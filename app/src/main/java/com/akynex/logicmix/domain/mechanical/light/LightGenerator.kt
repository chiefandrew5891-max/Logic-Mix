package com.akynex.logicmix.domain.mechanical.light

import com.akynex.logicmix.domain.mechanical.MechanicalGenerator
import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef
import com.akynex.logicmix.domain.mechanical.MechanicalTaskVerifier
import kotlin.random.Random

/** Size and content limits of one difficulty level. */
class LightProfile(
    val minRoute: Int, val maxRoute: Int, val size: Int, val levels: Int, val canMove: Boolean,
    val decoys: Int, val spare: Int, val rocks: Int, val fixed: Int,
    /** Beam slopes (cells along the floor, height levels) a gem may give; the first is always a level beam. */
    val slopes: List<Pair<Int, Int>>,
    val minHeights: Int, val minSloped: Int,
    /** How many route gems start away from their pedestal (at least). */
    val displaced: Int,
)

object LightProfiles {
    private val flat = listOf(1 to 0)
    private val gentle = listOf(1 to 0, 1 to 1, 1 to -1, 2 to 1, 2 to -1)
    private val full = gentle + listOf(1 to 2, 1 to -2)
    private val profiles = mapOf(
        1 to LightProfile(2, 3, 5, 1, false, 0, 0, 0, 0, flat, 1, 0, 0),
        2 to LightProfile(3, 4, 5, 3, true, 0, 2, 0, 0, gentle, 2, 1, 1),
        3 to LightProfile(4, 6, 6, 3, true, 0, 3, 1, 0, full, 2, 2, 2),
        4 to LightProfile(6, 8, 7, 4, true, 1, 3, 2, 1, full, 3, 3, 3),
        5 to LightProfile(8, 10, 8, 4, true, 2, 3, 3, 2, full, 3, 4, 4),
    )
    fun of(d: Int) = profiles.getValue(d.coerceIn(1, 5))
}

object LightGenerator : MechanicalGenerator<LightTask> {
    override val mechanicId = LightMechanism.ID
    override val generatorVersion = 2

    fun ref(d: Int, seed: Long) = MechanicalTaskRef(LightMechanism.ID, "light-D$d-$seed", seed, generatorVersion, d)

    /** A task of any kind; CLASSIC is the original generator, untouched, so its 25 catalogue tasks never change. */
    fun generate(kind: LightKind, difficulty: Int, seed: Long): LightTask =
        if (kind == LightKind.CLASSIC) generate(difficulty, seed) else LightNetGenerator.generate(kind, difficulty, seed)

    override fun generate(difficulty: Int, seed: Long): LightTask {
        val d = difficulty.coerceIn(1, 5)
        val rnd = Random(seed * 1_000_003L + d * 7919L + generatorVersion)
        repeat(6000) {
            val task = attempt(d, seed, rnd)
            if (task != null && LightVerifier.problems(task).isEmpty() && LightVerifier.fitsDifficulty(task, d)) return task
        }
        error("light generator could not build D$d seed $seed")
    }

    private val flatCuts = listOf(GemCut.EMERALD, GemCut.ASSCHER, GemCut.PRINCESS, GemCut.TRILLION)
    private fun cutFor(out: Dir3, rnd: Random) = when {
        out.h > 0 -> listOf(GemCut.ROUND, GemCut.HEXAGON).random(rnd)
        out.h < 0 -> listOf(GemCut.OVAL, GemCut.MARQUISE).random(rnd)
        else -> flatCuts.random(rnd)
    }

    internal object Heading {
        fun dx(h: Int) = intArrayOf(1, 0, -1, 0)[Math.floorMod(h, 4)]
        fun dy(h: Int) = intArrayOf(0, 1, 0, -1)[Math.floorMod(h, 4)]
        fun of(d: Dir3): Int = if (d.x > 0) 0 else if (d.y > 0) 1 else if (d.x < 0) 2 else 3
    }

    internal fun axis(heading: Int, slope: Pair<Int, Int>) = Dir3(Heading.dx(heading) * slope.first, Heading.dy(heading) * slope.first, slope.second)

