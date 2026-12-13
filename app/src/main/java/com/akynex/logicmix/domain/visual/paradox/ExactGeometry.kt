package com.akynex.logicmix.domain.visual.paradox

import kotlin.math.abs

/** Exact rational number on Long; every coordinate used by the paradox puzzles is an integer, so intermediate values stay tiny. */
class Q private constructor(val n: Long, val d: Long) : Comparable<Q> {
    operator fun plus(o: Q) = of(Math.addExact(Math.multiplyExact(n, o.d), Math.multiplyExact(o.n, d)), Math.multiplyExact(d, o.d))
    operator fun minus(o: Q) = of(Math.subtractExact(Math.multiplyExact(n, o.d), Math.multiplyExact(o.n, d)), Math.multiplyExact(d, o.d))
    operator fun times(o: Q) = of(Math.multiplyExact(n, o.n), Math.multiplyExact(d, o.d))
    operator fun div(o: Q) = of(Math.multiplyExact(n, o.d), Math.multiplyExact(d, o.n))
    override fun compareTo(other: Q): Int = Math.multiplyExact(n, other.d).compareTo(Math.multiplyExact(other.n, d))
    override fun equals(other: Any?) = other is Q && n == other.n && d == other.d
    override fun hashCode() = 31 * n.hashCode() + d.hashCode()
    override fun toString() = if (d == 1L) "$n" else "$n/$d"
    fun toDouble() = n.toDouble() / d
    val isZero get() = n == 0L

    companion object {
        val ZERO = Q(0, 1)
        val ONE = Q(1, 1)
        fun of(n: Long, d: Long = 1): Q {
            require(d != 0L) { "zero denominator" }
            val g = gcd(abs(n), abs(d)).coerceAtLeast(1)
            val s = if (d < 0) -1 else 1
            return Q(s * n / g, s * d / g)
        }
        private tailrec fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)
    }
}

data class IPt(val x: Int, val y: Int)

class QPt(val x: Q, val y: Q)

/** Twice the signed shoelace area of an integer polygon. */
fun area2(p: List<IPt>): Long {
    var s = 0L
    for (i in p.indices) { val a = p[i]; val b = p[(i + 1) % p.size]; s += a.x.toLong() * b.y - b.x.toLong() * a.y }
    return s
}

fun area(p: List<IPt>): Q = Q.of(abs(area2(p)), 2)

private fun areaQ(p: List<QPt>): Q {
    if (p.size < 3) return Q.ZERO
    var s = Q.ZERO
    for (i in p.indices) { val a = p[i]; val b = p[(i + 1) % p.size]; s += a.x * b.y - b.x * a.y }
    return if (s < Q.ZERO) Q.ZERO - s / Q.of(2) else s / Q.of(2)
}

/** Area of the intersection of two convex integer polygons (either orientation), by exact Sutherland–Hodgman clipping. */
fun overlapArea(a: List<IPt>, b: List<IPt>): Q {
    val clip = if (area2(b) >= 0) b else b.reversed()
    var out: List<QPt> = a.map { QPt(Q.of(it.x.toLong()), Q.of(it.y.toLong())) }
    for (i in clip.indices) {
        val c1 = clip[i]; val c2 = clip[(i + 1) % clip.size]
        val ex = (c2.x - c1.x).toLong(); val ey = (c2.y - c1.y).toLong()
        fun side(p: QPt): Q = Q.of(ex) * (p.y - Q.of(c1.y.toLong())) - Q.of(ey) * (p.x - Q.of(c1.x.toLong()))
        val input = out
        out = ArrayList()
        if (input.isEmpty()) return Q.ZERO
        for (j in input.indices) {
            val p = input[j]; val q = input[(j + 1) % input.size]
            val sp = side(p); val sq = side(q)
            val pIn = sp >= Q.ZERO; val qIn = sq >= Q.ZERO
            if (pIn) out.add(p)
            if (pIn != qIn) {
                val t = sp / (sp - sq)
                out.add(QPt(p.x + (q.x - p.x) * t, p.y + (q.y - p.y) * t))
            }
        }
    }
    return areaQ(out)
}

/** True when the polygon is convex (all turns the same way, no zero-length edges). */
fun isConvex(p: List<IPt>): Boolean {
    if (p.size < 3) return false
    var sign = 0
    for (i in p.indices) {
        val a = p[i]; val b = p[(i + 1) % p.size]; val c = p[(i + 2) % p.size]
        val cr = (b.x - a.x).toLong() * (c.y - b.y) - (b.y - a.y).toLong() * (c.x - b.x)
        if (cr == 0L) continue
        val s = if (cr > 0) 1 else -1
        if (sign == 0) sign = s else if (s != sign) return false
    }
    return sign != 0
}
