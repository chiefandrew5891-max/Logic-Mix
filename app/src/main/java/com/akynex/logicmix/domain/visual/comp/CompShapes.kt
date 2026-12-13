package com.akynex.logicmix.domain.visual.comp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The shape library. Each kind is a unit-size contour (extent about 1 around the origin, y down) built mathematically; [place] puts it in the field.
 * Cell figures are deliberately absent: Composition works on free geometry (curves, stars, petals, rings and other outlines with holes).
 */
object CompShapes {
    val kinds = listOf(
        "circle", "ellipse", "square", "rect", "rhombus", "triangle", "hexagon", "pentagon", "star5", "star6", "star8",
        "ring", "frame", "target", "crescent", "flower5", "flower6", "leaf", "drop", "blob", "cross", "ell", "arrow", "bolt", "heart", "moon2",
    )

    private fun ngon(n: Int, r: Double = 1.0, a0: Double = -PI / 2) = List(n) { P(r * cos(a0 + 2 * PI * it / n), r * sin(a0 + 2 * PI * it / n)) }
    private fun poly(vararg xy: Double) = List(xy.size / 2) { P(xy[2 * it], xy[2 * it + 1]) }
    private fun polar(n: Int, f: (Double) -> Double) = List(n) { val t = 2 * PI * it / n; val r = f(t); P(r * cos(t), r * sin(t)) }
    private fun circle(r: Double, cx: Double = 0.0, cy: Double = 0.0) = ngon(64, r, 0.0).map { P(it.x + cx, it.y + cy) }
    private fun star(n: Int, inner: Double) = List(2 * n) { val r = if (it % 2 == 0) 1.0 else inner; val t = -PI / 2 + PI * it / n; P(r * cos(t), r * sin(t)) }

    fun make(kind: String, v: Int = 0): Region = when (kind) {
        "circle" -> Region(listOf(circle(1.0)))
        "ellipse" -> Region(listOf(circle(1.0).map { P(it.x, it.y * 0.58) }))
        "square" -> Region(listOf(poly(-0.82, -0.82, 0.82, -0.82, 0.82, 0.82, -0.82, 0.82)))
        "rect" -> Region(listOf(poly(-1.0, -0.55, 1.0, -0.55, 1.0, 0.55, -1.0, 0.55)))
        "rhombus" -> Region(listOf(poly(0.0, -1.0, 0.72, 0.0, 0.0, 1.0, -0.72, 0.0)))
        "triangle" -> Region(listOf(poly(0.0, -1.0, 0.95, 0.72, -0.95, 0.72)))
        "hexagon" -> Region(listOf(ngon(6, 1.0, 0.0)))
        "pentagon" -> Region(listOf(ngon(5)))
        "star5" -> Region(listOf(star(5, 0.42)))
        "star6" -> Region(listOf(star(6, 0.52)))
        "star8" -> Region(listOf(star(8, 0.62)))
        "ring" -> Region(listOf(circle(1.0), circle(0.55)))
        "frame" -> Region(listOf(poly(-0.88, -0.88, 0.88, -0.88, 0.88, 0.88, -0.88, 0.88), circle(0.5)))
        "target" -> Region(listOf(circle(1.0), circle(0.7), circle(0.38)))
        "crescent" -> CompGeom.op(Region(listOf(circle(1.0))), Region(listOf(circle(0.82, 0.5, -0.12))), CompOp.DIFF)
        "moon2" -> CompGeom.op(Region(listOf(circle(1.0))), Region(listOf(circle(0.75, 0.62, 0.28))), CompOp.DIFF)
        "flower5" -> Region(listOf(polar(120) { 0.42 + 0.58 * (0.5 + 0.5 * cos(5 * it)) }))
        "flower6" -> Region(listOf(polar(120) { 0.4 + 0.6 * (0.5 + 0.5 * cos(6 * it)) }))
        "leaf" -> Region(listOf(leaf()))
        "drop" -> Region(listOf(List(72) { val t = 2 * PI * it / 72; P(0.78 * sin(t) * sin(t / 2), -cos(t)) }))
        "blob" -> Region(listOf(blob(v)))
        "cross" -> Region(listOf(poly(-0.3, -1.0, 0.3, -1.0, 0.3, -0.3, 1.0, -0.3, 1.0, 0.3, 0.3, 0.3, 0.3, 1.0, -0.3, 1.0, -0.3, 0.3, -1.0, 0.3, -1.0, -0.3, -0.3, -0.3)))
        "ell" -> Region(listOf(poly(-0.8, -1.0, -0.2, -1.0, -0.2, 0.4, 0.9, 0.4, 0.9, 1.0, -0.8, 1.0)))
        "arrow" -> Region(listOf(poly(-1.0, -0.28, 0.1, -0.28, 0.1, -0.75, 1.0, 0.0, 0.1, 0.75, 0.1, 0.28, -1.0, 0.28)))
        "bolt" -> Region(listOf(poly(0.15, -1.0, -0.65, 0.12, -0.05, 0.12, -0.25, 1.0, 0.7, -0.2, 0.05, -0.2, 0.55, -1.0)))
        "heart" -> Region(listOf(List(96) { val t = 2 * PI * it / 96; P(16 * sin(t).let { s -> s * s * s } / 17.0, -(13 * cos(t) - 5 * cos(2 * t) - 2 * cos(3 * t) - cos(4 * t)) / 17.0 + 0.1) }))
        else -> error("unknown shape kind $kind")
    }

    private fun leaf(): List<P> {
        val n = 40
        val top = List(n + 1) { val t = it.toDouble() / n; P(-1.0 + 2 * t, -0.62 * sin(PI * t) * (1 - 0.35 * t)) }
        val bottom = List(n - 1) { val t = 1 - (it + 1).toDouble() / n; P(-1.0 + 2 * t, 0.28 * sin(PI * t)) }
        return top + bottom
    }

    /** A smooth star-shaped blob: a few low harmonics with fixed, seed-derived amplitudes and phases. */
    private fun blob(v: Int): List<P> {
        val h = { k: Int -> ((v * 7919 + k * 104729) % 1000) / 1000.0 }
        return polar(72) { t -> 0.78 + 0.14 * cos(2 * t + 6.28 * h(1)) + 0.12 * cos(3 * t + 6.28 * h(2)) + 0.06 * cos(5 * t + 6.28 * h(3)) }
    }

    /** Scales by [radius], turns by [deg] (clockwise), optionally mirrors first, and centres at ([cx], [cy]). */
    fun place(r: Region, radius: Double, deg: Double, mirror: Boolean, cx: Double, cy: Double): Region {
        val c = cos(Math.toRadians(deg)); val s = sin(Math.toRadians(deg))
        return r.map { p ->
            val x = (if (mirror) -p.x else p.x) * radius; val y = p.y * radius
            P(cx + x * c - y * s, cy + x * s + y * c)
        }
    }

    fun holes(kind: String) = make(kind).rings.size - 1
}