    private class Node(val x: Int, val y: Int, val h: Int)

    private fun attempt(d: Int, seed: Long, rnd: Random): LightTask? {
        val pr = LightProfiles.of(d)
        val n = pr.minRoute + rnd.nextInt(pr.maxRoute - pr.minRoute + 1)
        val size = pr.size

        // 1. the route: source, n gems, receiver; every leg is a straight line along a primitive direction
        val nodes = arrayListOf(Node(rnd.nextInt(size), rnd.nextInt(size), rnd.nextInt(pr.levels)))
        val dirs = arrayListOf<Dir3>()
        fun legOptions(from: Node, dir: Dir3) = (1..4).filter { k ->
            val x = from.x + k * dir.x; val y = from.y + k * dir.y; val h = from.h + k * dir.h
            k * dir.horizontalLength in 2..5 &&
                x in 0 until size && y in 0 until size && h in 0 until pr.levels && nodes.none { it.x == x && it.y == y }
        }
        for (i in 0..n) {
            val from = nodes[i]; val prev = dirs.lastOrNull()
            // candidate outgoing directions: any heading for the first leg, a left/right/straight turn afterwards
            val candidates = (if (prev == null) (0..3).flatMap { h -> pr.slopes.map { axis(h, it) } }
            else (-1..1).flatMap { turn -> pr.slopes.map { axis(Heading.of(prev) + turn, it) } })
                .filter { c -> prev == null || !(c.h == prev.h && c.horizontalLength == prev.horizontalLength && Heading.of(c) == Heading.of(prev)) }
                .filter { legOptions(from, it).isNotEmpty() }
            if (candidates.isEmpty()) return null
            // prefer sloped legs when the level asks for them
            val sloped = candidates.filter { it.h != 0 }
            val dir = if (sloped.isNotEmpty() && pr.minSloped > 0 && rnd.nextInt(10) < 6) sloped.random(rnd) else candidates.random(rnd)
            dirs.add(dir)
            val k = legOptions(from, dir).random(rnd)
            nodes.add(Node(from.x + k * dir.x, from.y + k * dir.y, from.h + k * dir.h))
        }
        if (nodes.map { it.h }.distinct().size < pr.minHeights) return null
        if (dirs.count { it.h != 0 } < pr.minSloped) return null

        // 2. gems get ports from the legs: the entrance faces back along the incoming leg, the exit along the next one
        val solvedYaw = IntArray(n) { rnd.nextInt(4) }
        val palettes = (0 until GEM_PALETTES).shuffled(rnd)
        val fixedSet = (0 until n).shuffled(rnd).take(pr.fixed).toSet()
        val gems = ArrayList<LightGem>()
        for (i in 0 until n) {
            val worldIn = -dirs[i]; val worldOut = dirs[i + 1]
            gems.add(LightGem(i, cutFor(worldOut, rnd), palettes[i % GEM_PALETTES], i in fixedSet, i + 1, solvedYaw[i], worldIn.turned(-solvedYaw[i]), worldOut.turned(-solvedYaw[i])))
        }
        val peds = ArrayList<Pedestal>()
        nodes.forEach { peds.add(Pedestal(it.x, it.y, it.h)) }
        val sourceSlot = 0; val receiverSlot = n + 1
        val receiver = LightReceiver(receiverSlot, -dirs[n])
        val source = LightSource(sourceSlot, dirs[0])
        val taken = HashSet<Pair<Int, Int>>(); nodes.forEach { taken.add(it.x to it.y) }
        val solSlots = ArrayList<Int>((0 until n).map { it + 1 }); val solYaws = ArrayList<Int>(solvedYaw.toList())
        val rocks = ArrayList<Rock>()
        fun build() = LightTask(ref(d, seed), size, size, pr.levels, peds.toList(), rocks.toList(), source, receiver, gems.toList(), pr.canMove)
        fun solvedOk(): Boolean {
            val tr = LightOptics.trace(build(), LightState(solSlots.toList(), solYaws.toList()))
            return tr.end == TraceEnd.REACHED && tr.hits == (0 until n).toList()
        }
        if (!solvedOk()) return null
        fun freeCell(): Pair<Int, Int>? = (0 until size).flatMap { x -> (0 until size).map { y -> x to y } }.filter { it !in taken }.shuffled(rnd).firstOrNull()

        // 3. decoys, spare pedestals and rocks, each kept only if the route still works
        repeat(pr.decoys) {
            var done = false
            repeat(25) {
                if (done) return@repeat
                val c = freeCell() ?: return null
                val a = axis(rnd.nextInt(4), pr.slopes.random(rnd)); val b = axis(rnd.nextInt(4), pr.slopes.random(rnd))
                if (a == b) return@repeat
                peds.add(Pedestal(c.first, c.second, rnd.nextInt(pr.levels)))
                val id = gems.size
                val yaw = rnd.nextInt(4)
                gems.add(LightGem(id, cutFor(b, rnd), palettes[id % GEM_PALETTES], false, peds.size - 1, yaw, a, b))
                solSlots.add(peds.size - 1); solYaws.add(yaw)
                if (solvedOk()) { taken.add(c); done = true } else { peds.removeAt(peds.size - 1); gems.removeAt(gems.size - 1); solSlots.removeAt(solSlots.size - 1); solYaws.removeAt(solYaws.size - 1) }
            }
            if (!done) return null
        }
        if (pr.canMove) repeat(pr.spare) {
            var done = false
            repeat(25) {
                if (done) return@repeat
                val c = freeCell() ?: return null
                peds.add(Pedestal(c.first, c.second, rnd.nextInt(pr.levels)))
                if (solvedOk()) { taken.add(c); done = true } else peds.removeAt(peds.size - 1)
            }
            if (!done) return null
        }
        repeat(pr.rocks) {
            var done = false
            val lined = nodes.drop(1).dropLast(1)
            repeat(40) {
                if (done) return@repeat
                // rocks stand in line with a gem, where a wrong turn of that gem would send the beam
                val c = (if (rnd.nextInt(3) > 0 && lined.isNotEmpty()) lined.random(rnd).let { g ->
                    val k = 1 + rnd.nextInt(3); val hd = rnd.nextInt(4)
                    (g.x + Heading.dx(hd) * k) to (g.y + Heading.dy(hd) * k)
                } else freeCell()) ?: return null
                if (c.first !in 0 until size || c.second !in 0 until size || c in taken) return@repeat
                rocks.add(Rock(c.first, c.second, rnd.nextInt(pr.levels)))
                if (solvedOk()) { taken.add(c); done = true } else rocks.removeAt(rocks.size - 1)
            }
            if (!done) return null
        }

        // 4. the starting arrangement: wrong turns everywhere, and gems on the wrong pedestals where moving is allowed
        val startSlot = solSlots.toMutableList(); val startYaw = solYaws.toMutableList()
        val loose = gems.indices.filter { !gems[it].fixed }
        val reserved = HashSet<Int>().also { it.add(sourceSlot); it.add(receiverSlot); gems.filter { g -> g.fixed }.forEach { g -> it.add(g.startSlot) } }
        val freeSlots = peds.indices.filter { it !in reserved }
        val routeLoose = loose.filter { it < n }
        if (pr.canMove) {
            if (d == 2) {
                val g = routeLoose.random(rnd)
                startSlot[g] = freeSlots.filter { s -> loose.none { solSlots[it] == s } }.randomOrNull(rnd) ?: return null
            } else {
                val order = freeSlots.shuffled(rnd)
                loose.forEachIndexed { k, g -> startSlot[g] = order[k] }
            }
            if (routeLoose.count { startSlot[it] != solSlots[it] } < pr.displaced.coerceAtMost(routeLoose.size)) return null
        }
        for (g in loose) startYaw[g] = rnd.nextInt(4)
        val start = gems.mapIndexed { i, g -> g.copy(startSlot = startSlot[i], startYaw = startYaw[i]) }
        val scrambled = LightTask(ref(d, seed), size, size, pr.levels, peds.toList(), rocks.toList(), source, receiver, start, pr.canMove)
        if (LightOptics.isCorrect(scrambled, LightPuzzle.initialState(scrambled))) return null
        return shuffleSlots(scrambled, rnd)
    }

