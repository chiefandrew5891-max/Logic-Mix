package com.akynex.logicmix.domain.mechanical.light

import com.akynex.logicmix.domain.mechanical.MechanicalGenerator
import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef
import com.akynex.logicmix.domain.mechanical.MechanicalTaskVerifier
import kotlin.random.Random

/** Size and content limits of one difficulty level. */
class LightProfile(
    val minRoute: Int, val maxRoute: Int, val width: Int, val depth: Int, val levels: Int, val canMove: Boolean,
    val decoys: Int, val spare: Int, val rocks: Int, val fixed: Int, val cuts: List<GemCut>, val maxWalk: Int,
)

object LightProfiles {
    private val flatCuts = listOf(GemCut.EMERALD, GemCut.ASSCHER, GemCut.PRINCESS)
    private val all = GemCut.values().toList()
    private val profiles = mapOf(
        1 to LightProfile(2, 3, 4, 4, 1, false, 0, 0, 0, 0, flatCuts, 2),
        2 to LightProfile(3, 4, 5, 5, 1, true, 0, 2, 0, 0, flatCuts, 2),
        3 to LightProfile(4, 6, 5, 5, 3, true, 0, 2, 1, 0, all, 2),
        4 to LightProfile(5, 6, 6, 6, 3, true, 1, 2, 2, 1, all, 2),
        5 to LightProfile(6, 8, 7, 7, 4, true, 2, 2, 3, 2, all, 2),
    )
    fun of(d: Int) = profiles.getValue(d.coerceIn(1, 5))
}

object LightGenerator : MechanicalGenerator<LightTask> {
    override val mechanicId = LightMechanism.ID
    override val generatorVersion = 1

    fun ref(d: Int, seed: Long) = MechanicalTaskRef(LightMechanism.ID, "light-D$d-$seed", seed, generatorVersion, d)

    override fun generate(difficulty: Int, seed: Long): LightTask {
        val d = difficulty.coerceIn(1, 5)
        val rnd = Random(seed * 1_000_003L + d * 7919L + generatorVersion)
        repeat(3000) {
            val task = attempt(d, seed, rnd)
            if (task != null && LightVerifier.problems(task).isEmpty() && LightVerifier.fitsDifficulty(task, d) && LightVerifier.hasSolution(task)) return task
        }
        error("light generator could not build D$d seed $seed")
    }

    private class Step(val p: Pt, val heading: Int, val dz: Int)

