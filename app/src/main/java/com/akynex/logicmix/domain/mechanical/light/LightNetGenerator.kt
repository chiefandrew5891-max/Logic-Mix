package com.akynex.logicmix.domain.mechanical.light

import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef
import kotlin.random.Random

/** Limits of one difficulty level of the branching kinds; the topology itself comes from a [Plan]. */
internal class NetProfile(
    val size: Int, val levels: Int, val slopes: List<Pair<Int, Int>>,
    val decoys: Int, val spare: Int, val rocks: Int, val fixed: Int, val minHeights: Int, val minSloped: Int, val displaced: Int,
)

private enum class Role { SRC, RCV, SPLIT, MERGE }

/** A component of the light network: an emitter, a receiver, a splitting gem (1 in, [outs] out) or a merging gem ([ins] in, 1 out). */
private class Comp(val role: Role, val ins: Int, val outs: Int)

/** A chain of [gems] plain gems from out port [aOut] of component [a] to in port [bIn] of component [b]. */
private class Edge(val a: Int, val aOut: Int, val b: Int, val bIn: Int, val gems: IntRange)

private class Plan(val comps: List<Comp>, val edges: List<Edge>)

private class PlanBuilder {
    val comps = ArrayList<Comp>()
    val edges = ArrayList<Edge>()
    private val nextOut = HashMap<Int, Int>()
    private val nextIn = HashMap<Int, Int>()
    private fun add(c: Comp): Int { comps.add(c); return comps.size - 1 }
    fun src() = add(Comp(Role.SRC, 0, 1))
    fun rcv() = add(Comp(Role.RCV, 1, 0))
    fun split(outs: Int) = add(Comp(Role.SPLIT, 1, outs))
    fun merge(ins: Int) = add(Comp(Role.MERGE, ins, 1))
    fun link(a: Int, b: Int, gems: IntRange) {
        val o = nextOut.getOrDefault(a, 0); nextOut[a] = o + 1
        val i = nextIn.getOrDefault(b, 0); nextIn[b] = i + 1
        edges.add(Edge(a, o, b, i, gems))
    }
    fun build() = Plan(comps, edges)
}

/**
 * SPLITTER, COLOR and COMBINED tasks. A task is a tree of components (emitters, splitting and merging gems, receivers)
 * joined by chains of plain gems. The solved arrangement is built first, growing every chain outwards from a placed
 * component, and checked with the real flow; only then are the loose gems scrambled. Nothing here touches the classic generator.
 */
object LightNetGenerator {
    const val VERSION = 3

    private val gentle = listOf(1 to 0, 1 to 1, 1 to -1, 2 to 1, 2 to -1)
    private val full = gentle + listOf(1 to 2, 1 to -2)

    private val profiles = mapOf(
        2 to NetProfile(5, 3, gentle, 0, 2, 0, 0, 2, 1, 1),
        3 to NetProfile(6, 3, full, 0, 2, 1, 1, 2, 2, 2),
        4 to NetProfile(7, 4, full, 1, 2, 2, 2, 3, 3, 3),
        5 to NetProfile(8, 4, full, 1, 2, 3, 3, 3, 4, 4),
    )
    internal fun profile(d: Int) = profiles.getValue(d.coerceIn(2, 5))

    /** The lowest level a kind appears at: splitting from D2, colour from D3, the combination from D4. */
    fun minLevel(kind: LightKind) = when (kind) { LightKind.CLASSIC -> 1; LightKind.SPLITTER -> 2; LightKind.COLOR -> 3; LightKind.COMBINED -> 4 }

    fun ref(kind: LightKind, d: Int, seed: Long) = MechanicalTaskRef(LightMechanism.ID, "light-${kind.tag}-D$d-$seed", seed, VERSION, d)

