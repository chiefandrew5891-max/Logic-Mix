package com.akynex.logicmix.domain.mechanical.hydraulic

/**
 * The simplified model of an ideal, incompressible, lossless liquid: P = F / S, F = P · S, V = S · x, x = V / S, W = P · V.
 * Everything is exact (see [Rat]); this is not a fluid-dynamics simulation. Pure functions, no state.
 */
object HydraulicPhysics {
    const val MAX_STROKES = 200

    fun force(p: Rat, s: Rat) = p * s
    fun volume(s: Rat, x: Rat) = s * x
    fun stroke(v: Rat, s: Rat) = v / s
    fun work(p: Rat, v: Rat) = p * v

    /** The vessels whose valve is open during the 1-based pump [stroke]; after the last phase the last one stays. */
    fun openAt(task: HydTask, stroke: Int): Set<Int> {
        var left = stroke
        for (ph in task.phases) {
            if (left <= ph.strokes) return ph.open
            left -= ph.strokes
        }
        return task.phases.lastOrNull()?.open ?: emptySet()
    }

    /** Fill levels after [strokes] pump strokes: an open vessel takes its doser share and stops at its capacity; a closed one takes nothing. */
    fun levelsAfter(task: HydTask, strokes: Int): List<Rat> {
        val lv = task.vessels.map { it.initial }.toMutableList()
        for (s in 1..strokes) {
            val open = openAt(task, s)
            task.vessels.forEachIndexed { i, v ->
                if (v.id in open && lv[i] < v.capacity) lv[i] = minOf(v.capacity, lv[i] + v.rate)
            }
        }
        return lv
    }

    /** Per vessel the pump stroke on which it becomes full (0 when it starts full, -1 when it does not within [limit] strokes). */
    fun fillStrokes(task: HydTask, limit: Int = MAX_STROKES): IntArray {
        val res = IntArray(task.vessels.size) { -1 }
        val lv = task.vessels.map { it.initial }.toMutableList()
        task.vessels.forEachIndexed { i, v -> if (lv[i] >= v.capacity) res[i] = 0 }
        for (s in 1..limit) {
            val open = openAt(task, s)
            task.vessels.forEachIndexed { i, v ->
                if (res[i] < 0 && v.id in open) {
                    lv[i] = minOf(v.capacity, lv[i] + v.rate)
                    if (lv[i] >= v.capacity) res[i] = s
                }
            }
        }
        return res
    }

    /** Number of strokes the animation of a forecast task has to show. */
    fun showStrokes(task: HydTask): Int {
        val f = fillStrokes(task)
        return when (task.kind) {
            HydKind.FILL_FORECAST -> f.filter { it > 0 }.minOrNull() ?: 0
            else -> f.maxOrNull()?.coerceAtLeast(0) ?: 0
        }
    }

    /**
     * The one right option of a FILL_FORECAST (vessel index, or the vessel count for "at the same time") or EVENT_ORDER
     * task (index of the order); -1 when the task has no single answer.
     */
    fun correctOption(task: HydTask): Int {
        val f = fillStrokes(task)
        return when (task.kind) {
            HydKind.FILL_FORECAST -> {
                val times = f.filter { it > 0 }
                val first = times.minOrNull() ?: return -1
                val winners = f.indices.filter { f[it] == first }
                if (winners.size == 1) winners[0] else task.vessels.size
            }
            HydKind.EVENT_ORDER -> {
                if (f.any { it <= 0 } || f.toSet().size != f.size) return -1
                val order = task.vessels.indices.sortedBy { f[it] }.map { task.vessels[it].id }
                val hits = task.orders.indices.filter { task.orders[it] == order }
                if (hits.size == 1) hits[0] else -1
            }
            else -> -1
        }
    }

    /** Whether a working piston of [area] holds the load with the available pressure and the stroke fits the liquid supply. */
    fun pistonWorks(task: HydTask, area: Rat): Boolean {
        val d = task.drives.firstOrNull() ?: return false
        val p = task.pressures.firstOrNull() ?: return false
        return force(p, area) >= d.load && volume(area, d.stroke) <= task.supply
    }

    /**
     * What a set of drive [modes] does. A drive moves its full stroke only if its valve is open, the pressure gives enough force, the
     * force does not trip the pressure switch and the supply still holds the displaced volume; drives are served in order.
     * Closed valves and too little pressure never move liquid.
     */
    class DriveReport(val moved: List<Boolean>, val volume: Rat, val work: Rat, val remaining: Rat)

    fun drives(task: HydTask, modes: List<Int>): DriveReport {
        var left = task.supply
        var used = Rat.ZERO
        var work = Rat.ZERO
        val moved = task.drives.mapIndexed { i, d ->
            val m = modes.getOrElse(i) { 0 }
            if (m <= 0 || m > task.pressures.size) return@mapIndexed false
            val p = task.pressures[m - 1]
            val f = force(p, d.area)
            if (f < d.load) return@mapIndexed false
            if (d.maxForce != null && f > d.maxForce) return@mapIndexed false
            val v = volume(d.area, d.stroke)
            if (v > left) return@mapIndexed false
            left -= v
            used += v
            work += HydraulicPhysics.work(p, v)
            true
        }
        return DriveReport(moved, used, work, left)
    }

    fun drivesSolved(task: HydTask, modes: List<Int>): Boolean {
        val r = drives(task, modes)
        if (task.drives.indices.any { r.moved[it] != task.drives[it].required }) return false
        val b = task.budget
        return b == null || r.work <= b
    }

    /** The judgement of the answer in [state]; the same for the screen, the validator and the solver. */
    fun isCorrect(task: HydTask, state: HydState): Boolean = when (task.kind) {
        HydKind.FILL_FORECAST, HydKind.EVENT_ORDER -> state.choice >= 0 && state.choice == correctOption(task)
        HydKind.PISTON_AREA -> state.choice in task.areas.indices && pistonWorks(task, task.areas[state.choice])
        HydKind.DRIVE_PLAN, HydKind.ENERGY_BUDGET -> drivesSolved(task, state.modes)
    }
}
