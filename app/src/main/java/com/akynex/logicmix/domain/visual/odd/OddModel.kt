package com.akynex.logicmix.domain.visual.odd

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class Pt(val x: Double, val y: Double)

/** Drawing primitives. Everything is expressed in unit coordinates: the figure fits the circle of radius 1 around the origin. */
enum class K { POLY, BLOB, LINE, ELLIPSE, DOT, SEG, ARROW, RING }

const val C_MAIN = -1
const val C_ALT = -2
const val C_INK = 6
const val C_HOLE = 7
const val OD_PALETTE = 6

/** Part roles used by texts, hint highlighting and the rule library. */
const val ROLE_MAIN = 0
const val ROLE_INNER = 1
const val ROLE_MARK = 2
const val ROLE_STRUCT = 3
const val ROLE_DECOR = 4

/**
 * One primitive. POLY: closed polygon through [pts]. BLOB: closed smooth curve through [pts] (Catmull-Rom). LINE: open polyline.
 * ELLIPSE: centre pts[0], radii [r] and [r2], rotated by [ang]. DOT: filled disc. RING: circle outline. SEG: segment pts[0]-pts[1]. ARROW: pts[0] tail, pts[1] head.
 * [color]: palette slot, [C_MAIN]/[C_ALT] (the figure's own hues), [C_INK] or [C_HOLE] (background-coloured cut-out).
 */
class OdPart(
    val k: K, val pts: List<Pt>, val r: Double = 0.0, val r2: Double = 0.0, val ang: Double = 0.0,
    val color: Int = C_MAIN, val fill: Boolean = true, val role: Int = ROLE_MAIN,
)

/**
 * A drawn figure. [turn] is the rotation (degrees) already baked into the geometry, [sizePct] a draw-time scale (decor only), [hue] the main hue,
 * [style] the look: 0 flat, 1 ink (black and white lines), 2 solid (extruded), 3 art (gradient and edge).
 */
class OdFig(val parts: List<OdPart>, val style: Int = 0, val hue: Int = 0, val sizePct: Int = 100, val turn: Int = 0) {
    fun withLook(style: Int = this.style, hue: Int = this.hue, sizePct: Int = this.sizePct, turn: Int = this.turn) = OdFig(parts, style, hue, sizePct, turn)
    fun resolve(c: Int): Int = when (c) { C_MAIN -> hue; C_ALT -> (hue + 3) % OD_PALETTE; else -> c }
}

object OddXf {
    fun rot(p: Pt, a: Double): Pt { val c = cos(a); val s = sin(a); return Pt(p.x * c - p.y * s, p.x * s + p.y * c) }

    /** Mirror (x to -x) first, then rotate by [a] radians, then move to [shift]. */
    fun part(o: OdPart, a: Double, mirror: Boolean, shift: Pt = Pt(0.0, 0.0)): OdPart {
        fun f(p: Pt): Pt { val q = rot(if (mirror) Pt(-p.x, p.y) else p, a); return Pt(q.x + shift.x, q.y + shift.y) }
        val na = (if (mirror) -o.ang else o.ang) + a
        return OdPart(o.k, o.pts.map(::f), o.r, o.r2, na, o.color, o.fill, o.role)
    }

    fun fig(f: OdFig, deg: Int, mirror: Boolean = false): OdFig =
        OdFig(f.parts.map { part(it, Math.toRadians(deg.toDouble()), mirror) }, f.style, f.hue, f.sizePct, (f.turn + deg) % 360)
}

object OddGeo {
    /** Closed uniform Catmull-Rom spline through [p] sampled [steps] times per span. */
    fun catmull(p: List<Pt>, steps: Int = 10): List<Pt> {
        val n = p.size
        val out = ArrayList<Pt>(n * steps)
        for (i in 0 until n) {
            val p0 = p[(i - 1 + n) % n]; val p1 = p[i]; val p2 = p[(i + 1) % n]; val p3 = p[(i + 2) % n]
            for (s in 0 until steps) {
                val t = s.toDouble() / steps; val t2 = t * t; val t3 = t2 * t
                fun c(a: Double, b: Double, c: Double, d: Double) = 0.5 * (2 * b + (-a + c) * t + (2 * a - 5 * b + 4 * c - d) * t2 + (-a + 3 * b - 3 * c + d) * t3)
                out += Pt(c(p0.x, p1.x, p2.x, p3.x), c(p0.y, p1.y, p2.y, p3.y))
            }
        }
        return out
    }

    fun ellipse(p: OdPart, n: Int = 64): List<Pt> = List(n) {
        val t = 2 * PI * it / n
        val q = Pt(p.r * cos(t), p.r2 * sin(t))
        val e = OddXf.rot(q, p.ang)
        Pt(e.x + p.pts[0].x, e.y + p.pts[0].y)
    }

    /** The closed outline used both for drawing and for geometry tests; null for non-area primitives. */
    fun outline(p: OdPart): List<Pt>? = when (p.k) {
        K.POLY -> p.pts
        K.BLOB -> catmull(p.pts)
        K.ELLIPSE -> ellipse(p)
        else -> null
    }

    /** Distance from the origin to the farthest point of a primitive's drawn outline. */
    fun reach(o: OdPart): Double = when (o.k) {
        K.DOT, K.RING -> hypot(o.pts[0].x, o.pts[0].y) + o.r
        K.ELLIPSE -> ellipse(o).maxOf { hypot(it.x, it.y) }
        K.BLOB -> catmull(o.pts).maxOf { hypot(it.x, it.y) }
        else -> o.pts.maxOf { hypot(it.x, it.y) }
    }

    fun cross(o: Pt, a: Pt, b: Pt) = (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)

    fun area(p: List<Pt>): Double { var s = 0.0; for (i in p.indices) { val a = p[i]; val b = p[(i + 1) % p.size]; s += a.x * b.y - b.x * a.y }; return s / 2 }

    fun isConvex(p: List<Pt>, eps: Double = 1e-9): Boolean {
        var pos = false; var neg = false
        for (i in p.indices) {
            val c = cross(p[i], p[(i + 1) % p.size], p[(i + 2) % p.size])
            if (c > eps) pos = true else if (c < -eps) neg = true
        }
        return !(pos && neg)
    }

    fun dist(a: Pt, b: Pt) = hypot(a.x - b.x, a.y - b.y)

    fun angleOf(p: Pt) = atan2(p.y, p.x)

    /** True when the two open segments cross at a single interior point (shared endpoints and touching do not count). */
    fun segCross(a: Pt, b: Pt, c: Pt, d: Pt): Boolean {
        val d1 = cross(a, b, c); val d2 = cross(a, b, d); val d3 = cross(c, d, a); val d4 = cross(c, d, b)
        val e = 1e-9
        return ((d1 > e && d2 < -e) || (d1 < -e && d2 > e)) && ((d3 > e && d4 < -e) || (d3 < -e && d4 > e))
    }

    fun norm(a: Double): Double { var x = a % (2 * PI); if (x < 0) x += 2 * PI; return x }

    fun same(a: Double, b: Double, eps: Double = 1e-6) = abs(a - b) < eps
}