    private fun plan(kind: LightKind, d: Int, rnd: Random): Plan {
        val b = PlanBuilder()
        when (kind) {
            LightKind.SPLITTER -> when (d) {
                2 -> { val s = b.src(); val x = b.split(2); val r1 = b.rcv(); val r2 = b.rcv(); b.link(s, x, 1..2); b.link(x, r1, 0..1); b.link(x, r2, 1..1) }
                3 -> if (rnd.nextBoolean()) {
                    val s = b.src(); val x = b.split(3); val r = List(3) { b.rcv() }
                    b.link(s, x, 1..2); r.forEach { b.link(x, it, 0..1) }
                } else {
                    val s = b.src(); val x = b.split(2); val x2 = b.split(2); val r = List(3) { b.rcv() }
                    b.link(s, x, 1..1); b.link(x, r[0], 1..2); b.link(x, x2, 1..1); b.link(x2, r[1], 0..1); b.link(x2, r[2], 0..1)
                }
                else -> {
                    val s = b.src(); val x = b.split(2); val x2 = b.split(2); val r = List(3) { b.rcv() }
                    b.link(s, x, 1..2); b.link(x, x2, 1..1); b.link(x2, r[0], 1..1); b.link(x2, r[1], 1..2); b.link(x, r[2], 1..2)
                }
            }
            LightKind.COLOR -> when (d) {
                3 -> { val s1 = b.src(); val s2 = b.src(); val y = b.merge(2); val r = b.rcv(); b.link(s1, y, 1..1); b.link(s2, y, 1..2); b.link(y, r, 1..1) }
                4 -> {
                    val s = List(3) { b.src() }; val y1 = b.merge(2); val y2 = b.merge(2); val r = b.rcv()
                    b.link(s[0], y1, 1..1); b.link(s[1], y1, 1..1); b.link(y1, y2, 1..1); b.link(s[2], y2, 1..1); b.link(y2, r, 1..2)
                }
                else -> {
                    val s = List(4) { b.src() }; val y1 = b.merge(3); val y2 = b.merge(2); val r = b.rcv()
                    b.link(s[0], y1, 0..1); b.link(s[1], y1, 1..1); b.link(s[2], y1, 0..1); b.link(y1, y2, 1..2); b.link(s[3], y2, 1..1); b.link(y2, r, 1..1)
                }
            }
            else -> when {
                d <= 4 -> {
                    val s1 = b.src(); val s2 = b.src(); val x = b.split(2); val y = b.merge(2); val r1 = b.rcv(); val r2 = b.rcv()
                    b.link(s1, x, 1..1); b.link(x, r1, 1..1); b.link(x, y, 1..1); b.link(s2, y, 0..1); b.link(y, r2, 1..1)
                }
                rnd.nextBoolean() -> {
                    val s = List(3) { b.src() }; val x = b.split(2); val y1 = b.merge(2); val y2 = b.merge(2); val r1 = b.rcv(); val r2 = b.rcv()
                    b.link(s[0], x, 1..1); b.link(x, y1, 1..1); b.link(x, y2, 1..2); b.link(s[1], y1, 0..1); b.link(s[2], y2, 0..1); b.link(y1, r1, 1..1); b.link(y2, r2, 0..1)
                }
                else -> {
                    val s1 = b.src(); val s2 = b.src(); val x = b.split(2); val x2 = b.split(2); val y = b.merge(2); val r = List(3) { b.rcv() }
                    b.link(s1, x, 1..1); b.link(x, y, 1..1); b.link(s2, y, 0..1); b.link(y, x2, 1..1); b.link(x2, r[0], 0..1); b.link(x2, r[1], 1..1); b.link(x, r[2], 1..2)
                }
            }
        }
        return b.build()
    }

    fun generate(kind: LightKind, difficulty: Int, seed: Long): LightTask {
        require(kind != LightKind.CLASSIC) { "classic tasks come from LightGenerator" }
        val d = difficulty.coerceIn(minLevel(kind), 5)
        val rnd = Random(seed * 1_000_003L + d * 7919L + kind.ordinal * 104_729L + VERSION)
        repeat(8000) {
            val task = attempt(kind, d, seed, rnd)
            if (task != null && LightVerifier.problems(task).isEmpty() && LightVerifier.fitsDifficulty(task, d)) return task
        }
        error("light generator could not build $kind D$d seed $seed")
    }

    private class Node(val x: Int, val y: Int, val h: Int)

    private fun cutFor(out: Dir3, rnd: Random) = when {
        out.h > 0 -> GemCut.ROUND
        out.h < 0 -> listOf(GemCut.OVAL, GemCut.MARQUISE).random(rnd)
        else -> listOf(GemCut.EMERALD, GemCut.PRINCESS, GemCut.ASSCHER).random(rnd)
    }

