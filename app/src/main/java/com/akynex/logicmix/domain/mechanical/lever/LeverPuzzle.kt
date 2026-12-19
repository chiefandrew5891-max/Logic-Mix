package com.akynex.logicmix.domain.mechanical.lever

import com.akynex.logicmix.domain.mechanical.MechanicalOutcome
import com.akynex.logicmix.domain.mechanical.MechanicalPuzzle
import com.akynex.logicmix.domain.mechanical.MechanicalStateCodec

/**
 * Searches balanced configurations beam by beam, children first, so a beam is judged as soon as its own marks are decided.
 * Weights already on the field in [start] are kept; supports are always free to move to any allowed position.
 */
object LeverSolver {
    class Solution(val placed: Map<Int, String>, val pivots: Map<Int, Int>, val steps: List<LeverAction>)

    private fun postOrder(task: LeverTask): List<Int> {
        val out = ArrayList<Int>()
        fun walk(b: Int) {
            for (s in task.slotsOf(b)) if (s.kind == LeverSlotKind.LINK) walk(s.child)
            out += b
        }
        walk(0)
        return out
    }

    fun solve(task: LeverTask, start: LeverState = LeverState(), limit: Int = 1, nodeBudget: Int = 400_000): List<Solution> {
        val results = ArrayList<Solution>()
        val order = postOrder(task)
        var nodes = 0

        fun finish(placed: Map<Int, String>, pivots: Map<Int, Int>) {
            val steps = ArrayList<LeverAction>()
            for ((b, x) in pivots.entries.sortedBy { it.key }) if (x != start.pivotOf(task, b)) steps += LeverAction.MovePivot(b, x)
            for ((slot, w) in placed.entries.sortedBy { it.key }) if (slot !in start.placed) steps += LeverAction.Place(w, slot)
            results += Solution(placed, pivots, steps)
        }

        fun go(i: Int, used: Set<String>, placed: Map<Int, String>, pivots: Map<Int, Int>, totals: Map<Int, Long>) {
            if (results.size >= limit || nodes > nodeBudget) return
            if (i == order.size) { finish(placed, pivots); return }
            val beam = task.beams[order[i]]
            val slots = task.slotsOf(beam.id)
            for (p in beam.pivots) {
                // fixed part of the moment and mass of this beam
                var torque = 0L
                var total = 0L
                val open = ArrayList<LeverSlot>()
                for (s in slots) when (s.kind) {
                    LeverSlotKind.FIXED -> { torque += s.mass.toLong() * (s.x - p); total += s.mass }
                    LeverSlotKind.LINK -> { val w = totals.getValue(s.child); torque += w * (s.x - p); total += w }
                    LeverSlotKind.FREE -> {
                        val forced = start.placed[s.id]
                        if (forced != null) {
                            val m = task.weight(forced)?.mass?.toLong() ?: 0L
                            torque += m * (s.x - p); total += m
                        } else open += s
                    }
                }
                val localPlaced = HashMap(placed)
                for (s in slots) if (s.kind == LeverSlotKind.FREE) start.placed[s.id]?.let { localPlaced[s.id] = it }

                fun assign(k: Int, usedNow: Set<String>, tq: Long, tot: Long, acc: Map<Int, String>) {
                    if (results.size >= limit || nodes++ > nodeBudget) return
                    if (k == open.size) {
                        if (tq == 0L) go(i + 1, usedNow, acc, pivots + (beam.id to p), totals + (beam.id to tot))
                        return
                    }
                    val s = open[k]
                    val arm = (s.x - p).toLong()
                    if (k == open.size - 1 && arm != 0L) {
                        // the last open mark is fixed by the others: only the exact mass (or nothing) can balance
                        if (tq == 0L) assign(k + 1, usedNow, tq, tot, acc)
                        for (w in task.inventory) {
                            if (w.id in usedNow) continue
                            if (tq + w.mass * arm == 0L) assign(k + 1, usedNow + w.id, 0L, tot + w.mass, acc + (s.id to w.id))
                        }
                        return
                    }
                    assign(k + 1, usedNow, tq, tot, acc)
                    for (w in task.inventory) {
                        if (w.id in usedNow) continue
                        assign(k + 1, usedNow + w.id, tq + w.mass * arm, tot + w.mass, acc + (s.id to w.id))
                    }
                }
                assign(0, used, torque, total, localPlaced)
            }
        }

        val forcedUsed = start.placed.values.toSet()
        go(0, forcedUsed, start.placed.filterKeys { task.slot(it)?.kind == LeverSlotKind.FREE }, emptyMap(), emptyMap())
        return results
    }

