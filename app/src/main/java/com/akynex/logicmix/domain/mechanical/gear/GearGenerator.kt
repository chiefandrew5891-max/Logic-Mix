package com.akynex.logicmix.domain.mechanical.gear

import com.akynex.logicmix.domain.mechanical.MechanicalGenerator
import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef
import com.akynex.logicmix.domain.mechanical.MechanicalTaskVerifier
import kotlin.random.Random

/**
 * Local deterministic generator and independent verifier of Gear Mechanism tasks.
 * It builds a solved, geometrically exact train, hands the removable gears to the inventory and adds distractors.
 */
object GearGenerator : MechanicalGenerator<GearTask>, MechanicalTaskVerifier<GearTask> {
    override val mechanicId = GearMechanism.ID
    override val generatorVersion = 2

    const val BOARD = 100.0
    private const val MAX_ATTEMPTS = 80
    private const val GAP = 0.6
    private const val EDGE_MARGIN = 1.0

    private enum class Kind { FREE, FIXED, COMPOUND, TARGET }

    private class Node(
        val x: Double, val y: Double, val piece: GearPiece, val role: AxleRole,
        val parent: Int, val inPlane: Int,
    )

    /** Tooth-count classes at module 1: very small, small, medium, large, very large (diameters of about 10 to 50 units). */
    private val CLASSES = listOf(10..12, 13..17, 18..26, 27..36, 38..48)

    /** Relative weight of each class per difficulty: the wide range is reserved for the harder levels. */
    private fun weights(d: Int): IntArray = when (d) {
        1 -> intArrayOf(1, 3, 3, 0, 0)
        2 -> intArrayOf(1, 3, 3, 1, 0)
        3 -> intArrayOf(1, 2, 2, 2, 1)
        else -> intArrayOf(2, 2, 2, 2, 2)
    }

    private fun pickZ(rnd: Random, d: Int): Int {
        val w = weights(d)
        var roll = rnd.nextInt(w.sum())
        for (i in w.indices) {
            if (roll < w[i]) return CLASSES[i].random(rnd)
            roll -= w[i]
        }
        return CLASSES[2].random(rnd)
    }

    private class Build(val rnd: Random, val bend: Double, val d: Int) {
        val nodes = ArrayList<Node>()
        val decoys = ArrayList<Pair<Double, Double>>()
    }

    private fun simple(plane: Int, z: Int) = GearPiece("tmp", listOf(GearRim(plane, z)))
    private fun compound(za: Int, zb: Int) = GearPiece("tmp", listOf(GearRim(0, za), GearRim(1, zb)))

    private fun clear(b: Build, x: Double, y: Double, piece: GearPiece, parent: Int): Boolean {
        val r = piece.reach
        if (x - r < EDGE_MARGIN || y - r < EDGE_MARGIN || x + r > BOARD - EDGE_MARGIN || y + r > BOARD - EDGE_MARGIN) return false
        b.nodes.forEachIndexed { i, n ->
            if (i == parent) return@forEachIndexed
            val d = StrictMath.hypot(n.x - x, n.y - y)
            for (ra in n.piece.rims) for (rb in piece.rims) {
                if (ra.plane == rb.plane && d < n.piece.outerRadius(ra) + piece.outerRadius(rb) + GAP) return false
            }
        }
        for ((dx, dy) in b.decoys) if (StrictMath.hypot(dx - x, dy - y) < r + 9.0) return false
        return true
    }

    /** Appends [items] as a chain after [parent], keeping the mesh exact; returns the final node index or -1. */
    private fun chain(b: Build, parentIdx: Int, inPlane: Int, items: List<Kind>, heading0: Double, zr: IntRange, bendScale: Double = 1.0): Int {
        var parent = parentIdx
        var plane = inPlane
        var heading = heading0
        for (kind in items) {
            var placed = false
            for (t in 0 until 24) {
                val bendSpan = b.bend * bendScale * (if (t < 12) 1.0 else 1.6)
                val ang = heading + (b.rnd.nextDouble() * 2 - 1) * bendSpan
                val z = pickZ(b.rnd, b.d)
                val piece = if (kind == Kind.COMPOUND) {
                    // one big and one small ring, in random order, so the two levels are clearly different
                    val big = (22..40).random(b.rnd)
                    val small = (10..16).random(b.rnd)
                    if (b.rnd.nextBoolean()) compound(big, small) else compound(small, big)
                } else simple(plane, z)
                val pn = b.nodes[parent]
                val pRim = pn.piece.rim(plane) ?: return -1
                val cRim = piece.rim(plane) ?: return -1
                val dist = pn.piece.radius(pRim) + piece.radius(cRim)
                val x = pn.x + StrictMath.cos(ang) * dist
                val y = pn.y + StrictMath.sin(ang) * dist
                if (!clear(b, x, y, piece, parent)) continue
                val role = when (kind) {
                    Kind.FREE, Kind.COMPOUND -> AxleRole.FREE
                    Kind.FIXED -> AxleRole.FIXED
                    Kind.TARGET -> AxleRole.TARGET
                }
                b.nodes += Node(x, y, piece, role, parent, plane)
                parent = b.nodes.size - 1
                heading = ang
                if (kind == Kind.COMPOUND) plane = 1
                placed = true
                break
            }
            if (!placed) return -1
        }
        return parent
    }

