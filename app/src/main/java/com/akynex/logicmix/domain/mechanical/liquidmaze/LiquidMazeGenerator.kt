package com.akynex.logicmix.domain.mechanical.liquidmaze

import com.akynex.logicmix.domain.mechanical.MechanicalGenerator
import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef
import com.akynex.logicmix.domain.mechanical.MechanicalTaskVerifier
import com.akynex.logicmix.domain.mechanical.hydraulic.Rat
import kotlin.random.Random

object LiquidMazeRules {
    const val MAX_SUPPLY = 24
    const val MAX_INCOMING = 4
    val VESSELS = mapOf(1 to 2..3, 2 to 3..4, 3 to 4..5, 4 to 5..7, 5 to 6..10)

    /** The set of vessels that are full first, per the independent solver. */
    fun answer(task: LmTask): List<Int> = LiquidMazeSolver.solve(task).answer

    /** Index of the single correct option, or -1 when no option or several options match. */
    fun correctOption(task: LmTask): Int {
        val a = answer(task).sorted()
        val hits = task.options.indices.filter { task.options[it].sorted() == a }
        return if (hits.size == 1) hits[0] else -1
    }

    /** Vessel that a quick estimate would pick: smallest capacity per feed rate among directly fed vessels. */
    fun naiveWinner(task: LmTask): Int {
        val fed = task.feeds.groupBy { it.target }.mapValues { e -> e.value.sumOf { it.rate } }
        return fed.minByOrNull { Rat.of(task.vessels[it.key].capacity.toLong() - task.vessels[it.key].initial, it.value.toLong()).toDouble() }?.key ?: -1
    }

    fun depth(task: LmTask): Int {
        val d = IntArray(task.vessels.size) { 1 }
        for (i in task.vessels.indices) {
            val v = task.vessels[i]
            if (v.outlet == LmOutlet.OPEN) d[v.target] = maxOf(d[v.target], d[i] + 1)
        }
        return d.max()
    }

    fun merges(task: LmTask): Boolean {
        val into = IntArray(task.vessels.size)
        task.vessels.forEach { if (it.outlet == LmOutlet.OPEN) into[it.target]++ }
        task.feeds.forEach { into[it.target]++ }
        return into.any { it >= 2 }
    }
}

object LiquidMazeVerifier : MechanicalTaskVerifier<LmTask> {
    override fun problems(task: LmTask): List<String> {
        val out = ArrayList<String>()
        val n = task.vessels.size
        if (n < 2) out += "too few vessels"
        if (task.slots.sorted() != (0 until n).toList()) out += "slots are not a permutation"
        if (task.feeds.isEmpty()) out += "no feed"
        if (task.supply <= 0) out += "no supply"
        val roof = task.vessels.maxOfOrNull { it.rim } ?: 0
        task.vessels.forEachIndexed { i, v ->
            if (v.capacity < 1 || v.initial !in 0 until v.capacity) out += "vessel $i: bad fill"
            if (v.base < 0) out += "vessel $i: below the floor"
            when (v.outlet) {
                LmOutlet.NONE -> Unit
                LmOutlet.PLUG, LmOutlet.DRAIN, LmOutlet.OPEN -> if (v.threshold !in 1 until v.capacity) out += "vessel $i: outlet height outside the vessel"
            }
            if (v.overflows && v.initial > v.threshold) out += "vessel $i: starts above its outlet"
            if (v.outlet == LmOutlet.DRAIN && v.outletY < 1) out += "vessel $i: drain too low"
            if (v.outlet == LmOutlet.OPEN) {
                if (v.target <= i || v.target >= n) out += "vessel $i: outlet not downward in the network"
                else if (task.vessels[v.target].rim >= v.outletY) out += "vessel $i: overflow would have to rise to vessel ${v.target}"
            }
        }
        val incoming = IntArray(n)
        task.vessels.forEach { if (it.outlet == LmOutlet.OPEN && it.target in 0 until n) incoming[it.target]++ }
        task.feeds.forEach { if (it.target in 0 until n) incoming[it.target]++ else out += "feed to nowhere" }
        if (incoming.any { it > LiquidMazeRules.MAX_INCOMING }) out += "too many pipes into one vessel"
        if (task.feeds.any { it.rate !in 1..3 }) out += "feed rate out of range"
        if (task.supply > LiquidMazeRules.MAX_SUPPLY) out += "supply too large"
        if (out.isNotEmpty()) return out
        out += LiquidMazeLayout.problems(task)
        val sol = LiquidMazeSolver.solve(task)
        val total = Rat.of(task.vessels.sumOf { it.initial }.toLong() + task.supply)
        val parts = sol.segments.lastOrNull()?.volEnd?.fold(Rat.ZERO) { a, b -> a + b } ?: Rat.of(task.vessels.sumOf { it.initial }.toLong())
        val left = sol.segments.lastOrNull()?.supplyEnd ?: Rat.of(task.supply.toLong())
        if (parts + sol.drained + left != total) out += "volume is not conserved"
        if (LiquidMazeRules.correctOption(task) < 0) out += "the answer is not exactly one option"
        if (task.options.map { it.sorted() }.toSet().size != task.options.size) out += "duplicate options"
        if (roof <= 0) out += "no height"
        return out
    }

