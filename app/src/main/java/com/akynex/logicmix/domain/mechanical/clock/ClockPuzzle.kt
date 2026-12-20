package com.akynex.logicmix.domain.mechanical.clock

import com.akynex.logicmix.domain.mechanical.MechanicalOutcome
import com.akynex.logicmix.domain.mechanical.MechanicalPuzzle
import com.akynex.logicmix.domain.mechanical.MechanicalStateCodec

/**
 * Works out every correct answer straight from the task's goal, never from anything the generator stored.
 * SET_TIME and NUMBER tasks accept any value in the answer set; CHOICE tasks have exactly the options whose
 * meaning matches the goal.
 */
object ClockSolver {
    /** Search horizon (real minutes) for "first moment" goals. */
    const val HORIZON = 4000
    const val MAX_NUMBER = 999

    fun timeAnswers(task: ClockTask): Set<Int> = when (val g = task.goal) {
        is ClockGoal.ShiftTime -> setOf(ClockMath.norm(task.clocks[g.clock].start + g.delta))
        is ClockGoal.TurnTo -> if (g.degrees % 6 == 0) setOf(ClockMath.norm(task.clocks[g.clock].start + g.degrees / 6)) else emptySet()
        is ClockGoal.SetAngleInRange -> (g.from..g.to).filter { ClockMath.angleHalf(it) == g.halfDeg }.toSet()
        is ClockGoal.ShownAfter -> listOfNotNull(task.clocks[g.clock].let { it.rate.shown(it.start, g.delta) }).toSet()
        else -> emptySet()
    }

    fun numberAnswers(task: ClockTask): Set<Int> = when (val g = task.goal) {
        is ClockGoal.AngleAt -> ClockMath.angleHalf(task.clocks[g.clock].start).takeIf { it % 2 == 0 }?.let { setOf(it / 2) } ?: emptySet<Int>()
        is ClockGoal.HourTurnMinutes -> setOf(2 * g.degrees)
        is ClockGoal.BetweenTimes -> setOf(ClockMath.norm(task.clocks[g.b].start - task.clocks[g.a].start))
        is ClockGoal.RealUntilShows -> {
            val c = task.clocks[g.clock]
            listOfNotNull((1..HORIZON).firstOrNull { c.rate.shown(c.start, it) == g.shown }).toSet()
        }
        is ClockGoal.FirstMinuteHandsMeet -> first(task, g.a, g.b) { x, y -> ClockMath.minute(x) == ClockMath.minute(y) }
        is ClockGoal.FirstSameTime -> first(task, g.a, g.b) { x, y -> x == y }
        else -> emptySet()
    }

    private fun first(task: ClockTask, a: Int, b: Int, same: (Int, Int) -> Boolean): Set<Int> {
        val ca = task.clocks[a]
        val cb = task.clocks[b]
        for (t in 1..HORIZON) {
            val x = ca.rate.shown(ca.start, t) ?: continue
            val y = cb.rate.shown(cb.start, t) ?: continue
            if (same(x, y)) return setOf(t)
        }
        return emptySet()
    }

    fun optionIsCorrect(task: ClockTask, option: ClockOption): Boolean = when (option) {
        is ClockOption.Time -> option.minute in timeAnswers(task)
        is ClockOption.Face -> (task.goal as? ClockGoal.FaceWithAngle)?.let { ClockMath.angleHalf(option.minute) == it.halfDeg } ?: (option.minute in timeAnswers(task))
        is ClockOption.Degrees -> (task.goal as? ClockGoal.MinuteTurn)?.let { option.degrees == 6 * it.delta } ?: false
        is ClockOption.Minutes -> option.minutes in numberAnswers(task)
        is ClockOption.Dial -> (task.goal as? ClockGoal.WhichDial)?.let { g ->
            task.clocks.getOrNull(option.clock)?.let { it.rate.shown(it.start, g.delta) == g.target }
        } ?: false
    }

    fun correctIndices(task: ClockTask): List<Int> = task.options.indices.filter { optionIsCorrect(task, task.options[it]) }

    fun isCorrect(task: ClockTask, state: ClockState): Boolean = when (task.mode) {
        ClockMode.SET_TIME -> ClockMath.norm(state.time) in timeAnswers(task)
        ClockMode.NUMBER -> state.number in numberAnswers(task)
        ClockMode.CHOICE -> state.choice in task.options.indices && optionIsCorrect(task, task.options[state.choice])
    }

