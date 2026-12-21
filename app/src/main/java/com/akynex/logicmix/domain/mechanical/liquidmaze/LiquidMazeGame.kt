package com.akynex.logicmix.domain.mechanical.liquidmaze

import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.hint.HintRequest
import com.akynex.logicmix.domain.mechanical.MechanicalMoveResult
import com.akynex.logicmix.domain.mechanical.MechanicalOutcome
import com.akynex.logicmix.domain.mechanical.MechanicalPuzzle
import com.akynex.logicmix.domain.mechanical.MechanicalSession
import com.akynex.logicmix.domain.mechanical.MechanicalSnapshot
import com.akynex.logicmix.domain.mechanical.MechanicalStateCodec

data class LmState(val choice: Int = -1, val struck: Set<Int> = emptySet(), val solved: Boolean = false)

sealed interface LmAction {
    data class Choose(val option: Int) : LmAction
    data class Strike(val option: Int) : LmAction
    data object Check : LmAction
}

object LiquidMazePuzzle : MechanicalPuzzle<LmTask, LmState, LmAction> {
    override val mechanicId = LiquidMazeMechanism.ID

    override fun initialState(task: LmTask) = LmState()

    override fun isLegal(task: LmTask, state: LmState, action: LmAction): Boolean = !state.solved && when (action) {
        is LmAction.Choose -> action.option in 0 until task.optionCount && action.option !in state.struck && action.option != state.choice
        is LmAction.Strike -> action.option in 0 until task.optionCount && action.option !in state.struck
        LmAction.Check -> state.choice == LiquidMazeRules.correctOption(task)
    }

    override fun apply(task: LmTask, state: LmState, action: LmAction): LmState = when (action) {
        is LmAction.Choose -> state.copy(choice = action.option)
        is LmAction.Strike -> state.copy(struck = state.struck + action.option, choice = if (state.choice == action.option) -1 else state.choice)
        LmAction.Check -> state.copy(solved = true)
    }

    override fun outcome(task: LmTask, state: LmState) = if (state.solved) MechanicalOutcome.WON else MechanicalOutcome.IN_PROGRESS

    /** Crosses out a wrong option, or points at the right one when only it and one more remain. */
    override fun hint(task: LmTask, state: LmState): LmAction? {
        if (state.solved) return null
        val right = LiquidMazeRules.correctOption(task)
        if (right < 0) return null
        val wrong = (0 until task.optionCount).filter { it != right && it !in state.struck }
        return when {
            state.choice == right -> LmAction.Check
            state.choice in wrong -> LmAction.Strike(state.choice)
            wrong.size > 1 -> LmAction.Strike(wrong.first())
            else -> LmAction.Choose(right)
        }
    }
}

object LiquidMazeStateCodec : MechanicalStateCodec<LmState> {
    override val version = 1

    override fun encode(state: LmState): String = (if (state.solved) "1" else "0") + ";" + state.choice + ";" + state.struck.sorted().joinToString(",")

    override fun decode(version: Int, raw: String): LmState? {
        if (version != 1) return null
        val p = raw.split(";")
        if (p.size != 3 || p[0] !in listOf("0", "1")) return null
        val choice = p[1].toIntOrNull() ?: return null
        val struck = if (p[2].isEmpty()) emptyList() else p[2].split(",").map { it.toIntOrNull() ?: return null }
        if (choice < -1 || struck.any { it < 0 }) return null
        return LmState(choice, struck.toSet(), p[0] == "1")
    }
}

enum class LmStatus { PLAYING, SOLVED, LOST }

enum class LmVerdict { SOLVED, WRONG, LOST, UNCHANGED, LOCKED }

/** One play under the common rules: two attempts, three hints via HintPolicy / HintPermit. Choosing is free; only [check] judges. */
class LiquidMazeGame private constructor(
    val task: LmTask,
    private val session: MechanicalSession<LmTask, LmState, LmAction>,
    attemptsUsed: Int,
    private var wrongChoice: Int,
) {
    constructor(task: LmTask) : this(task, newSession(task), 0, -2)

    var attemptsUsed: Int = attemptsUsed
        private set

    val state: LmState get() = session.state
    val hintsUsed: Int get() = session.hintsUsed
    val attemptsLeft: Int get() = (MAX_ATTEMPTS - attemptsUsed).coerceAtLeast(0)
    val status: LmStatus
        get() = when {
            session.outcome == MechanicalOutcome.WON -> LmStatus.SOLVED
            attemptsUsed >= MAX_ATTEMPTS -> LmStatus.LOST
            else -> LmStatus.PLAYING
        }
    val locked: Boolean get() = status != LmStatus.PLAYING

    fun choose(option: Int): Boolean = !locked && session.perform(LmAction.Choose(option)) == MechanicalMoveResult.APPLIED

    fun check(): LmVerdict {
        if (locked) return LmVerdict.LOCKED
        if (state.choice < 0) return LmVerdict.UNCHANGED
        if (state.choice == LiquidMazeRules.correctOption(task)) {
            session.perform(LmAction.Check)
            return LmVerdict.SOLVED
        }
        if (state.choice == wrongChoice) return LmVerdict.UNCHANGED
        wrongChoice = state.choice
        attemptsUsed++
        return if (attemptsUsed >= MAX_ATTEMPTS) LmVerdict.LOST else LmVerdict.WRONG
    }

    fun hint(): LmAction? {
        if (locked || HintPolicy.left(hintsUsed) <= 0) return null
        if (!HintPermit.Local.allow(HintRequest(task.ref.taskId, hintsUsed + 1))) return null
        val a = session.useHint() ?: return null
        if (a !is LmAction.Check) session.perform(a)
        return a
    }

    fun save(): String = listOf(attemptsUsed, hintsUsed, wrongChoice, LiquidMazeStateCodec.encode(state)).joinToString("#")

    companion object {
        const val MAX_ATTEMPTS = 2

        private fun newSession(task: LmTask) = MechanicalSession(LiquidMazePuzzle, LiquidMazeStateCodec, task.ref, task)

        fun restore(task: LmTask, raw: String): LiquidMazeGame? {
            val p = raw.split("#", limit = 4)
            if (p.size != 4) return null
            val attempts = p[0].toIntOrNull()?.coerceIn(0, MAX_ATTEMPTS) ?: return null
            val hints = p[1].toIntOrNull()?.coerceIn(0, HintPolicy.DEFAULT_MAX) ?: return null
            val wrong = p[2].toIntOrNull() ?: return null
            val decoded = LiquidMazeStateCodec.decode(LiquidMazeStateCodec.version, p[3]) ?: return null
            if (decoded.choice >= task.optionCount || decoded.struck.any { it >= task.optionCount }) return null
            val snap = MechanicalSnapshot(task.ref, LiquidMazeStateCodec.version, p[3], hints, attempts)
            val session = MechanicalSession.restore(LiquidMazePuzzle, LiquidMazeStateCodec, task, snap) ?: return null
            return LiquidMazeGame(task, session, attempts, wrong)
        }
    }
}
