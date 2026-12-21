package com.akynex.logicmix.domain.mechanical.hydraulic

import com.akynex.logicmix.domain.mechanical.MechanicalGenerator
import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef
import com.akynex.logicmix.domain.mechanical.MechanicalTaskVerifier
import kotlin.random.Random

/** Independent checks of a task; solvability and the answers come from [HydraulicSolver] / [HydraulicPhysics], not from the generator. */
object HydraulicVerifier : MechanicalTaskVerifier<HydTask> {
    override fun problems(task: HydTask): List<String> = buildList {
        if (task.pressures.any { it <= Rat.ZERO }) add("pressure must be positive")
        if (task.pressures.zipWithNext().any { it.first >= it.second }) add("pressures must increase")
        when (task.kind) {
            HydKind.FILL_FORECAST, HydKind.EVENT_ORDER -> {
                if (task.vessels.indices.any { task.vessels[it].id != it }) add("vessel ids must equal indices")
                for (v in task.vessels) {
                    if (v.capacity <= Rat.ZERO || v.rate <= Rat.ZERO) add("vessel ${v.id}: capacity and rate must be positive")
                    if (v.initial < Rat.ZERO || v.initial >= v.capacity) add("vessel ${v.id}: must start partly filled")
                }
                if (task.phases.isEmpty() || task.phases.any { it.strokes <= 0 || it.open.isEmpty() || it.open.any { id -> id !in task.vessels.indices } }) add("bad phases")
                // The pump delivers its volume each stroke; the doser rates of the open valves cannot take more than that.
                if (task.phases.any { ph -> ph.open.sumOf { task.vessels.getOrNull(it)?.rate?.toDouble() ?: 0.0 } > task.pump.toDouble() + 1e-9 }) add("dosers take more than the pump gives")
                if (task.vessels.size !in 2..3) add("vessel count")
                if (task.kind == HydKind.EVENT_ORDER) {
                    val perms = task.orders
                    if (perms.size < 2 || perms.toSet().size != perms.size) add("orders must be distinct")
                    if (perms.any { it.sorted() != task.vessels.indices.toList() }) add("orders must be permutations")
                }
                if (isEmpty() && HydraulicPhysics.correctOption(task) < 0) add("no single correct answer")
                if (isEmpty() && task.kind == HydKind.FILL_FORECAST && HydraulicPhysics.correctOption(task) >= task.vessels.size) add("tie for first place")
            }
            HydKind.PISTON_AREA -> {
                if (task.drives.size != 1 || task.pressures.size != 1) add("one drive and one pressure expected")
                if (task.areas.size < 2 || task.areas.toSet().size != task.areas.size || task.areas.any { it <= Rat.ZERO }) add("bad area options")
                if (task.supply <= Rat.ZERO) add("supply")
                if (isEmpty() && HydraulicSolver.correctOptions(task).size != 1) add("needs exactly one right area")
            }
            HydKind.DRIVE_PLAN, HydKind.ENERGY_BUDGET -> {
                if (task.drives.isEmpty() || task.pressures.isEmpty()) add("drives and pressures needed")
                if (task.drives.indices.any { task.drives[it].id != it }) add("drive ids must equal indices")
                for (d in task.drives) if (d.area <= Rat.ZERO || d.load <= Rat.ZERO || d.stroke <= Rat.ZERO) add("drive ${d.id}: values must be positive")
                if (task.drives.none { it.required }) add("nothing to lift")
                if (task.supply <= Rat.ZERO) add("supply")
                if (isEmpty() && HydraulicPhysics.drivesSolved(task, List(task.drives.size) { 0 })) add("solved from the start")
                if (task.kind == HydKind.ENERGY_BUDGET && (task.budget ?: Rat.ZERO) <= Rat.ZERO) add("budget")
            }
        }
    }

    override fun hasSolution(task: HydTask) = HydraulicSolver.hasSolution(task)

    override fun fitsDifficulty(task: HydTask, difficulty: Int): Boolean {
        if (task.kind.difficulty != difficulty) return false
        return when (difficulty) {
            1 -> task.phases.size == 1 && task.vessels.size in 2..3
            2 -> task.vessels.size == 3 && task.phases.size >= 2
            3 -> task.areas.size == 3
            4 -> task.drives.size == 3 && task.pressures.size >= 3 && task.drives.any { !it.required }
            5 -> task.drives.size == 3 && task.budget != null && task.pressures.size == 2
            else -> false
        }
    }

