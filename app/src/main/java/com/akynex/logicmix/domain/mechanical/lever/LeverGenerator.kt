package com.akynex.logicmix.domain.mechanical.lever

import com.akynex.logicmix.domain.mechanical.MechanicalGenerator
import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef
import com.akynex.logicmix.domain.mechanical.MechanicalTaskVerifier
import kotlin.random.Random

/** Independent checks of a task; solvability comes from [LeverSolver], never from how the generator built the task. */
object LeverVerifier : MechanicalTaskVerifier<LeverTask> {
    val INVENTORY = mapOf(1 to 3..4, 2 to 4..5, 3 to 5..7, 4 to 6..8, 5 to 8..10)

    override fun problems(task: LeverTask): List<String> = buildList {
        val beams = task.beams
        if (beams.isEmpty()) { add("no beams"); return@buildList }
        if (beams.indices.any { beams[it].id != it }) add("beam ids must equal indices")
        if (task.slots.map { it.id }.toSet().size != task.slots.size) add("duplicate slot ids")
        for (b in beams) {
            if (b.length !in 4..14) add("beam ${b.id}: length ${b.length}")
            if (b.pivots.isEmpty() || b.pivots.any { it !in 1 until b.length } || b.pivots.toSet().size != b.pivots.size) add("beam ${b.id}: bad supports")
            val own = task.slotsOf(b.id)
            if (own.any { it.x !in 0..b.length }) add("beam ${b.id}: mark outside")
            if (own.map { it.x }.toSet().size != own.size) add("beam ${b.id}: two marks at one place")
            if (own.none { it.kind != LeverSlotKind.FREE }) add("beam ${b.id}: nothing to balance")
        }
        for (s in task.slots) {
            if (s.beam !in beams.indices) add("slot ${s.id}: no beam")
            if (s.kind == LeverSlotKind.FIXED && s.mass <= 0) add("slot ${s.id}: mass")
            if (s.kind == LeverSlotKind.LINK && s.child !in 1 until beams.size) add("slot ${s.id}: bad link")
        }
        for (b in 1 until beams.size) if (task.slots.count { it.kind == LeverSlotKind.LINK && it.child == b } != 1) add("beam $b: needs exactly one hanger")
        if (task.slots.any { it.kind == LeverSlotKind.LINK && it.child <= it.beam }) add("cycle or backwards link")
        if (task.inventory.map { it.id }.toSet().size != task.inventory.size) add("duplicate weights")
        if (task.inventory.any { it.mass <= 0 }) add("weight mass")
        if (isEmpty()) {
            if (LeverLayout.overlaps(task)) add("beams overlap")
            if (LeverPhysics.evaluate(task, LeverState()).solved) add("solved from the start")
        }
    }

    override fun hasSolution(task: LeverTask) = LeverSolver.solve(task).isNotEmpty()

    override fun fitsDifficulty(task: LeverTask, difficulty: Int): Boolean {
        val n = task.beams.size
        val loads = task.slots.count { it.kind != LeverSlotKind.LINK }
        val movable = task.beams.any { it.movable }
        if (task.inventory.size !in (INVENTORY[difficulty] ?: return false)) return false
        return when (difficulty) {
            1 -> n == 1 && !movable
            2 -> n == 1 && !movable
            3 -> n == 1 && loads >= 3
            4 -> n == 2
            5 -> n in 3..4
            else -> false
        }
    }

    override fun fingerprint(task: LeverTask): String =
        task.beams.joinToString("|") { "${it.length}:${it.pivots.joinToString(".")}" } + "/" +
            task.slots.joinToString(",") { "${it.beam}@${it.x}${it.kind.name[0]}${if (it.kind == LeverSlotKind.LINK) it.child else it.mass}" } + "/" +
            task.inventory.joinToString(",") { it.mass.toString() }
}

object LeverGenerator : MechanicalGenerator<LeverTask> {
    override val mechanicId = LeverMechanism.ID
    override val generatorVersion = 1

    private class Load(val beam: Int, val x: Int, val mass: Int)
    private class Link(val beam: Int, val x: Int, val child: Int)
    private class Built(val lengths: List<Int>, val pivots: List<Int>, val loads: List<Load>, val links: List<Link>)

