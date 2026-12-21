package com.akynex.logicmix.domain.mechanical.hydraulic

import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.hint.HintRequest
import com.akynex.logicmix.domain.mechanical.MechanicalMoveResult
import com.akynex.logicmix.domain.mechanical.MechanicalOutcome
import com.akynex.logicmix.domain.mechanical.MechanicalSession
import com.akynex.logicmix.domain.mechanical.MechanicalSnapshot

enum class HydStatus { PLAYING, SOLVED, LOST }

enum class HydVerdict { SOLVED, WRONG, LOST, UNCHANGED, LOCKED }

/**
 * One play of a hydraulic task under the common LogicMIX rules: two attempts, three hints through HintPolicy / HintPermit.
 * Choosing, switching drives, undoing and restarting are free and say nothing about correctness; only [check] judges and may spend an attempt.
 */
class HydraulicGame private constructor(
    val task: HydTask,
    private val session: MechanicalSession<HydTask, HydState, HydAction>,
    attemptsUsed: Int,
    private var wrongKey: String?,
) {
    constructor(task: HydTask) : this(task, newSession(task), 0, null)

    var attemptsUsed: Int = attemptsUsed
        private set

    val state: HydState get() = session.state
    val hintsUsed: Int get() = session.hintsUsed
    val attemptsLeft: Int get() = (MAX_ATTEMPTS - attemptsUsed).coerceAtLeast(0)
    val canUndo: Boolean get() = session.canUndo && !locked

    val status: HydStatus
        get() = when {
            session.outcome == MechanicalOutcome.WON -> HydStatus.SOLVED
            attemptsUsed >= MAX_ATTEMPTS -> HydStatus.LOST
            else -> HydStatus.PLAYING
        }
    val locked: Boolean get() = status != HydStatus.PLAYING

    private fun key(s: HydState) = "${s.choice}|${s.modes.joinToString(",")}"

    private fun act(a: HydAction) = !locked && session.perform(a) == MechanicalMoveResult.APPLIED

    fun choose(option: Int) = act(HydAction.Choose(option))
    fun setDrive(drive: Int, mode: Int) = act(HydAction.SetDrive(drive, mode))
    fun undo(): Boolean = !locked && session.undo()

    /** Back to the start; spent hints and attempts stay spent. */
    fun restart() { if (!locked) session.restart() }

    /** Always available, whatever the construction looks like. */
    fun check(): HydVerdict {
        if (locked) return HydVerdict.LOCKED
        if (HydraulicPhysics.isCorrect(task, state)) {
            session.perform(HydAction.Check)
            wrongKey = null
            return HydVerdict.SOLVED
        }
        val k = key(state)
        if (k == wrongKey) return HydVerdict.UNCHANGED
        wrongKey = k
        attemptsUsed++
        return if (attemptsUsed >= MAX_ATTEMPTS) HydVerdict.LOST else HydVerdict.WRONG
    }

    /** A hint: crossing out an option or setting a drive is applied to the state here, so the screen only has to show it. */
    fun hint(): HydAction? {
        if (locked || HintPolicy.left(hintsUsed) <= 0) return null
        if (!HintPermit.Local.allow(HintRequest(task.ref.taskId, hintsUsed + 1))) return null
        val a = session.useHint() ?: return null
        when (a) {
            is HydAction.Strike, is HydAction.Choose, is HydAction.SetDrive -> session.perform(a)
            HydAction.Check -> Unit
        }
        return a
    }

    fun save(): String = listOf(attemptsUsed, hintsUsed, wrongKey.orEmpty(), HydraulicStateCodec.encode(state)).joinToString("#")

    companion object {
        const val MAX_ATTEMPTS = 2

        private fun newSession(task: HydTask) = MechanicalSession(HydraulicPuzzle, HydraulicStateCodec, task.ref, task)

        private fun fits(task: HydTask, s: HydState): Boolean =
            s.choice < task.optionCount && s.struck.all { it < task.optionCount } &&
                (task.kind.isChoice && s.modes.isEmpty() || !task.kind.isChoice && s.modes.size == task.drives.size && s.modes.all { it <= task.pressures.size })

        fun restore(task: HydTask, raw: String): HydraulicGame? {
            val p = raw.split("#", limit = 4)
            if (p.size != 4) return null
            val attempts = p[0].toIntOrNull()?.coerceIn(0, MAX_ATTEMPTS) ?: return null
            val hints = p[1].toIntOrNull()?.coerceIn(0, HintPolicy.DEFAULT_MAX) ?: return null
            val decoded = HydraulicStateCodec.decode(HydraulicStateCodec.version, p[3]) ?: return null
            if (!fits(task, decoded)) return null
            val snap = MechanicalSnapshot(task.ref, HydraulicStateCodec.version, p[3], hints, attempts)
            val session = MechanicalSession.restore(HydraulicPuzzle, HydraulicStateCodec, task, snap) ?: return null
            return HydraulicGame(task, session, attempts, p[2].ifEmpty { null })
        }
    }
}
