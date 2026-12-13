package com.akynex.logicmix.domain.visual.odd

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.round

/** Hint/explanation categories. */
const val CAT_CONTOUR = 0
const val CAT_COUNT = 1
const val CAT_SYMMETRY = 2
const val CAT_POSITION = 3
const val CAT_COLOR = 4
const val CAT_LINKS = 5

/**
 * One measurable property. [values] returns one comparable value per figure; the value is computed from the figure's geometry (not stored).
 * A feature *isolates* figure j when the other three share a value that j does not: that is exactly "j is the odd one" under that feature.
 */
class OddFeature(val id: String, val cat: Int, val values: (List<OdFig>) -> List<Any>) {
    fun isolates(figs: List<OdFig>): Int {
        val v = values(figs)
        for (j in v.indices) {
            val rest = v.filterIndexed { i, _ -> i != j }
            if (rest.all { it == rest[0] } && v[j] != rest[0]) return j
        }
        return -1
    }
}

object OddFeatures {
    private fun per(id: String, cat: Int, f: (OdFig) -> Any) = OddFeature(id, cat) { l -> l.map(f) }

    private fun main(f: OdFig) = f.parts.filter { it.role == ROLE_MAIN && it.color != C_HOLE }
    private fun mainPoly(f: OdFig) = main(f).firstOrNull { it.k == K.POLY }

    fun corners(p: OdPart): Int {
        val n = p.pts.size
        var c = 0
        for (i in 0 until n) {
            val a = p.pts[(i + n - 1) % n]; val b = p.pts[i]; val d = p.pts[(i + 1) % n]
            val cr = OddGeo.cross(a, b, d) / (OddGeo.dist(a, b) * OddGeo.dist(b, d) + 1e-12)
            if (abs(cr) > 0.05) c++
        }
        return c
    }

    private fun cornersOf(f: OdFig, role: Int) = f.parts.filter { it.role == role && it.k == K.POLY && it.color != C_HOLE }.sumOf { corners(it) }

    private fun isPrime(n: Int) = n >= 2 && (2..n / 2).none { n % it == 0 }

    private fun marks(f: OdFig) = f.parts.filter { it.role == ROLE_MARK }.sortedBy { OddGeo.norm(OddGeo.angleOf(centreOf(it))) }

    private fun centreOf(p: OdPart): Pt = if (p.pts.size == 1) p.pts[0] else Pt(p.pts.sumOf { it.x } / p.pts.size, p.pts.sumOf { it.y } / p.pts.size)

    private fun markTag(p: OdPart) = "${p.k}${if (p.k == K.POLY) p.pts.size else 0}${p.color}"

    private fun canon(seq: List<String>, mirror: Boolean): String {
        fun best(s: List<String>) = s.indices.minOfOrNull { i -> (s.drop(i) + s.take(i)).joinToString(",") } ?: ""
        val a = best(seq)
        return if (mirror) minOf(a, best(seq.reversed())) else a
    }

    private fun relabel(seq: List<Int>): List<Int> { val m = HashMap<Int, Int>(); return seq.map { m.getOrPut(it) { m.size } } }

    private fun pattern(seq: List<Int>, mirror: Boolean): String {
        fun best(s: List<Int>) = s.indices.minOfOrNull { i -> relabel(s.drop(i) + s.take(i)).joinToString(",") } ?: ""
        val a = best(seq)
        return if (mirror) minOf(a, best(seq.reversed())) else a
    }

    private class G(val nodes: List<Pt>, val edges: List<Pair<Int, Int>>)

    private fun graph(f: OdFig): G {
        val nodes = f.parts.filter { it.role == ROLE_STRUCT && it.k == K.DOT }.map { it.pts[0] }
        fun idx(p: Pt) = nodes.indices.minByOrNull { OddGeo.dist(nodes[it], p) } ?: -1
        val edges = f.parts.filter { it.role == ROLE_STRUCT && it.k == K.SEG }.map { idx(it.pts[0]) to idx(it.pts[1]) }
        return G(nodes, edges)
    }

    private fun components(g: G): Int {
        val par = IntArray(g.nodes.size) { it }
        fun find(x: Int): Int { var a = x; while (par[a] != a) a = par[a]; return a }
        for ((a, b) in g.edges) par[find(a)] = find(b)
        return g.nodes.indices.map(::find).toSet().size
    }

