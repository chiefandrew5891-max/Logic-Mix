package com.akynex.logicmix.domain.visual.silhouette

import com.akynex.logicmix.domain.visual.mosaic.MGeo
import com.akynex.logicmix.domain.visual.mosaic.MPt
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Geometry of Silhouette Assembly on top of the shared vector kernel (MPt, MCubic, MGeo.flatten: a fixed, deterministic 10 chords per cubic).
 * Curves are never compared pixel-wise: every check works on the flattened polygons with the documented tolerances below.
 *
 * Flattening error: a cubic of arc angle a and radius r deviates from its 10-chord polygon by at most r(1 - cos(a/20)); for a 90 degree arc of radius
 * 30 board units this is 0.09 units (board = 100 units on the longer side of the viewBox), so [TOL] = 0.2 covers two independent approximations
 * of the same curve with a safety margin.
 */
object SilGeo {
    /** Distance (board units) below which two boundaries count as touching, and the slack of the inside/overlap tests. */
    const val TOL = 0.2

    /** Relative tolerance of the "pieces add up to the silhouette" area check. */
    const val AREA_REL = 0.004

    fun segDist(p: MPt, a: MPt, b: MPt): Double {
        val dx = b.x - a.x; val dy = b.y - a.y
        val l2 = dx * dx + dy * dy
        val t = if (l2 < 1e-18) 0.0 else (((p.x - a.x) * dx + (p.y - a.y) * dy) / l2).coerceIn(0.0, 1.0)
        return p.dist(MPt(a.x + t * dx, a.y + t * dy))
    }

    fun distToBoundary(poly: List<MPt>, p: MPt): Double {
        var best = Double.MAX_VALUE
        for (i in poly.indices) best = min(best, segDist(p, poly[i], poly[(i + 1) % poly.size]))
        return best
    }

    class Box(val x0: Double, val y0: Double, val x1: Double, val y1: Double) {
        fun disjoint(o: Box, slack: Double) = x1 < o.x0 - slack || o.x1 < x0 - slack || y1 < o.y0 - slack || o.y1 < y0 - slack
    }

    fun box(poly: List<MPt>): Box {
        var x0 = Double.MAX_VALUE; var y0 = Double.MAX_VALUE; var x1 = -Double.MAX_VALUE; var y1 = -Double.MAX_VALUE
        for (p in poly) { x0 = min(x0, p.x); y0 = min(y0, p.y); x1 = max(x1, p.x); y1 = max(y1, p.y) }
        return Box(x0, y0, x1, y1)
    }

    /** A crossing that matters: the segments cross transversally and the crossing is deeper than TOL/4 (touching and sliver contacts are ignored). */
    private fun deepCross(p: MPt, q: MPt, r: MPt, s: MPt): Boolean {
        if (!MGeo.properCross(p, q, r, s, 1e-12)) return false
        val depth = minOf(segDist(p, r, s), segDist(q, r, s), segDist(r, p, q), segDist(s, p, q))
        return depth > TOL / 4
    }

    fun edgesCrossDeep(a: List<MPt>, b: List<MPt>): Boolean {
        for (i in a.indices) {
            val p = a[i]; val q = a[(i + 1) % a.size]
            val lx0 = min(p.x, q.x); val lx1 = max(p.x, q.x); val ly0 = min(p.y, q.y); val ly1 = max(p.y, q.y)
            for (j in b.indices) {
                val r = b[j]; val s = b[(j + 1) % b.size]
                if (max(r.x, s.x) < lx0 || min(r.x, s.x) > lx1 || max(r.y, s.y) < ly0 || min(r.y, s.y) > ly1) continue
                if (deepCross(p, q, r, s)) return true
            }
        }
        return false
    }

    private fun orient(a: MPt, b: MPt, c: MPt) = (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)

    private fun onSeg(a: MPt, b: MPt, c: MPt) = c.x >= min(a.x, b.x) - 1e-9 && c.x <= max(a.x, b.x) + 1e-9 && c.y >= min(a.y, b.y) - 1e-9 && c.y <= max(a.y, b.y) + 1e-9