    private fun freeCount(b: Build) = b.nodes.count { it.role == AxleRole.FREE } + b.decoys.size

    private fun addDecoy(b: Build): Boolean {
        repeat(30) {
            val x = 10 + b.rnd.nextDouble() * 80
            val y = 10 + b.rnd.nextDouble() * 80
            val ok = b.nodes.all { n -> StrictMath.hypot(n.x - x, n.y - y) > n.piece.reach + 14.0 } &&
                b.decoys.all { StrictMath.hypot(it.first - x, it.second - y) > 18.0 }
            if (ok) { b.decoys += x to y; return true }
        }
        return false
    }

    private fun layout(d: Int, b: Build): Boolean {
        val rnd = b.rnd
        val mx = 18 + rnd.nextDouble() * 64
        val my = 18 + rnd.nextDouble() * 64
        val motorZ = pickZ(rnd, d)
        val motor = simple(0, motorZ)
        if (!clear(b, mx, my, motor, -1)) return false
        b.nodes += Node(mx, my, motor, AxleRole.MOTOR, -1, 0)
        val toCenter = StrictMath.atan2(50 - my, 50 - mx)
        val heading = toCenter + (rnd.nextDouble() * 2 - 1) * 0.5
        val interior = 8..16
        val target = 10..18
        when (d) {
            1 -> {
                val n = 1 + rnd.nextInt(2)
                if (chain(b, 0, 0, List(n) { Kind.FREE } + Kind.TARGET, heading, interior) < 0) return false
            }
            2 -> {
                val n = 2 + rnd.nextInt(3)
                if (chain(b, 0, 0, List(n) { Kind.FREE } + Kind.TARGET, heading, interior, 0.8) < 0) return false
            }
            3 -> {
                val free = 3 + rnd.nextInt(2)
                val items = ArrayList<Kind>()
                repeat(free) { items += Kind.FREE }
                if (rnd.nextBoolean()) items.add(1 + rnd.nextInt(free), Kind.FIXED)
                items += Kind.TARGET
                if (chain(b, 0, 0, items, heading, interior) < 0) return false
                if (rnd.nextInt(3) == 0) addDecoy(b)
            }
            4 -> {
                val trunk = chain(b, 0, 0, listOf(Kind.FIXED), heading, 14..18)
                if (trunk < 0) return false
                val th = StrictMath.atan2(b.nodes[trunk].y - my, b.nodes[trunk].x - mx)
                val spread = 0.6 + rnd.nextDouble() * 0.7
                val withCompound = rnd.nextInt(3) == 0
                for (side in intArrayOf(-1, 1)) {
                    val n = 2 + rnd.nextInt(2)
                    val items = if (withCompound && side == -1) listOf(Kind.FREE, Kind.COMPOUND, Kind.TARGET) else List(n) { Kind.FREE } + Kind.TARGET
                    if (chain(b, trunk, 0, items, th + side * spread, interior) < 0) return false
                }
                if (rnd.nextInt(3) == 0 && freeCount(b) < 7) addDecoy(b)
            }
            else -> {
                val trunk = chain(b, 0, 0, listOf(Kind.FIXED), heading, 14..18)
                if (trunk < 0) return false
                val th = StrictMath.atan2(b.nodes[trunk].y - my, b.nodes[trunk].x - mx)
                val three = rnd.nextInt(3) == 0
                val spread = if (three) 0.95 else 0.7
                val aSide = if (rnd.nextBoolean()) -1 else 1
                val a = ArrayList<Kind>()
                a += Kind.FREE
                a += Kind.COMPOUND
                if (rnd.nextBoolean()) a += Kind.FREE
                a += Kind.TARGET
                // plane 1 chain: compound output continues on plane 1; chain() tracks the plane itself
                if (chain(b, trunk, 0, a, th + aSide * spread, 8..14) < 0) return false
                val n = 2 + rnd.nextInt(2)
                if (chain(b, trunk, 0, List(n) { Kind.FREE } + Kind.TARGET, th - aSide * spread, 8..14) < 0) return false
                if (three) {
                    val m = 1 + rnd.nextInt(2)
                    if (chain(b, trunk, 0, List(m) { Kind.FREE } + Kind.TARGET, th, 8..14) < 0) return false
                }
                while (freeCount(b) < 5 && addDecoy(b)) Unit
            }
        }
        return true
    }