    private val shapes = mapOf(
        4 to listOf(intArrayOf(-1, 0)),
        5 to listOf(intArrayOf(-1, 0, 0), intArrayOf(-1, 0, 1, 2), intArrayOf(-1, 0, 0, 1), intArrayOf(-1, 0, 1, 1)),
    )

    override fun generate(difficulty: Int, seed: Long): LeverTask {
        val d = difficulty.coerceIn(1, 5)
        val rnd = Random(seed * 1_000_003L + d * 7919L + generatorVersion)
        repeat(400) {
            val task = attempt(d, seed, rnd)
            if (task != null && LeverVerifier.problems(task).isEmpty() && LeverVerifier.fitsDifficulty(task, d) && LeverVerifier.hasSolution(task)) return task
        }
        error("lever generator could not build D$d seed $seed")
    }

    private fun attempt(d: Int, seed: Long, rnd: Random): LeverTask? {
        val built = if (d == 1) buildD1(rnd) else buildTree(d, rnd) ?: return null
        val hideCount = when (d) { 1 -> 1; 2 -> 1; 3 -> 2; 4 -> 2 + rnd.nextInt(2); else -> 3 + rnd.nextInt(2) }
        val hidden = built.loads.indices.filter { d != 1 || it < 2 }.shuffled(rnd).take(hideCount).toSet()
        if (hidden.size < hideCount) return null
        var id = 0
        val slots = ArrayList<LeverSlot>()
        val inventoryMasses = ArrayList<Int>()
        for ((i, l) in built.loads.withIndex()) {
            if (i in hidden) { slots += LeverSlot(id++, l.beam, l.x, LeverSlotKind.FREE); inventoryMasses += l.mass }
            else slots += LeverSlot(id++, l.beam, l.x, LeverSlotKind.FIXED, l.mass)
        }
        for (k in built.links) slots += LeverSlot(id++, k.beam, k.x, LeverSlotKind.LINK, child = k.child)
        // spare empty marks that nothing needs
        val decoys = when (d) { 1 -> rnd.nextInt(2); 2 -> 1; 3 -> 1 + rnd.nextInt(2); 4 -> 1; else -> rnd.nextInt(2) }
        repeat(decoys) {
            val b = rnd.nextInt(built.lengths.size)
            val free = (0..built.lengths[b]).filter { x -> x != built.pivots[b] && slots.none { it.beam == b && it.x == x } }
            if (free.isNotEmpty()) slots += LeverSlot(id++, b, free[rnd.nextInt(free.size)], LeverSlotKind.FREE)
        }
        val size = LeverVerifier.INVENTORY.getValue(d).let { it.first + rnd.nextInt(it.last - it.first + 1) }
        if (inventoryMasses.size > size) return null
        val pool = (1..12).filter { it !in inventoryMasses }.shuffled(rnd).toMutableList()
        while (inventoryMasses.size < size) inventoryMasses += if (pool.isNotEmpty()) pool.removeAt(0) else 1 + rnd.nextInt(9)
        val inventory = inventoryMasses.shuffled(rnd).mapIndexed { i, m -> LeverWeight("w${i + 1}", m) }

        val spare = when (d) { 3 -> 0.45; 4 -> 0.5; 5 -> 0.6; else -> 0.0 }
        val beams = built.lengths.indices.map { b ->
            val len = built.lengths[b]
            val true0 = built.pivots[b]
            if (rnd.nextDouble() < spare) {
                val alts = (1 until len).filter { it != true0 }.shuffled(rnd).take(1 + rnd.nextInt(2))
                LeverBeam(b, len, (alts + true0).shuffled(rnd))
            } else LeverBeam(b, len, listOf(true0))
        }
        val ref = MechanicalTaskRef(LeverMechanism.ID, "lever-D$d-$seed", seed, generatorVersion, d)
        return LeverTask(ref, beams, slots.sortedBy { it.beam * 100 + it.x }.mapIndexed { i, s -> LeverSlot(i, s.beam, s.x, s.kind, s.mass, s.child) }, inventory)
    }

