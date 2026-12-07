package com.akynex.logicmix.domain.visual.x

/*
 * Shared spatial kernel for Shadow, Perspective, Three Views and Cube Folding. Pure integer math, no rendering.
 *
 * Coordinate system (right handed): x to the right, y up, z toward the viewer.
 *   front view  = looking from +z:  column = x,         row = H-1-y
 *   side view   = looking from +x:  column = D-1-z,     row = H-1-y   (the front of the body is on the left)
 *   top view    = looking from +y:  column = x,         row = z       (the front of the body is at the bottom)
 * Rotations are proper (det = +1); a mirror is always a separate, explicit operation.
 */

data class V3(val x: Int, val y: Int, val z: Int) {
    operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V3) = V3(x - o.x, y - o.y, z - o.z)
    operator fun unaryMinus() = V3(-x, -y, -z)
    fun dot(o: V3) = x * o.x + y * o.y + z * o.z
    fun enc() = "$x,$y,$z"

    companion object {
        val EX = V3(1, 0, 0)
        val EY = V3(0, 1, 0)
        val EZ = V3(0, 0, 1)

        /** Axis directions in a fixed order: +x, -x, +y, -y, +z, -z. */
        val AXES = listOf(EX, -EX, EY, -EY, EZ, -EZ)
        fun parse(s: String): V3? = s.split(',').let { p -> if (p.size != 3) null else V3(p[0].toIntOrNull() ?: return null, p[1].toIntOrNull() ?: return null, p[2].toIntOrNull() ?: return null) }
    }
}

data class P2(val x: Int, val y: Int)

/** A proper rotation of the cube (one of 24), stored as a row-major 3x3 integer matrix. */
class Rot private constructor(private val m: IntArray) {
    fun apply(v: V3) = V3(m[0] * v.x + m[1] * v.y + m[2] * v.z, m[3] * v.x + m[4] * v.y + m[5] * v.z, m[6] * v.x + m[7] * v.y + m[8] * v.z)

    /** The rotation that applies this one first and [o] second. */
    fun then(o: Rot) = Rot(IntArray(9) { i -> (0..2).sumOf { k -> o.m[i / 3 * 3 + k] * m[k * 3 + i % 3] } })

    fun inverse() = Rot(IntArray(9) { i -> m[i % 3 * 3 + i / 3] })
    fun det() = m[0] * (m[4] * m[8] - m[5] * m[7]) - m[1] * (m[3] * m[8] - m[5] * m[6]) + m[2] * (m[3] * m[7] - m[4] * m[6])
    fun key() = m.joinToString("")
    override fun equals(other: Any?) = other is Rot && m.contentEquals(other.m)
    override fun hashCode() = m.contentHashCode()

    companion object {
        val IDENTITY = Rot(intArrayOf(1, 0, 0, 0, 1, 0, 0, 0, 1))

        /** Quarter turn about +x: y -> z -> -y. */
        val X90 = Rot(intArrayOf(1, 0, 0, 0, 0, -1, 0, 1, 0))

        /** Quarter turn about +y: z -> x -> -z. */
        val Y90 = Rot(intArrayOf(0, 0, 1, 0, 1, 0, -1, 0, 0))

        /** Quarter turn about +z: x -> y -> -x. */
        val Z90 = Rot(intArrayOf(0, -1, 0, 1, 0, 0, 0, 0, 1))

        /** The 24 proper rotations in a fixed (breadth first) order; the index is a stable id. */
        val ALL: List<Rot> by lazy {
            val seen = LinkedHashSet<Rot>().apply { add(IDENTITY) }
            var i = 0
            while (i < seen.size) {
                val r = seen.elementAt(i++)
                for (g in listOf(X90, Y90, Z90)) seen.add(r.then(g))
            }
            seen.toList()
        }

        fun quarter(axis: Int, turns: Int): Rot {
            var r = IDENTITY
            repeat(((turns % 4) + 4) % 4) { r = r.then(listOf(X90, Y90, Z90)[axis]) }
            return r
        }
    }
}

/** Voxel bodies are sets of integer cells; "shape" always means up to translation. */
object Vox {
    fun normalize(b: Set<V3>): Set<V3> {
        if (b.isEmpty()) return b
        val mx = b.minOf { it.x }; val my = b.minOf { it.y }; val mz = b.minOf { it.z }
        return b.mapTo(LinkedHashSet()) { V3(it.x - mx, it.y - my, it.z - mz) }
    }

    fun rotate(b: Set<V3>, r: Rot) = normalize(b.mapTo(LinkedHashSet()) { r.apply(it) })

    /** Reflection in the plane x = 0; this is NOT a rotation and cannot be undone by one. */
    fun mirror(b: Set<V3>) = normalize(b.mapTo(LinkedHashSet()) { V3(-it.x, it.y, it.z) })