    private fun range(d: Int): Pair<IntRange, IntRange> = when (d) {
        1 -> 1..2 to 2..3
        2 -> 2..4 to 4..6
        3 -> 3..5 to 5..7
        4 -> 4..7 to 6..9
        else -> 5..9 to 7..12
    }

    private fun assemble(d: Int, seed: Long, b: Build): GearTask? {
        val rnd = b.rnd
        val (freeRange, invRange) = range(d)
        val free = freeCount(b)
        if (free !in freeRange) return null
        // Solved world: free positions hold their pieces, so targets can be read from exact kinematics.
        val axles = ArrayList<Axle>()
        val solution = ArrayList<GearPiece>()
        b.nodes.forEachIndexed { i, n ->
            when (n.role) {
                AxleRole.FREE -> { axles += Axle(i, n.x, n.y, AxleRole.FREE); solution += n.piece }
                else -> axles += Axle(i, n.x, n.y, n.role, n.piece.withId("f$i"))
            }
        }
        var next = b.nodes.size
        for ((x, y) in b.decoys) axles += Axle(next++, x, y, AxleRole.FREE)
        val solvedIds = HashMap<Int, String>()
        var k = 0
        b.nodes.forEachIndexed { i, n -> if (n.role == AxleRole.FREE) solvedIds[i] = "s${k++}" }
        val tmpInv = solution.mapIndexed { i, p -> p.withId("s$i") }
        val bare = GearTask(MechanicalTaskRef(mechanicId, "tmp", seed, generatorVersion, d), BOARD, axles, tmpInv, emptyList())
        val eval = GearPhysics.evaluate(bare, solvedIds)
        if (eval.analysis.problems.isNotEmpty() || eval.sim.jammed) return null
        if (eval.analysis.meshes.size != b.nodes.size - 1) return null

        val targets = axles.filter { it.role == AxleRole.TARGET }.map { t ->
            val w = eval.sim.omega[t.id] ?: return null
            when (d) {
                1, 2 -> TargetSpec(t.id)
                3, 4 -> TargetSpec(t.id, direction = w.sign)
                else -> TargetSpec(t.id, direction = w.sign, ratio = w.abs())
            }
        }

        // Distractors: wrong sizes, duplicates and (from D3) a twin with a different tooth module.
        val extra = ArrayList<GearPiece>()
        val want = (invRange.first.coerceAtLeast(solution.size) + rnd.nextInt(invRange.last - invRange.first + 1)).coerceAtMost(invRange.last)
        val target = want.coerceAtLeast(solution.size + (if (d == 1) 1 else 2)).coerceAtMost(invRange.last)
        val pool = solution.filter { !it.isCompound }
        if (d >= 3) {
            // Same pitch radius, different tooth module: looks right, but must never mesh.
            val big = pool.firstOrNull { it.rims[0].teeth % 5 == 0 && it.rims[0].teeth >= 15 }
            val small = pool.firstOrNull { it.rims[0].teeth % 4 == 0 && it.rims[0].teeth >= 12 }
            if (big != null) {
                extra += GearPiece("tmp", listOf(GearRim(big.rims[0].plane, big.rims[0].teeth * 4 / 5)), 1.25)
            } else if (small != null) {
                extra += GearPiece("tmp", listOf(GearRim(small.rims[0].plane, small.rims[0].teeth * 5 / 4)), 0.8)
            }
        }
        if (d >= 4) {
            val comp = solution.firstOrNull { it.isCompound }
            if (comp != null && comp.rims[0].teeth % 5 == 0 && comp.rims[0].teeth >= 15) {
                // a compound twin whose input ring has another module (the second ring keeps the default)
                extra += GearPiece("tmp", listOf(GearRim(0, comp.rims[0].teeth * 4 / 5, 1.25), comp.rims[1]))
            }
        }
        var guard = 0
        while (solution.size + extra.size < target && guard++ < 40) {
            val src = solution[rnd.nextInt(solution.size)]
            val c = when (rnd.nextInt(3)) {
                0 -> src
                else -> {
                    val z = src.rims[0].teeth
                    val step = if (rnd.nextBoolean()) 1 + rnd.nextInt(3) else (z / 4).coerceAtLeast(2)
                    val delta = step * (if (rnd.nextBoolean()) 1 else -1)
                    if (src.isCompound) src else GearPiece("tmp", listOf(GearRim(src.rims[0].plane, (z + delta).coerceIn(GearMath.MIN_TEETH, 48))))
                }
            }
            extra += c
        }
        if (solution.size + extra.size < invRange.first) return null
        val inventory = (solution + extra).shuffled(rnd).mapIndexed { i, p -> p.withId("p$i") }
        return GearTask(
            MechanicalTaskRef(mechanicId, "gear-D$d-$seed", seed, generatorVersion, d),
            BOARD, axles, inventory, targets,
        )
    }

