package com.akynex.logicmix.domain.mechanical.hydraulic

import com.akynex.logicmix.domain.mechanical.MechanicalOutcome
import com.akynex.logicmix.domain.mechanical.MechanicalPuzzle
import com.akynex.logicmix.domain.mechanical.MechanicalStateCodec

/** Independent solver: tries every answer under the physics, so it never reads how the generator built the task. */
object HydraulicSolver {
    /** Options of a choice task that are correct (exactly one for the forecasts, at least one for a piston). */
    fun correctOptions(task: HydTask): List<Int> = when (task.kind) {
        HydKind.FILL_FORECAST, HydKind.EVENT_ORDER -> HydraulicPhysics.correctOption(task).let { if (it >= 0) listOf(it) else emptyList() }
        HydKind.PISTON_AREA -> task.areas.indices.filter { HydraulicPhysics.pistonWorks(task, task.areas[it]) }
        else -> emptyList()
    }

    /** All settings of the drives that solve the task; at most (pressures + 1)^drives candidates are tried. */
    fun driveSolutions(task: HydTask, limit: Int = Int.MAX_VALUE): List<List<Int>> {
        val n = task.drives.size
        val base = task.pressures.size + 1
        var total = 1L
        repeat(n) { total *= base }
        if (n == 0 || total > 100_000) return emptyList()
        val out = ArrayList<List<Int>>()
        for (code in 0 until total) {
            var c = code
            val modes = List(n) { val m = (c % base).toInt(); c /= base; m }
            if (HydraulicPhysics.drivesSolved(task, modes)) {
                out += modes
                if (out.size >= limit) break
            }
        }
        return out
    }

    fun hasSolution(task: HydTask): Boolean =
        if (task.kind.isChoice) correctOptions(task).isNotEmpty() else driveSolutions(task, 1).isNotEmpty()

    /** A useful next action: cross out a wrong option, set the first wrong drive, or check when everything is right. */
    fun hint(task: HydTask, state: HydState): HydAction? {
        if (state.solved) return null
        if (task.kind.isChoice) {
            val right = correctOptions(task)
            if (right.isEmpty()) return null
            val wrong = (0 until task.optionCount).filter { it !in right && it !in state.struck }
            return when {
                state.choice in right -> HydAction.Check
                state.choice in wrong -> HydAction.Strike(state.choice)
                wrong.isNotEmpty() && (0 until task.optionCount).count { it !in state.struck } > 2 -> HydAction.Strike(wrong.first())
                else -> HydAction.Choose(right.first { it !in state.struck })
            }
        }
        val modes = List(task.drives.size) { state.modes.getOrElse(it) { 0 } }
        val sols = driveSolutions(task)
        if (sols.isEmpty()) return null
        val best = sols.minByOrNull { s -> s.indices.count { s[it] != modes[it] } } ?: return null
        val i = best.indices.firstOrNull { best[it] != modes[it] } ?: return HydAction.Check
        return HydAction.SetDrive(i, best[i])
    }
}

object HydraulicPuzzle : MechanicalPuzzle<HydTask, HydState, HydAction> {
    override val mechanicId = HydraulicMechanism.ID

    override fun initialState(task: HydTask) = HydState(modes = List(if (task.kind.isChoice) 0 else task.drives.size) { 0 })

    override fun isLegal(task: HydTask, state: HydState, action: HydAction): Boolean = !state.solved && when (action) {
        is HydAction.Choose -> task.kind.isChoice && action.option in 0 until task.optionCount && action.option !in state.struck && action.option != state.choice
        is HydAction.SetDrive -> !task.kind.isChoice && action.drive in task.drives.indices && action.mode in 0..task.pressures.size &&
            state.modes.getOrElse(action.drive) { 0 } != action.mode
        is HydAction.Strike -> task.kind.isChoice && action.option in 0 until task.optionCount && action.option !in state.struck
        HydAction.Check -> HydraulicPhysics.isCorrect(task, state)
    }

    override fun apply(task: HydTask, state: HydState, action: HydAction): HydState = when (action) {
        is HydAction.Choose -> state.copy(choice = action.option)
        is HydAction.SetDrive -> state.copy(modes = List(task.drives.size) { if (it == action.drive) action.mode else state.modes.getOrElse(it) { 0 } })
        is HydAction.Strike -> state.copy(struck = state.struck + action.option, choice = if (state.choice == action.option) -1 else state.choice)
        HydAction.Check -> state.copy(solved = true)
    }

    override fun outcome(task: HydTask, state: HydState) = if (state.solved) MechanicalOutcome.WON else MechanicalOutcome.IN_PROGRESS

    override fun hint(task: HydTask, state: HydState): HydAction? = HydraulicSolver.hint(task, state)
}

object HydraulicStateCodec : MechanicalStateCodec<HydState> {
    override val version = 1

    override fun encode(state: HydState): String =
        (if (state.solved) "1" else "0") + ";" + state.choice + ";" + state.modes.joinToString(",") + ";" + state.struck.sorted().joinToString(",")

    override fun decode(version: Int, raw: String): HydState? {
        if (version != 1) return null
        val p = raw.split(";")
        if (p.size != 4 || p[0] !in listOf("0", "1")) return null
        val choice = p[1].toIntOrNull() ?: return null
        fun ints(s: String): List<Int>? = if (s.isEmpty()) emptyList() else s.split(",").map { it.toIntOrNull() ?: return null }
        val modes = ints(p[2]) ?: return null
        val struck = ints(p[3]) ?: return null
        if (choice < -1 || modes.any { it < 0 } || struck.any { it < 0 }) return null
        return HydState(choice, modes, struck.toSet(), p[0] == "1")
    }
}
