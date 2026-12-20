package com.akynex.logicmix.domain.mechanical.clock

import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.hint.HintRequest
import com.akynex.logicmix.domain.mechanical.MechanicalMoveResult
import com.akynex.logicmix.domain.mechanical.MechanicalOutcome
import com.akynex.logicmix.domain.mechanical.MechanicalSession
import com.akynex.logicmix.domain.mechanical.MechanicalSnapshot

enum class ClockStatus { PLAYING, SOLVED, LOST }

enum class ClockVerdict { SOLVED, WRONG, LOST, UNCHANGED, LOCKED }

/**
 * One play of a Clockwork task under the common LogicMIX rules: two attempts, three hints. Setting hands, steppers and
 * cards are free and say nothing about correctness; only [check] judges and may spend an attempt.
 */
class ClockGame private constructor(
    val task: ClockTask,
    private val session: MechanicalSession<ClockTask, ClockState, ClockAction>,
    attemptsUsed: Int,
    private var wrongKey: String?,
) {
    constructor(task: ClockTask) : this(task, newSession(task), 0, null)

    var attemptsUsed: Int = attemptsUsed
        private set

    val state: ClockState get() = session.state
    val hintsUsed: Int get() = session.hintsUsed
    val attemptsLeft: Int get() = (MAX_ATTEMPTS - attemptsUsed).coerceAtLeast(0)

    val status: ClockStatus
        get() = when {
            session.outcome == MechanicalOutcome.WON -> ClockStatus.SOLVED
            attemptsUsed >= MAX_ATTEMPTS -> ClockStatus.LOST
            else -> ClockStatus.PLAYING
        }
    val locked: Boolean get() = status != ClockStatus.PLAYING

    private fun key(s: ClockState) = when (task.mode) {
        ClockMode.SET_TIME -> "t${s.time}"
        ClockMode.NUMBER -> "n${s.number}"
        ClockMode.CHOICE -> "c${s.choice}"
    }

    private fun act(a: ClockAction) = !locked && session.perform(a) == MechanicalMoveResult.APPLIED

    fun setTime(minute: Int) = act(ClockAction.SetTime(ClockMath.norm(minute)))
    fun setNumber(value: Int) = act(ClockAction.SetNumber(value))
    fun choose(index: Int) = act(ClockAction.Choose(index))
    fun undo(): Boolean = !locked && session.undo()

    /** Back to the starting reading; spent hints and attempts stay spent. */
    fun restart() { if (!locked) session.restart() }

    /** Always available. A choice task with nothing picked is not judged. */
    fun check(): ClockVerdict {
        if (locked) return ClockVerdict.LOCKED
        if (task.mode == ClockMode.CHOICE && state.choice < 0) return ClockVerdict.UNCHANGED
        if (ClockSolver.isCorrect(task, state)) {
            session.perform(ClockAction.Check)
            wrongKey = null
            return ClockVerdict.SOLVED
        }
        val k = key(state)
        if (k == wrongKey) return ClockVerdict.UNCHANGED
        wrongKey = k
        attemptsUsed++
        return if (attemptsUsed >= MAX_ATTEMPTS) ClockVerdict.LOST else ClockVerdict.WRONG
    }

    /** The next official hint (more concrete each time) or null when none is left. */
    fun hint(): ClockHint? {
        if (locked || HintPolicy.left(hintsUsed) <= 0) return null
        if (!HintPermit.Local.allow(HintRequest(task.ref.taskId, hintsUsed + 1))) return null
        val level = hintsUsed + 1
        val h = ClockSolver.hint(task, state, level) ?: return null
        session.useHint() ?: return null
        return h
    }

    fun save(): String = listOf(attemptsUsed, hintsUsed, wrongKey.orEmpty(), ClockStateCodec.encode(state)).joinToString("#")

    companion object {
        const val MAX_ATTEMPTS = 2

        private fun newSession(task: ClockTask) = MechanicalSession(ClockPuzzle, ClockStateCodec, task.ref, task)

        fun restore(task: ClockTask, raw: String): ClockGame? {
            val p = raw.split("#", limit = 4)
            if (p.size != 4) return null
            val attempts = p[0].toIntOrNull()?.coerceIn(0, MAX_ATTEMPTS) ?: return null
            val hints = p[1].toIntOrNull()?.coerceIn(0, HintPolicy.DEFAULT_MAX) ?: return null
            val snap = MechanicalSnapshot(task.ref, ClockStateCodec.version, p[3], hints, attempts)
            val session = MechanicalSession.restore(ClockPuzzle, ClockStateCodec, task, snap) ?: return null
            if (session.state.choice >= task.options.size) return null
            return ClockGame(task, session, attempts, p[2].ifEmpty { null })
        }
    }
}