    override fun hasSolution(task: LmTask) = LiquidMazeRules.correctOption(task) >= 0

    override fun fitsDifficulty(task: LmTask, difficulty: Int): Boolean {
        val n = task.vessels.size
        if (LiquidMazeRules.VESSELS[difficulty]?.contains(n) != true) return false
        val plugs = task.vessels.count { it.outlet == LmOutlet.PLUG }
        val drains = task.vessels.count { it.outlet == LmOutlet.DRAIN }
        val ans = LiquidMazeRules.answer(task)
        val surprising = ans.isEmpty() || LiquidMazeRules.naiveWinner(task) !in ans || ans.size > 1
        return when (difficulty) {
            1 -> plugs == 0 && drains == 0 && task.feeds.all { it.rate == 1 }
            2 -> plugs >= 1
            3 -> task.feeds.map { it.rate }.toSet().size >= 2 && surprising
            4 -> LiquidMazeRules.depth(task) >= 3 && surprising
            5 -> LiquidMazeRules.merges(task) && drains >= 1 && task.feeds.size >= 2 && surprising
            else -> false
        }
    }

    override fun fingerprint(task: LmTask): String =
        task.vessels.joinToString("|") { "${it.capacity},${it.initial},${it.base},${it.outlet},${it.threshold},${it.target}" } +
            "/" + task.feeds.joinToString(",") { "${it.target}:${it.rate}" } + "/" + task.supply + "/" + task.slots.joinToString(",")
}

object LiquidMazeGenerator : MechanicalGenerator<LmTask> {
    override val mechanicId = LiquidMazeMechanism.ID
    override val generatorVersion = 1
    const val MAX_TRIES = 3000

    override fun generate(difficulty: Int, seed: Long): LmTask {
        val d = difficulty.coerceIn(1, 5)
        // A seed that yields no valid structure within the budget moves on to the next seed, so a task is always produced.
        for (s in seed until seed + 50) {
            val rnd = Random(s * 1_000_003L + d * 7_919L + generatorVersion)
            repeat(MAX_TRIES) { attempt -> build(d, s, rnd, attempt)?.let { return it } }
        }
        error("Liquid Maze: no task for difficulty $d, seed $seed")
    }