    /** Pedestal order carries no meaning; scramble it so indices do not reveal the route. */
    private fun shuffleSlots(t: LightTask, rnd: Random): LightTask {
        val order = t.pedestals.indices.shuffled(rnd)
        val newIndex = IntArray(order.size); order.forEachIndexed { n, old -> newIndex[old] = n }
        return LightTask(
            t.ref, t.width, t.depth, t.levels, order.map { t.pedestals[it] }, t.rocks,
            LightSource(newIndex[t.source.slot], t.source.dir), LightReceiver(newIndex[t.receiver.slot], t.receiver.port),
            t.gems.map { it.copy(startSlot = newIndex[it.startSlot]) }, t.canMove,
        )
    }
}

object LightVerifier : MechanicalTaskVerifier<LightTask> {
    private fun primitive(d: Dir3): Boolean {
        fun gcd(a: Int, b: Int): Int = if (b == 0) Math.abs(a) else gcd(b, a % b)
        return d.horizontalLength > 0 && (d.x == 0 || d.y == 0) && gcd(gcd(d.x, d.y), d.h) == 1
    }

    private fun portsOk(g: LightGem): Boolean {
        val ins = g.entrances(0); val outs = g.exits(0)
        if (!(ins + outs).all { primitive(it) } || (ins + outs).toSet().size != ins.size + outs.size) return false
        return when (g.role) {
            GemRole.PLAIN -> ins.size == 1 && outs.size == 1
            GemRole.SPLITTER -> ins.size == 1 && outs.size in 2..3
            GemRole.MERGER -> ins.size in 2..3 && outs.size == 1
        }
    }

