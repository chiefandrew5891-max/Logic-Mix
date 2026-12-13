package com.akynex.logicmix.domain.visual.seq

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Vector outlines for every [Motif] in a unit box (centre at 0,0, "up" is -y, extent about 1). Platform independent: the renderer
 * converts the segments once into a cached path, and the offline preview tool reads the very same data.
 * A segment is `[op, coords...]` with op 0 = move, 1 = line, 2 = cubic, 3 = close.
 */
object SeqMotifs {
    private class B {
        val s = ArrayList<DoubleArray>()
        fun m(x: Double, y: Double) = s.add(doubleArrayOf(0.0, x, y))
        fun l(x: Double, y: Double) = s.add(doubleArrayOf(1.0, x, y))
        fun c(a: Double, b: Double, c: Double, d: Double, x: Double, y: Double) = s.add(doubleArrayOf(2.0, a, b, c, d, x, y))
        fun z() = s.add(doubleArrayOf(3.0))
    }

    private const val K = 0.5523

    /** Outline segments; [n] matters only for sectors (their opening angle). */
    fun segs(motif: Motif, form: Int, n: Int = 1): List<DoubleArray> {
        val b = B()
        val f = form.coerceIn(0, 2)
        when (motif) {
            Motif.PETAL -> {
                val w = doubleArrayOf(1.0, 0.68, 1.22)[f]
                b.m(0.0, 0.5); b.c(0.55 * w, 0.2, 0.55 * w, -0.45, 0.12, -0.5); b.c(0.06, -0.4, -0.06, -0.4, -0.12, -0.5)
                b.c(-0.55 * w, -0.45, -0.55 * w, 0.2, 0.0, 0.5); b.z()
            }
            Motif.TEARDROP -> {
                val w = doubleArrayOf(1.0, 0.7, 1.12)[f]
                b.m(0.0, -0.5); b.c(0.1 * w, -0.28, 0.38 * w, -0.12, 0.38 * w, 0.12); b.c(0.38 * w, 0.35, 0.2 * w, 0.5, 0.0, 0.5)
                b.c(-0.2 * w, 0.5, -0.38 * w, 0.35, -0.38 * w, 0.12); b.c(-0.38 * w, -0.12, -0.1 * w, -0.28, 0.0, -0.5); b.z()
            }
            Motif.DIAMOND -> {
                val w = doubleArrayOf(0.32, 0.2, 0.44)[f]
                b.m(0.0, -0.5); b.l(w, 0.0); b.l(0.0, 0.5); b.l(-w, 0.0); b.z()
            }
            Motif.CIRCLE -> {
                val rx = doubleArrayOf(0.46, 0.3, 0.5)[f]; val ry = doubleArrayOf(0.46, 0.46, 0.32)[f]
                b.m(0.0, -ry); b.c(rx * K, -ry, rx, -ry * K, rx, 0.0); b.c(rx, ry * K, rx * K, ry, 0.0, ry)
                b.c(-rx * K, ry, -rx, ry * K, -rx, 0.0); b.c(-rx, -ry * K, -rx * K, -ry, 0.0, -ry); b.z()
            }
            Motif.CRESCENT -> {
                val t = doubleArrayOf(0.14, 0.02, 0.26)[f]
                b.m(-0.5, -0.22); b.c(-0.5, 0.5, 0.5, 0.5, 0.5, -0.22); b.c(0.3, t + 0.05, -0.3, t + 0.05, -0.5, -0.22); b.z()
            }
            Motif.SQUARE -> {
                val h = 0.4; val cr = doubleArrayOf(0.02, 0.13, 0.24)[f]; val k = cr * (1 - K)
                b.m(-h + cr, -h); b.l(h - cr, -h); b.c(h - k, -h, h, -h + k, h, -h + cr); b.l(h, h - cr); b.c(h, h - k, h - k, h, h - cr, h)
                b.l(-h + cr, h); b.c(-h + k, h, -h, h - k, -h, h - cr); b.l(-h, -h + cr); b.c(-h, -h + k, -h + k, -h, -h + cr, -h); b.z()
            }
            Motif.TRAPEZOID -> {
                val t = doubleArrayOf(0.24, 0.1, 0.34)[f]
                b.m(-t, -0.42); b.l(t, -0.42); b.l(0.46, 0.42); b.l(-0.46, 0.42); b.z()
            }
            Motif.TRIANGLE -> {
                val w = doubleArrayOf(0.5, 0.38, 0.58)[f]
                b.m(0.0, -0.46); b.l(w, 0.38); b.l(-w, 0.38); b.z()
            }
            Motif.ARROW -> {
                val w = doubleArrayOf(0.44, 0.3, 0.5)[f]
                b.m(0.0, -0.5); b.l(w, 0.02); b.l(0.16, 0.02); b.l(0.16, 0.5); b.l(-0.16, 0.5); b.l(-0.16, 0.02); b.l(-w, 0.02); b.z()
            }
            Motif.LEAF -> {
                val w = doubleArrayOf(0.5, 0.34, 0.64)[f]
                b.m(0.0, 0.5); b.c(w, 0.22, w * 0.9, -0.3, 0.0, -0.5); b.c(-w * 0.9, -0.3, -w, 0.22, 0.0, 0.5); b.z()
            }
            Motif.COMMA -> {
                val w = doubleArrayOf(1.0, 0.75, 1.2)[f]
                b.m(0.05, -0.5); b.c(0.5 * w, -0.42, 0.52 * w, 0.0, 0.28 * w, 0.3); b.c(0.12 * w, 0.5, -0.2 * w, 0.52, -0.34 * w, 0.28)
                b.c(-0.1 * w, 0.34, 0.12 * w, 0.12, 0.1 * w, -0.1); b.c(0.08 * w, -0.3, -0.12 * w, -0.35, 0.05, -0.5); b.z()
            }
            Motif.BLADE -> {
                val w = doubleArrayOf(1.0, 0.7, 1.2)[f]
                b.m(-0.05, 0.5); b.c(-0.18, 0.1, -0.1, -0.3, 0.46 * w, -0.5); b.c(0.4 * w, -0.1, 0.32 * w, 0.3, -0.05, 0.5); b.z()
            }
            Motif.FLAG -> {
                val h = doubleArrayOf(0.2, 0.1, 0.3)[f]
                b.m(-0.4, -0.5); b.l(-0.28, -0.5); b.l(-0.28, 0.5); b.l(-0.4, 0.5); b.z()
                b.m(-0.28, -0.46); b.c(0.05, -0.5, 0.28, -0.34, 0.48, -0.2 + h * 0.0); b.c(0.28, 0.0 + h, 0.05, 0.04 + h, -0.28, 0.04 + h); b.z()
            }
            Motif.STAR -> {
                val ri = doubleArrayOf(0.5, 0.38, 0.64)[f] * 0.5
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) 0.5 else ri
                    val a = i * PI / 5
                    val x = r * sin(a); val y = -r * cos(a)
                    if (i == 0) b.m(x, y) else b.l(x, y)
                }
                b.z()
            }
            Motif.HEART -> {
                val w = doubleArrayOf(1.0, 0.76, 1.15)[f]
                b.m(0.0, 0.46); b.c(-0.5 * w, 0.1, -0.52 * w, -0.3, -0.25 * w, -0.42); b.c(-0.1 * w, -0.48, 0.0, -0.38, 0.0, -0.28)
                b.c(0.0, -0.38, 0.1 * w, -0.48, 0.25 * w, -0.42); b.c(0.52 * w, -0.3, 0.5 * w, 0.1, 0.0, 0.46); b.z()
            }
            Motif.CLOVER -> {
                val a0 = doubleArrayOf(0.22, 0.08, 0.36)[f]
                val steps = 96
                for (i in 0 until steps) {
                    val th = 2 * PI * i / steps
                    val r = 0.5 * (a0 + (1 - a0) * abs(cos(2 * th)))
                    val x = r * sin(th); val y = -r * cos(th)
                    if (i == 0) b.m(x, y) else b.l(x, y)
                }
                b.z()
            }
            Motif.SECTOR -> sector(b, f, n.coerceAtLeast(2))
        }
        return b.s
    }

    /** Wedge from the centre (unit radius) opening [360/n] degrees upwards; form 1 is a ring sector, form 2 a pointed kite. */
    private fun sector(b: B, f: Int, n: Int) {
        val half = (PI / n) * 0.94
        fun pt(r: Double, a: Double) = doubleArrayOf(r * sin(a), -r * cos(a))
        fun arc(r: Double, from: Double, to: Double, forward: Boolean) {
            val parts = Math.max(1, Math.ceil(abs(to - from) / (PI / 2)).toInt())
            val d = (to - from) / parts
            for (i in 0 until parts) {
                val a0 = from + d * i; val a1 = a0 + d
                val kk = 4.0 / 3.0 * Math.tan((a1 - a0) / 4)
                val p0 = pt(r, a0); val p1 = pt(r, a1)
                b.c(p0[0] + kk * r * cos(a0), p0[1] + kk * r * sin(a0), p1[0] - kk * r * cos(a1), p1[1] - kk * r * sin(a1), p1[0], p1[1])
            }
        }
        when (f) {
            1 -> {
                val ri = 0.36
                val p = pt(ri, -half); b.m(p[0], p[1]); val q = pt(1.0, -half); b.l(q[0], q[1]); arc(1.0, -half, half, true)
                val r2 = pt(ri, half); b.l(r2[0], r2[1]); arc(ri, half, -half, false); b.z()
            }
            2 -> {
                val p = pt(0.9, -half); val q = pt(0.9, half); val tip = pt(1.0, 0.0)
                b.m(0.0, 0.0); b.l(p[0], p[1]); b.l(tip[0], tip[1]); b.l(q[0], q[1]); b.z()
            }
            else -> {
                b.m(0.0, 0.0); val q = pt(1.0, -half); b.l(q[0], q[1]); arc(1.0, -half, half, true); b.z()
            }
        }
    }
}
