package com.akynex.logicmix.domain.mechanical.gear

import com.akynex.logicmix.domain.mechanical.MechanicalOutcome
import com.akynex.logicmix.domain.mechanical.MechanicalPuzzle
import com.akynex.logicmix.domain.mechanical.MechanicalStateCodec

object GearMechanism {
    const val ID = "ml.gear_mechanism"
}

/** Searches placements with pruning: only gears that engage the turning train are tried, and each placement set is visited once. */
object GearSolver {
    class Solution(val placed: Map<Int, String>, val steps: List<GearAction.Place>)

    fun solve(task: GearTask, start: Map<Int, String> = emptyMap(), limit: Int = 1, nodeBudget: Int = 60_000): List<Solution> {
        val results = ArrayList<Solution>()
        val visited = HashSet<String>()
        var nodes = 0
        val free = task.freeAxles

        fun key(p: Map<Int, String>) = p.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" }

        fun dfs(placed: Map<Int, String>, steps: List<GearAction.Place>) {
            if (results.size >= limit || nodes++ > nodeBudget) return
            if (!visited.add(key(placed))) return
            val eval = GearPhysics.evaluate(task, placed)
            if (eval.analysis.problems.isNotEmpty() || eval.sim.jammed) return
            if (eval.solved) {
                results += Solution(placed, steps)
                return
            }
            val used = placed.values.toSet()
            for (axle in free) {
                if (axle.id in placed) continue
                for (piece in task.inventory) {
                    if (piece.id in used) continue
                    val next = placed + (axle.id to piece.id)
                    val e2 = GearPhysics.evaluate(task, next)
                    if (e2.analysis.problems.isNotEmpty() || e2.sim.jammed) continue
                    val engaged = if (start.isEmpty()) axle.id in e2.sim.omega else e2.analysis.meshes.any { it.a == axle.id || it.b == axle.id }
                    if (!engaged) continue
                    dfs(next, steps + GearAction.Place(piece.id, axle.id))
                }
            }
        }
        dfs(start, emptyList())
        return results
    }

    /** The most useful next action for [state]: place the next gear of a working train, remove a blocking one, or check the finished mechanism. */
    fun hint(task: GearTask, state: GearState): GearAction? {
        val sol = solve(task, state.placed).firstOrNull()
        if (sol != null) {
            return sol.steps.firstOrNull() ?: if (state.solved) null else GearAction.Check
        }
        for (axle in state.placed.keys.reversed()) {
            if (solve(task, state.placed - axle).isNotEmpty()) return GearAction.Remove(axle)
        }
        return state.placed.keys.lastOrNull()?.let { GearAction.Remove(it) }
    }
}

object GearPuzzle : MechanicalPuzzle<GearTask, GearState, GearAction> {
    override val mechanicId = GearMechanism.ID

    override fun initialState(task: GearTask) = GearState()

    override fun isLegal(task: GearTask, state: GearState, action: GearAction): Boolean = when (action) {
        is GearAction.Place -> !state.solved && GearPhysics.canSeat(task, state.placed, action.pieceId, action.axleId)
        is GearAction.Remove -> action.axleId in state.placed
        GearAction.Start -> !state.running
        GearAction.Stop -> state.running
        GearAction.Check -> !state.solved && state.placed.isNotEmpty() && GearPhysics.evaluate(task, state.placed).solved // only a correct answer is a game move; wrong ones never change state
    }

    override fun apply(task: GearTask, state: GearState, action: GearAction): GearState = when (action) {
        is GearAction.Place -> GearState(state.placed + (action.axleId to action.pieceId), false)
        is GearAction.Remove -> GearState(state.placed - action.axleId, false)
        GearAction.Start -> state.copy(running = true)
        GearAction.Stop -> state.copy(running = false)
        GearAction.Check -> state.copy(running = true, solved = true)
    }

    /** Won only after an explicit successful Check; any mathematically valid arrangement counts, not only the generator's. */
    override fun outcome(task: GearTask, state: GearState): MechanicalOutcome =
        if (state.solved) MechanicalOutcome.WON else MechanicalOutcome.IN_PROGRESS

    override fun hint(task: GearTask, state: GearState): GearAction? = GearSolver.hint(task, state)
}

object GearStateCodec : MechanicalStateCodec<GearState> {
    override val version = 2

    override fun encode(state: GearState): String =
        (if (state.solved) "2" else if (state.running) "1" else "0") + ";" + state.placed.entries.joinToString(",") { "${it.key}=${it.value}" }

    override fun decode(version: Int, raw: String): GearState? {
        if (version != 2) return null
        val parts = raw.split(";", limit = 2)
        if (parts.size != 2 || parts[0] !in listOf("0", "1", "2")) return null
        val placed = LinkedHashMap<Int, String>()
        if (parts[1].isNotEmpty()) {
            for (item in parts[1].split(",")) {
                val kv = item.split("=")
                val axle = kv.getOrNull(0)?.toIntOrNull() ?: return null
                val piece = kv.getOrNull(1)?.takeIf { it.isNotEmpty() } ?: return null
                placed[axle] = piece
            }
        }
        return GearState(placed, parts[0] != "0", parts[0] == "2")
    }
}