    fun crossings(f: OdFig): Int {
        val g = graph(f)
        var x = 0
        for (i in g.edges.indices) for (j in i + 1 until g.edges.size) {
            val (a, b) = g.edges[i]; val (c, d) = g.edges[j]
            if (a == c || a == d || b == c || b == d) continue
            if (OddGeo.segCross(g.nodes[a], g.nodes[b], g.nodes[c], g.nodes[d])) x++
        }
        return x
    }

    fun components(f: OdFig): Int = components(graph(f))

    fun cyclomatic(f: OdFig): Int { val g = graph(f); return g.edges.size - g.nodes.size + components(g) }

    fun regions(f: OdFig): Int = cyclomatic(f) + crossings(f)

    /** Colour of the bead the central arrow points at equals the colour of the central disc (null when the figure has no such arrow). */
    private fun arrowMatches(f: OdFig): Any {
        val arrow = f.parts.firstOrNull { it.k == K.ARROW } ?: return "-"
        val disc = f.parts.firstOrNull { it.k == K.DOT && it.role == ROLE_INNER } ?: return "-"
        val dir = OddGeo.angleOf(Pt(arrow.pts[1].x - arrow.pts[0].x, arrow.pts[1].y - arrow.pts[0].y))
        val bead = marks(f).minByOrNull { val d = OddGeo.norm(OddGeo.angleOf(centreOf(it)) - dir); minOf(d, 2 * Math.PI - d) } ?: return "-"
        return f.resolve(bead.color) == f.resolve(disc.color)
    }

    private fun parallelPairs(p: OdPart): Int {
        val n = p.pts.size; var c = 0
        for (i in 0 until n) for (j in i + 1 until n) {
            val a = Pt(p.pts[(i + 1) % n].x - p.pts[i].x, p.pts[(i + 1) % n].y - p.pts[i].y)
            val b = Pt(p.pts[(j + 1) % n].x - p.pts[j].x, p.pts[(j + 1) % n].y - p.pts[j].y)
            if (abs(a.x * b.y - a.y * b.x) < 0.02 * hypot(a.x, a.y) * hypot(b.x, b.y)) c++
        }
        return c
    }