    private fun attempt(d: Int, seed: Long, rnd: Random): LightTask? {
        val pr = LightProfiles.of(d)
        val routeN = pr.minRoute + rnd.nextInt(pr.maxRoute - pr.minRoute + 1)
        val z0 = rnd.nextInt(pr.levels)
        var pos = Pt(rnd.nextInt(pr.width), rnd.nextInt(pr.depth), z0)
        var heading = rnd.nextInt(4)
        var dz = if (pr.levels == 1) 0 else rnd.nextInt(3) - 1
        val source = Step(pos, heading, dz)
        val gemPts = ArrayList<Pt>(); val gemCuts = ArrayList<GemCut>(); val gemYaws = ArrayList<Int>()
        val beam = arrayListOf(pos)
        fun free(p: Pt) = p.x in 0 until pr.width && p.y in 0 until pr.depth && p.z in 0 until pr.levels && p !in beam
        fun walk(): Boolean {
            val len = 1 + rnd.nextInt(pr.maxWalk)
            repeat(len) {
                pos = Pt(pos.x + Heading.dx(heading), pos.y + Heading.dy(heading), pos.z + dz)
                if (!free(pos)) return false
                beam.add(pos)
            }
            return true
        }
        repeat(routeN) {
            if (!walk()) return null
            if (gemPts.any { g -> g.x == pos.x && g.y == pos.y } || (source.p.x == pos.x && source.p.y == pos.y)) return null
            val options = pr.cuts.flatMap { c -> (0..3).flatMap { y -> listOf(Pair(c, y)) } }
                .filter { (c, y) -> LightOptics.redirect(c, heading, dz, y) != null }
            val (cut, yaw) = options.random(rnd)
            val r = LightOptics.redirect(cut, heading, dz, yaw)!!
            gemPts.add(pos); gemCuts.add(cut); gemYaws.add(yaw)
            heading = Math.floorMod(heading + r.turn, 4); dz = r.dz
        }
        if (!walk()) return null
        val receiver = pos
        if (receiver.x == source.p.x && receiver.y == source.p.y) return null
        if (gemPts.any { it.x == receiver.x && it.y == receiver.y }) return null
        if (d >= 3 && beam.map { it.z }.distinct().size < 2) return null

        val cells = HashSet<Pair<Int, Int>>()
        val peds = ArrayList<Pedestal>()
        fun addPed(p: Pt): Int { cells.add(p.x to p.y); peds.add(Pedestal(p.x, p.y, p.z)); return peds.size - 1 }
        val sourceIdx = addPed(source.p)
        val gemIdx = gemPts.map { addPed(it) }
        val recvIdx = addPed(receiver)

        fun minBeamZ(x: Int, y: Int) = beam.filter { it.x == x && it.y == y }.minOfOrNull { it.z }
        fun freeCells() = (0 until pr.width).flatMap { x -> (0 until pr.depth).map { y -> x to y } }.filter { it !in cells }.shuffled(rnd)

        val extraGems = ArrayList<Pair<GemCut, Int>>()
        val decoyIdx = ArrayList<Int>()
        repeat(pr.decoys) {
            val c = freeCells().firstOrNull { minBeamZ(it.first, it.second) == null || minBeamZ(it.first, it.second)!! >= 0 } ?: return null
            decoyIdx.add(addPed(Pt(c.first, c.second, rnd.nextInt(pr.levels).coerceAtMost(minBeamZ(c.first, c.second) ?: pr.levels))))
            extraGems.add(pr.cuts.random(rnd) to rnd.nextInt(4))
        }
        if (pr.canMove) repeat(pr.spare) {
            val c = freeCells().firstOrNull() ?: return null
            addPed(Pt(c.first, c.second, rnd.nextInt(pr.levels).coerceAtMost(minBeamZ(c.first, c.second) ?: pr.levels)))
        }
        val rocks = ArrayList<Rock>()
        repeat(pr.rocks) {
            val c = freeCells().firstOrNull { (x, y) -> (minBeamZ(x, y) ?: 1) >= 1 } ?: return@repeat
            val top = (minBeamZ(c.first, c.second) ?: (pr.levels)) - 1
            rocks.add(Rock(c.first, c.second, rnd.nextInt(top.coerceAtLeast(0) + 1).coerceAtMost(top)))
            cells.add(c)
        }

        val total = routeN + extraGems.size
        val fixedSet = (0 until routeN).shuffled(rnd).take(pr.fixed).toSet()
        // solution arrangement
        val solSlot = IntArray(total); val solYaw = IntArray(total)
        for (i in 0 until routeN) { solSlot[i] = gemIdx[i]; solYaw[i] = gemYaws[i] }
        for (j in extraGems.indices) { solSlot[routeN + j] = decoyIdx[j]; solYaw[routeN + j] = extraGems[j].second }
        // scramble loose gems
        val looseIds = (0 until total).filter { it !in fixedSet }
        val startSlot = solSlot.copyOf(); val startYaw = solYaw.copyOf()
        if (pr.canMove) {
            val pool = looseIds.map { solSlot[it] }.toMutableList()
            val extra = (peds.indices).filter { it != sourceIdx && it != recvIdx && it !in fixedSet.map { f -> solSlot[f] } && it !in pool }
            val all = (pool + extra).shuffled(rnd)
            looseIds.forEachIndexed { k, g -> startSlot[g] = all[k] }
        }
        for (g in looseIds) startYaw[g] = rnd.nextInt(4)
        val gems = (0 until total).map { g ->
            val cut = if (g < routeN) gemCuts[g] else extraGems[g - routeN].first
            LightGem(g, cut, rnd.nextInt(GEM_PALETTES), g in fixedSet, startSlot[g], startYaw[g])
        }
        val task = LightTask(ref(d, seed), pr.width, pr.depth, pr.levels, peds, rocks, LightSource(sourceIdx, source.heading, source.dz), recvIdx, gems, pr.canMove)
        // the constructed answer must really work, passing exactly the route gems in order
        val sol = LightState(solSlot.toList(), solYaw.toList())
        val tr = LightOptics.trace(task, sol)
        if (tr.end != TraceEnd.REACHED || tr.hits != (0 until routeN).toList()) return null
        if (LightOptics.isCorrect(task, LightPuzzle.initialState(task))) return null
        return shuffleSlots(task, rnd)
    }