    private fun attempt(kind: LightKind, d: Int, seed: Long, rnd: Random): LightTask? {
        val pr = profile(d)
        val plan = plan(kind, d, rnd)
        val size = pr.size
        val nodes = ArrayList<Node>()
        val heading = LightGenerator.Heading
        val dirs = (0..3).flatMap { h -> pr.slopes.map { LightGenerator.axis(h, it) } }

        // ports of every component: outward directions, assigned when the component is placed
        val inDir = plan.comps.map { arrayOfNulls<Dir3>(it.ins) }
        val outDir = plan.comps.map { arrayOfNulls<Dir3>(it.outs) }
        val nodeOf = arrayOfNulls<Node>(plan.comps.size)
        fun legOptions(from: Node, dir: Dir3) = (1..4).filter { k ->
            val x = from.x + k * dir.x; val y = from.y + k * dir.y; val h = from.h + k * dir.h
            k * dir.horizontalLength in 2..5 && x in 0 until size && y in 0 until size && h in 0 until pr.levels && nodes.none { it.x == x && it.y == y }
        }
        fun assignPorts(c: Int): Boolean {
            val used = (inDir[c].toList() + outDir[c].toList()).filterNotNull().toMutableSet()
            val at = nodeOf[c]!!
            for (arr in listOf(inDir[c], outDir[c])) for (i in arr.indices) {
                if (arr[i] != null) continue
                // only directions that still leave room for a leg from this node
                val pick = dirs.filter { it !in used && legOptions(at, it).isNotEmpty() }.randomOrNull(rnd) ?: return false
                arr[i] = pick; used.add(pick)
            }
            return true
        }
        class Chain(val gems: List<Node>, val end: Node, val legs: List<Dir3>)
        fun grow(from: Node, first: Dir3, n: Int): Chain? {
            val created = ArrayList<Node>(); val legs = ArrayList<Dir3>()
            var cur = from; var dir = first
            for (leg in 0..n) {
                if (leg > 0) {
                    val prev = legs.last()
                    val cands = (-1..1).flatMap { turn -> pr.slopes.map { LightGenerator.axis(heading.of(prev) + turn, it) } }
                        .filter { c -> !(c.h == prev.h && c.horizontalLength == prev.horizontalLength && heading.of(c) == heading.of(prev)) }
                        .filter { legOptions(cur, it).isNotEmpty() }
                    if (cands.isEmpty()) return null
                    val sloped = cands.filter { it.h != 0 }
                    dir = if (sloped.isNotEmpty() && pr.minSloped > 0 && rnd.nextInt(10) < 6) sloped.random(rnd) else cands.random(rnd)
                }
                val ks = legOptions(cur, dir)
                if (ks.isEmpty()) return null
                val k = ks.random(rnd)
                val nx = Node(cur.x + k * dir.x, cur.y + k * dir.y, cur.h + k * dir.h)
                nodes.add(nx); created.add(nx); legs.add(dir); cur = nx
            }
            return Chain(created.dropLast(1), created.last(), legs)
        }

        val root = Node(rnd.nextInt(size), rnd.nextInt(size), rnd.nextInt(pr.levels))
        nodes.add(root); nodeOf[0] = root
        if (!assignPorts(0)) return null

        // gems of the chains, in beam order, with the world directions of their entrance and exit
        val plain = ArrayList<Triple<Node, Dir3, Dir3>>()
        val todo = plan.edges.toMutableList()
        while (todo.isNotEmpty()) {
            val e = todo.firstOrNull { (nodeOf[it.a] != null) != (nodeOf[it.b] != null) } ?: return null
            todo.remove(e)
            val n = e.gems.first + rnd.nextInt(e.gems.last - e.gems.first + 1)
            if (nodeOf[e.a] != null) {
                val ch = grow(nodeOf[e.a]!!, outDir[e.a][e.aOut]!!, n) ?: return null
                inDir[e.b][e.bIn] = -ch.legs.last(); nodeOf[e.b] = ch.end
                if (!assignPorts(e.b)) return null
                ch.gems.forEachIndexed { j, g -> plain.add(Triple(g, -ch.legs[j], ch.legs[j + 1])) }
            } else {
                val ch = grow(nodeOf[e.b]!!, inDir[e.b][e.bIn]!!, n) ?: return null
                outDir[e.a][e.aOut] = -ch.legs.last(); nodeOf[e.a] = ch.end
                if (!assignPorts(e.a)) return null
                // grown against the beam: the beam leaves gem j along the reverse of the leg that led to it
                ch.gems.forEachIndexed { j, g -> plain.add(Triple(g, ch.legs[j + 1], -ch.legs[j])) }
            }
        }
        if (nodes.size != nodes.distinctBy { it.x to it.y }.size) return null

        val heights = nodes.map { it.h }.distinct().size
        if (heights < pr.minHeights) return null
        val legDirs = plain.map { it.third } + plan.comps.indices.flatMap { c -> outDir[c].filterNotNull() }
        if (legDirs.count { it.h != 0 } < pr.minSloped) return null

        // pedestals in node order; slots are node indices
        val peds = ArrayList<Pedestal>(nodes.map { Pedestal(it.x, it.y, it.h) })
        fun slot(n: Node) = nodes.indexOf(n)

        val routeCount = plain.size + plan.comps.count { it.role == Role.SPLIT || it.role == Role.MERGE }
        val solvedYaw = IntArray(routeCount) { rnd.nextInt(4) }
        val palettes = (0 until GEM_PALETTES).shuffled(rnd)
        val fixedSet = (0 until routeCount).shuffled(rnd).take(pr.fixed).toSet()
        val gems = ArrayList<LightGem>()
        for ((i, p) in plain.withIndex()) {
            val (node, worldIn, worldOut) = p
            gems.add(LightGem(i, cutFor(worldOut, rnd), palettes[i % GEM_PALETTES], i in fixedSet, slot(node), solvedYaw[i], worldIn.turned(-solvedYaw[i]), worldOut.turned(-solvedYaw[i])))
        }
        val colours = if (kind == LightKind.SPLITTER) null else {
            val k = plan.comps.count { it.role == Role.SRC }
            if (k <= 3) LightColor.primaries.shuffled(rnd).take(k) else List(k) { LightColor.primaries.random(rnd) }
        }
        val sources = ArrayList<LightSource>(); val receivers = ArrayList<LightReceiver>()
        var srcIndex = 0
        for ((c, comp) in plan.comps.withIndex()) {
            val sl = slot(nodeOf[c]!!)
            when (comp.role) {
                Role.SRC -> sources.add(LightSource(sl, outDir[c][0]!!, colours?.get(srcIndex++) ?: LightColor.WHITE))
                Role.RCV -> receivers.add(LightReceiver(sl, inDir[c][0]!!, 0))
                Role.SPLIT -> {
                    val i = gems.size; val y = solvedYaw[i]
                    val outs = outDir[c].map { it!!.turned(-y) }
                    gems.add(LightGem(i, GemCut.TRILLION, palettes[i % GEM_PALETTES], i in fixedSet, sl, y, inDir[c][0]!!.turned(-y), outs[0], GemRole.SPLITTER, emptyList(), outs.drop(1)))
                }
                Role.MERGE -> {
                    val i = gems.size; val y = solvedYaw[i]
                    val ins = inDir[c].map { it!!.turned(-y) }
                    gems.add(LightGem(i, GemCut.HEXAGON, palettes[i % GEM_PALETTES], i in fixedSet, sl, y, ins[0], outDir[c][0]!!.turned(-y), GemRole.MERGER, ins.drop(1), emptyList()))
                }
            }
        }
        val n = gems.size
        val solSlots = ArrayList<Int>(gems.map { it.startSlot }); val solYaws = ArrayList<Int>(solvedYaw.toList())
        val rocks = ArrayList<Rock>()
        val ref = ref(kind, d, seed)
        var rcv: List<LightReceiver> = receivers
        fun build(g: List<LightGem> = gems) = LightTask(ref, size, size, pr.levels, peds.toList(), rocks.toList(), sources[0], rcv[0], g.toList(), true, sources.drop(1), rcv.drop(1), kind)
        fun lit(): LightFlow = LightOptics.flow(build(), LightState(solSlots.toList(), solYaws.toList()))
        fun solvedOk(): Boolean {
            val f = lit()
            return !f.truncated && f.solved && f.gemsLit.containsAll((0 until n).toList())
        }
        // colour receivers name the colour that the solved arrangement brings
        if (kind != LightKind.SPLITTER) {
            val f0 = LightOptics.flow(LightTask(ref, size, size, pr.levels, peds, emptyList(), sources[0], receivers[0], gems, true, sources.drop(1), receivers.drop(1), kind), LightState(solSlots.toList(), solYaws.toList()))
            if (f0.truncated || f0.gemsLit.size < n) return null
            rcv = receivers.map { r -> (f0.lit[r.slot] ?: return null).let { c -> r.copy(need = c) } }
            if (kind == LightKind.COLOR && rcv.all { it.need in LightColor.primaries }) return null
        }
        if (!solvedOk()) return null

        val taken = HashSet<Pair<Int, Int>>(); nodes.forEach { taken.add(it.x to it.y) }
        fun freeCell(): Pair<Int, Int>? = (0 until size).flatMap { x -> (0 until size).map { y -> x to y } }.filter { it !in taken }.shuffled(rnd).firstOrNull()

        // decoys, spare pedestals and rocks, each kept only if the intended light still works exactly
        repeat(pr.decoys) {
            var done = false
            repeat(25) {
                if (done) return@repeat
                val c = freeCell() ?: return null
                val a = dirs.random(rnd); val bOut = dirs.random(rnd)
                if (a == bOut) return@repeat
                peds.add(Pedestal(c.first, c.second, rnd.nextInt(pr.levels)))
                val id = gems.size; val yaw = rnd.nextInt(4)
                gems.add(LightGem(id, cutFor(bOut, rnd), palettes[id % GEM_PALETTES], false, peds.size - 1, yaw, a, bOut))
                solSlots.add(peds.size - 1); solYaws.add(yaw)
                if (solvedOk()) { taken.add(c); done = true } else { peds.removeAt(peds.size - 1); gems.removeAt(gems.size - 1); solSlots.removeAt(solSlots.size - 1); solYaws.removeAt(solYaws.size - 1) }
            }
            if (!done) return null
        }
        repeat(pr.spare) {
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
            repeat(40) {
                if (done) return@repeat
                val g = nodes.drop(1).random(rnd)
                val k = 1 + rnd.nextInt(3); val hd = rnd.nextInt(4)
                val c = (g.x + heading.dx(hd) * k) to (g.y + heading.dy(hd) * k)
                if (c.first !in 0 until size || c.second !in 0 until size || c in taken) return@repeat
                rocks.add(Rock(c.first, c.second, rnd.nextInt(pr.levels)))
                if (solvedOk()) { taken.add(c); done = true } else rocks.removeAt(rocks.size - 1)
            }
            if (!done) return null
        }

        // the starting arrangement: every loose gem on a wrong pedestal where possible, and turned at random
        val startSlot = solSlots.toMutableList(); val startYaw = solYaws.toMutableList()
        val loose = gems.indices.filter { !gems[it].fixed }
        val ends = (sources.map { it.slot } + rcv.map { it.slot }).toSet()
        val reserved = HashSet<Int>(ends).also { s -> gems.filter { it.fixed }.forEach { s.add(it.startSlot) } }
        val freeSlots = peds.indices.filter { it !in reserved }
        val order = freeSlots.shuffled(rnd)
        if (order.size < loose.size) return null
        loose.forEachIndexed { k, g -> startSlot[g] = order[k] }
        if (loose.count { it < n && startSlot[it] != solSlots[it] } < pr.displaced.coerceAtMost(loose.count { it < n })) return null
        for (g in loose) startYaw[g] = rnd.nextInt(4)
        val start = gems.mapIndexed { i, g -> g.copy(startSlot = startSlot[i], startYaw = startYaw[i]) }
        val scrambled = build(start)
        if (LightOptics.isCorrect(scrambled, LightPuzzle.initialState(scrambled))) return null
        return shuffleSlots(scrambled, rnd)
    }