    val all: List<OddFeature> = listOf(
        per("curved", CAT_CONTOUR) { f -> main(f).any { it.k == K.BLOB || it.k == K.ELLIPSE } },
        per("corners", CAT_CONTOUR) { f -> cornersOf(f, ROLE_MAIN) },
        per("convex", CAT_CONTOUR) { f -> main(f).all { p -> OddGeo.outline(p)?.let { OddGeo.isConvex(it, 1e-7) } ?: true } },
        per("parallel", CAT_CONTOUR) { f -> mainPoly(f)?.let { parallelPairs(it) } ?: -1 },
        per("equilateral", CAT_CONTOUR) { f ->
            val p = mainPoly(f)
            if (p == null) false else {
                val l = p.pts.indices.map { OddGeo.dist(p.pts[it], p.pts[(it + 1) % p.pts.size]) }
                val m = l.average(); l.all { abs(it - m) < 0.03 * m }
            }
        },
        per("holes", CAT_CONTOUR) { f -> f.parts.count { it.color == C_HOLE } },
        per("cornersEven", CAT_COUNT) { f -> cornersOf(f, ROLE_MAIN) % 2 == 0 },
        per("cornersPrime", CAT_COUNT) { f -> isPrime(cornersOf(f, ROLE_MAIN)) },
        per("cornersMult3", CAT_COUNT) { f -> cornersOf(f, ROLE_MAIN) % 3 == 0 },
        per("mainCount", CAT_COUNT) { f -> main(f).size },
        per("mainEven", CAT_COUNT) { f -> main(f).size % 2 == 0 },
        per("marks", CAT_COUNT) { f -> f.parts.count { it.role == ROLE_MARK } },
        per("marksEven", CAT_COUNT) { f -> f.parts.count { it.role == ROLE_MARK } % 2 == 0 },
        per("innerCount", CAT_COUNT) { f -> f.parts.count { it.role == ROLE_INNER && it.k != K.ARROW } },
        per("hasParallel", CAT_CONTOUR) { f -> mainPoly(f)?.let { p -> parallelPairs(p) > 0 } ?: false },
        per("innerEqMain", CAT_COUNT) { f -> f.parts.count { it.role == ROLE_INNER && it.k != K.ARROW } == main(f).size },
        per("nestDelta", CAT_COUNT) { f -> cornersOf(f, ROLE_INNER) - cornersOf(f, ROLE_MAIN) },
        per("axes", CAT_SYMMETRY) { f -> OddSig.axes(OddSig.of(f)) },
        per("mirrorSym", CAT_SYMMETRY) { f -> OddSig.axes(OddSig.of(f)) > 0 },
        per("rot", CAT_SYMMETRY) { f -> OddSig.rotOrder(OddSig.of(f)) },
        per("central", CAT_SYMMETRY) { f -> OddSig.rotOrder(OddSig.of(f)).let { it == OddSig.CIRCLE || it % 2 == 0 } },
        OddFeature("congruent", CAT_POSITION) { l -> classes(l, false) },
        OddFeature("congruentMirror", CAT_POSITION) { l -> classes(l, true) },
        per("ringOrder", CAT_POSITION) { f -> canon(marks(f).map(::markTag), false) },
        per("ringOrderMirror", CAT_POSITION) { f -> canon(marks(f).map(::markTag), true) },
        per("oppositeEqual", CAT_COLOR) { f -> val m = marks(f); m.size % 2 == 0 && (0 until m.size / 2).all { f.resolve(m[it].color) == f.resolve(m[it + m.size / 2].color) } },
        per("ringColours", CAT_COLOR) { f -> canon(marks(f).map { f.resolve(it.color).toString() }, false) },
        per("ringPattern", CAT_COLOR) { f -> pattern(marks(f).map { f.resolve(it.color) }, false) },
        per("ringPatternMirror", CAT_COLOR) { f -> pattern(marks(f).map { f.resolve(it.color) }, true) },
        per("arrowMatches", CAT_COLOR) { f -> arrowMatches(f) },
        per("colours", CAT_COLOR) { f -> f.parts.filter { it.role != ROLE_DECOR && it.color != C_HOLE }.map { f.resolve(it.color) }.toSet().size },
        per("mainColour", CAT_COLOR) { f -> f.parts.firstOrNull { it.role == ROLE_MAIN }?.let { f.resolve(it.color) } ?: -1 },
        per("components", CAT_LINKS) { f -> components(graph(f)) },
        per("cycles", CAT_LINKS) { f -> cyclomatic(f) },
        per("hasLoop", CAT_LINKS) { f -> cyclomatic(f) > 0 },
        per("crossings", CAT_LINKS) { f -> crossings(f) },
        per("regions", CAT_LINKS) { f -> regions(f) },
        per("edges", CAT_LINKS) { f -> graph(f).edges.size },
        per("leaves", CAT_LINKS) { f -> val g = graph(f); g.nodes.indices.count { n -> g.edges.count { it.first == n || it.second == n } == 1 } },
        per("maxDegree", CAT_LINKS) { f -> val g = graph(f); g.nodes.indices.maxOfOrNull { n -> g.edges.count { it.first == n || it.second == n } } ?: 0 },
        per("degrees", CAT_LINKS) { f -> val g = graph(f); g.nodes.indices.map { n -> g.edges.count { it.first == n || it.second == n } }.sorted().joinToString(",") },
        // Decor: properties a solver might (wrongly) latch onto. They must never single out a figure.
        per("size", CAT_CONTOUR) { f -> f.sizePct / 5 },
        per("turn", CAT_POSITION) { f -> f.turn / 10 },
        per("hue", CAT_COLOR) { f -> f.hue },
        per("extent", CAT_CONTOUR) { f -> round(f.parts.maxOf { OddGeo.reach(it) } * 8).toInt() },
        per("pointTotal", CAT_COUNT) { f -> OddSig.of(f).size },
        per("partTotal", CAT_COUNT) { f -> f.parts.size },
    )

    val byId: Map<String, OddFeature> = all.associateBy { it.id }

    private fun classes(l: List<OdFig>, mirror: Boolean): List<Any> {
        val sigs = l.map { OddSig.of(it) }
        val rep = ArrayList<Int>()
        return sigs.indices.map { i ->
            val c = rep.firstOrNull { OddSig.congruent(sigs[it], sigs[i], mirror) }
            if (c == null) { rep += i; i } else c
        }
    }

    /** Features that never describe a figure's logic, only its decoration; used by the difficulty and validator reports. */
    val decor = setOf("size", "turn", "hue", "extent", "mainColour", "colours")

    /** The figure that each feature singles out (or -1), for every feature of the library. */
    fun isolations(figs: List<OdFig>): Map<String, Int> = all.associate { it.id to it.isolates(figs) }
}