    private fun buildD1(rnd: Random): Built {
        val m = 1 + rnd.nextInt(9)
        val dist = 1 + rnd.nextInt(4)
        val loads = ArrayList<Load>()
        val leftHidden = rnd.nextBoolean()
        // the hidden load is listed first in the pair; its side is random
        loads += Load(0, if (leftHidden) 5 - dist else 5 + dist, m)
        loads += Load(0, if (leftHidden) 5 + dist else 5 - dist, m)
        if (rnd.nextBoolean()) {
            val d2 = (1..4).filter { it != dist }.random(rnd)
            val m2 = 1 + rnd.nextInt(9)
            loads += Load(0, 5 - d2, m2); loads += Load(0, 5 + d2, m2)
        }
        return Built(listOf(10), listOf(5), loads, emptyList())
    }

    private fun buildTree(d: Int, rnd: Random): Built? {
        val parents = when (d) { 4, 5 -> shapes.getValue(d).random(rnd); else -> intArrayOf(-1) }
        val n = parents.size
        val lengths = IntArray(n) { i ->
            when {
                d == 2 -> listOf(8, 10, 12).random(rnd)
                d == 3 -> listOf(10, 12).random(rnd)
                i == 0 -> listOf(10, 12).random(rnd)
                else -> listOf(6, 8, 10).random(rnd)
            }
        }
        val pivots = IntArray(n) { i -> (2..lengths[i] - 2).random(rnd) }
        val totals = IntArray(n)
        val loads = ArrayList<Load>()
        val links = ArrayList<Link>()
        for (b in n - 1 downTo 0) {
            val children = (0 until n).filter { parents[it] == b }
            val len = lengths[b]
            val p = pivots[b]
            val loadCount = when (d) { 2 -> 2 + rnd.nextInt(2); 3 -> 3 + rnd.nextInt(2); else -> 2 + rnd.nextInt(2) }
            var ok = false
            for (t in 0 until 300) {
                val marks = (0..len).filter { it != p }.shuffled(rnd)
                if (marks.size < children.size + loadCount) return null
                val linkMarks = marks.take(children.size)
                val loadMarks = marks.drop(children.size).take(loadCount - 1)
                var net = 0L
                children.forEachIndexed { i, c -> net += totals[c].toLong() * (linkMarks[i] - p) }
                val ms = loadMarks.map { 1 + rnd.nextInt(6) }
                loadMarks.forEachIndexed { i, x -> net += ms[i].toLong() * (x - p) }
                if (net == 0L) continue
                val used = linkMarks + loadMarks
                val cand = marks.filter { it !in used && (it - p) != 0 && ((it - p) > 0) == (net < 0) }
                    .filter { net % (it - p) == 0L && (-net / (it - p)) in 1..12 }
                if (cand.isEmpty()) continue
                val x = cand.random(rnd)
                val last = (-net / (x - p)).toInt()
                loadMarks.forEachIndexed { i, mx -> loads += Load(b, mx, ms[i]) }
                loads += Load(b, x, last)
                children.forEachIndexed { i, c -> links += Link(b, linkMarks[i], c) }
                totals[b] = ms.sum() + last + children.sumOf { totals[it] }
                ok = true
                break
            }
            if (!ok) return null
        }
        return Built(lengths.toList(), pivots.toList(), loads, links)
    }
}

/** Frozen demonstration tasks: five seeds per difficulty, always the same task for the same generator version. */
object LeverCatalog {
    private val seeds = mapOf(
        1 to longArrayOf(101, 102, 103, 104, 105),
        2 to longArrayOf(201, 202, 203, 204, 205),
        3 to longArrayOf(301, 302, 303, 304, 305),
        4 to longArrayOf(401, 402, 403, 404, 405),
        5 to longArrayOf(501, 502, 503, 504, 505),
    )

    const val PER_LEVEL = 5
    fun seed(difficulty: Int, index: Int): Long = seeds.getValue(difficulty.coerceIn(1, 5))[index.coerceIn(0, PER_LEVEL - 1)]
    fun task(difficulty: Int, index: Int): LeverTask = LeverGenerator.generate(difficulty.coerceIn(1, 5), seed(difficulty, index))
    fun all(): List<LeverTask> = (1..5).flatMap { d -> (0 until PER_LEVEL).map { task(d, it) } }
}