    override fun problems(task: LightTask): List<String> = buildList {
        if (task.width !in 2..9 || task.depth !in 2..9 || task.levels !in 1..5) add("bad size")
        if (task.pedestals.any { it.x !in 0 until task.width || it.y !in 0 until task.depth || it.h !in 0 until task.levels }) add("pedestal outside")
        if (task.pedestals.map { it.x to it.y }.distinct().size != task.pedestals.size) add("two pedestals in one cell")
        if (task.rocks.any { r -> task.pedestals.any { it.x == r.x && it.y == r.y } }) add("rock on pedestal")
        val ends = task.sources.map { it.slot } + task.receivers.map { it.slot }
        if (task.sources.any { !primitive(it.dir) || it.color !in 1..LightColor.WHITE } || task.receivers.any { !primitive(it.port) || it.need !in 0..LightColor.WHITE }) add("bad end direction")
        if (ends.any { it !in task.pedestals.indices } || ends.toSet().size != ends.size) add("bad ends")
        if (task.gems.withIndex().any { (i, g) -> g.id != i || g.startSlot !in task.pedestals.indices || g.startYaw !in 0..3 || g.palette !in 0 until GEM_PALETTES || !portsOk(g) }) add("bad gem")
        if (task.gems.map { it.startSlot }.distinct().size != task.gems.size) add("two gems on one pedestal")
        if (task.gems.any { it.startSlot in ends }) add("gem on an end pedestal")
        val splitters = task.gems.count { it.role == GemRole.SPLITTER }; val mergers = task.gems.count { it.role == GemRole.MERGER }
        val kindOk = when (task.kind) {
            LightKind.CLASSIC -> splitters + mergers == 0 && task.sources.size == 1 && task.receivers.size == 1 && task.source.color == LightColor.WHITE && task.receiver.need == 0
            LightKind.SPLITTER -> splitters > 0 && mergers == 0 && task.sources.all { it.color == LightColor.WHITE } && task.receivers.all { it.need == 0 }
            LightKind.COLOR -> mergers > 0 && splitters == 0 && task.receivers.all { it.need != 0 }
            LightKind.COMBINED -> mergers > 0 && splitters > 0 && task.receivers.all { it.need != 0 }
        }
        if (!kindOk) add("kind does not match the content")
        if (task.kind != LightKind.CLASSIC && !task.canMove) add("flow tasks need movable gems")
        if (isNotEmpty()) return@buildList
        if (LightOptics.isCorrect(task, LightPuzzle.initialState(task))) add("already solved at start")
    }

