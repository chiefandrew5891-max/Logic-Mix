package com.akynex.logicmix.domain.visual.x

import kotlin.random.Random

/**
 * Cube folding by rolling. The net lies in the plane y = 0 seen from above (+y toward the viewer): column -> +x, row -> +z, so "up" on
 * the paper is -z. The cube sits under the paper and touches the current cell with its +y face; printed symbols face outward.
 * Rolling to the east/west/north/south neighbour turns the cube by a quarter turn, so the face that ends under the next cell is
 * determined purely by integer rotations. A hexomino folds into a cube iff the six cells get six different faces and every shared
 * edge is consistent (this also rejects nets containing a 2x2 block).
 */
object CubeNets {
    /** Net directions in a fixed order: east, west, north, south (as column/row steps). */
    val DIRS = listOf(P2(1, 0), P2(-1, 0), P2(0, -1), P2(0, 1))

    /** Rolling the cube one cell in direction [dir] (0=E, 1=W, 2=N, 3=S). */
    fun roll(dir: Int): Rot = when (dir) { 0 -> Rot.Z90; 1 -> Rot.Z90.inverse(); 2 -> Rot.X90; else -> Rot.X90.inverse() }

    /** World direction of the top of a symbol with [rot] clockwise quarter turns on the paper (0 = up = -z). */
    val SYMBOL_UP = listOf(-V3.EZ, V3.EX, V3.EZ, -V3.EX)

    class Step(val cell: P2, val parent: P2, val dir: Int)

    /** [orient] maps each cell to the cube orientation while the cube rests on it; [normal]/[up] are in the cube-fixed frame. */
    class Folded(val steps: List<Step>, val orient: Map<P2, Rot>) {
        fun normal(c: P2) = orient.getValue(c).inverse().apply(V3.EY)
        fun up(c: P2, rot: Int) = orient.getValue(c).inverse().apply(SYMBOL_UP[rot and 3])
    }

    /** Null when the shape is not a net of a cube (wrong size, disconnected, overlapping faces or inconsistent edges). */
    fun fold(cells: Set<P2>, base: P2): Folded? {
        if (cells.size != 6 || base !in cells) return null
        val orient = LinkedHashMap<P2, Rot>().apply { put(base, Rot.IDENTITY) }
        val steps = mutableListOf<Step>()
        val q = ArrayDeque(listOf(base))
        while (q.isNotEmpty()) {
            val c = q.removeFirst()
            for (d in DIRS.indices) {
                val n = P2(c.x + DIRS[d].x, c.y + DIRS[d].y)
                if (n in cells && n !in orient) { orient[n] = orient.getValue(c).then(roll(d)); steps += Step(n, c, d); q.addLast(n) }
            }
        }
        if (orient.size != 6) return null
        val f = Folded(steps, orient)
        if (cells.map { f.normal(it) }.toSet().size != 6) return null
        for (c in cells) for (d in DIRS.indices) {
            val n = P2(c.x + DIRS[d].x, c.y + DIRS[d].y)
            if (n in cells && orient.getValue(n) != orient.getValue(c).then(roll(d))) return null
        }
        return f
    }

    fun folds(cells: Set<P2>): Boolean {
        val base = cells.minWithOrNull(compareBy({ it.y }, { it.x })) ?: return false
        return fold(cells, base) != null
    }

    private fun dihedral(s: Set<P2>) = (0..3).flatMap { k -> listOf(Shadows.rot(s, k), Shadows.rot(Shadows.mirror(s), k)) }
    fun canon(s: Set<P2>) = dihedral(s).minOf { Shadows.key(it) }

    /** All 35 free hexominoes, one representative each, in a fixed order. */
    val hexominoes: List<Set<P2>> by lazy {
        var level = mapOf(canon(setOf(P2(0, 0))) to setOf(P2(0, 0)))
        repeat(5) {
            val next = java.util.TreeMap<String, Set<P2>>()
            for (s in level.values) for (c in s) for (d in DIRS) {
                val n = P2(c.x + d.x, c.y + d.y)
                if (n !in s) (Shadows.normalize(s + n)).let { next.putIfAbsent(canon(it), it) }
            }
            level = next
        }
        level.toSortedMap().values.toList()
    }

