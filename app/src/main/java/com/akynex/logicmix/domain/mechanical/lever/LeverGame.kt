package com.akynex.logicmix.domain.mechanical.lever

import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.hint.HintRequest
import com.akynex.logicmix.domain.mechanical.MechanicalMoveResult
import com.akynex.logicmix.domain.mechanical.MechanicalOutcome
import com.akynex.logicmix.domain.mechanical.MechanicalSession
import com.akynex.logicmix.domain.mechanical.MechanicalSnapshot

enum class LeverStatus { PLAYING, SOLVED, LOST }

enum class LeverVerdict { SOLVED, WRONG, LOST, UNCHANGED, LOCKED }

/**
 * One play of a Lever Logic task under the common LogicMIX rules: two attempts, three hints. Placing, moving supports,
 * removing, undoing and restarting are free and say nothing about correctness; only [check] judges and may spend an attempt.
 */
class LeverGame private constructor(
    val task: LeverTask,
    private val session: MechanicalSession<LeverTask, LeverState, LeverAction>,
    attemptsUsed: Int,
    private var wrongKey: String?,
) {
    constructor(task: LeverTask) : this(task, newSession(task), 0, null)

    var attemptsUsed: Int = attemptsUsed
        private set

    val state: LeverState get() = session.state
    val hintsUsed: Int get() = session.hintsUsed
    val attemptsLeft: Int get() = (MAX_ATTEMPTS - attemptsUsed).coerceAtLeast(0)
    val canUndo: Boolean get() = session.canUndo && !locked

    val status: LeverStatus
        get() = when {
            session.outcome == MechanicalOutcome.WON -> LeverStatus.SOLVED
            attemptsUsed >= MAX_ATTEMPTS -> LeverStatus.LOST
            else -> LeverStatus.PLAYING
        }
    val locked: Boolean get() = status != LeverStatus.PLAYING

    private fun key(s: LeverState) =
        s.placed.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" } + "|" +
            task.beams.indices.joinToString(",") { s.pivotOf(task, it).toString() }

    private fun act(a: LeverAction) = !locked && session.perform(a) == MechanicalMoveResult.APPLIED

    fun place(weightId: String, slotId: Int) = act(LeverAction.Place(weightId, slotId))
    fun remove(slotId: Int) = act(LeverAction.Remove(slotId))
    fun movePivot(beam: Int, x: Int) = act(LeverAction.MovePivot(beam, x))
    fun undo(): Boolean = !locked && session.undo()

    /** Clears the weights and puts the supports back; spent hints and attempts stay spent. */
    fun restart() { if (!locked) session.restart() }

    /** Always available, whatever the construction looks like. */
    fun check(): LeverVerdict {
        if (locked) return LeverVerdict.LOCKED
        if (LeverPhysics.evaluate(task, state).solved) {
            session.perform(LeverAction.Check)
            wrongKey = null
            return LeverVerdict.SOLVED
        }
        val k = key(state)
        if (k == wrongKey) return LeverVerdict.UNCHANGED
        wrongKey = k
        attemptsUsed++
        return if (attemptsUsed >= MAX_ATTEMPTS) LeverVerdict.LOST else LeverVerdict.WRONG
    }

    fun hint(): LeverAction? {
        if (locked || HintPolicy.left(hintsUsed) <= 0) return null
        if (!HintPermit.Local.allow(HintRequest(task.ref.taskId, hintsUsed + 1))) return null
        return session.useHint()
    }

    fun save(): String = listOf(attemptsUsed, hintsUsed, wrongKey.orEmpty(), LeverStateCodec.encode(state)).joinToString("#")

    companion object {
        const val MAX_ATTEMPTS = 2

        private fun newSession(task: LeverTask) = MechanicalSession(LeverPuzzle, LeverStateCodec, task.ref, task)

        fun restore(task: LeverTask, raw: String): LeverGame? {
            val p = raw.split("#", limit = 4)
            if (p.size != 4) return null
            val attempts = p[0].toIntOrNull()?.coerceIn(0, MAX_ATTEMPTS) ?: return null
            val hints = p[1].toIntOrNull()?.coerceIn(0, HintPolicy.DEFAULT_MAX) ?: return null
            val snap = MechanicalSnapshot(task.ref, LeverStateCodec.version, p[3], hints, attempts)
            val session = MechanicalSession.restore(LeverPuzzle, LeverStateCodec, task, snap) ?: return null
            return LeverGame(task, session, attempts, p[2].ifEmpty { null })
        }
    }
}
