package com.akynex.logicmix.domain.visual.comp

import java.util.BitSet
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/** The work field is the square 0..[FIELD] on both axes; every operand card and every answer card uses exactly this frame. */
const val FIELD = 100.0

data class P(val x: Double, val y: Double)

enum class CompOp(val symbol: String, val key: Char) {
    UNION("∪", '|'), INTERSECT("∩", '&'), DIFF("−", '\\'), XOR("△", '^');

    companion object { fun byKey(c: Char) = entries.firstOrNull { it.key == c } }
}

/**
 * A planar region given by closed rings and the even-odd rule: a point is inside when a ray from it crosses an odd number of ring edges.
 * Holes, separate components and nested islands need no special cases. Curves are stored as polygons: circles use 64 segments (chord error
 * R(1-cos(pi/64)) < 0.0012 R, i.e. below 0.04 units for R = 34 on the 100-unit field), smooth contours 72-96 segments (error below 0.06 units).
 */
class Region(val rings: List<List<P>>) {
    val isEmpty: Boolean get() = rings.isEmpty()

    /** Sampling mask on a 200 x 200 grid (step 0.5); used for areas, equivalence and readability, never for the boolean operation itself. */
    val mask: BitSet by lazy { CompGeom.rasterize(this) }

    /** Area in field units squared, from the mask (error below the perimeter times the step 0.5, about 1%). */
    val area: Double by lazy { mask.cardinality() * CompGeom.CELL }

    fun contains(p: P): Boolean {
        var inside = false
        for (r in rings) for (i in r.indices) {
            val a = r[i]; val b = r[(i + 1) % r.size]
            if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x) inside = !inside
        }
        return inside
    }

    fun map(f: (P) -> P) = Region(rings.map { r -> r.map(f) })

    companion object { val EMPTY = Region(emptyList()) }
}

/** Polygon boolean operations. Edges of both operands are split at every mutual crossing; each piece is kept or dropped by the operation's rule. */
object CompGeom {
    const val STEP = 0.5
    const val CELL = STEP * STEP
    private const val N = 200
    private const val SNAP = 1e6

    /** Two shapes whose symmetric difference is smaller than this (field units squared, 0.04% of the field) are treated as the same picture. */
    const val SAME_AREA = 4.0

    private class Seg(val a: P, val b: P)
    private data class K(val x: Long, val y: Long)

    private fun segs(r: Region): List<Seg> = r.rings.flatMap { ring -> ring.indices.map { Seg(ring[it], ring[(it + 1) % ring.size]) } }

    private fun key(p: P) = K((p.x * SNAP).roundToLong(), (p.y * SNAP).roundToLong())

    fun op(a: Region, b: Region, op: CompOp): Region {
        val sa = segs(a); val sb = segs(b)
        val splitA = Array(sa.size) { ArrayList<Pair<Double, P>>(2) }
        val splitB = Array(sb.size) { ArrayList<Pair<Double, P>>(2) }
        for (i in sa.indices) {
            val s = sa[i]
            val x0 = min(s.a.x, s.b.x); val x1 = max(s.a.x, s.b.x); val y0 = min(s.a.y, s.b.y); val y1 = max(s.a.y, s.b.y)
            for (j in sb.indices) {
                val t = sb[j]
                if (max(t.a.x, t.b.x) < x0 || min(t.a.x, t.b.x) > x1 || max(t.a.y, t.b.y) < y0 || min(t.a.y, t.b.y) > y1) continue
                val rx = s.b.x - s.a.x; val ry = s.b.y - s.a.y; val qx = t.b.x - t.a.x; val qy = t.b.y - t.a.y
                val den = rx * qy - ry * qx
                if (abs(den) < 1e-12) continue
                val u = ((t.a.x - s.a.x) * qy - (t.a.y - s.a.y) * qx) / den
                val v = ((t.a.x - s.a.x) * ry - (t.a.y - s.a.y) * rx) / den
                if (u <= 1e-9 || u >= 1 - 1e-9 || v <= 1e-9 || v >= 1 - 1e-9) continue
                val p = P(s.a.x + u * rx, s.a.y + u * ry)
                splitA[i].add(u to p); splitB[j].add(v to p)
            }
        }
        val out = ArrayList<Seg>()
        fun emit(src: List<Seg>, splits: Array<ArrayList<Pair<Double, P>>>, other: Region, keepInside: Boolean?) {
            for (i in src.indices) {
                val pts = ArrayList<P>(splits[i].size + 2)
                pts.add(src[i].a); splits[i].sortedBy { it.first }.forEach { pts.add(it.second) }; pts.add(src[i].b)
                for (k in 0 until pts.size - 1) {
                    val u = pts[k]; val w = pts[k + 1]
                    if (hypot(u.x - w.x, u.y - w.y) < 1e-9) continue
                    val keep = keepInside == null || other.contains(P((u.x + w.x) / 2, (u.y + w.y) / 2)) == keepInside
                    if (keep) out.add(Seg(u, w))
                }
            }
        }
        when (op) {
            CompOp.UNION -> { emit(sa, splitA, b, false); emit(sb, splitB, a, false) }
            CompOp.INTERSECT -> { emit(sa, splitA, b, true); emit(sb, splitB, a, true) }
            CompOp.DIFF -> { emit(sa, splitA, b, false); emit(sb, splitB, a, true) }
            CompOp.XOR -> { emit(sa, splitA, b, null); emit(sb, splitB, a, null) }
        }
        return link(out)
    }