    internal fun build(d: Int, seed: Long): GearTask? {
        for (attempt in 0 until MAX_ATTEMPTS) {
            val rnd = Random(seed * 1_000_003L + d * 7919L + attempt)
            val bend = when (d) { 1, 2 -> 0.45; 3 -> 1.1; else -> 0.9 }
            val b = Build(rnd, bend, d)
            if (!layout(d, b)) continue
            val task = assemble(d, seed, b) ?: continue
            if (problems(task).isEmpty() && fitsDifficulty(task, d)) return task
        }
        return null
    }

    override fun generate(difficulty: Int, seed: Long): GearTask {
        require(difficulty in 1..5) { "difficulty" }
        return build(difficulty, seed) ?: GearCatalog.fallback(difficulty, seed)
    }

    /** First task of consecutive seeds whose structure is not in [avoid]; used to keep fresh tasks different. */
    fun generateFresh(difficulty: Int, startSeed: Long, avoid: Set<String>): GearTask {
        var s = startSeed
        repeat(40) {
            val t = build(difficulty, s)
            if (t != null && fingerprint(t) !in avoid) return t
            s++
        }
        return generate(difficulty, startSeed)
    }

    // ---- verifier ----

    override fun problems(task: GearTask): List<String> {
        val out = ArrayList<String>()
        val roles = task.axles.groupBy { it.role }
        if ((roles[AxleRole.MOTOR]?.size ?: 0) != 1) out += "needs exactly one motor"
        if (task.targets.isEmpty()) out += "no targets"
        if (task.targets.any { t -> task.axles.none { it.id == t.axleId && it.role == AxleRole.TARGET } }) out += "target spec without target axle"
        if (task.axles.map { it.id }.toSet().size != task.axles.size) out += "duplicate axle ids"
        if (task.inventory.map { it.id }.toSet().size != task.inventory.size) out += "duplicate piece ids"
        if (task.axles.any { it.role != AxleRole.FREE && it.fixed == null }) out += "fixed axle without piece"
        if (out.isNotEmpty()) return out
        val fixedOnly = GearPhysics.piecesOn(task, emptyMap())
        val base = GearPhysics.analyze(task, fixedOnly)
        if (base.problems.isNotEmpty()) out += "base geometry invalid: " + base.problems.first().kind
        if (task.targets.any { t -> GearPhysics.evaluate(task, emptyMap()).sim.omega.containsKey(t.axleId) }) out += "already solved without placing anything"
        if (out.isEmpty() && !hasSolution(task)) out += "no solution"
        return out
    }

    override fun hasSolution(task: GearTask): Boolean = GearSolver.solve(task, limit = 1).isNotEmpty()

    override fun fitsDifficulty(task: GearTask, difficulty: Int): Boolean {
        val (freeRange, invRange) = range(difficulty)
        val free = task.freeAxles.size
        if (free !in freeRange || task.inventory.size !in invRange) return false
        val targetsOk = when (difficulty) {
            1, 2, 3 -> task.targets.size == 1
            4 -> task.targets.size == 2
            else -> task.targets.size in 2..3
        }
        if (!targetsOk) return false
        val reqOk = when (difficulty) {
            1, 2 -> task.targets.all { it.direction == null && it.ratio == null }
            3, 4 -> task.targets.all { it.direction != null && it.ratio == null }
            else -> task.targets.all { it.direction != null && it.ratio != null }
        }
        if (!reqOk) return false
        if (difficulty == 5 && task.inventory.none { it.isCompound }) return false
        if (difficulty == 3 && task.inventory.none { it.module != GearMath.MODULE }) return true
        return true
    }

    /** Structure key: topology, tooth counts, inventory and requirements; coordinates are deliberately left out. */
    override fun fingerprint(task: GearTask): String {
        val axles = task.axles.joinToString("|") { a ->
            "${a.role.name[0]}${a.fixed?.rims?.joinToString("+") { "${it.plane}:${it.teeth}" } ?: ""}"
        }
        val inv = task.inventory.map { p -> p.rims.joinToString("+") { "${it.plane}:${it.teeth}" + (it.module?.let { m -> "m$m" } ?: "") } + "@" + p.module }.sorted().joinToString(",")
        val tg = task.targets.joinToString(",") { "${it.direction}/${it.ratio}" }
        return "D${task.ref.difficulty}#$axles#$inv#$tg"
    }
}
