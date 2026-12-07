package com.akynex.logicmix.domain.visual.x

import kotlin.math.abs

/**
 * Exact number of the field Q(sqrt 2): (a + b*sqrt2) / d, always normalised (d > 0, lowest terms), so equality is structural.
 * All Stage 5B.2 geometry is computed with it: rotations by multiples of 45 degrees stay exact and no pixel/float comparison
 * ever decides a result. [toDouble] exists only for cheap pre-filters and for the future UI.
 */
class Q2 private constructor(val a: Long, val b: Long, val d: Long) : Comparable<Q2> {
    operator fun plus(o: Q2) = of(
        Math.addExact(Math.multiplyExact(a, o.d), Math.multiplyExact(o.a, d)),
        Math.addExact(Math.multiplyExact(b, o.d), Math.multiplyExact(o.b, d)),
        Math.multiplyExact(d, o.d),
    )

    operator fun minus(o: Q2) = this + (-o)
    operator fun unaryMinus() = Q2(-a, -b, d)

    operator fun times(o: Q2) = of(
        Math.addExact(Math.multiplyExact(a, o.a), Math.multiplyExact(2L, Math.multiplyExact(b, o.b))),
        Math.addExact(Math.multiplyExact(a, o.b), Math.multiplyExact(b, o.a)),
        Math.multiplyExact(d, o.d),
    )

    operator fun div(o: Q2): Q2 {
        require(!o.isZero) { "division by zero" }
        val norm = Math.subtractExact(Math.multiplyExact(o.a, o.a), Math.multiplyExact(2L, Math.multiplyExact(o.b, o.b)))
        return this * of(Math.multiplyExact(o.d, o.a), -Math.multiplyExact(o.d, o.b), norm)
    }

    val isZero get() = a == 0L && b == 0L

    fun sign(): Int = when {
        a == 0L && b == 0L -> 0
        a >= 0 && b >= 0 -> 1
        a <= 0 && b <= 0 -> -1
        a > 0 -> if (a * a > 2 * b * b) 1 else -1
        else -> if (2 * b * b > a * a) 1 else -1
    }

    override fun compareTo(other: Q2): Int = (this - other).sign()
    override fun equals(other: Any?) = other is Q2 && a == other.a && b == other.b && d == other.d
    override fun hashCode() = ((a * 31 + b) * 31 + d).hashCode()
    fun abs() = if (sign() < 0) -this else this
    fun toDouble() = (a + b * SQRT2_D) / d
    fun encode() = if (b == 0L && d == 1L) "$a" else "${a}_${b}_$d"
    override fun toString() = encode()

    companion object {
        private const val SQRT2_D = 1.4142135623730951
        val ZERO = Q2(0, 0, 1)
        val ONE = Q2(1, 0, 1)
        val SQRT2 = Q2(0, 1, 1)
        val HALF = Q2(1, 0, 2)

        private fun gcd(x: Long, y: Long): Long { var p = abs(x); var q = abs(y); while (q != 0L) { val t = p % q; p = q; q = t }; return p }

        fun of(a: Long, b: Long = 0, d: Long = 1): Q2 {
            require(d != 0L) { "zero denominator" }
            val s = if (d < 0) -1 else 1
            val g = gcd(gcd(a, b), d)
            return Q2(s * a / g, s * b / g, s * d / g)
        }

        fun of(a: Int, b: Int = 0, d: Int = 1) = of(a.toLong(), b.toLong(), d.toLong())

        fun decode(raw: String): Q2? = runCatching {
            val f = raw.split('_')
            when (f.size) {
                1 -> of(f[0].toLong())
                3 -> of(f[0].toLong(), f[1].toLong(), f[2].toLong().also { require(it != 0L) })
                else -> null
            }
        }.getOrNull()
    }
}

data class Pt(val x: Q2, val y: Q2) : Comparable<Pt> {
    operator fun plus(o: Pt) = Pt(x + o.x, y + o.y)
    operator fun minus(o: Pt) = Pt(x - o.x, y - o.y)
    fun cross(o: Pt) = x * o.y - y * o.x
    fun dot(o: Pt) = x * o.x + y * o.y
    override fun compareTo(other: Pt): Int { val c = x.compareTo(other.x); return if (c != 0) c else y.compareTo(other.y) }
    fun encode() = "${x.encode()},${y.encode()}"

    companion object {
        fun of(x: Int, y: Int) = Pt(Q2.of(x), Q2.of(y))
        fun decode(raw: String): Pt? { val f = raw.split(','); return if (f.size == 2) Pt(Q2.decode(f[0]) ?: return null, Q2.decode(f[1]) ?: return null) else null }
    }
}