    /** The 11 nets of the cube (as free shapes) and the 24 shapes that are not. */
    val validNets: List<Set<P2>> by lazy { hexominoes.filter { folds(it) } }
    val invalidNets: List<Set<P2>> by lazy { hexominoes.filter { !folds(it) } }

    fun hasBlock(s: Set<P2>) = s.any { c -> P2(c.x + 1, c.y) in s && P2(c.x, c.y + 1) in s && P2(c.x + 1, c.y + 1) in s }

    fun longestLine(s: Set<P2>): Int {
        var best = 0
        for (c in s) for ((dx, dy) in listOf(1 to 0, 0 to 1)) {
            if (P2(c.x - dx, c.y - dy) in s) continue
            var n = 0
            while (P2(c.x + dx * n, c.y + dy * n) in s) n++
            best = maxOf(best, n)
        }
        return best
    }
}

/** One step of the folding animation (data only): [cell] turns about the hinge it shares with [parent]. */
class FoldStep(val cell: P2, val parent: P2, val hingeAxis: Int, val angleDeg: Int, val finalNormal: V3, val finalUp: V3)

enum class CubeKind { FOLD_VIEW, OPPOSITE, NET_CHECK }

/** Glyph ids: 0..5 look the same in every direction (colours), 6..13 are asymmetric and have an orientation. */
object Glyphs {
    const val FREE = 6
    const val TOTAL = 14
    fun oriented(g: Int) = g >= FREE
}

/** One visible face of a cube picture: glyph and the direction of its top (index into [V3.AXES]; 0 for orientation-free glyphs). */
data class FaceView(val glyph: Int, val up: Int) { fun enc() = "$glyph.$up" }

/**
 * FOLD_VIEW: the net with [marks] (glyph, symbol rotation per cell) is folded; [views] are cube pictures showing the top (+y),
 * front (+z) and right (+x) faces; the correct one is possible for some pose of the folded cube (or, with [invert], the only impossible one).
 * OPPOSITE: which glyph lies opposite the face at [askCell]; [glyphOptions] are the candidates.
 * NET_CHECK: [nets] are hexomino shapes; the correct one is the only net that folds (or, with [invert], the only one that does not).
 */
class CubeFoldPuzzle(
    override val id: String, override val difficulty: Int, override val genVersion: Int,
    val kind: CubeKind, override val correct: Int, val invert: Boolean = false,
    val net: Set<P2> = emptySet(), val base: P2 = P2(0, 0), val marks: Map<P2, Pair<Int, Int>> = emptyMap(), val askCell: P2 = P2(0, 0),
    val views: List<List<FaceView>> = emptyList(), val glyphOptions: List<Int> = emptyList(), val nets: List<Set<P2>> = emptyList(),
) : ChoicePuzzle {
    override val mechanic get() = VxMechanic.CUBE_FOLDING
    override val optionCount get() = maxOf(views.size, glyphOptions.size, nets.size)
    override val signature get() = listOf(
        kind, correct, invert, Shadows.key(net), "${base.x},${base.y}", marks.entries.sortedWith(compareBy({ it.key.y }, { it.key.x })).joinToString(";") { "${it.key.x},${it.key.y}=${it.value.first}.${it.value.second}" },
        "${askCell.x},${askCell.y}", views.joinToString("/") { v -> v.joinToString("+") { it.enc() } }, glyphOptions.joinToString("/"), nets.joinToString("/") { Shadows.key(it) },
    ).joinToString("|")

    fun folded() = CubeNets.fold(net, base)

    /** Data for the future explanatory animation: BFS fold order, hinge axis (0 = x, 2 = z), angle, and each face's final pose. */
    fun foldPlan(): List<FoldStep> {
        val f = folded() ?: return emptyList()
        return f.steps.map { s ->
            val (axis, angle) = when (s.dir) { 0 -> 2 to -90; 1 -> 2 to 90; 2 -> 0 to -90; else -> 0 to 90 }
            FoldStep(s.cell, s.parent, axis, angle, f.normal(s.cell), f.up(s.cell, marks[s.cell]?.second ?: 0))
        }
    }
}

object CubeFoldRules : ChoiceRules<CubeFoldPuzzle>() {
    private val POS = listOf(V3.EY, V3.EZ, V3.EX)

    /** glyph + fixed up per fixed normal of the folded cube. */
    fun faces(p: CubeFoldPuzzle): Map<V3, Pair<Int, V3>> {
        val f = p.folded() ?: return emptyMap()
        return p.net.associate { c -> val (g, r) = p.marks.getValue(c); f.normal(c) to (g to f.up(c, r)) }
    }

