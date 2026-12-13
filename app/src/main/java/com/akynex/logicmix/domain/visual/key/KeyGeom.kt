package com.akynex.logicmix.domain.visual.key

import com.akynex.logicmix.domain.visual.comp.CompGeom
import com.akynex.logicmix.domain.visual.comp.FIELD
import com.akynex.logicmix.domain.visual.comp.P
import com.akynex.logicmix.domain.visual.comp.Region
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Smallest local difference found by [KeyGeom.dev]: [hd] is the two-sided Hausdorff distance (field units) after the best turn of [deg] degrees. */
class Dev(val hd: Double, val deg: Double)

/**
 * A contour prepared for comparison: segments and boundary samples relative to the centroid, so a turn is a plain rotation about the origin.
 * Samples are at most [STEP] apart, so the sampled Hausdorff distance is below the exact one by less than [STEP]/2 on straight edges.
 */
class KeyProbe(ring: List<P>) {
    val cx: Double
    val cy: Double
    val px: DoubleArray
    val py: DoubleArray
    val sx: DoubleArray
    val sy: DoubleArray

    init {
        val c = KeyGeom.centroid(ring)
        cx = c.x; cy = c.y
        px = DoubleArray(ring.size) { ring[it].x - cx }
        py = DoubleArray(ring.size) { ring[it].y - cy }
        val xs = ArrayList<Double>(); val ys = ArrayList<Double>()
        for (i in ring.indices) {
            val a = ring[i]; val b = ring[(i + 1) % ring.size]
            val n = max(1, kotlin.math.ceil(hypot(b.x - a.x, b.y - a.y) / STEP).toInt())
            for (k in 0 until n) { xs.add(a.x + (b.x - a.x) * k / n - cx); ys.add(a.y + (b.y - a.y) * k / n - cy) }
        }
        sx = xs.toDoubleArray(); sy = ys.toDoubleArray()
    }

    companion object { const val STEP = 1.6 }
}

/**
 * Geometry of key profiles. Everything is computed on polygons (no pixels): a profile is one simple closed ring in the 100 x 100 field, turned
 * about the field centre, optionally mirrored left to right. Curves are flattened with a chord error below [FLAT] units (0.04% of the field).
 */
object KeyGeom {
    const val C = FIELD / 2

    /** Distance from the field centre to the farthest point of every base profile; leaves room for any turn inside the frame. */
    const val R0 = 38.0

    /** A distorted variant may reach this far from the centre and still stay inside the frame after any turn. */
    const val MAX_R = 46.0

    /** Maximum chord error of a flattened curve, in field units. */
    const val FLAT = 0.04

    /** A key and a lock contour match when no point of either is farther than this from the other (field units); the exact transforms give about 0. */
    const val FIT_TOL = 0.6

    fun shoelace(r: List<P>): Double {
        var s = 0.0
        for (i in r.indices) { val a = r[i]; val b = r[(i + 1) % r.size]; s += a.x * b.y - b.x * a.y }
        return s / 2
    }

    fun area(r: List<P>) = abs(shoelace(r))

    fun centroid(r: List<P>): P {
        var a = 0.0; var x = 0.0; var y = 0.0
        for (i in r.indices) {
            val p = r[i]; val q = r[(i + 1) % r.size]
            val cr = p.x * q.y - q.x * p.y
            a += cr; x += (p.x + q.x) * cr; y += (p.y + q.y) * cr
        }
        if (abs(a) < 1e-9) return P(r.sumOf { it.x } / r.size, r.sumOf { it.y } / r.size)
        return P(x / (3 * a), y / (3 * a))
    }

    /** Clockwise turn on the screen (y down) about the field centre. */
    fun rotate(r: Region, deg: Double): Region {
        if (deg == 0.0) return r
        val c = cos(Math.toRadians(deg)); val s = sin(Math.toRadians(deg))
        return r.map { p -> val dx = p.x - C; val dy = p.y - C; P(C + dx * c - dy * s, C + dx * s + dy * c) }
    }

    fun mirror(r: Region): Region = CompGeom.mirror(r)

    fun maxRadius(r: Region): Double = r.rings.maxOf { ring -> ring.maxOf { hypot(it.x - C, it.y - C) } }

    private fun orient(a: P, b: P, c: P) = (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)

    /** True when no two non-adjacent edges of the ring cross. */
    fun isSimple(ring: List<P>): Boolean {
        val n = ring.size
        if (n < 3) return false
        for (i in 0 until n) {
            val a = ring[i]; val b = ring[(i + 1) % n]
            for (j in i + 1 until n) {
                if (j == i + 1 || (i == 0 && j == n - 1)) continue
                val c = ring[j]; val d = ring[(j + 1) % n]
                if (max(a.x, b.x) < min(c.x, d.x) || max(c.x, d.x) < min(a.x, b.x) || max(a.y, b.y) < min(c.y, d.y) || max(c.y, d.y) < min(a.y, b.y)) continue
                val o1 = orient(a, b, c); val o2 = orient(a, b, d); val o3 = orient(c, d, a); val o4 = orient(c, d, b)
                if (o1 * o2 < -1e-12 && o3 * o4 < -1e-12) return false
            }
        }
        return true
    }