    /** Closed segments p-q and r-s share at least one point (crossing, touching or collinear overlap). */
    private fun touches(p: MPt, q: MPt, r: MPt, s: MPt): Boolean {
        val d1 = orient(p, q, r); val d2 = orient(p, q, s); val d3 = orient(r, s, p); val d4 = orient(r, s, q)
        if (((d1 > 1e-9 && d2 < -1e-9) || (d1 < -1e-9 && d2 > 1e-9)) && ((d3 > 1e-9 && d4 < -1e-9) || (d3 < -1e-9 && d4 > 1e-9))) return true
        return (abs(d1) <= 1e-9 && onSeg(p, q, r)) || (abs(d2) <= 1e-9 && onSeg(p, q, s)) || (abs(d3) <= 1e-9 && onSeg(r, s, p)) || (abs(d4) <= 1e-9 && onSeg(r, s, q))
    }

    /** Self-intersection of one outline: two non-adjacent edges share a point (crossing or touching). */
    fun selfIntersects(poly: List<MPt>): Boolean {
        val n = poly.size
        for (i in 0 until n) {
            val p = poly[i]; val q = poly[(i + 1) % n]
            val x0 = min(p.x, q.x); val x1 = max(p.x, q.x); val y0 = min(p.y, q.y); val y1 = max(p.y, q.y)
            for (j in i + 2 until n) {
                if (i == 0 && j == n - 1) continue
                val r = poly[j]; val s = poly[(j + 1) % n]
                if (max(r.x, s.x) < x0 - 1e-9 || min(r.x, s.x) > x1 + 1e-9 || max(r.y, s.y) < y0 - 1e-9 || min(r.y, s.y) > y1 + 1e-9) continue
                if (touches(p, q, r, s)) return true
            }
        }
        return false
    }

    /** Interior probe points: midpoints and quarter points of the spans of five horizontal scan lines. Deterministic, a few dozen points at most. */
    fun interior(poly: List<MPt>): List<MPt> {
        val b = box(poly)
        val out = ArrayList<MPt>()
        for (k in 1..5) {
            val y = b.y0 + (b.y1 - b.y0) * (k / 6.0) + 1e-7
            val xs = ArrayList<Double>()
            for (i in poly.indices) {
                val p = poly[i]; val q = poly[(i + 1) % poly.size]
                if ((p.y > y) != (q.y > y)) xs += p.x + (y - p.y) / (q.y - p.y) * (q.x - p.x)
            }
            xs.sort()
            var i = 0
            while (i + 1 < xs.size) {
                val a = xs[i]; val c = xs[i + 1]
                if (c - a > 4 * TOL) { out += MPt((a + c) / 2, y); out += MPt(a + (c - a) / 4, y); out += MPt(a + (c - a) * 3 / 4, y) }
                i += 2
            }
        }
        return out
    }

    private fun deepInside(poly: List<MPt>, p: MPt) = MGeo.contains(poly, p) && distToBoundary(poly, p) > TOL / 2

    /** The two outlines share interior area (tolerance [TOL]). [ia]/[ib] are the interior probes of a and b. */
    fun overlap(a: List<MPt>, ia: List<MPt>, b: List<MPt>, ib: List<MPt>): Boolean {
        if (box(a).disjoint(box(b), 0.0)) return false
        if (edgesCrossDeep(a, b)) return true
        return ia.any { deepInside(b, it) } || ib.any { deepInside(a, it) }
    }

    /** [inner] lies inside [outer] (tolerance [TOL]). */
    fun inside(inner: List<MPt>, ii: List<MPt>, outer: List<MPt>): Boolean {
        for (p in inner) if (!MGeo.contains(outer, p) && distToBoundary(outer, p) > TOL) return false
        if (edgesCrossDeep(inner, outer)) return false
        return ii.all { MGeo.contains(outer, it) }
    }

    /** Local outline to board: mirror (orient odd) first, then rotation by (orient / 2) * rotStep degrees, then translation. */
    fun transform(local: List<MPt>, x: Double, y: Double, rotStep: Int, orient: Int): List<MPt> {
        val rot = orient / 2; val mirror = orient % 2 == 1
        val a = rot * rotStep * PI / 180.0
        val c = cos(a); val s = sin(a)
        return local.map {
            val px = if (mirror) -it.x else it.x
            MPt(px * c - it.y * s + x, px * s + it.y * c + y)
        }
    }

    fun nearlyEqual(a: Double, b: Double) = abs(a - b) <= max(1e-9, AREA_REL * max(abs(a), abs(b)))
}