    fun key(b: Set<V3>) = normalize(b).sortedWith(compareBy({ it.x }, { it.y }, { it.z })).joinToString(";") { it.enc() }

    fun parse(s: String): Set<V3>? = if (s.isEmpty()) emptySet() else s.split(';').mapTo(LinkedHashSet()) { V3.parse(it) ?: return null }

    /** Same shape after some proper rotation. */
    fun rotEquivalent(a: Set<V3>, b: Set<V3>): Boolean {
        if (a.size != b.size) return false
        val nb = normalize(b)
        return Rot.ALL.any { rotate(a, it) == nb }
    }

    fun canon(b: Set<V3>) = Rot.ALL.minOf { key(rotate(b, it)) }

    fun isChiral(b: Set<V3>) = !rotEquivalent(b, mirror(b))

    /** Number of proper rotations that map the body onto itself (1 = no symmetry). */
    fun symmetries(b: Set<V3>): Int = Rot.ALL.count { rotate(b, it) == normalize(b) }

    fun connected(b: Set<V3>): Boolean {
        if (b.isEmpty()) return false
        val seen = HashSet<V3>().apply { add(b.first()) }
        val q = ArrayDeque(listOf(b.first()))
        while (q.isNotEmpty()) {
            val c = q.removeFirst()
            for (a in V3.AXES) (c + a).let { if (it in b && seen.add(it)) q.addLast(it) }
        }
        return seen.size == b.size
    }

    fun dims(b: Set<V3>) = Triple(b.maxOf { it.x } + 1, b.maxOf { it.y } + 1, b.maxOf { it.z } + 1)

    /** Faces seen by the standard camera: only +x, +y and +z faces without a neighbour; returns (cell, axisIndex 0=x,1=y,2=z). */
    fun visibleFaces(b: Set<V3>): List<Pair<V3, Int>> = b.sortedWith(compareBy({ it.y }, { it.z }, { it.x })).flatMap { c ->
        listOfNotNull(
            if (c + V3.EX !in b) c to 0 else null,
            if (c + V3.EY !in b) c to 1 else null,
            if (c + V3.EZ !in b) c to 2 else null,
        )
    }

    /** Random connected body of [n] cells inside a w x h x d box; null when the box is too small. */
    fun randomBody(rnd: kotlin.random.Random, n: Int, w: Int, h: Int, d: Int): Set<V3>? {
        if (n > w * h * d) return null
        val b = LinkedHashSet<V3>().apply { add(V3(rnd.nextInt(w), rnd.nextInt(h), rnd.nextInt(d))) }
        var guard = 0
        while (b.size < n && guard++ < 400) {
            val c = b.elementAt(rnd.nextInt(b.size)) + V3.AXES[rnd.nextInt(6)]
            if (c.x in 0 until w && c.y in 0 until h && c.z in 0 until d) b.add(c)
        }
        return if (b.size == n) b else null
    }
}

/** Fixed camera for the future renderer: isometric, looking at the body from (+x,+y,+z) toward the origin, y up. */
object IsoCamera { const val YAW_DEG = 45; const val PITCH_DEG_X1000 = 35264 }

/** A 2D boolean mask stored by set bits (row * w + col). */
data class Mask(val w: Int, val h: Int, val on: Set<Int>) {
    fun has(c: Int, r: Int) = c in 0 until w && r in 0 until h && (r * w + c) in on
    fun enc() = "$w,$h," + (0 until w * h).joinToString("") { if (it in on) "1" else "0" }

    companion object {
        fun parse(s: String): Mask? {
            val p = s.split(',')
            if (p.size != 3) return null
            val w = p[0].toIntOrNull() ?: return null
            val h = p[1].toIntOrNull() ?: return null
            if (w !in 1..32 || h !in 1..32 || p[2].length != w * h || p[2].any { it != '0' && it != '1' }) return null
            return Mask(w, h, p[2].indices.filter { p[2][it] == '1' }.toSet())
        }
    }
}

/** Orthographic projections of a body that lives in a w x h x d box, per the conventions above. */
object Views {
    fun front(b: Set<V3>, w: Int, h: Int) = Mask(w, h, b.mapTo(HashSet()) { (h - 1 - it.y) * w + it.x })
    fun side(b: Set<V3>, h: Int, d: Int) = Mask(d, h, b.mapTo(HashSet()) { (h - 1 - it.y) * d + (d - 1 - it.z) })
    fun top(b: Set<V3>, w: Int, d: Int) = Mask(w, d, b.mapTo(HashSet()) { it.z * w + it.x })