    /** Pedestal order carries no meaning; scramble it so indices do not reveal the network. */
    private fun shuffleSlots(t: LightTask, rnd: Random): LightTask {
        val order = t.pedestals.indices.shuffled(rnd)
        val ni = IntArray(order.size); order.forEachIndexed { n, old -> ni[old] = n }
        return LightTask(
            t.ref, t.width, t.depth, t.levels, order.map { t.pedestals[it] }, t.rocks,
            t.source.copy(slot = ni[t.source.slot]), t.receiver.copy(slot = ni[t.receiver.slot]),
            t.gems.map { it.copy(startSlot = ni[it.startSlot]) }, t.canMove,
            t.extraSources.map { it.copy(slot = ni[it.slot]) }, t.extraReceivers.map { it.copy(slot = ni[it.slot]) }, t.kind,
        )
    }

    /** Whether [task] is a well-formed, solvable task of [kind] at level [d] (the independent check of the generator). */
    fun fits(task: LightTask, d: Int): Boolean {
        if (task.kind == LightKind.CLASSIC || d < minLevel(task.kind)) return false
        val pr = profile(d)
        val sol = LightSolver.solve(task) ?: return false
        val splitters = task.gems.count { it.role == GemRole.SPLITTER }; val mergers = task.gems.count { it.role == GemRole.MERGER }
        val shape = when (task.kind) {
            LightKind.SPLITTER -> task.sources.size == 1 && task.receivers.size >= 2 && splitters >= 1
            LightKind.COLOR -> task.sources.size >= 2 && task.receivers.size >= 1 && mergers >= 1
            else -> task.sources.size >= 2 && task.receivers.size >= 2 && splitters >= 1 && mergers >= 1
        }
        val ends = (task.sources.map { it.slot } + task.receivers.map { it.slot } + sol.route.map { sol.state.slots[it] })
        val heights = ends.map { task.pedestals[it].h }.distinct().size
        return shape && heights >= pr.minHeights && task.levels == pr.levels && task.rocks.size == pr.rocks &&
            task.gems.count { it.fixed } == pr.fixed && task.gems.size - sol.route.size >= pr.decoys && task.canMove
    }
}
