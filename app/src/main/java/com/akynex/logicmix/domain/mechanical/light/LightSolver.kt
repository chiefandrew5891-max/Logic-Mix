package com.akynex.logicmix.domain.mechanical.light

/** A complete winning state and the gems the beam passes, in order. */
class LightSolution(val state: LightState, val route: List<Int>)

/**
 * Independent solver: it follows the beam from the emitter and, at every free pedestal it meets, tries leaving it
 * empty or standing a loose gem there in each of the four turns. It never looks at a stored solution. Gems that the
 * beam does not use are parked on pedestals the beam never touches.
 */
object LightSolver {
    const val NODE_LIMIT = 400_000

    /** A winning state, preferring the player's current arrangement where it can be kept; null when none exists within the limit. */
    fun solve(task: LightTask, prefer: LightState? = null): LightSolution? = Search(task, prefer).run()

    fun hasSolution(task: LightTask) = solve(task) != null

    private class Search(val task: LightTask, val prefer: LightState?) {
        var nodes = 0
        val used = BooleanArray(task.gems.size)
        val placeGem = HashMap<Int, Int>() // slot -> gem
        val placeYaw = HashMap<Int, Int>()
        val route = ArrayList<Int>()
        val visited = LinkedHashSet<Pt>()
        var found: LightSolution? = null
        val fixedAt: Map<Int, LightGem> = task.gems.filter { it.fixed }.associateBy { it.startSlot }
        val homeOf: Map<Int, LightGem> = task.loose.associateBy { it.startSlot }

        fun run(): LightSolution? {
            visited.add(task.sourcePoint)
            dfs(task.sourcePoint, task.source.heading, task.source.dz)
            return found
        }

        fun dfs(pos: Pt, heading: Int, dz: Int): Boolean {
            if (++nodes > NODE_LIMIT) return false
            val next = Pt(pos.x + Heading.dx(heading), pos.y + Heading.dy(heading), pos.z + dz)
            if (!LightOptics.inside(task, next) || LightOptics.solid(task, next) || next in visited) return false
            val slot = task.slotAtPoint(next)
            if (slot == task.receiverSlot) { visited.add(next); val ok = finish(); visited.remove(next); return ok }
            if (slot == task.source.slot) return false
            visited.add(next)
            val ok = step(next, slot, heading, dz)
            visited.remove(next)
            return ok
        }

        fun step(next: Pt, slot: Int, heading: Int, dz: Int): Boolean {
            if (slot < 0) return dfs(next, heading, dz)
            val fixed = fixedAt[slot]
            if (fixed != null) {
                val r = LightOptics.redirect(fixed.cut, heading, dz, fixed.startYaw) ?: return false
                route.add(fixed.id)
                val ok = dfs(next, Math.floorMod(heading + r.turn, 4), r.dz)
                if (!ok) route.removeAt(route.size - 1)
                return ok
            }
            val candidates: List<LightGem> = if (task.canMove) task.loose.filter { !used[it.id] } else listOfNotNull(homeOf[slot])
            val ordered = candidates.sortedBy { if (prefer != null && prefer.slots[it.id] == slot) 0 else 1 }
            for (g in ordered) {
                val yaws = (0..3).sortedBy { if (prefer != null && prefer.slots[g.id] == slot && prefer.yaws[g.id] == it) 0 else 1 }
                for (y in yaws) {
                    val r = LightOptics.redirect(g.cut, heading, dz, y) ?: continue
                    used[g.id] = true; placeGem[slot] = g.id; placeYaw[slot] = y; route.add(g.id)
                    if (dfs(next, Math.floorMod(heading + r.turn, 4), r.dz)) return true
                    used[g.id] = false; placeGem.remove(slot); placeYaw.remove(slot); route.removeAt(route.size - 1)
                }
            }
            // an empty pedestal can be passed only when no loose gem is forced to stand on it
            if (task.canMove || homeOf[slot] == null) return dfs(next, heading, dz)
            return false
        }

        fun finish(): Boolean {
            val n = task.gems.size
            val slots = IntArray(n) { task.gems[it].startSlot }
            val yaws = IntArray(n) { task.gems[it].startYaw }
            for ((s, g) in placeGem) { slots[g] = s; yaws[g] = placeYaw.getValue(s) }
            val rest = task.loose.filter { !used[it.id] }
            if (task.canMove) {
                val touched = visited.map { task.slotAtPoint(it) }.toSet()
                val free = ArrayDeque(task.freeSlots.filter { it !in placeGem && it !in touched })
                for (g in rest) {
                    val s = if (g.startSlot in free) g.startSlot else (free.firstOrNull() ?: return false)
                    free.remove(s)
                    slots[g.id] = s
                    if (prefer != null) yaws[g.id] = prefer.yaws[g.id]
                }
            }
            val state = LightState(slots.toList(), yaws.toList())
            if (!LightOptics.isCorrect(task, state)) return false
            found = LightSolution(state, route.toList())
            return true
        }
    }

    /** Gems that are not yet where the solution wants them, in the order the beam meets them. */
    fun misplaced(solution: LightSolution, state: LightState) =
        solution.route.filter { state.slots[it] != solution.state.slots[it] || state.yaws[it] != solution.state.yaws[it] }

    /** Hint number [level] (1..3), always about the current task and never stored: more concrete each time. */
    fun hint(task: LightTask, state: LightState, level: Int): LightHint? {
        val solution = solve(task, state) ?: return null
        val wrong = misplaced(solution, state)
        if (wrong.isEmpty()) return null
        val g = (if (level >= 3 && wrong.size > 1) wrong[1] else wrong[0])
        val slot = solution.state.slots[g]
        val steps = Math.floorMod(solution.state.yaws[g] - state.yaws[g], 4)
        return if (level == 1 && state.slots[g] != slot) LightHint.Place(g, slot) else LightHint.Turn(g, slot, steps)
    }
}