    override fun fingerprint(task: HydTask): String = buildString {
        append(task.kind.name).append('/').append(task.pump).append('/').append(task.supply).append('/').append(task.budget)
        append('/').append(task.pressures.joinToString(","))
        append('/').append(task.vessels.joinToString(",") { "${it.capacity}:${it.initial}:${it.rate}" })
        append('/').append(task.phases.joinToString(",") { "${it.strokes}:${it.open.sorted()}" })
        append('/').append(task.areas.joinToString(","))
        append('/').append(task.drives.joinToString(",") { "${it.area}:${it.load}:${it.stroke}:${it.required}:${it.maxForce}" })
    }
}

object HydraulicGenerator : MechanicalGenerator<HydTask> {
    override val mechanicId = HydraulicMechanism.ID
    override val generatorVersion = 1

    /** Seed 0 gives the reference calculation of the assignment for D1, D3 and D5. */
    const val REFERENCE_SEED = 0L

    private fun ref(d: Int, seed: Long) = MechanicalTaskRef(mechanicId, "hyd-v$generatorVersion-d$d-s$seed", seed, generatorVersion, d)
    private fun r(n: Int, d: Int = 1) = Rat.of(n, d)

    override fun generate(difficulty: Int, seed: Long): HydTask {
        val d = difficulty.coerceIn(1, 5)
        if (seed == REFERENCE_SEED) reference(d)?.let { return it }
        val rnd = Random(seed * 1_000_003L + d * 7919L + generatorVersion)
        repeat(500) {
            val task = when (d) {
                1 -> forecast(seed, rnd)
                2 -> order(seed, rnd)
                3 -> piston(seed, rnd)
                4 -> plan(seed, rnd)
                else -> budget(seed, rnd)
            }
            if (task != null && HydraulicVerifier.problems(task).isEmpty() && HydraulicVerifier.fitsDifficulty(task, d) && HydraulicVerifier.hasSolution(task)) return task
        }
        error("hydraulic generator could not build D$d seed $seed")
    }

    /** The calculation examples from the assignment. */
    fun reference(d: Int): HydTask? = when (d) {
        1 -> HydTask(
            ref(1, REFERENCE_SEED), HydKind.FILL_FORECAST, pump = r(3),
            vessels = listOf(Vessel(0, r(4), r(1, 5), r(1)), Vessel(1, r(6), r(1, 7), r(2))),
            phases = listOf(FillPhase(1, setOf(0, 1))),
        )
        3 -> HydTask(
            ref(3, REFERENCE_SEED), HydKind.PISTON_AREA,
            drives = listOf(Drive(0, Rat.ZERO, r(10), r(4))), pressures = listOf(r(4)), supply = r(12), areas = listOf(r(2), r(3), r(4)),
        )
        5 -> HydTask(
            ref(5, REFERENCE_SEED), HydKind.ENERGY_BUDGET,
            drives = listOf(Drive(0, r(3), r(8), r(3)), Drive(1, r(4), r(18), r(2)), Drive(2, r(2), r(9), r(1))),
            pressures = listOf(r(3), r(5)), supply = r(19), budget = r(77),
        )
        else -> null
    }

    private fun forecast(seed: Long, rnd: Random): HydTask? {
        val n = 2 + rnd.nextInt(2)
        val rates = List(n) { 1 + rnd.nextInt(3) }
        val pump = rates.sum() + rnd.nextInt(2)
        val dens = listOf(2, 3, 4, 5, 6, 7)
        val vessels = List(n) {
            val cap = 3 + rnd.nextInt(6)
            val den = dens[rnd.nextInt(dens.size)]
            Vessel(it, r(cap), r(rnd.nextInt(den), den), r(rates[it]))
        }
        return HydTask(ref(1, seed), HydKind.FILL_FORECAST, pump = r(pump), vessels = vessels, phases = listOf(FillPhase(1, vessels.indices.toSet())))
    }

    private fun order(seed: Long, rnd: Random): HydTask? {
        val rates = List(3) { 1 + rnd.nextInt(3) }
        val dens = listOf(2, 3, 4, 5)
        val vessels = List(3) {
            val cap = 3 + rnd.nextInt(5)
            val den = dens[rnd.nextInt(dens.size)]
            Vessel(it, r(cap), r(rnd.nextInt(den), den), r(rates[it]))
        }
        val pump = rates.sum()
        val phases = List(2 + rnd.nextInt(2)) {
            val open = vessels.indices.filter { rnd.nextBoolean() }.toSet().ifEmpty { setOf(rnd.nextInt(3)) }
            FillPhase(1 + rnd.nextInt(3), open)
        }
        val base = HydTask(ref(2, seed), HydKind.EVENT_ORDER, pump = r(pump), vessels = vessels, phases = phases)
        val f = HydraulicPhysics.fillStrokes(base)
        if (f.any { it <= 0 } || f.toSet().size != 3) return null
        val right = base.vessels.indices.sortedBy { f[it] }
        val perms = listOf(
            listOf(0, 1, 2), listOf(0, 2, 1), listOf(1, 0, 2), listOf(1, 2, 0), listOf(2, 0, 1), listOf(2, 1, 0),
        ).filter { it != right }.shuffled(rnd).take(3)
        val orders = (perms + listOf(right)).shuffled(rnd)
        return HydTask(base.ref, base.kind, base.pump, vessels, phases, orders = orders)
    }