    /** Pedestal order carries no meaning; scramble it so indices do not reveal the route. */
    private fun shuffleSlots(t: LightTask, rnd: Random): LightTask {
        val order = t.pedestals.indices.shuffled(rnd)
        val newIndex = IntArray(order.size); order.forEachIndexed { n, old -> newIndex[old] = n }
        return LightTask(
            t.ref, t.width, t.depth, t.levels, order.map { t.pedestals[it] }, t.rocks,
            LightSource(newIndex[t.source.slot], t.source.heading, t.source.dz), newIndex[t.receiverSlot],
            t.gems.map { it.copy(startSlot = newIndex[it.startSlot]) }, t.canMove,
        )
    }
}

object LightVerifier : MechanicalTaskVerifier<LightTask> {
    override fun problems(task: LightTask): List<String> = buildList {
        if (task.width !in 2..8 || task.depth !in 2..8 || task.levels !in 1..5) add("bad size")
        if (task.pedestals.any { it.x !in 0 until task.width || it.y !in 0 until task.depth || it.h !in 0 until task.levels }) add("pedestal outside")
        if (task.pedestals.map { it.x to it.y }.distinct().size != task.pedestals.size) add("two pedestals in one cell")
        if (task.rocks.any { r -> task.pedestals.any { it.x == r.x && it.y == r.y } }) add("rock on pedestal")
        if (task.source.dz !in -1..1 || task.source.heading !in 0..3) add("bad source")
        if (task.source.slot !in task.pedestals.indices || task.receiverSlot !in task.pedestals.indices || task.source.slot == task.receiverSlot) add("bad ends")
        if (task.gems.withIndex().any { (i, g) -> g.id != i || g.startSlot !in task.pedestals.indices || g.startYaw !in 0..3 || g.palette !in 0 until GEM_PALETTES }) add("bad gem")
        if (task.gems.map { it.startSlot }.distinct().size != task.gems.size) add("two gems on one pedestal")
        if (task.gems.any { it.startSlot == task.source.slot || it.startSlot == task.receiverSlot }) add("gem on an end pedestal")
        if (isNotEmpty()) return@buildList
        if (LightOptics.isCorrect(task, LightPuzzle.initialState(task))) add("already solved at start")
    }

    override fun hasSolution(task: LightTask) = LightSolver.hasSolution(task)

    override fun fitsDifficulty(task: LightTask, difficulty: Int): Boolean {
        val pr = LightProfiles.of(difficulty)
        val sol = LightSolver.solve(task) ?: return false
        val extra = task.gems.size - sol.route.size
        val routeOk = sol.route.size in pr.minRoute..pr.maxRoute
        val heights = (task.pedestals.map { it.h } + task.sourcePoint.z).distinct().size
        return routeOk && task.canMove == pr.canMove && task.levels == pr.levels &&
            task.rocks.size == pr.rocks &&
            task.gems.count { it.fixed } == pr.fixed && extra >= pr.decoys && (difficulty < 3 || heights >= 2)
    }

    override fun fingerprint(task: LightTask) =
        "${task.width}x${task.depth}x${task.levels};${task.pedestals};${task.rocks};${task.source};${task.receiverSlot};${task.gems.map { listOf(it.cut, it.fixed, it.startSlot, it.startYaw) }}"
}

object LightCatalog {
    private val seeds = mapOf(
        1 to longArrayOf(1101, 1102, 1103, 1104, 1105),
        2 to longArrayOf(1201, 1202, 1203, 1204, 1205),
        3 to longArrayOf(1301, 1302, 1303, 1304, 1305),
        4 to longArrayOf(1401, 1402, 1403, 1404, 1405),
        5 to longArrayOf(1501, 1502, 1503, 1504, 1505),
    )
    const val PER_LEVEL = 5
    fun seed(difficulty: Int, index: Int): Long = seeds.getValue(difficulty.coerceIn(1, 5))[index.coerceIn(0, PER_LEVEL - 1)]
    fun task(difficulty: Int, index: Int): LightTask = LightGenerator.generate(difficulty.coerceIn(1, 5), seed(difficulty, index))
    fun all(): List<LightTask> = (1..5).flatMap { d -> (0 until PER_LEVEL).map { task(d, it) } }
}