/** A simple polygon, counter-clockwise, no repeated or collinear-redundant requirements beyond what [Geo.clean] gives. */
class Poly(val pts: List<Pt>) {
    val size get() = pts.size
    val area: Q2 by lazy(LazyThreadSafetyMode.NONE) { Geo.area(pts) }
    private val bb: DoubleArray by lazy(LazyThreadSafetyMode.NONE) {
        val xs = pts.map { it.x.toDouble() }; val ys = pts.map { it.y.toDouble() }
        doubleArrayOf(xs.min(), ys.min(), xs.max(), ys.max())
    }

    /** Cheap float pre-filter with a safe margin; only ever used to prove two polygons are apart. */
    fun apart(o: Poly) = bb[2] < o.bb[0] - 1e-6 || o.bb[2] < bb[0] - 1e-6 || bb[3] < o.bb[1] - 1e-6 || o.bb[3] < bb[1] - 1e-6
    fun encode() = pts.joinToString(" ") { it.encode() }
    override fun equals(other: Any?) = other is Poly && Geo.key(this) == Geo.key(other) && pts.minOrNull() == other.pts.minOrNull()
    override fun hashCode() = Geo.key(this).hashCode()
}

/** Exact 2D geometry shared by Tangram, Shape Key, Perfect Fit and Dissection. */
object Geo {
    private val H = Q2.HALF * Q2.SQRT2 // sqrt2 / 2
    private val COS = listOf(Q2.ONE, H, Q2.ZERO, -H, -Q2.ONE, -H, Q2.ZERO, H)
    private val SIN = listOf(Q2.ZERO, H, Q2.ONE, H, Q2.ZERO, -H, -Q2.ONE, -H)

    fun poly(vararg xy: Int): Poly = ccw(List(xy.size / 2) { Pt.of(xy[2 * it], xy[2 * it + 1]) })

    /** Twice the signed area. */
    fun area2(pts: List<Pt>): Q2 {
        var s = Q2.ZERO
        for (i in pts.indices) s += pts[i].cross(pts[(i + 1) % pts.size])
        return s
    }

    fun area(pts: List<Pt>): Q2 = area2(pts).abs() * Q2.HALF
    fun ccw(pts: List<Pt>): Poly = Poly(if (area2(pts).sign() < 0) pts.reversed() else pts)

    /** Removes collinear vertices and duplicates; the result has no redundant vertices. */
    fun clean(pts: List<Pt>): List<Pt> {
        var cur = pts.filterIndexed { i, p -> p != pts[(i + 1) % pts.size] }
        var changed = true
        while (changed && cur.size > 2) {
            changed = false
            for (i in cur.indices) {
                val a = cur[(i + cur.size - 1) % cur.size]; val b = cur[i]; val c = cur[(i + 1) % cur.size]
                if ((b - a).cross(c - b).isZero) { cur = cur.filterIndexed { j, _ -> j != i }; changed = true; break }
            }
        }
        return cur
    }

    fun translate(p: Poly, t: Pt) = Poly(p.pts.map { it + t })

    /** k * 45 degrees counter-clockwise about the origin; exact. */
    fun rotate(p: Poly, k: Int): Poly {
        val c = COS[((k % 8) + 8) % 8]; val s = SIN[((k % 8) + 8) % 8]
        return Poly(p.pts.map { Pt(c * it.x - s * it.y, s * it.x + c * it.y) })
    }

    /** Mirror image about the vertical axis; keeps the counter-clockwise order. */
    fun mirror(p: Poly) = Poly(p.pts.map { Pt(-it.x, it.y) }.reversed())

    /** flip, then rotate by [rot] * 45 degrees, then translate. */
    fun place(base: Poly, rot: Int, flip: Boolean, t: Pt): Poly = translate(rotate(if (flip) mirror(base) else base, rot), t)

    /** Translation that puts the lexicographically smallest vertex at the origin, as a canonical start vertex first. */
    fun normalized(p: Poly): List<Pt> {
        val c = clean(p.pts)
        val i0 = c.indices.minByOrNull { c[it] } ?: return emptyList()
        val o = c[i0]
        return List(c.size) { c[(i0 + it) % c.size] - o }
    }

    /** Equal keys <=> the polygons are the same shape in the same orientation (translation only). */
    fun key(p: Poly): String = normalized(p).joinToString(";") { it.encode() }

