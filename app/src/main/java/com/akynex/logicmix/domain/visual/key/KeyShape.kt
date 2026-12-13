package com.akynex.logicmix.domain.visual.key

import com.akynex.logicmix.domain.visual.comp.CompGeom
import com.akynex.logicmix.domain.visual.comp.CompOp
import com.akynex.logicmix.domain.visual.comp.P
import com.akynex.logicmix.domain.visual.comp.Region
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/** One harmonic of a smooth star-shaped contour: r(t) = r0 + sum amp_k * r0 * cos(k t + phase_k). */
data class Harm(val k: Int, val amp: Double, val phase: Double)

/**
 * A parametric closed outline in its own coordinates. The parameters are kept (they are what the distractor generator edits); the polygon used for
 * geometry and drawing is produced by [ring] with an adaptive chord error of at most [KeyGeom.FLAT] units for circular arcs and Bezier curves.
 */
sealed interface KeyShape {
    fun ring(): List<P>

    data class Circle(val r: Double) : KeyShape { override fun ring() = KeyCurves.ellipse(r, r) }
    data class Ellipse(val rx: Double, val ry: Double) : KeyShape { override fun ring() = KeyCurves.ellipse(rx, ry) }
    data class Rect(val w: Double, val h: Double) : KeyShape {
        override fun ring() = listOf(P(-w / 2, -h / 2), P(w / 2, -h / 2), P(w / 2, h / 2), P(-w / 2, h / 2))
    }
    data class Poly(val pts: List<P>) : KeyShape { override fun ring() = pts }

    /** A polygon whose corner i is rounded by a tangent arc of radius radii[i] (0 keeps the corner sharp). */
    data class RPoly(val pts: List<P>, val radii: List<Double>) : KeyShape { override fun ring() = KeyCurves.rounded(pts, radii) }

    /** Star-shaped smooth contour around the origin: radius r0 modulated by [harm]. */
    data class Polar(val r0: Double, val harm: List<Harm>) : KeyShape {
        override fun ring() = KeyCurves.polar(r0) { t -> 1.0 + harm.sumOf { it.amp * cos(it.k * t + it.phase) } }
    }

    /** An Archimedean spiral turn from radius r0 to r1 closed by a radial step: a stepped, snail-like section. */
    data class Spiral(val r0: Double, val r1: Double) : KeyShape {
        override fun ring() = KeyCurves.polar(1.0) { t -> (r0 + (r1 - r0) * t / (2 * PI)) }
    }

    /** A vertical bar whose axis follows amp * sin(2 pi * periods * y / len + phase); [width] is measured horizontally. */
    data class Wave(val len: Double, val width: Double, val amp: Double, val periods: Double, val phase: Double) : KeyShape {
        override fun ring() = KeyCurves.wave(len, width, amp, periods, phase)
    }

    /** SVG-like path with absolute commands M, L, Q, C, Z (space separated numbers). */
    data class Bez(val d: String) : KeyShape { override fun ring() = KeyCurves.path(d) }
}

object KeyCurves {
    fun ellipse(rx: Double, ry: Double): List<P> {
        val r = max(rx, ry)
        val n = max(24, ceil(PI / acos(1 - KeyGeom.FLAT / r)).toInt())
        return List(n) { val t = 2 * PI * it / n; P(rx * cos(t), ry * sin(t)) }
    }

    fun polar(r0: Double, f: (Double) -> Double): List<P> {
        val n = 240
        return List(n) { val t = 2 * PI * it / n; val r = r0 * f(t); P(r * cos(t), r * sin(t)) }
    }

    fun wave(len: Double, width: Double, amp: Double, periods: Double, phase: Double): List<P> {
        val n = 64
        val ys = List(n + 1) { -len / 2 + len * it / n }
        val xc = { y: Double -> amp * sin(2 * PI * periods * (y + len / 2) / len + phase) }
        val right = ys.map { P(xc(it) + width / 2, it) }
        val left = ys.reversed().map { P(xc(it) - width / 2, it) }
        return right + left
    }

    private fun cubic(p0: P, p1: P, p2: P, p3: P, out: MutableList<P>, depth: Int = 0) {
        fun dist(p: P): Double {
            val dx = p3.x - p0.x; val dy = p3.y - p0.y
            val l = hypot(dx, dy)
            return if (l < 1e-9) hypot(p.x - p0.x, p.y - p0.y) else kotlin.math.abs((p.x - p0.x) * dy - (p.y - p0.y) * dx) / l
        }
        if (depth >= 12 || max(dist(p1), dist(p2)) <= KeyGeom.FLAT) { out.add(p3); return }
        fun mid(a: P, b: P) = P((a.x + b.x) / 2, (a.y + b.y) / 2)
        val a = mid(p0, p1); val b = mid(p1, p2); val c = mid(p2, p3)
        val d = mid(a, b); val e = mid(b, c); val m = mid(d, e)
        cubic(p0, a, d, m, out, depth + 1); cubic(m, e, c, p3, out, depth + 1)
    }

