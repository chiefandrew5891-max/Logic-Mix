package com.akynex.logicmix.domain.mechanical.lever

class LeverEval(val totals: Map<Int, Long>, val torques: Map<Int, Long>, val solved: Boolean)

/** Exact integer statics of massless rigid beams; never used while the player assembles, only for the final check and the solver. */
object LeverPhysics {
    fun evaluate(task: LeverTask, state: LeverState): LeverEval {
        val totals = HashMap<Int, Long>()
        val torques = HashMap<Int, Long>()
        fun total(beam: Int, depth: Int): Long {
            totals[beam]?.let { return it }
            if (depth > task.beams.size) return 0L
            val pivot = state.pivotOf(task, beam)
            var sum = 0L
            var torque = 0L
            for (s in task.slotsOf(beam)) {
                val m: Long = when (s.kind) {
                    LeverSlotKind.FIXED -> s.mass.toLong()
                    LeverSlotKind.FREE -> state.placed[s.id]?.let { task.weight(it)?.mass?.toLong() } ?: 0L
                    LeverSlotKind.LINK -> total(s.child, depth + 1)
                }
                sum += m
                torque += m * (s.x - pivot)
            }
            totals[beam] = sum
            torques[beam] = torque
            return sum
        }
        for (b in task.beams) total(b.id, 0)
        val solved = task.beams.all { b -> b.id in torques && torques.getValue(b.id) == 0L && state.pivotOf(task, b.id) in b.pivots }
        return LeverEval(totals, torques, solved)
    }

    /** Whether the action itself is possible: an empty FREE slot and a weight not already on a beam. Says nothing about correctness. */
    fun canSeat(task: LeverTask, state: LeverState, weightId: String, slotId: Int): Boolean {
        val s = task.slot(slotId) ?: return false
        return s.kind == LeverSlotKind.FREE && slotId !in state.placed && task.weight(weightId) != null && weightId !in state.placed.values
    }

    fun canMovePivot(task: LeverTask, beam: Int, x: Int): Boolean = beam in task.beams.indices && x in task.beams[beam].pivots
}