    private fun piston(seed: Long, rnd: Random): HydTask? {
        val p = 2 + rnd.nextInt(5)
        val s0 = 3 + rnd.nextInt(6)
        val x = 2 + rnd.nextInt(4)
        // F lies above what area s0-1 can lift and within what s0 can; the supply is enough for s0 but not for s0+1.
        val load = p * (s0 - 1) + 1 + rnd.nextInt(p)
        val supply = s0 * x + rnd.nextInt(x)
        val areas = listOf(s0 - 1, s0, s0 + 1).map { r(it) }.shuffled(rnd)
        return HydTask(ref(3, seed), HydKind.PISTON_AREA, drives = listOf(Drive(0, Rat.ZERO, r(load), r(x))), pressures = listOf(r(p)), supply = r(supply), areas = areas)
    }

    private fun plan(seed: Long, rnd: Random): HydTask? {
        val pressures = listOf(listOf(2, 3, 5), listOf(2, 4, 6), listOf(1, 3, 4), listOf(3, 4, 7))[rnd.nextInt(4)]
        val roles = listOf(true, true, false).shuffled(rnd)
        val drives = ArrayList<Drive>()
        var supply = 0
        for (i in 0 until 3) {
            val s = 2 + rnd.nextInt(4)
            val x = 1 + rnd.nextInt(3)
            if (roles[i]) {
                val j = rnd.nextInt(3)
                val low = if (j == 0) 0 else pressures[j - 1] * s
                val high = pressures[j] * s
                val load = low + 1 + rnd.nextInt(high - low)
                val limit = if (j < 2) pressures[j + 1] * s - 1 else null
                val maxF = limit?.let { r(high + rnd.nextInt(it - high + 1)) }
                drives += Drive(i, r(s), r(load), r(x), true, maxF)
                supply += s * x
            } else {
                val high = pressures.last() * s
                drives += Drive(i, r(s), r(1 + rnd.nextInt(high)), r(x), false, null)
            }
        }
        return HydTask(ref(4, seed), HydKind.DRIVE_PLAN, drives = drives, pressures = pressures.map { r(it) }, supply = r(supply + rnd.nextInt(2)))
    }

    private fun budget(seed: Long, rnd: Random): HydTask? {
        val lo = 2 + rnd.nextInt(3)
        val hi = lo + 1 + rnd.nextInt(3)
        val needsHigh = listOf(true, false, rnd.nextBoolean()).shuffled(rnd)
        val drives = ArrayList<Drive>()
        var supply = 0
        var work = 0
        for (i in 0 until 3) {
            val s = 2 + rnd.nextInt(4)
            val x = 1 + rnd.nextInt(3)
            val load = if (needsHigh[i]) lo * s + 1 + rnd.nextInt((hi - lo) * s) else 1 + rnd.nextInt(lo * s)
            drives += Drive(i, r(s), r(load), r(x))
            supply += s * x
            work += (if (needsHigh[i]) hi else lo) * s * x
        }
        return HydTask(ref(5, seed), HydKind.ENERGY_BUDGET, drives = drives, pressures = listOf(r(lo), r(hi)), supply = r(supply), budget = r(work))
    }
}

/** Frozen demonstration tasks: five per difficulty. Index 0 of D1, D3 and D5 is the calculation example from the assignment. */
object HydraulicCatalog {
    private val seeds = mapOf(
        1 to longArrayOf(HydraulicGenerator.REFERENCE_SEED, 802, 803, 804, 805),
        2 to longArrayOf(901, 902, 903, 904, 905),
        3 to longArrayOf(HydraulicGenerator.REFERENCE_SEED, 1002, 1003, 1004, 1005),
        4 to longArrayOf(1101, 1102, 1103, 1104, 1105),
        5 to longArrayOf(HydraulicGenerator.REFERENCE_SEED, 1202, 1203, 1204, 1205),
    )

    const val PER_LEVEL = 5
    fun seed(difficulty: Int, index: Int): Long = seeds.getValue(difficulty.coerceIn(1, 5))[index.coerceIn(0, PER_LEVEL - 1)]
    fun task(difficulty: Int, index: Int): HydTask = HydraulicGenerator.generate(difficulty.coerceIn(1, 5), seed(difficulty, index))
    fun all(): List<HydTask> = (1..5).flatMap { d -> (0 until PER_LEVEL).map { task(d, it) } }
}