    /** The picture seen at (top, front, right) when the cube is posed by [r]. */
    fun view(faces: Map<V3, Pair<Int, V3>>, r: Rot): List<FaceView> = POS.map { n ->
        val (g, u) = faces.getValue(r.inverse().apply(n))
        FaceView(g, if (Glyphs.oriented(g)) V3.AXES.indexOf(r.apply(u)) else 0)
    }

    fun possible(faces: Map<V3, Pair<Int, V3>>, v: List<FaceView>) = Rot.ALL.any { view(faces, it) == v }

    fun truthful(p: CubeFoldPuzzle): List<Int> = (0 until p.optionCount).filter { i ->
        when (p.kind) {
            CubeKind.FOLD_VIEW -> possible(faces(p), p.views[i]) != p.invert
            CubeKind.OPPOSITE -> {
                val f = p.folded()
                val opp = f?.let { fo -> p.net.first { c -> fo.normal(c) == -fo.normal(p.askCell) } }
                opp != null && p.marks[opp]?.first == p.glyphOptions[i]
            }
            CubeKind.NET_CHECK -> CubeNets.folds(p.nets[i]) != p.invert
        }
    }

    override fun specific(p: CubeFoldPuzzle, s: ChoiceState, level: Int): VxHint? = when (p.kind) {
        CubeKind.FOLD_VIEW -> when (level) {
            1 -> {
                val f = p.folded()!!
                // items = [x1, y1, x2, y2]: two cells that are neighbours on the cube though not on the paper
                val pairs = p.net.toList().let { l -> l.flatMap { a -> l.filter { b -> (b.y > a.y || (b.y == a.y && b.x > a.x)) && f.normal(a).dot(f.normal(b)) == 0 && Math.abs(a.x - b.x) + Math.abs(a.y - b.y) > 1 }.map { a to it } } }
                pairs.firstOrNull()?.let { VxHint(1, "cube.hint.adjacent", listOf(it.first.x, it.first.y, it.second.x, it.second.y)) }
            }
            else -> {
                val f = p.folded()!!
                val oriented = p.net.filter { Glyphs.oriented(p.marks.getValue(it).first) && it != p.base }.minWithOrNull(compareBy({ it.y }, { it.x }))
                if (oriented != null) {
                    val st = f.steps.first { it.cell == oriented }
                    // items = [cell x, y]; params = [symbol rotation on the paper, direction of the fold edge (0=E,1=W,2=N,3=S)]
                    VxHint(2, "cube.hint.orientation", listOf(oriented.x, oriented.y), listOf(p.marks.getValue(oriented).second, st.dir))
                } else p.foldPlan().firstOrNull()?.let { VxHint(2, "cube.hint.fold", listOf(it.cell.x, it.cell.y, it.parent.x, it.parent.y), listOf(it.hingeAxis, it.angleDeg)) }
            }
        }
        CubeKind.OPPOSITE -> {
            val f = p.folded()!!
            when (level) {
                // items = [ask x, y, neighbour x, y]: a face that touches the asked one on the cube (so it is not opposite)
                1 -> p.net.filter { it != p.askCell && f.normal(it).dot(f.normal(p.askCell)) == 0 }.minWithOrNull(compareBy({ it.y }, { it.x }))
                    ?.let { VxHint(1, "cube.hint.adjacent", listOf(p.askCell.x, p.askCell.y, it.x, it.y)) }
                // items = [x1, y1, x2, y2]: two cells with one cell between them in a straight line are opposite (not involving the asked face)
                else -> p.net.flatMap { a -> listOf(P2(a.x + 2, a.y), P2(a.x, a.y + 2)).filter { b -> b in p.net && P2((a.x + b.x) / 2, (a.y + b.y) / 2) in p.net && a != p.askCell && b != p.askCell }.map { a to it } }
                    .firstOrNull()?.let { VxHint(2, "cube.hint.strip", listOf(it.first.x, it.first.y, it.second.x, it.second.y)) }
            }
        }
        CubeKind.NET_CHECK -> when (level) {
            // items = [option index]: a 2x2 block of squares can never wrap around a cube corner
            1 -> p.nets.indexOfFirst { CubeNets.hasBlock(it) }.takeIf { it >= 0 }?.let { VxHint(1, "cube.hint.block", listOf(it)) }
            // items = [option index]; params = [length of its longest straight strip]: more than four squares in a line cannot wrap around
            else -> p.nets.indexOfFirst { CubeNets.longestLine(it) >= 5 }.takeIf { it >= 0 }?.let { VxHint(2, "cube.hint.strip", listOf(it), listOf(CubeNets.longestLine(p.nets[it]))) }
        }
    }
}