    /** Every distinct orientation key over rotations [steps] (multiples of 45 degrees) and, optionally, the mirror image. */
    fun orientations(p: Poly, steps: List<Int>, mirror: Boolean): Set<String> {
        val out = linkedSetOf<String>()
        for (f in if (mirror) listOf(false, true) else listOf(false)) for (k in steps) out += key(place(p, k, f, Pt(Q2.ZERO, Q2.ZERO)))
        return out
    }

    /** Congruence under rotations [steps] and optional mirror (translation always allowed). */
    fun congruent(a: Poly, b: Poly, steps: List<Int> = listOf(0, 2, 4, 6), mirror: Boolean = false) = key(b) in orientations(a, steps, mirror)

    /** Number of rotations/reflections (among 8 rotations x 2) that map the polygon onto itself; 1 = no symmetry. */
    fun symmetries(p: Poly): Int {
        val own = key(p)
        var n = 0
        for (f in listOf(false, true)) for (k in 0 until 8) if (key(place(p, k, f, Pt(Q2.ZERO, Q2.ZERO))) == own) n++
        return n
    }

    fun bounds(p: Poly): Pair<Pt, Pt> =
        Pt(p.pts.minOf2 { it.x }, p.pts.minOf2 { it.y }) to Pt(p.pts.maxOf2 { it.x }, p.pts.maxOf2 { it.y })

    private fun <T> List<T>.minOf2(f: (T) -> Q2): Q2 = map(f).reduce { a, b -> if (a <= b) a else b }
    private fun <T> List<T>.maxOf2(f: (T) -> Q2): Q2 = map(f).reduce { a, b -> if (a >= b) a else b }

    private fun lineCross(a: Pt, b: Pt, c: Pt, d: Pt): Pt {
        val r = b - a; val s = d - c
        val t = (c - a).cross(s) / r.cross(s)
        return Pt(a.x + r.x * t, a.y + r.y * t)
    }

    /**
     * Cuts the convex polygon along the infinite line through [a] and [b]. Both halves must have a positive area, otherwise the cut is
     * degenerate (touches only an edge or a vertex, or misses the polygon) and null is returned. The sum of the two areas equals the original.
     */
    fun splitConvex(p: Poly, a: Pt, b: Pt): Pair<Poly, Poly>? {
        val left = ArrayList<Pt>(); val right = ArrayList<Pt>()
        for (i in p.pts.indices) {
            val u = p.pts[i]; val v = p.pts[(i + 1) % p.size]
            val su = (b - a).cross(u - a).sign(); val sv = (b - a).cross(v - a).sign()
            if (su >= 0) left.add(u)
            if (su <= 0) right.add(u)
            if ((su > 0 && sv < 0) || (su < 0 && sv > 0)) { val x = lineCross(u, v, a, b); left.add(x); right.add(x) }
        }
        val l = clean(left); val r = clean(right)
        if (l.size < 3 || r.size < 3) return null
        val pl = Poly(l); val pr = Poly(r)
        if (pl.area.sign() <= 0 || pr.area.sign() <= 0) return null
        return pl to pr
    }

    /** Intersection of the convex polygon [subject] with the convex polygon [clip] (both counter-clockwise); possibly degenerate. */
    fun clipConvex(subject: List<Pt>, clip: List<Pt>): List<Pt> {
        var out = subject
        for (i in clip.indices) {
            if (out.isEmpty()) return out
            val a = clip[i]; val b = clip[(i + 1) % clip.size]
            val inp = out; out = ArrayList()
            for (j in inp.indices) {
                val p = inp[j]; val q = inp[(j + 1) % inp.size]
                val sp = (b - a).cross(p - a).sign(); val sq = (b - a).cross(q - a).sign()
                if (sp >= 0) { out.add(p); if (sq < 0) out.add(lineCross(p, q, a, b)) } else if (sq >= 0) out.add(lineCross(p, q, a, b))
            }
        }
        return out
    }

    /** Area of the common interior of two convex polygons: 0 means they only touch (or are apart). */
    fun overlapArea(a: Poly, b: Poly): Q2 {
        if (a.apart(b)) return Q2.ZERO
        val r = clipConvex(a.pts, b.pts)
        return if (r.size < 3) Q2.ZERO else area(r)
    }

    fun overlaps(a: Poly, b: Poly) = overlapArea(a, b).sign() > 0

    /** Closed containment of a point in a convex polygon (boundary counts). */
    fun contains(p: Poly, q: Pt): Boolean = p.pts.indices.all { (p.pts[(it + 1) % p.size] - p.pts[it]).cross(q - p.pts[it]).sign() >= 0 }