    /** The largest body with these three projections; the triple is realizable iff its own projections equal the inputs. */
    fun maximalBody(f: Mask, s: Mask, t: Mask): Set<V3> {
        val w = f.w; val h = f.h; val d = s.w
        val out = LinkedHashSet<V3>()
        for (x in 0 until w) for (y in 0 until h) for (z in 0 until d) {
            if (f.has(x, h - 1 - y) && s.has(d - 1 - z, h - 1 - y) && t.has(x, z)) out.add(V3(x, y, z))
        }
        return out
    }

    fun realizable(f: Mask, s: Mask, t: Mask): Boolean {
        if (f.h != s.h || f.w != t.w || s.w != t.h) return false
        val m = maximalBody(f, s, t)
        return front(m, f.w, f.h) == f && side(m, f.h, s.w) == s && top(m, f.w, s.w) == t
    }
}

/** Oblique parallel-light shadow of voxel centres on the plane z = 0 for light direction (lx, ly, -1). */
object Shadows {
    fun cast(b: Set<V3>, lx: Int, ly: Int): Set<P2> = normalize(b.mapTo(LinkedHashSet()) { P2(it.x + lx * it.z, it.y + ly * it.z) })

    fun normalize(s: Set<P2>): Set<P2> {
        if (s.isEmpty()) return s
        val mx = s.minOf { it.x }; val my = s.minOf { it.y }
        return s.mapTo(LinkedHashSet()) { P2(it.x - mx, it.y - my) }
    }

    fun rot90(s: Set<P2>) = normalize(s.mapTo(LinkedHashSet()) { P2(-it.y, it.x) })
    fun rot(s: Set<P2>, turns: Int): Set<P2> { var r = normalize(s); repeat(((turns % 4) + 4) % 4) { r = rot90(r) }; return r }
    fun mirror(s: Set<P2>) = normalize(s.mapTo(LinkedHashSet()) { P2(-it.x, it.y) })
    fun key(s: Set<P2>) = normalize(s).sortedWith(compareBy({ it.y }, { it.x })).joinToString(";") { "${it.x},${it.y}" }
    fun parse(s: String): Set<P2>? = if (s.isEmpty()) emptySet() else s.split(';').mapTo(LinkedHashSet()) { t -> t.split(',').let { p -> if (p.size != 2) return null else P2(p[0].toIntOrNull() ?: return null, p[1].toIntOrNull() ?: return null) } }
    fun connected(s: Set<P2>): Boolean {
        if (s.isEmpty()) return false
        val seen = HashSet<P2>().apply { add(s.first()) }
        val q = ArrayDeque(listOf(s.first()))
        while (q.isNotEmpty()) {
            val c = q.removeFirst()
            for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) P2(c.x + dx, c.y + dy).let { if (it in s && seen.add(it)) q.addLast(it) }
        }
        return seen.size == s.size
    }
}

/** One-answer multiple choice shared by Shadow, Perspective and Cube Folding. */
interface ChoicePuzzle : VxPuzzle {
    val optionCount: Int
    val correct: Int
}

/** [wrong] holds options the player already tried; [done] is true only after the correct pick. */
data class ChoiceState(val wrong: Set<Int> = emptySet(), val done: Boolean = false)

abstract class ChoiceRules<P : ChoicePuzzle> : VxRules<P, ChoiceState, Int> {
    override fun initial(p: P) = ChoiceState()

    override fun apply(p: P, s: ChoiceState, a: Int): ChoiceState? = when {
        s.done || a !in 0 until p.optionCount || a in s.wrong -> null
        a == p.correct -> s.copy(done = true)
        else -> s.copy(wrong = s.wrong + a)
    }

    override fun isSolved(p: P, s: ChoiceState) = s.done
    override fun solution(p: P) = listOf(p.correct)
    override fun encode(p: P, s: ChoiceState) = s.wrong.sorted().joinToString(".") + "/" + (if (s.done) "1" else "0")

    override fun decode(p: P, raw: String): ChoiceState? {
        val f = raw.split('/')
        if (f.size != 2 || f[1] !in listOf("0", "1")) return null
        val wrong = if (f[0].isEmpty()) emptySet() else f[0].split('.').map { it.toIntOrNull() ?: return null }.toSet()
        if (wrong.any { it !in 0 until p.optionCount || it == p.correct }) return null
        return ChoiceState(wrong, f[1] == "1")
    }

    final override fun hint(p: P, s: ChoiceState, level: Int): VxHint? = if (level == 3) eliminate(p, s) else specific(p, s, level)

    /** Hints 1 and 2, mechanic specific. */
    protected abstract fun specific(p: P, s: ChoiceState, level: Int): VxHint?

    /** Hint 3: marks one wrong option (the board is untouched); useful only while at least three options remain. */
    private fun eliminate(p: P, s: ChoiceState): VxHint? {
        val live = (0 until p.optionCount).filter { it !in s.wrong }
        if (live.size < 3) return null
        return VxHint(3, "vx.hint.eliminate", listOf(live.first { it != p.correct }))
    }
}