    /** The accepted time closest (round the dial) to [from], so a hint never points at a far-away alternative. */
    fun nearestTime(task: ClockTask, from: Int): Int? = timeAnswers(task).minByOrNull {
        val d = Math.floorMod(it - from, ClockMath.CYCLE)
        minOf(d, ClockMath.CYCLE - d)
    }

    /** Graded official hint: [level] 1..3, each more concrete than the last. */
    fun hint(task: ClockTask, state: ClockState, level: Int): ClockHint? = when (task.mode) {
        ClockMode.SET_TIME -> nearestTime(task, state.time)?.let { t ->
            when {
                level <= 1 -> ClockHint.Hour(ClockMath.hour(t))
                level == 2 -> ClockHint.Minute(ClockMath.minute(t))
                else -> ClockHint.Exact(t)
            }
        }
        ClockMode.NUMBER -> numberAnswers(task).firstOrNull()?.let { a ->
            when {
                level <= 1 -> ClockHint.Range(maxOf(0, a - 20), a + 20)
                level == 2 -> ClockHint.Range(maxOf(0, a - 5), a + 5)
                else -> ClockHint.Number(a)
            }
        }
        ClockMode.CHOICE -> {
            val right = correctIndices(task).toSet()
            task.options.indices.filter { it !in right }.getOrNull(maxOf(level, 1) - 1)?.let { ClockHint.Eliminate(it) }
        }
    }
}

object ClockPuzzle : MechanicalPuzzle<ClockTask, ClockState, ClockAction> {
    override val mechanicId = ClockMechanism.ID

    override fun initialState(task: ClockTask) = ClockState(time = task.startTime)

    override fun isLegal(task: ClockTask, state: ClockState, action: ClockAction): Boolean = !state.solved && when (action) {
        is ClockAction.SetTime -> task.mode == ClockMode.SET_TIME && action.minute in 0 until ClockMath.CYCLE
        is ClockAction.SetNumber -> task.mode == ClockMode.NUMBER && action.value in 0..ClockSolver.MAX_NUMBER
        is ClockAction.Choose -> task.mode == ClockMode.CHOICE && action.index in task.options.indices
        ClockAction.Check -> ClockSolver.isCorrect(task, state)
    }

    override fun apply(task: ClockTask, state: ClockState, action: ClockAction): ClockState = when (action) {
        is ClockAction.SetTime -> state.copy(time = action.minute)
        is ClockAction.SetNumber -> state.copy(number = action.value)
        is ClockAction.Choose -> state.copy(choice = action.index)
        ClockAction.Check -> state.copy(solved = true)
    }

    override fun outcome(task: ClockTask, state: ClockState): MechanicalOutcome =
        if (state.solved) MechanicalOutcome.WON else MechanicalOutcome.IN_PROGRESS

    override fun hint(task: ClockTask, state: ClockState): ClockAction? = when (task.mode) {
        ClockMode.SET_TIME -> ClockSolver.nearestTime(task, state.time)?.let { ClockAction.SetTime(it) }
        ClockMode.NUMBER -> ClockSolver.numberAnswers(task).firstOrNull()?.let { ClockAction.SetNumber(it) }
        ClockMode.CHOICE -> ClockSolver.correctIndices(task).firstOrNull()?.let { ClockAction.Choose(it) }
    }
}

object ClockStateCodec : MechanicalStateCodec<ClockState> {
    override val version = 1

    override fun encode(state: ClockState) = "${if (state.solved) 1 else 0};${state.time};${state.number};${state.choice}"

    override fun decode(version: Int, raw: String): ClockState? {
        if (version != 1) return null
        val p = raw.split(";")
        if (p.size != 4 || p[0] !in listOf("0", "1")) return null
        val time = p[1].toIntOrNull()?.takeIf { it in 0 until ClockMath.CYCLE } ?: return null
        val number = p[2].toIntOrNull()?.takeIf { it in 0..ClockSolver.MAX_NUMBER } ?: return null
        val choice = p[3].toIntOrNull()?.takeIf { it >= -1 } ?: return null
        return ClockState(time, number, choice, p[0] == "1")
    }
}