    private fun build(d: Int, seed: Long, rnd: Random, attempt: Int): LmTask? {
        val n = LiquidMazeRules.VESSELS.getValue(d).let { it.first + rnd.nextInt(it.last - it.first + 1) }
        val maxCap = if (d <= 2) 5 else 6
        val caps = List(n) { 3 + rnd.nextInt(maxCap - 2) }
        // Structure: vessel i may overflow only into a vessel with a higher index.
        val kind = Array(n) { LmOutlet.NONE }
        val target = IntArray(n) { -1 }
        for (i in 0 until n) {
            val last = i == n - 1
            val roll = rnd.nextInt(100)
            kind[i] = when {
                d == 1 -> if (last || roll < 15) LmOutlet.NONE else LmOutlet.OPEN
                last -> if (d >= 2 && roll < 40) LmOutlet.PLUG else if (d == 5 && roll < 70) LmOutlet.DRAIN else LmOutlet.NONE
                roll < 62 -> LmOutlet.OPEN
                roll < 74 -> LmOutlet.PLUG
                roll < 86 && d >= 3 -> LmOutlet.DRAIN
                else -> LmOutlet.NONE
            }
            if (kind[i] == LmOutlet.OPEN) target[i] = if (d >= 4 && rnd.nextInt(3) == 0 && i + 2 < n) i + 2 + rnd.nextInt(n - i - 2) else i + 1 + rnd.nextInt(minOf(2, n - i - 1))
        }
        if (d >= 2 && kind.none { it == LmOutlet.PLUG }) { val k = rnd.nextInt(n); if (kind[k] != LmOutlet.OPEN) kind[k] = LmOutlet.PLUG else return null }
        if (d == 5 && kind.none { it == LmOutlet.DRAIN }) { val k = rnd.nextInt(n); if (kind[k] == LmOutlet.NONE) kind[k] = LmOutlet.DRAIN else return null }
        if (d == 1 && kind.none { it == LmOutlet.OPEN }) return null
        val hasIn = BooleanArray(n)
        for (i in 0 until n) if (kind[i] == LmOutlet.OPEN) hasIn[target[i]] = true
        val feedTargets = (0 until n).filter { !hasIn[it] }.toMutableList()
        if (d >= 3) repeat(rnd.nextInt(2)) { val k = rnd.nextInt(n); if (k !in feedTargets) feedTargets += k }
        if (d >= 4 && feedTargets.size < 2) { val k = rnd.nextInt(n); if (k !in feedTargets) feedTargets += k }
        if (feedTargets.size > 4) return null
        val rates = feedTargets.map { if (d == 1) 1 else 1 + rnd.nextInt(3) }
        val thr = IntArray(n) { if (kind[it] == LmOutlet.NONE) 0 else 1 + rnd.nextInt(caps[it] - 1) }
        val base = IntArray(n)
        for (i in n - 1 downTo 0) {
            base[i] = when (kind[i]) {
                LmOutlet.OPEN -> maxOf(0, base[target[i]] + caps[target[i]] - thr[i] + 1 + rnd.nextInt(2))
                LmOutlet.DRAIN -> maxOf(0, 1 - thr[i]) + rnd.nextInt(2)
                else -> rnd.nextInt(2)
            }
        }
        val init = IntArray(n) { i ->
            val ceiling = if (kind[i] == LmOutlet.OPEN || kind[i] == LmOutlet.DRAIN) thr[i] else caps[i] - 2
            if (rnd.nextInt(3) == 0 && ceiling > 0) rnd.nextInt(ceiling + 1) else 0
        }
        val vessels = List(n) { LmVessel(caps[it], init[it], base[it], kind[it], thr[it], target[it]) }
        val feeds = feedTargets.indices.map { LmFeed(feedTargets[it], rates[it]) }
        // Supply: ample (the first vessel fills) about two times in three, otherwise it runs out first.
        val probe = LiquidMazeSolver.solve(vessels, feeds, 1000)
        if (probe.none) return null
        val need = Rat.of(feeds.sumOf { it.rate }.toLong()) * probe.endTime
        val ample = rnd.nextInt(100) < 70
        val supply = if (ample) need.ceil().toInt() + 1 + rnd.nextInt(3) else (need.ceil().toInt() - 1 - rnd.nextInt(3)).let { if (it < 1) return null else it }
        if (supply > LiquidMazeRules.MAX_SUPPLY || (!ample && Rat.of(supply.toLong()) >= need)) return null
        val sol = LiquidMazeSolver.solve(vessels, feeds, supply)
        if (sol.answer.size > 2) return null
        val pair = if (sol.answer.size == 2) sol.answer.sorted() else (0 until n).shuffled(rnd).take(2).sorted()
        val options = (0 until n).map { listOf(it) } + listOf(pair) + listOf(emptyList())
        val ref = MechanicalTaskRef(LiquidMazeMechanism.ID, "lm-$d-$seed", seed, generatorVersion, d)
        // Several column orders are tried: pipes must neither cross each other nor pass through a vessel.
        repeat(60) {
            val slots = (0 until n).shuffled(rnd)
            val task = LmTask(ref, vessels, feeds, supply, slots, options)
            if (LiquidMazeVerifier.problems(task).isEmpty() && LiquidMazeVerifier.fitsDifficulty(task, d)) return task
        }
        return null
    }
}

/** Frozen demonstration tasks: five per difficulty. */
object LiquidMazeCatalog {
    const val PER_LEVEL = 5
    private val seeds = mapOf(
        1 to longArrayOf(1101, 1102, 1103, 1104, 1105),
        2 to longArrayOf(1201, 1202, 1203, 1204, 1205),
        3 to longArrayOf(1301, 1302, 1303, 1304, 1305),
        4 to longArrayOf(1401, 1402, 1403, 1404, 1405),
        5 to longArrayOf(1501, 1502, 1503, 1504, 1505),
    )

    fun seed(difficulty: Int, index: Int): Long = seeds.getValue(difficulty.coerceIn(1, 5))[index.coerceIn(0, PER_LEVEL - 1)]
    fun task(difficulty: Int, index: Int): LmTask = LiquidMazeGenerator.generate(difficulty.coerceIn(1, 5), seed(difficulty, index))
    fun all(): List<LmTask> = (1..5).flatMap { d -> (0 until PER_LEVEL).map { task(d, it) } }
}
