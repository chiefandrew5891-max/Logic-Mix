package com.akynex.logicmix.domain.mechanical.light

/** A complete winning state and the gems the beam passes, in order. */
class LightSolution(val state: LightState, val route: List<Int>)

/**
 * Independent solver: it follows the real beam from the emitter. At every step it asks the optics what the beam meets
 * first; where a free pedestal lies exactly on the line it tries each loose gem there in each turn whose entrance
 * port faces the beam. It never looks at a stored solution. Gems that the beam does not use are parked on pedestals
 * where they do not disturb the beam.
 */
object LightSolver {
    const val NODE_LIMIT = 300_000
    const val MAX_SOLUTIONS = 48

    /** All winning states found (up to [limit]), each with the gems it uses. */
    fun solveAll(task: LightTask, limit: Int = MAX_SOLUTIONS): List<LightSolution> = Search(task, limit).run()

    /** The winning state closest to [prefer] (the player's arrangement) or any one; null when none exists. */
    fun solve(task: LightTask, prefer: LightState? = null): LightSolution? {
        val all = solveAll(task)
        if (prefer == null) return all.firstOrNull()
        return all.minByOrNull { cost(it, prefer) }
    }

    fun hasSolution(task: LightTask) = solveAll(task, 1).isNotEmpty()

    private fun cost(s: LightSolution, p: LightState) =
        s.route.sumOf { (if (s.state.slots[it] != p.slots[it]) 2 else 0) + (if (s.state.yaws[it] != p.yaws[it]) 1 else 0) }

    private class Search(val task: LightTask, val limit: Int) {
        var nodes = 0
        val found = ArrayList<LightSolution>()
        val placed = HashMap<Int, Int>() // slot -> gem standing there during the search
        val yaw = IntArray(task.gems.size) { task.gems[it].startYaw }
        val used = BooleanArray(task.gems.size)
        val route = ArrayList<Int>()
        val seenFixed = HashSet<Int>()

        fun run(): List<LightSolution> {
            for (g in task.gems) if (g.fixed || !task.canMove) placed[g.startSlot] = g.id
            val s = task.pedestals[task.source.slot]
            dfs(LightWorld.centre(s.x, s.y, s.h), task.source.slot, task.source.dir)
            return found
        }

        fun onRay(from: Int, to: Int, dir: Dir3): Boolean {
            val a = task.pedestals[from]; val b = task.pedestals[to]
            val dx = b.x - a.x; val dy = b.y - a.y; val dh = b.h - a.h
            val k = when { dir.x != 0 -> dx / dir.x; dir.y != 0 -> dy / dir.y; else -> return false }
            return k >= 1 && dx == k * dir.x && dy == k * dir.y && dh == k * dir.h
        }

        fun dfs(o: P3, own: Int, dir: Dir3) {
            if (found.size >= limit || ++nodes > NODE_LIMIT) return
            val hit = LightOptics.firstHit(task, placed, o, own, dir)
            when (hit) {
                is Hit.Receiver -> if (hit.onAxis && dir == -task.receiver.port) record()
                is Hit.Gem -> enter(hit.slot, placed.getValue(hit.slot), dir)
                else -> tryPlace(o, own, dir)
            }
        }

        fun enter(slot: Int, g: Int, dir: Dir3) {
            val gem = task.gems[g]
            val p = task.pedestals[slot]
            val c = LightWorld.centre(p.x, p.y, p.h)
            if (gem.fixed) {
                if (!seenFixed.add(g)) return
                if (dir == -gem.entrance(gem.startYaw)) { route.add(g); dfs(c, slot, gem.exit(gem.startYaw)); route.removeAt(route.size - 1) }
                seenFixed.remove(g)
            } else if (!used[g]) {
                for (y in 0..3) {
                    if (dir != -gem.entrance(y)) continue
                    used[g] = true; yaw[g] = y; route.add(g)
                    dfs(c, slot, gem.exit(y))
                    route.removeAt(route.size - 1); used[g] = false
                }
            }
        }

        fun tryPlace(o: P3, own: Int, dir: Dir3) {
            if (!task.canMove) return
            for (s in task.freeSlots) {
                if (s in placed || !onRay(own, s, dir)) continue
                for (gem in task.loose) {
                    if (used[gem.id]) continue
                    placed[s] = gem.id
                    val h = LightOptics.firstHit(task, placed, o, own, dir)
                    if (h is Hit.Gem && h.slot == s && h.onAxis) enter(s, gem.id, dir)
                    placed.remove(s)
                    if (found.size >= limit) return
                }
            }
        }

        fun record() {
            val n = task.gems.size
            val slots = IntArray(n) { task.gems[it].startSlot }
            val yaws = IntArray(n) { task.gems[it].startYaw }
            val onRoute = HashSet<Int>()
            for ((slot, g) in placed) if (used[g] || task.gems[g].fixed) { slots[g] = slot; if (used[g]) yaws[g] = yaw[g]; onRoute.add(g) }
            if (task.canMove) {
                val rest = task.loose.filter { it.id !in onRoute }
                val pool = task.freeSlots.filter { s -> onRoute.none { slots[it] == s } }
                var parked = rest.isEmpty()
                var attempt = 0
                while (!parked && attempt < 12) {
                    val free = ArrayDeque(pool.drop(attempt % pool.size.coerceAtLeast(1)) + pool.take(attempt % pool.size.coerceAtLeast(1)))
                    for (g in rest) {
                        val s = if (attempt == 0 && g.startSlot in free) g.startSlot else free.firstOrNull() ?: break
                        free.remove(s); slots[g.id] = s
                    }
                    parked = LightOptics.isCorrect(task, LightState(slots.toList(), yaws.toList()))
                    attempt++
                }
                if (!parked) return
            }
            val state = LightState(slots.toList(), yaws.toList())
            if (!LightOptics.isCorrect(task, state)) return
            found.add(LightSolution(state, route.toList()))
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
        val blocker = state.slots.indexOf(slot).takeIf { it >= 0 && it != g }
        if (state.slots[g] != slot && blocker != null) {
            // the pedestal is taken: first clear it by moving the gem standing there to an empty one
            val needed = solution.route.map { solution.state.slots[it] }.toSet()
            val empty = task.freeSlots.firstOrNull { it !in state.slots && it !in needed } ?: task.freeSlots.firstOrNull { it !in state.slots }
            if (empty != null && !task.gems[blocker].fixed) return LightHint.Place(blocker, empty)
        }
        val needsTurn = steps != 0
        return when {
            state.slots[g] != slot && (level == 1 || !needsTurn) -> LightHint.Place(g, slot)
            else -> LightHint.Turn(g, slot, steps)
        }
    }
}
