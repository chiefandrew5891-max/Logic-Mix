package com.akynex.logicmix.domain.mechanical.light

import com.akynex.logicmix.domain.mechanical.MechanicalOutcome
import com.akynex.logicmix.domain.mechanical.MechanicalPuzzle
import com.akynex.logicmix.domain.mechanical.MechanicalStateCodec

object LightPuzzle : MechanicalPuzzle<LightTask, LightState, LightAction> {
    override val mechanicId = LightMechanism.ID

    override fun initialState(task: LightTask) = LightState(task.gems.map { it.startSlot }, task.gems.map { it.startYaw })

    override fun isLegal(task: LightTask, state: LightState, action: LightAction): Boolean = !state.solved && when (action) {
        is LightAction.Rotate -> action.gem in task.gems.indices && !task.gems[action.gem].fixed
        is LightAction.Move -> task.canMove && action.gem in task.gems.indices && !task.gems[action.gem].fixed &&
            action.slot in task.freeSlots && state.slots.withIndex().none { (g, s) -> s == action.slot && g != action.gem } &&
            state.slots[action.gem] != action.slot
        LightAction.Check -> LightOptics.isCorrect(task, state)
    }

    override fun apply(task: LightTask, state: LightState, action: LightAction): LightState = when (action) {
        is LightAction.Rotate -> state.copy(yaws = state.yaws.toMutableList().also { it[action.gem] = (it[action.gem] + 1) % 4 })
        is LightAction.Move -> state.copy(slots = state.slots.toMutableList().also { it[action.gem] = action.slot })
        LightAction.Check -> state.copy(solved = true)
    }

    override fun outcome(task: LightTask, state: LightState) = if (state.solved) MechanicalOutcome.WON else MechanicalOutcome.IN_PROGRESS

    override fun hint(task: LightTask, state: LightState): LightAction? = when (val h = LightSolver.hint(task, state, 1)) {
        is LightHint.Place -> LightAction.Move(h.gem, h.slot)
        is LightHint.Turn -> LightAction.Rotate(h.gem)
        null -> null
    }
}

object LightStateCodec : MechanicalStateCodec<LightState> {
    override val version = 1

    override fun encode(state: LightState) = "${if (state.solved) 1 else 0};${state.slots.joinToString(",")};${state.yaws.joinToString(",")}"

    override fun decode(version: Int, raw: String): LightState? {
        if (version != 1) return null
        val p = raw.split(";")
        if (p.size != 3 || p[0] !in listOf("0", "1")) return null
        val slots = p[1].split(",").map { it.toIntOrNull() ?: return null }
        val yaws = p[2].split(",").map { it.toIntOrNull()?.takeIf { y -> y in 0..3 } ?: return null }
        if (slots.size != yaws.size || slots.isEmpty()) return null
        return LightState(slots, yaws, p[0] == "1")
    }
}
