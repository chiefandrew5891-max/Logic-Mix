package com.akynex.logicmix.domain.mechanical.light

import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.hint.HintRequest
import com.akynex.logicmix.domain.mechanical.MechanicalMoveResult
import com.akynex.logicmix.domain.mechanical.MechanicalOutcome
import com.akynex.logicmix.domain.mechanical.MechanicalSession
import com.akynex.logicmix.domain.mechanical.MechanicalSnapshot

enum class LightStatus { PLAYING, SOLVED, LOST }

enum class LightVerdict { SOLVED, WRONG, LOST, UNCHANGED, LOCKED }

/**
 * One play of a Light Path task under the common LogicMIX rules: two attempts, three hints. Moving and turning gems is
 * free and never shows where the beam goes; only [check] judges and may spend an attempt.
 */
class LightGame private constructor(
    val task: LightTask,
    private val session: MechanicalSession<LightTask, LightState, LightAction>,
    attemptsUsed: Int,
    private var wrongKey: String?,
) {
    constructor(task: LightTask) : this(task, newSession(task), 0, null)

    var attemptsUsed: Int = attemptsUsed
        private set

    val state: LightState get() = session.state
    val hintsUsed: Int get() = session.hintsUsed
    val attemptsLeft: Int get() = (MAX_ATTEMPTS - attemptsUsed).coerceAtLeast(0)
    val canUndo: Boolean get() = session.canUndo

    val status: LightStatus
        get() = when {
            session.outcome == MechanicalOutcome.WON -> LightStatus.SOLVED
            attemptsUsed >= MAX_ATTEMPTS -> LightStatus.LOST
            else -> LightStatus.PLAYING
        }
    val locked: Boolean get() = status != LightStatus.PLAYING

    private fun act(a: LightAction) = !locked && session.perform(a) == MechanicalMoveResult.APPLIED

    fun rotate(gem: Int) = act(LightAction.Rotate(gem))
    fun move(gem: Int, slot: Int) = act(LightAction.Move(gem, slot))
    fun undo(): Boolean = !locked && session.undo()

    /** Back to the starting arrangement; spent hints and attempts stay spent. */
    fun restart() { if (!locked) session.restart() }

    /** Always available. Pressing it again on the same arrangement costs nothing. */
    fun check(): LightVerdict {
        if (locked) return LightVerdict.LOCKED
        if (LightOptics.isCorrect(task, state)) {
            session.perform(LightAction.Check)
            wrongKey = null
            return LightVerdict.SOLVED
        }
        val k = state.key()
        if (k == wrongKey) return LightVerdict.UNCHANGED
        wrongKey = k
        attemptsUsed++
        return if (attemptsUsed >= MAX_ATTEMPTS) LightVerdict.LOST else LightVerdict.WRONG
    }

    /** The next official hint (more concrete each time) or null when none is left. */
    fun hint(): LightHint? {
        if (locked || HintPolicy.left(hintsUsed) <= 0) return null
        if (!HintPermit.Local.allow(HintRequest(task.ref.taskId, hintsUsed + 1))) return null
        val h = LightSolver.hint(task, state, hintsUsed + 1) ?: return null
        session.useHint() ?: return null
        return h
    }

    fun save(): String = listOf(attemptsUsed, hintsUsed, wrongKey.orEmpty(), LightStateCodec.encode(state)).joinToString("#")

    companion object {
        const val MAX_ATTEMPTS = 2

        private fun newSession(task: LightTask) = MechanicalSession(LightPuzzle, LightStateCodec, task.ref, task)

        fun restore(task: LightTask, raw: String): LightGame? {
            val p = raw.split("#", limit = 4)
            if (p.size != 4) return null
            val attempts = p[0].toIntOrNull()?.coerceIn(0, MAX_ATTEMPTS) ?: return null
            val hints = p[1].toIntOrNull()?.coerceIn(0, HintPolicy.DEFAULT_MAX) ?: return null
            val snap = MechanicalSnapshot(task.ref, LightStateCodec.version, p[3], hints, attempts)
            val session = MechanicalSession.restore(LightPuzzle, LightStateCodec, task, snap) ?: return null
            val s = session.state
            if (s.slots.size != task.gems.size || s.slots.any { it !in task.pedestals.indices }) return null
            return LightGame(task, session, attempts, p[2].ifEmpty { null })
        }
    }
}
