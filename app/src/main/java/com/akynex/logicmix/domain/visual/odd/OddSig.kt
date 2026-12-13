package com.akynex.logicmix.domain.visual.odd

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.round
import kotlin.math.sin

/** A labelled point: the figure's geometry reduced to what a rigid motion must preserve. Hues are NOT part of the label (a recoloured copy is the same figure). */
class Lp(val x: Double, val y: Double, val label: String)

/**
 * Exact (tolerance 0.02) geometric comparison on [Lp] sets: congruence under rotation and optionally reflection, axes of mirror symmetry and the
 * order of rotational symmetry. All centred on the centroid of the point set, so figures need not be drawn around the same origin.
 */
object OddSig {
    private const val EPS = 0.02

    /** Stand-in for "infinitely many" axes/rotations: a figure made only of centred circles. */
    const val CIRCLE = 99

    private fun q(v: Double) = round(v * 100).toInt()

    fun of(f: OdFig): List<Lp> {
        val out = ArrayList<Lp>()
        for (p in f.parts) {
            val tag = "${p.role}${if (p.fill) 'f' else 'o'}${if (p.color == C_MAIN || p.color == C_ALT) 'h' else p.color.toString()}"
            when (p.k) {
                K.POLY, K.BLOB, K.LINE -> {
                    val closed = p.k != K.LINE
                    val n = p.pts.size
                    for (i in 0 until n) {
                        out += Lp(p.pts[i].x, p.pts[i].y, "${p.k}v$tag")
                        if (closed || i < n - 1) { val b = p.pts[(i + 1) % n]; out += Lp((p.pts[i].x + b.x) / 2, (p.pts[i].y + b.y) / 2, "${p.k}m$tag") }
                    }
                }
                K.ELLIPSE -> {
                    val c = p.pts[0]
                    if (OddGeo.same(p.r, p.r2, 1e-4)) out += Lp(c.x, c.y, "O${q(p.r)}$tag")
                    else {
                        out += Lp(c.x, c.y, "E${q(p.r)}_${q(p.r2)}$tag")
                        val ax = OddXf.rot(Pt(p.r, 0.0), p.ang); val bx = OddXf.rot(Pt(0.0, p.r2), p.ang)
                        out += Lp(c.x + ax.x, c.y + ax.y, "Ea$tag"); out += Lp(c.x - ax.x, c.y - ax.y, "Ea$tag")
                        out += Lp(c.x + bx.x, c.y + bx.y, "Eb$tag"); out += Lp(c.x - bx.x, c.y - bx.y, "Eb$tag")
                    }
                }
                K.DOT -> out += Lp(p.pts[0].x, p.pts[0].y, "D${q(p.r)}$tag")
                K.RING -> out += Lp(p.pts[0].x, p.pts[0].y, "R${q(p.r)}$tag")
                K.SEG -> { out += Lp(p.pts[0].x, p.pts[0].y, "S$tag"); out += Lp(p.pts[1].x, p.pts[1].y, "S$tag"); out += Lp((p.pts[0].x + p.pts[1].x) / 2, (p.pts[0].y + p.pts[1].y) / 2, "s$tag") }
                K.ARROW -> { out += Lp(p.pts[0].x, p.pts[0].y, "At$tag"); out += Lp(p.pts[1].x, p.pts[1].y, "Ah$tag"); out += Lp((p.pts[0].x + p.pts[1].x) / 2, (p.pts[0].y + p.pts[1].y) / 2, "Am$tag") }
            }
        }
        return out
    }

    private fun centred(p: List<Lp>): List<Lp> {
        if (p.isEmpty()) return p
        val cx = p.sumOf { it.x } / p.size; val cy = p.sumOf { it.y } / p.size
        return p.map { Lp(it.x - cx, it.y - cy, it.label) }
    }

    private fun rotate(p: List<Lp>, a: Double): List<Lp> { val c = cos(a); val s = sin(a); return p.map { Lp(it.x * c - it.y * s, it.x * s + it.y * c, it.label) } }
    private fun flipX(p: List<Lp>) = p.map { Lp(-it.x, it.y, it.label) }
    private fun reflect(p: List<Lp>, phi: Double): List<Lp> { val c = cos(2 * phi); val s = sin(2 * phi); return p.map { Lp(it.x * c + it.y * s, it.x * s - it.y * c, it.label) } }

    private fun matches(a: List<Lp>, b: List<Lp>, eps: Double = EPS): Boolean {
        if (a.size != b.size) return false
        val used = BooleanArray(b.size)
        for (p in a) {
            var found = -1
            for (j in b.indices) if (!used[j] && b[j].label == p.label && hypot(b[j].x - p.x, b[j].y - p.y) < eps) { found = j; break }
            if (found < 0) return false
            used[found] = true
        }
        return true
    }

    /** A far-from-centre point whose label is rare: rotations are tried only against points of the same label. */
    private fun anchor(p: List<Lp>): Lp? {
        val far = p.filter { hypot(it.x, it.y) > 0.06 }
        if (far.isEmpty()) return null
        val count = far.groupingBy { it.label }.eachCount()
        return far.minWith(compareBy<Lp> { count[it.label]!! }.thenByDescending { hypot(it.x, it.y) })
    }

    /** [eps] is the matching tolerance; a large one answers "is it nearly congruent?", used to keep mirror tasks clearly chiral. */
    fun congruent(a0: List<Lp>, b0: List<Lp>, mirror: Boolean, eps: Double = EPS): Boolean {
        if (a0.size != b0.size) return false
        val a = centred(if (mirror) flipX(a0) else a0); val b = centred(b0)
        val an = anchor(a) ?: return matches(a, b, eps)
        val ra = hypot(an.x, an.y); val ta = atan2(an.y, an.x)
        for (q in b) {
            if (q.label != an.label || kotlin.math.abs(hypot(q.x, q.y) - ra) > eps) continue
            if (matches(rotate(a, atan2(q.y, q.x) - ta), b, eps)) return true
        }
        return false
    }

    /** Number of mirror axes through the centroid. */
    fun axes(p0: List<Lp>): Int {
        val p = centred(p0)
        val far = p.filter { hypot(it.x, it.y) > 0.06 }
        if (far.isEmpty()) return CIRCLE
        val cands = HashSet<Int>()
        fun add(phi: Double) { cands += Math.floorMod(round(phi * 1000).toInt(), round(PI * 1000).toInt()) }
        for (i in far.indices) {
            add(atan2(far[i].y, far[i].x))
            for (j in i + 1 until far.size) if (far[i].label == far[j].label && kotlin.math.abs(hypot(far[i].x, far[i].y) - hypot(far[j].x, far[j].y)) < EPS)
                add((atan2(far[i].y, far[i].x) + atan2(far[j].y, far[j].x)) / 2)
        }
        val ok = ArrayList<Double>()
        for (c in cands) {
            val phi = c / 1000.0
            if (matches(reflect(p, phi), p) && ok.none { kotlin.math.abs(it - phi) < 0.01 || kotlin.math.abs(it - phi) > PI - 0.01 }) ok += phi
        }
        return ok.size
    }

    /** Order of the rotation group (1 = none). */
    fun rotOrder(p0: List<Lp>): Int {
        val p = centred(p0)
        val an = anchor(p) ?: return CIRCLE
        val ra = hypot(an.x, an.y); val ta = atan2(an.y, an.x)
        var n = 0
        for (q in p) {
            if (q.label != an.label || kotlin.math.abs(hypot(q.x, q.y) - ra) > EPS) continue
            if (matches(rotate(p, atan2(q.y, q.x) - ta), p)) n++
        }
        return n.coerceAtLeast(1)
    }
}