    override fun hasSolution(task: LightTask) = LightSolver.hasSolution(task)

    /** Heights of the emitter, of the gems a solution uses (where it puts them) and of the receiver. */
    fun routeHeights(task: LightTask, sol: LightSolution): List<Int> =
        listOf(task.pedestals[task.source.slot].h) + sol.route.map { task.pedestals[sol.state.slots[it]].h } + task.pedestals[task.receiver.slot].h

    override fun fitsDifficulty(task: LightTask, difficulty: Int): Boolean {
        if (task.kind != LightKind.CLASSIC) return LightNetGenerator.fits(task, difficulty)
        val pr = LightProfiles.of(difficulty)
        val sol = LightSolver.solve(task) ?: return false
        val heights = routeHeights(task, sol).distinct().size
        val routeOk = sol.route.size in pr.minRoute..pr.maxRoute
        val spatial = if (difficulty == 1) heights == 1 else heights >= pr.minHeights
        return routeOk && spatial && task.canMove == pr.canMove && task.levels == pr.levels &&
            task.rocks.size == pr.rocks && task.gems.count { it.fixed } == pr.fixed && task.gems.size - sol.route.size >= pr.decoys
    }

    override fun fingerprint(task: LightTask) =
        "${task.width}x${task.depth}x${task.levels};${task.pedestals};${task.rocks};${task.source};${task.receiver};${task.gems.map { listOf(it.cut, it.fixed, it.startSlot, it.startYaw, it.inPort, it.outPort) }}" +
            if (task.kind == LightKind.CLASSIC) "" else ";${task.kind};${task.extraSources};${task.extraReceivers};${task.gems.map { listOf(it.role, it.extraIn, it.extraOut) }}"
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

    /** The 15 curated tasks of the branching kinds (SPLITTER, COLOR, COMBINED); the 25 above are the classic ones. */
    private val extraSeeds: Map<Pair<LightKind, Int>, LongArray> = mapOf(
        (LightKind.SPLITTER to 2) to longArrayOf(2201, 2202),
        (LightKind.SPLITTER to 3) to longArrayOf(2301, 2302),
        (LightKind.SPLITTER to 4) to longArrayOf(2401),
        (LightKind.COLOR to 3) to longArrayOf(3301, 3302),
        (LightKind.COLOR to 4) to longArrayOf(3401, 3402),
        (LightKind.COLOR to 5) to longArrayOf(3501),
        (LightKind.COMBINED to 4) to longArrayOf(4401, 4402),
        (LightKind.COMBINED to 5) to longArrayOf(4501, 4502, 4503),
    )

    /** Difficulty levels a kind has curated tasks at. */
    fun levels(kind: LightKind): List<Int> = if (kind == LightKind.CLASSIC) (1..5).toList() else extraSeeds.keys.filter { it.first == kind }.map { it.second }.sorted()

    fun count(kind: LightKind, difficulty: Int): Int = if (kind == LightKind.CLASSIC) PER_LEVEL else extraSeeds[kind to difficulty]?.size ?: 0

    fun task(kind: LightKind, difficulty: Int, index: Int): LightTask {
        if (kind == LightKind.CLASSIC) return task(difficulty, index)
        val d = levels(kind).let { l -> if (difficulty in l) difficulty else l.minByOrNull { Math.abs(it - difficulty) }!! }
        val seeds = extraSeeds.getValue(kind to d)
        return LightGenerator.generate(kind, d, seeds[index.coerceIn(0, seeds.size - 1)])
    }

    fun extra(): List<LightTask> = extraSeeds.entries.sortedWith(compareBy({ it.key.first.ordinal }, { it.key.second })).flatMap { (k, v) -> v.indices.map { task(k.first, k.second, it) } }
}