    private fun link(edges: List<Seg>): Region {
        val adj = HashMap<K, MutableList<Int>>()
        edges.forEachIndexed { i, e -> adj.getOrPut(key(e.a)) { ArrayList() }.add(i); adj.getOrPut(key(e.b)) { ArrayList() }.add(i) }
        val used = BooleanArray(edges.size)
        val rings = ArrayList<List<P>>()
        for (e0 in edges.indices) {
            if (used[e0]) continue
            used[e0] = true
            val start = key(edges[e0].a)
            val ring = arrayListOf(edges[e0].a)
            var cur = edges[e0].b
            while (key(cur) != start) {
                ring.add(cur)
                val next = adj[key(cur)]?.firstOrNull { !used[it] } ?: break
                used[next] = true
                val e = edges[next]
                cur = if (key(e.a) == key(cur)) e.b else e.a
            }
            val clean = simplify(ring)
            if (clean.size >= 3 && abs(shoelace(clean)) > 1e-6) rings.add(clean)
        }
        return Region(rings)
    }

    /** Drops repeated and collinear vertices. */
    fun simplify(ring: List<P>, tol: Double = 1e-9): List<P> {
        val r = ring.toMutableList()
        var changed = true
        while (changed && r.size >= 3) {
            changed = false
            val n = r.size
            for (i in 0 until n) {
                val a = r[(i + n - 1) % n]; val b = r[i]; val c = r[(i + 1) % n]
                val cross = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
                if (hypot(b.x - a.x, b.y - a.y) < 1e-9 || abs(cross) <= tol * max(1.0, hypot(c.x - a.x, c.y - a.y))) { r.removeAt(i); changed = true; break }
            }
        }
        return r
    }

    fun shoelace(r: List<P>): Double {
        var s = 0.0
        for (i in r.indices) { val a = r[i]; val b = r[(i + 1) % r.size]; s += a.x * b.y - b.x * a.y }
        return s / 2
    }

    fun ringAreas(r: Region): List<Double> = r.rings.map { abs(shoelace(it)) }

    fun rasterize(r: Region): BitSet {
        val bits = BitSet(N * N)
        val xs = ArrayList<Double>()
        for (j in 0 until N) {
            val y = (j + 0.5137) * STEP
            xs.clear()
            for (ring in r.rings) for (i in ring.indices) {
                val a = ring[i]; val b = ring[(i + 1) % ring.size]
                if ((a.y > y) != (b.y > y)) xs.add((b.x - a.x) * (y - a.y) / (b.y - a.y) + a.x)
            }
            xs.sort()
            var k = 0
            while (k + 1 < xs.size) {
                val c0 = max(0, ceil(xs[k] / STEP - 0.4813).toInt()); val c1 = min(N - 1, floor(xs[k + 1] / STEP - 0.4813).toInt())
                for (c in c0..c1) bits.set(j * N + c)
                k += 2
            }
        }
        return bits
    }

    /** Symmetric-difference area of two regions, from their masks. */
    fun diffArea(a: Region, b: Region): Double {
        val x = a.mask.clone() as BitSet
        x.xor(b.mask)
        return x.cardinality() * CELL
    }

    fun equivalent(a: Region, b: Region): Boolean = canonical(a) == canonical(b) || diffArea(a, b) < SAME_AREA

    /**
     * Canonical text of a region, independent of vertex order, winding and component order: vertices snapped to 0.001, collinear points removed,
     * every ring turned counter-clockwise and rotated to start at its smallest vertex, rings sorted.
     */
    fun canonical(r: Region): String = r.rings.map { ring ->
        val s = simplify(ring.map { P(Math.round(it.x * 1000) / 1000.0, Math.round(it.y * 1000) / 1000.0) }, 1e-3)
        val ccw = if (shoelace(s) < 0) s.reversed() else s
        val m = ccw.indices.minWithOrNull(compareBy({ ccw[it].x }, { ccw[it].y })) ?: 0
        (ccw.indices).joinToString(";") { val p = ccw[(m + it) % ccw.size]; "%.3f,%.3f".format(java.util.Locale.ROOT, p.x, p.y) }
    }.filter { it.isNotEmpty() }.sorted().joinToString("|")

    // ---- transforms in the shared frame ----
    /** Quarter turns clockwise (screen coordinates, y down) about the field centre. */
    fun rotate(r: Region, quarters: Int): Region {
        val q = ((quarters % 4) + 4) % 4
        if (q == 0) return r
        val c = FIELD / 2
        return r.map { p ->
            val dx = p.x - c; val dy = p.y - c
            when (q) { 1 -> P(c - dy, c + dx); 2 -> P(c - dx, c - dy); else -> P(c + dy, c - dx) }
        }
    }

    /** Mirror about the vertical centre line x = 50. */
    fun mirror(r: Region): Region = r.map { P(FIELD - it.x, it.y) }

    fun translate(r: Region, dx: Double, dy: Double) = r.map { P(it.x + dx, it.y + dy) }
}