object CubeFoldMechanic : VxMechanicDef<CubeFoldPuzzle, ChoiceState, Int>(VxMechanic.CUBE_FOLDING, CubeFoldRules) {
    override fun problems(p: CubeFoldPuzzle): List<String> {
        val out = mutableListOf<String>()
        if (p.optionCount != 4) out += "option count ${p.optionCount}"
        if (p.kind != CubeKind.NET_CHECK) {
            val f = p.folded()
            if (f == null) return out + "net does not fold"
            val glyphs = p.net.map { p.marks[it]?.first }
            if (glyphs.any { it == null } || glyphs.toSet().size != 6) out += "faces need six distinct glyphs"
            if (p.net.any { c -> p.marks.getValue(c).let { (g, r) -> r !in 0..3 || (!Glyphs.oriented(g) && r != 0) } }) out += "bad symbol rotation"
        }
        when (p.kind) {
            CubeKind.FOLD_VIEW -> if (p.views.map { v -> v.joinToString("+") { it.enc() } }.toSet().size != p.views.size) out += "identical pictures"
            CubeKind.OPPOSITE -> if (p.glyphOptions.toSet().size != p.glyphOptions.size || p.askCell !in p.net) out += "bad opposite options"
            CubeKind.NET_CHECK -> if (p.nets.map { CubeNets.canon(it) }.toSet().size != p.nets.size || p.nets.any { it.size != 6 || !Shadows.connected(it) }) out += "equivalent or broken nets"
        }
        if (CubeFoldRules.truthful(p) != listOf(p.correct)) out += "answer is not unique or not the stored one: ${CubeFoldRules.truthful(p)}"
        return out
    }

    private val plan = mapOf(
        1 to listOf("FV", "NC", "OP"), 2 to listOf("OP", "FV", "NC"), 3 to listOf("FV", "OP", "NI"),
        4 to listOf("FV", "NI", "FV"), 5 to listOf("FI", "FI", "FV"),
    )

    private fun variant(net: Set<P2>, rnd: Random): Set<P2> = Shadows.rot(if (rnd.nextBoolean()) Shadows.mirror(net) else net, rnd.nextInt(4))

    override fun generateOnce(d: Int, rnd: Random, id: String, genVersion: Int): GenOut<CubeFoldPuzzle> {
        val n = VxMechanic.parseId(id)?.second ?: return GenOut.reject("bad id")
        return when (val code = plan.getValue(d)[(n - 1) % 3]) {
            "NC", "NI" -> netCheck(d, rnd, id, genVersion, invert = code == "NI")
            else -> foldedPuzzle(d, rnd, id, genVersion, code, n)
        }
    }

    private fun netCheck(d: Int, rnd: Random, id: String, v: Int, invert: Boolean): GenOut<CubeFoldPuzzle> {
        val odd = if (invert) CubeNets.invalidNets else CubeNets.validNets
        val rest = if (invert) CubeNets.validNets else CubeNets.invalidNets
        val one = odd[rnd.nextInt(odd.size)]
        val others = rest.shuffled(rnd).take(3)
        val opts = (others + listOf(one)).map { variant(it, rnd) }.shuffled(rnd)
        val ci = opts.indexOfFirst { CubeNets.canon(it) == CubeNets.canon(one) }
        return GenOut.ok(CubeFoldPuzzle(id, d, v, CubeKind.NET_CHECK, ci, invert, nets = opts))
    }

    private fun glyphsFor(d: Int, rnd: Random): List<Int> {
        val free = (0 until Glyphs.FREE).shuffled(rnd)
        val ori = (Glyphs.FREE until Glyphs.TOTAL).shuffled(rnd)
        return when (d) { 1 -> free; 2 -> free.take(3) + ori.take(3); else -> ori.take(6) }.shuffled(rnd)
    }

