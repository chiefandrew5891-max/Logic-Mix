package com.akynex.logicmix.domain.visual.odd

import java.util.Random
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

/** Which rule (and so which explanation text) a task has; [a] and [b] are numbers shown in the explanation (common value, odd value). */
class OddRule(val kind: String, val a: Int = 0, val b: Int = 0)

/** Four raw figures: indices 0..2 share the property, index 3 is the odd one. Hues, sizes and extra turns are added later by the generator. */
class OddDraft(val figs: List<OdFig>, val rule: OddRule, val feature: String, val cat: Int, val group: Int, val focus: Int, val must: List<String> = emptyList())

const val FOCUS_MAIN = 1
const val FOCUS_INNER = 2
const val FOCUS_MARK = 4
const val FOCUS_STRUCT = 8
const val FOCUS_ALL = 15

/** Blueprint of one catalog task: graphic kind, logical variant and look are independent data. */
class OddSpec(
    val id: String, val difficulty: Int, val kind: String, val variant: Int, val style: Int, val col: Int, val vary: Int,
    val n1: Int, val n2: Int, val hard: Int, val seed: Long, val answerPos: Int,
) {
    val family: String get() = "$kind/$variant"
}

const val VARY_TURN = 1
const val VARY_SIZE = 2

/** Graphic building blocks: pure functions of a random source, producing unit-circle geometry. */
object OddBuild {
    fun Random.d(a: Double, b: Double) = a + nextDouble() * (b - a)
    fun Random.i(a: Int, b: Int) = a + nextInt(b - a + 1)
    fun <T> Random.pick(l: List<T>): T = l[nextInt(l.size)]

    fun reg(n: Int, r: Double, rot: Double = -PI / 2) = List(n) { Pt(r * cos(rot + 2 * PI * it / n), r * sin(rot + 2 * PI * it / n)) }

    fun poly(pts: List<Pt>, role: Int = ROLE_MAIN, color: Int = C_MAIN, fill: Boolean = true) = OdPart(K.POLY, pts, color = color, fill = fill, role = role)
    fun blob(pts: List<Pt>, role: Int = ROLE_MAIN, color: Int = C_MAIN, fill: Boolean = true) = OdPart(K.BLOB, pts, color = color, fill = fill, role = role)
    fun dot(c: Pt, r: Double, color: Int = C_MAIN, role: Int = ROLE_MARK) = OdPart(K.DOT, listOf(c), r, r, color = color, role = role)
    fun disc(c: Pt, r: Double, color: Int = C_MAIN, role: Int = ROLE_MAIN, fill: Boolean = true) = OdPart(K.ELLIPSE, listOf(c), r, r, color = color, fill = fill, role = role)
    fun oval(c: Pt, rx: Double, ry: Double, ang: Double, color: Int = C_MAIN, role: Int = ROLE_MAIN) = OdPart(K.ELLIPSE, listOf(c), rx, ry, ang, color, true, role)
    fun ring(c: Pt, r: Double, role: Int = ROLE_DECOR) = OdPart(K.RING, listOf(c), r, r, color = C_INK, fill = false, role = role)
    fun seg(a: Pt, b: Pt, role: Int = ROLE_STRUCT, color: Int = C_MAIN) = OdPart(K.SEG, listOf(a, b), color = color, fill = false, role = role)
    fun arrow(a: Pt, b: Pt, role: Int = ROLE_INNER, color: Int = C_INK) = OdPart(K.ARROW, listOf(a, b), color = color, fill = false, role = role)

    /** Marker of kind 0 disc, 1 triangle, 2 square, 3 diamond, 4 pentagon, pointing outward at angle [t] around the origin at radius [rad]. */
    fun marker(kind: Int, rad: Double, t: Double, size: Double, color: Int): OdPart {
        val c = Pt(rad * cos(t), rad * sin(t))
        if (kind == 0) return dot(c, size, color)
        val n = when (kind) { 1 -> 3; 2 -> 4; 3 -> 4; else -> 5 }
        val rot = t + if (kind == 2) PI / 4 else 0.0
        return poly(List(n) { Pt(c.x + size * 1.15 * cos(rot + 2 * PI * it / n), c.y + size * 1.15 * sin(rot + 2 * PI * it / n)) }, ROLE_MARK, color)
    }

    fun inside(p: Pt, poly: List<Pt>): Boolean {
        var c = false
        var j = poly.size - 1
        for (i in poly.indices) {
            if ((poly[i].y > p.y) != (poly[j].y > p.y) && p.x < (poly[j].x - poly[i].x) * (p.y - poly[i].y) / (poly[j].y - poly[i].y) + poly[i].x) c = !c
            j = i
        }
        return c
    }