    fun path(d: String): List<P> {
        val t = d.trim().split(Regex("[\\s,]+"))
        var i = 0
        val out = ArrayList<P>()
        var cur = P(0.0, 0.0)
        fun num() = t[i++].toDouble()
        while (i < t.size) {
            when (t[i++]) {
                "M" -> { cur = P(num(), num()); out.add(cur) }
                "L" -> { cur = P(num(), num()); out.add(cur) }
                "Q" -> {
                    val q = P(num(), num()); val e = P(num(), num())
                    cubic(cur, P(cur.x + 2.0 / 3 * (q.x - cur.x), cur.y + 2.0 / 3 * (q.y - cur.y)), P(e.x + 2.0 / 3 * (q.x - e.x), e.y + 2.0 / 3 * (q.y - e.y)), e, out)
                    cur = e
                }
                "C" -> { val a = P(num(), num()); val b = P(num(), num()); val e = P(num(), num()); cubic(cur, a, b, e, out); cur = e }
                "Z" -> {}
                else -> error("bad path command in $d")
            }
        }
        if (out.size > 1 && hypot(out.first().x - out.last().x, out.first().y - out.last().y) < 1e-9) out.removeAt(out.size - 1)
        return out
    }

    /** Polygon with tangent-arc corners; each arc is flattened to the global chord error. */
    fun rounded(pts: List<P>, radii: List<Double>): List<P> {
        val n = pts.size
        val out = ArrayList<P>()
        for (i in 0 until n) {
            val v = pts[i]; val pv = pts[(i + n - 1) % n]; val nx = pts[(i + 1) % n]
            val r = radii[i]
            if (r <= 1e-9) { out.add(v); continue }
            val l1 = hypot(pv.x - v.x, pv.y - v.y); val l2 = hypot(nx.x - v.x, nx.y - v.y)
            val d1 = P((pv.x - v.x) / l1, (pv.y - v.y) / l1); val d2 = P((nx.x - v.x) / l2, (nx.y - v.y) / l2)
            val cosA = (d1.x * d2.x + d1.y * d2.y).coerceIn(-1.0, 1.0)
            val ang = acos(cosA)
            if (ang < 1e-3 || ang > PI - 1e-3) { out.add(v); continue }
            val tn = tan(ang / 2)
            val tl = min(r / tn, 0.5 * min(l1, l2))
            val rr = tl * tn
            val s = P(v.x + d1.x * tl, v.y + d1.y * tl); val e = P(v.x + d2.x * tl, v.y + d2.y * tl)
            val bx = d1.x + d2.x; val by = d1.y + d2.y; val bl = hypot(bx, by)
            val cdist = rr / kotlin.math.sin(ang / 2)
            val c = P(v.x + bx / bl * cdist, v.y + by / bl * cdist)
            var a0 = atan2(s.y - c.y, s.x - c.x); val a1 = atan2(e.y - c.y, e.x - c.x)
            var da = a1 - a0
            while (da > PI) da -= 2 * PI
            while (da < -PI) da += 2 * PI
            val steps = max(2, ceil(Math.abs(da) / (2 * acos(1 - KeyGeom.FLAT / rr))).toInt())
            for (k in 0..steps) { val a = a0 + da * k / steps; out.add(P(c.x + rr * cos(a), c.y + rr * sin(a))) }
        }
        return out
    }
}

/** A shape placed in the profile: scaled (sx, sy), turned by [rot] degrees, moved to ([x], [y]); [add] unites it with the profile, otherwise it is cut out. */
data class KeyPart(val add: Boolean, val shape: KeyShape, val x: Double = 0.0, val y: Double = 0.0, val rot: Double = 0.0, val sx: Double = 1.0, val sy: Double = 1.0) {
    fun ring(jitter: Int = 0): List<P> {
        val c = cos(Math.toRadians(rot)); val s = sin(Math.toRadians(rot))
        val jx = 0.0137 * jitter; val jy = 0.0071 * jitter
        return shape.ring().map { p ->
            val ux = p.x * sx; val uy = p.y * sy
            P(x + jx + ux * c - uy * s, y + jy + ux * s + uy * c)
        }
    }
}

/** A profile recipe: [parts] in order, the first one adds the base shape. */
class KeyDef(val id: String, val name: String, val family: String, val parts: List<KeyPart>) {
    fun with(parts: List<KeyPart>) = KeyDef(id, name, family, parts)
}

/** Centre and scale that move a base profile into the field: centroid at the field centre, farthest point at [KeyGeom.R0]. Variants reuse the base's norm so size never differs. */
class KeyNorm(val cx: Double, val cy: Double, val s: Double) {
    fun apply(r: Region) = r.map { P((it.x - cx) * s + KeyGeom.C, (it.y - cy) * s + KeyGeom.C) }
}

object KeyBuilder {
    /** Raw (unnormalised) region of the recipe, or null when the parts do not make one simple ring. Parts are shifted by a tiny index-dependent amount so edges are never collinear. */
    fun raw(parts: List<KeyPart>): Region? {
        var acc: Region? = null
        parts.forEachIndexed { i, p ->
            val r = Region(listOf(p.ring(i)))
            acc = if (acc == null) r else CompGeom.op(acc!!, r, if (p.add) CompOp.UNION else CompOp.DIFF)
            if (acc!!.isEmpty) return null
        }
        val rings = acc!!.rings.map { CompGeom.simplify(it, 1e-7) }.filter { KeyGeom.area(it) > 1.0 }
        if (rings.size != 1 || rings[0].size < 3) return null
        return if (KeyGeom.isSimple(rings[0])) Region(rings) else null
    }

    fun norm(base: Region): KeyNorm {
        val ring = base.rings[0]
        val c = KeyGeom.centroid(ring)
        val rmax = ring.maxOf { hypot(it.x - c.x, it.y - c.y) }
        return KeyNorm(c.x, c.y, KeyGeom.R0 / rmax)
    }
}