    /** The most useful next action for [state]: move a support or place the next weight, take away a blocking weight, or check. */
    fun hint(task: LeverTask, state: LeverState): LeverAction? {
        if (state.solved) return null
        val sol = solve(task, state).firstOrNull()
        if (sol != null) return sol.steps.firstOrNull() ?: LeverAction.Check
        for (slot in state.placed.keys.reversed()) {
            if (solve(task, state.copy(placed = state.placed - slot)).isNotEmpty()) return LeverAction.Remove(slot)
        }
        return state.placed.keys.lastOrNull()?.let { LeverAction.Remove(it) }
    }
}

object LeverPuzzle : MechanicalPuzzle<LeverTask, LeverState, LeverAction> {
    override val mechanicId = LeverMechanism.ID

    override fun initialState(task: LeverTask) = LeverState()

    override fun isLegal(task: LeverTask, state: LeverState, action: LeverAction): Boolean = !state.solved && when (action) {
        is LeverAction.Place -> LeverPhysics.canSeat(task, state, action.weightId, action.slotId)
        is LeverAction.Remove -> action.slotId in state.placed
        is LeverAction.MovePivot -> LeverPhysics.canMovePivot(task, action.beam, action.x) && state.pivotOf(task, action.beam) != action.x
        LeverAction.Check -> LeverPhysics.evaluate(task, state).solved
    }

    override fun apply(task: LeverTask, state: LeverState, action: LeverAction): LeverState = when (action) {
        is LeverAction.Place -> state.copy(placed = state.placed + (action.slotId to action.weightId))
        is LeverAction.Remove -> state.copy(placed = state.placed - action.slotId)
        is LeverAction.MovePivot -> state.copy(pivots = state.pivots + (action.beam to action.x))
        LeverAction.Check -> state.copy(solved = true)
    }

    override fun outcome(task: LeverTask, state: LeverState): MechanicalOutcome =
        if (state.solved) MechanicalOutcome.WON else MechanicalOutcome.IN_PROGRESS

    override fun hint(task: LeverTask, state: LeverState): LeverAction? = LeverSolver.hint(task, state)
}

object LeverStateCodec : MechanicalStateCodec<LeverState> {
    override val version = 1

    override fun encode(state: LeverState): String =
        (if (state.solved) "1" else "0") + ";" +
            state.placed.entries.joinToString(",") { "${it.key}=${it.value}" } + ";" +
            state.pivots.entries.joinToString(",") { "${it.key}=${it.value}" }

    override fun decode(version: Int, raw: String): LeverState? {
        if (version != 1) return null
        val parts = raw.split(";")
        if (parts.size != 3 || parts[0] !in listOf("0", "1")) return null
        fun pairs(s: String): List<Pair<String, String>>? =
            if (s.isEmpty()) emptyList() else s.split(",").map { kv -> kv.split("=").takeIf { it.size == 2 && it[0].isNotEmpty() && it[1].isNotEmpty() }?.let { it[0] to it[1] } ?: return null }
        val placed = LinkedHashMap<Int, String>()
        for ((k, v) in pairs(parts[1]) ?: return null) placed[k.toIntOrNull() ?: return null] = v
        val pivots = LinkedHashMap<Int, Int>()
        for ((k, v) in pairs(parts[2]) ?: return null) pivots[k.toIntOrNull() ?: return null] = v.toIntOrNull() ?: return null
        return LeverState(placed, pivots, parts[0] == "1")
    }
}