    private fun foldedPuzzle(d: Int, rnd: Random, id: String, v: Int, code: String, n: Int): GenOut<CubeFoldPuzzle> {
        val net = variant(CubeNets.validNets[rnd.nextInt(CubeNets.validNets.size)], rnd)
        val cells = net.sortedWith(compareBy({ it.y }, { it.x }))
        val gl = glyphsFor(d, rnd)
        val marks = cells.indices.associate { cells[it] to (gl[it] to if (Glyphs.oriented(gl[it])) rnd.nextInt(4) else 0) }
        val base = cells[rnd.nextInt(6)]
        val proto = CubeFoldPuzzle(id, d, v, CubeKind.OPPOSITE, 0, net = net, base = base, marks = marks)
        val f = proto.folded() ?: return GenOut.reject("net does not fold")
        if (code == "OP") {
            val ask = cells[rnd.nextInt(6)]
            val opp = cells.first { f.normal(it) == -f.normal(ask) }
            val wrong = cells.filter { it != ask && it != opp }.map { marks.getValue(it).first }.shuffled(rnd).take(3)
            val opts = (wrong + listOf(marks.getValue(opp).first)).shuffled(rnd)
            return GenOut.ok(CubeFoldPuzzle(id, d, v, CubeKind.OPPOSITE, opts.indexOf(marks.getValue(opp).first), false, net, base, marks, ask, glyphOptions = opts))
        }
        return foldView(d, rnd, id, v, net, base, marks, invert = code == "FI", proto)
    }

    private fun foldView(d: Int, rnd: Random, id: String, v: Int, net: Set<P2>, base: P2, marks: Map<P2, Pair<Int, Int>>, invert: Boolean, proto: CubeFoldPuzzle): GenOut<CubeFoldPuzzle> {
        val faces = CubeFoldRules.faces(proto)
        val poses = Rot.ALL.shuffled(rnd)
        val possible = poses.map { CubeFoldRules.view(faces, it) }.distinctBy { v3 -> v3.joinToString("+") { it.enc() } }
        val truth = possible[0]
        val bad = mutableListOf<List<FaceView>>()
        fun add(c: List<FaceView>) { if (!CubeFoldRules.possible(faces, c)) bad += c }
        val oriented = truth.indices.filter { Glyphs.oriented(truth[it].glyph) }
        for (i in oriented) for (up in 0 until 6) {
            val n = CubeFoldRulesPos(i)
            if (V3.AXES[up].dot(n) == 0 && up != truth[i].up) add(truth.toMutableList().also { it[i] = FaceView(truth[i].glyph, up) })
        }
        for ((a, b) in listOf(0 to 1, 0 to 2, 1 to 2)) add(truth.toMutableList().also { it[a] = FaceView(truth[b].glyph, truth[b].up); it[b] = FaceView(truth[a].glyph, truth[a].up) })
        val allGlyphs = marks.values.map { it.first }
        for (i in 0..2) for (g in allGlyphs) if (g != truth[i].glyph) add(truth.toMutableList().also { it[i] = FaceView(g, if (Glyphs.oriented(g)) truth[i].up else 0) })
        // easy levels use the cruder swaps/replacements; hard levels prefer one twisted symbol
        val badPool = bad.distinctBy { b -> b.joinToString("+") { it.enc() } }.let { l -> if (d >= 4) l.sortedBy { rnd.nextInt() }.sortedByDescending { b -> b.count { f -> truth.contains(f) } } else l.shuffled(rnd) }
        val opts: List<List<FaceView>>
        val ci: Int
        if (!invert) {
            if (badPool.size < 3) return GenOut.reject("too few impossible pictures")
            opts = (badPool.take(3) + listOf(truth)).shuffled(rnd); ci = opts.indexOf(truth)
        } else {
            if (possible.size < 3 || badPool.isEmpty()) return GenOut.reject("too few pictures for the inverted question")
            val odd = badPool.first()
            opts = (possible.take(3) + listOf(odd)).shuffled(rnd); ci = opts.indexOf(odd)
        }
        return GenOut.ok(CubeFoldPuzzle(id, d, v, CubeKind.FOLD_VIEW, ci, invert, net, base, marks, views = opts))
    }

    /** Normal direction of picture position [i] (0 top, 1 front, 2 right). */
    private fun CubeFoldRulesPos(i: Int) = listOf(V3.EY, V3.EZ, V3.EX)[i]
}