    fun onSegment(a: Pt, b: Pt, q: Pt): Boolean =
        (b - a).cross(q - a).isZero && (q - a).dot(q - b).sign() <= 0

    /** True when the segment p-q runs along an edge of [b] (opposite direction, e.g. a shared wall) over a positive length. */
    fun edgeShared(p: Pt, q: Pt, b: Poly): Boolean {
        val e = q - p
        val len2 = e.dot(e)
        for (j in b.pts.indices) {
            val r = b.pts[j]; val s = b.pts[(j + 1) % b.size]
            if (!e.cross(r - p).isZero || !e.cross(s - p).isZero) continue
            val t1 = (r - p).dot(e) / len2; val t2 = (s - p).dot(e) / len2
            if (t2 >= t1) continue // not opposite
            val lo = if (t2 > Q2.ZERO) t2 else Q2.ZERO; val hi = if (t1 < Q2.ONE) t1 else Q2.ONE
            if (hi > lo) return true
        }
        return false
    }

    /** True when some edges of [a] and [b] run along each other (opposite directions) over a positive length. */
    fun sharesEdge(a: Poly, b: Poly): Boolean {
        if (a.apart(b)) return false
        return a.pts.indices.any { edgeShared(a.pts[it], a.pts[(it + 1) % a.size], b) }
    }

    /**
     * Outline of a union of interior-disjoint polygons: edges are split at every vertex lying on them, shared (opposite) edges cancel
     * and the rest is chained into loops. Counter-clockwise loops are outer boundaries, clockwise ones are holes.
     */
    fun boundary(parts: List<Poly>): List<List<Pt>> {
        val verts = parts.flatMap { it.pts }.toSortedSet()
        val edges = ArrayList<Pair<Pt, Pt>>()
        for (p in parts) for (i in p.pts.indices) {
            val a = p.pts[i]; val b = p.pts[(i + 1) % p.size]
            val on = verts.filter { it != a && it != b && onSegment(a, b, it) }.sortedBy { (it - a).dot(b - a) }
            var cur = a
            for (v in on) { edges += cur to v; cur = v }
            edges += cur to b
        }
        val left = HashMap<Pair<Pt, Pt>, Int>()
        for (e in edges) left.merge(e, 1, Int::plus)
        val live = ArrayList<Pair<Pt, Pt>>()
        for ((e, n) in left) {
            val rev = left[e.second to e.first] ?: 0
            val k = n - rev
            if (k > 0) repeat(k) { live += e }
        }
        live.sortWith(compareBy({ it.first }, { it.second }))
        val byFrom = live.groupBy { it.first }.mapValues { it.value.toMutableList() }
        val loops = ArrayList<List<Pt>>()
        val used = HashSet<Pair<Pt, Pt>>()
        for (start in live) {
            if (!used.add(start)) continue
            val loop = arrayListOf(start.first)
            var cur = start
            while (cur.second != start.first) {
                loop += cur.second
                val nexts = byFrom[cur.second] ?: break
                val nx = nexts.firstOrNull { it !in used } ?: break
                used += nx; cur = nx
            }
            loops += clean(loop)
        }
        return loops
    }

    /** Vertices of the outline loop that are convex corners (interior angle < 180 degrees) of the region. */
    fun convexCorners(loops: List<List<Pt>>): List<Pt> = loops.filter { area2(it).sign() > 0 }.flatMap { l ->
        l.indices.filter { (l[it] - l[(it + l.size - 1) % l.size]).cross(l[(it + 1) % l.size] - l[it]).sign() > 0 }.map { l[it] }
    }
}

/** A planar region given as interior-disjoint convex parts (a target silhouette, a dissection target, a container...). */
class Region(val parts: List<Poly>) {
    val area: Q2 by lazy(LazyThreadSafetyMode.NONE) { parts.fold(Q2.ZERO) { s, p -> s + p.area } }
    val vertices: List<Pt> by lazy(LazyThreadSafetyMode.NONE) { parts.flatMap { it.pts }.toSortedSet().toList() }
    val loops: List<List<Pt>> by lazy(LazyThreadSafetyMode.NONE) { Geo.boundary(parts) }
    val outline: Poly? by lazy(LazyThreadSafetyMode.NONE) { loops.singleOrNull()?.let { Poly(it) } }

    /** Interior of [piece] lies fully inside the region (boundary contact allowed). */
    fun covers(piece: Poly): Boolean {
        var inside = Q2.ZERO
        for (p in parts) inside += Geo.overlapArea(piece, p)
        return inside == piece.area
    }

    fun encode() = parts.joinToString("/") { it.encode() }
}
