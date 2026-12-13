package com.akynex.logicmix.domain.visual.mosaic

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** Plain 2D point in board units; independent of Compose. */
data class MPt(val x: Double, val y: Double) {
    operator fun plus(o: MPt) = MPt(x + o.x, y + o.y)
    operator fun minus(o: MPt) = MPt(x - o.x, y - o.y)
    operator fun times(k: Double) = MPt(x * k, y * k)
    fun dist(o: MPt) = hypot(x - o.x, y - o.y)
    fun rotated(deg: Int): MPt {
        val a = deg * PI / 180.0
        val c = cos(a); val s = sin(a)
        return MPt(x * c - y * s, x * s + y * c)
    }
}

/** One cubic Bezier segment; a straight line is a cubic whose control points sit on the line. */
data class MCubic(val p0: MPt, val c1: MPt, val c2: MPt, val p3: MPt) {
    fun reversed() = MCubic(p3, c2, c1, p0)
    fun translated(d: MPt) = MCubic(p0 + d, c1 + d, c2 + d, p3 + d)
    fun at(t: Double): MPt {
        val u = 1 - t
        val a = u * u * u; val b = 3 * u * u * t; val c = 3 * u * t * t; val d = t * t * t
        return MPt(a * p0.x + b * c1.x + c * c2.x + d * p3.x, a * p0.y + b * c1.y + c * c2.y + d * p3.y)
    }

    companion object {
        fun line(a: MPt, b: MPt) = MCubic(a, a + (b - a) * (1.0 / 3), a + (b - a) * (2.0 / 3), b)
    }
}

object MGeo {
    /** Fixed flattening: every cubic becomes this many chords, so all checks use one deterministic approximation. */
    const val FLATTEN = 10

    fun flatten(segs: List<MCubic>): List<MPt> {
        val out = ArrayList<MPt>(segs.size * FLATTEN)
        for (s in segs) for (i in 0 until FLATTEN) out += s.at(i.toDouble() / FLATTEN)
        return out
    }

    fun signedArea(poly: List<MPt>): Double {
        var a = 0.0
        for (i in poly.indices) { val p = poly[i]; val q = poly[(i + 1) % poly.size]; a += p.x * q.y - q.x * p.y }
        return a / 2
    }

    fun centroid(poly: List<MPt>): MPt {
        var cx = 0.0; var cy = 0.0; var a = 0.0
        for (i in poly.indices) {
            val p = poly[i]; val q = poly[(i + 1) % poly.size]
            val cr = p.x * q.y - q.x * p.y
            a += cr; cx += (p.x + q.x) * cr; cy += (p.y + q.y) * cr
        }
        return if (abs(a) < 1e-12) poly.first() else MPt(cx / (3 * a), cy / (3 * a))
    }

    fun perimeter(poly: List<MPt>): Double = poly.indices.sumOf { poly[it].dist(poly[(it + 1) % poly.size]) }

    /** Points spaced evenly along the closed outline. */
    fun resample(poly: List<MPt>, n: Int): List<MPt> {
        val per = perimeter(poly)
        val out = ArrayList<MPt>(n)
        var seg = 0; var acc = 0.0
        for (k in 0 until n) {
            val target = per * k / n
            while (true) {
                val a = poly[seg % poly.size]; val b = poly[(seg + 1) % poly.size]
                val l = a.dist(b)
                if (acc + l >= target - 1e-12 || seg > poly.size * 2) {
                    val t = if (l < 1e-12) 0.0 else ((target - acc) / l).coerceIn(0.0, 1.0)
                    out += a + (b - a) * t
                    break
                }
                acc += l; seg++
            }
        }
        return out
    }

    /** Symmetric Hausdorff distance between two point clouds sampled along outlines. */
    fun hausdorff(a: List<MPt>, b: List<MPt>): Double = maxOf(directed(a, b), directed(b, a))

    private fun directed(a: List<MPt>, b: List<MPt>): Double {
        var worst = 0.0
        for (p in a) {
            var best = Double.MAX_VALUE
            for (q in b) { val dx = p.x - q.x; val dy = p.y - q.y; val d = dx * dx + dy * dy; if (d < best) best = d }
            if (best > worst) worst = best
        }
        return sqrt(worst)
    }

    /** True when the open segments p-q and r-s cross at a single interior point. */
    fun properCross(p: MPt, q: MPt, r: MPt, s: MPt, eps: Double = 1e-9): Boolean {
        fun cross(a: MPt, b: MPt, c: MPt) = (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)
        val d1 = cross(p, q, r); val d2 = cross(p, q, s); val d3 = cross(r, s, p); val d4 = cross(r, s, q)
        return ((d1 > eps && d2 < -eps) || (d1 < -eps && d2 > eps)) && ((d3 > eps && d4 < -eps) || (d3 < -eps && d4 > eps))
    }

    fun contains(poly: List<MPt>, pt: MPt): Boolean {
        var inside = false
        var j = poly.size - 1
        for (i in poly.indices) {
            val a = poly[i]; val b = poly[j]
            if ((a.y > pt.y) != (b.y > pt.y) && pt.x < (b.x - a.x) * (pt.y - a.y) / (b.y - a.y) + a.x) inside = !inside
            j = i
        }
        return inside
    }
}
