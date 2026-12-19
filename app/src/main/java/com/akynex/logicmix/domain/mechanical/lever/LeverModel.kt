package com.akynex.logicmix.domain.mechanical.lever

import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef

object LeverMechanism {
    const val ID = "ml.lever_logic"
}

enum class LeverSlotKind { FREE, FIXED, LINK }

/**
 * An attachment mark on a beam at integer position [x] (0..length). FREE takes an inventory weight, FIXED carries a given
 * weight of [mass], LINK holds the child beam [child] that hangs from here by its pivot.
 */
class LeverSlot(val id: Int, val beam: Int, val x: Int, val kind: LeverSlotKind, val mass: Int = 0, val child: Int = -1)

/** A rigid, weightless beam with integer marks 0..[length]. [pivots] are the allowed support positions; the first is where it starts. */
class LeverBeam(val id: Int, val length: Int, val pivots: List<Int>) {
    val movable: Boolean get() = pivots.size > 1
    val initialPivot: Int get() = pivots.first()
}

class LeverWeight(val id: String, val mass: Int)

/**
 * Beam 0 is the root and hangs from the ceiling support; every other beam hangs by its pivot from exactly one LINK slot of its parent.
 * Everything is integer, so equilibrium is decided exactly: for every beam the sum of mass * (position - pivot) must be zero.
 */
class LeverTask(
    val ref: MechanicalTaskRef,
    val beams: List<LeverBeam>,
    val slots: List<LeverSlot>,
    val inventory: List<LeverWeight>,
) {
    val freeSlots: List<LeverSlot> get() = slots.filter { it.kind == LeverSlotKind.FREE }
    fun slot(id: Int): LeverSlot? = slots.firstOrNull { it.id == id }
    fun slotsOf(beam: Int): List<LeverSlot> = slots.filter { it.beam == beam }
    fun parentSlot(beam: Int): LeverSlot? = slots.firstOrNull { it.kind == LeverSlotKind.LINK && it.child == beam }
    fun weight(id: String): LeverWeight? = inventory.firstOrNull { it.id == id }
    fun depth(beam: Int): Int {
        var d = 0
        var cur = beam
        while (d <= beams.size) {
            val p = parentSlot(cur) ?: return d
            cur = p.beam
            d++
        }
        return d
    }
}

/** [placed] maps FREE slot id to weight id; [pivots] overrides the starting support position of a beam. Beams stay level until the answer is checked. */
data class LeverState(
    val placed: Map<Int, String> = emptyMap(),
    val pivots: Map<Int, Int> = emptyMap(),
    val solved: Boolean = false,
) {
    fun pivotOf(task: LeverTask, beam: Int): Int = pivots[beam] ?: task.beams[beam].initialPivot
}

sealed class LeverAction {
    data class Place(val weightId: String, val slotId: Int) : LeverAction()
    data class Remove(val slotId: Int) : LeverAction()
    data class MovePivot(val beam: Int, val x: Int) : LeverAction()
    object Check : LeverAction()
}