    private fun nearest(x: Double, y: Double, px: DoubleArray, py: DoubleArray): Double {
        var best = Double.MAX_VALUE
        var ax = px[px.size - 1]; var ay = py[py.size - 1]
        for (i in px.indices) {
            val bx = px[i]; val by = py[i]
            val dx = bx - ax; val dy = by - ay
            val l2 = dx * dx + dy * dy
            var t = if (l2 < 1e-12) 0.0 else ((x - ax) * dx + (y - ay) * dy) / l2
            t = if (t < 0) 0.0 else if (t > 1) 1.0 else t
            val ex = ax + t * dx - x; val ey = ay + t * dy - y
            val d = ex * ex + ey * ey
            if (d < best) best = d
            ax = bx; ay = by
        }
        return sqrt(best)
    }

    /** Farthest distance from the samples (turned by cs/sn) to the polygon; stops early once it exceeds [limit]. */
    private fun directed(sx: DoubleArray, sy: DoubleArray, cs: Double, sn: Double, px: DoubleArray, py: DoubleArray, limit: Double): Double {
        var m = 0.0
        for (i in sx.indices) {
            val d = nearest(sx[i] * cs - sy[i] * sn, sx[i] * sn + sy[i] * cs, px, py)
            if (d > m) { m = d; if (m > limit) return m }
        }
        return m
    }

    /** Two-sided Hausdorff distance between [a] turned clockwise by [deg] and [b], both about their centroids. */
    fun hd(a: KeyProbe, b: KeyProbe, deg: Double, limit: Double = Double.MAX_VALUE): Double {
        val r = Math.toRadians(deg); val cs = cos(r); val sn = sin(r)
        val d1 = directed(a.sx, a.sy, cs, sn, b.px, b.py, limit)
        if (d1 > limit) return d1
        return max(d1, directed(b.sx, b.sy, cs, -sn, a.px, a.py, limit))
    }

    /**
     * The smallest two-sided Hausdorff distance between the contours over every turn of [a] (not only quarter turns): a coarse scan every
     * 3 degrees, then refinement around the best few minima down to 0.1 degree. Mirroring is never tried here; callers mirror explicitly.
     */
    fun dev(a: KeyProbe, b: KeyProbe): Dev {
        val n = 120
        val v = DoubleArray(n)
        var best = Double.MAX_VALUE
        for (k in 0 until n) {
            v[k] = hd(a, b, k * 3.0, if (best == Double.MAX_VALUE) Double.MAX_VALUE else best + 4.0)
            if (v[k] < best) best = v[k]
        }
        val cands = (0 until n).filter { v[it] <= best + 4.0 && v[it] <= v[(it + n - 1) % n] && v[it] <= v[(it + 1) % n] }.sortedBy { v[it] }.take(5)
        var bestHd = Double.MAX_VALUE; var bestDeg = 0.0
        for (k in cands) {
            var cd = k * 3.0; var ch = v[k]
            for (step in doubleArrayOf(0.5, 0.1)) {
                val c0 = cd
                for (i in -6..6) { val d = c0 + i * step; val h = hd(a, b, d); if (h < ch) { ch = h; cd = d } }
            }
            if (ch < bestHd) { bestHd = ch; bestDeg = ((cd % 360) + 360) % 360 }
        }
        return Dev(bestHd, bestDeg)
    }


    /**
     * Exact [dev] value when the contours come within [thr] of each other for some turn; otherwise a value above [thr] (the scan found no turn that
     * close). Much cheaper than [dev] for pairs that are clearly different, because most turns are abandoned after a few samples.
     */
    fun near(a: KeyProbe, b: KeyProbe, thr: Double): Double {
        val lim = thr + 1.2
        val n = 180
        val v = DoubleArray(n) { hd(a, b, it * 2.0, lim) }
        val cands = (0 until n).filter { v[it] <= lim && v[it] <= v[(it + n - 1) % n] && v[it] <= v[(it + 1) % n] }.sortedBy { v[it] }.take(4)
        if (cands.isEmpty()) return lim
        var best = Double.MAX_VALUE
        for (k in cands) {
            var cd = k * 2.0; var ch = v[k]
            for (step in doubleArrayOf(0.5, 0.1)) {
                val c0 = cd
                for (i in -5..5) { val d = c0 + i * step; val h = hd(a, b, d); if (h < ch) { ch = h; cd = d } }
            }
            if (ch < best) best = ch
        }
        return best
    }

    fun dev(a: Region, b: Region) = dev(KeyProbe(a.rings[0]), KeyProbe(b.rings[0]))

    /** Mirror symmetry of a profile: its deviation from its own left-right mirror image over all turns. Small means the mirror equals a turn. */
    fun mirrorDeviation(r: Region): Double = dev(KeyProbe(r.rings[0]), KeyProbe(mirror(r).rings[0])).hd

    /** Largest k in 2..8 for which a turn of 360/k degrees maps the profile onto itself (within [FIT_TOL]); 1 when there is no rotational symmetry. */
    fun rotationalOrder(r: Region): Int {
        val p = KeyProbe(r.rings[0])
        for (k in 8 downTo 2) if (hd(p, p, 360.0 / k) <= FIT_TOL) return k
        return 1
    }

    /** True when [b] equals [a] after some turn (and, when [allowMirror], after mirroring first). */
    fun congruent(a: Region, b: Region, allowMirror: Boolean = false): Boolean =
        dev(a, b).hd <= FIT_TOL || (allowMirror && dev(mirror(a), b).hd <= FIT_TOL)
}