    /** Convex polygon with [n] sides: regular when [jit] is 0, otherwise radii and angles are perturbed while staying convex. */
    fun convexPoly(rnd: Random, n: Int, r: Double, jit: Double, rot: Double = rnd.nextDouble() * 2 * PI): List<Pt> {
        var j = jit
        repeat(40) {
            val pts = List(n) {
                val a = rot + 2 * PI * (it + rnd.d(-j, j) * 0.8) / n
                val rr = r * (1 - rnd.d(0.0, j))
                Pt(rr * cos(a), rr * sin(a))
            }
            if (OddGeo.isConvex(pts, 1e-4) && OddGeo.area(pts).let { it > 0 }) return pts
            j *= 0.93
        }
        return reg(n, r, rot)
    }

    /** Star-shaped polygon with no symmetry at all (checked), used for rotation and reflection tasks. */
    fun asymPoly(rnd: Random, n: Int): List<Pt> {
        while (true) {
            val step = 2 * PI / n
            val a0 = rnd.nextDouble() * 2 * PI
            val pts = List(n) {
                val a = a0 + it * step + rnd.d(-0.3, 0.3) * step
                val r = rnd.d(0.42, 0.95)
                Pt(r * cos(a), r * sin(a))
            }
            val sc = 0.92 / pts.maxOf { hypot(it.x, it.y) }
            val p = pts.map { Pt(it.x * sc, it.y * sc) }
            val sig = OddSig.of(OdFig(listOf(poly(p))))
            if (OddSig.axes(sig) == 0 && OddSig.rotOrder(sig) == 1) return p
        }
    }

    fun smoothBlob(rnd: Random, nc: Int, r: Double, lo: Double, convex: Boolean): List<Pt> {
        repeat(80) {
            val pts = List(nc) { val a = 2 * PI * (it + rnd.d(-0.15, 0.15)) / nc; val rr = r * rnd.d(lo, 1.0); Pt(rr * cos(a), rr * sin(a)) }
            if (!convex || OddGeo.isConvex(OddGeo.catmull(pts), 1e-7)) return pts
        }
        return List(nc) { Pt(r * cos(2 * PI * it / nc), r * sin(2 * PI * it / nc)) }
    }

    /** Smooth closed curve with n-fold mirror (dihedral) symmetry: r(t) = R (1 + a cos(n t) + b cos(2 n t)). */
    fun polarBlob(n: Int, r: Double, a: Double, b: Double, phase: Double = 0.0): List<Pt> {
        val m = 4 * n
        return List(m) {
            val t = 2 * PI * it / m
            val rr = r * (1 + a * cos(n * t) + b * cos(2 * n * t)) / (1 + a.coerceAtLeast(0.0) + b.coerceAtLeast(0.0))
            Pt(rr * cos(t + phase), rr * sin(t + phase))
        }
    }

    /** One teardrop petal pointing outward at angle [t]. */
    fun petal(t: Double, len: Double, w: Double, role: Int, color: Int): OdPart {
        val local = listOf(Pt(0.0, -0.10), Pt(w, -0.30 * len), Pt(w * 1.1, -0.64 * len), Pt(0.0, -len), Pt(-w * 1.1, -0.64 * len), Pt(-w, -0.30 * len))
        val a = t + PI / 2
        return blob(local.map { OddXf.rot(it, a) }, role, color)
    }

    fun flower(n: Int, inner: Int, rnd: Random, layers: Boolean): List<OdPart> {
        val out = ArrayList<OdPart>()
        val w = minOf(0.24, 0.9 * tan(PI / n) * 0.40)
        val rot = rnd.nextDouble() * 2 * PI
        for (k in 0 until n) out += petal(rot + 2 * PI * k / n, 0.94, w, ROLE_MAIN, C_MAIN)
        if (layers) for (k in 0 until n) out += petal(rot + 2 * PI * k / n, 0.56, w * 0.62, ROLE_DECOR, C_ALT)
        val o = rnd.nextDouble() * 2 * PI
        for (k in 0 until inner) out += dot(Pt(0.30 * cos(o + 2 * PI * k / inner), 0.30 * sin(o + 2 * PI * k / inner)), 0.055, C_INK, ROLE_INNER)
        out += dot(Pt(0.0, 0.0), 0.085, C_ALT, ROLE_DECOR)
        return out
    }
}
