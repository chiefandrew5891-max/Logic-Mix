package com.akynex.logicmix.domain.visual.key

import com.akynex.logicmix.domain.visual.comp.P
import com.akynex.logicmix.domain.visual.x.SearchBudget
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Decorative bow of the key. It never takes part in the maths of the task: only the section of the bit does. */
enum class KeyHandle { RING, LOZENGE, CLOVER, QUATREFOIL }

/**
 * The 25 Keyhole V3 tasks (`k3-` ids), five per level D1..D5 with 5/6/6/8/10 locks: one mechanical bit ([KeyBits]) and four sections of the owner's
 * library ([KeyLibrary]) per level; the wrong locks of a task are close relatives of the right one. The levels fix view and turn: D1 same view; D2 turned by 90;
 * D3 seen from the back (mirrored); D4 mirrored and upside down; D5 mirrored and turned by 135.
 */
object KeyV3Catalog {

    /** Spec profile index: 0..4 are the mechanical bits [KeyBits], 5..24 the library families [KeyLibrary] (index - 5 is the family). */
    private const val LIB = 5
    private val handles = KeyHandle.values()

    private class Plan(val view: KeyView, val angle: Double, val locks: Int)
    private val levels = listOf(
        Plan(KeyView.FRONT, 0.0, 5), Plan(KeyView.FRONT, 90.0, 6), Plan(KeyView.BACK, 0.0, 6), Plan(KeyView.BACK, 180.0, 8), Plan(KeyView.BACK, 135.0, 10),
    )

    /** 25 tasks, five per level: the legacy bit of the level first, then four library families. Ids k3-001..k3-025 in level order. */
    val specs: List<KeySpec> = List(25) { n ->
        val lv = n / 5; val k = n % 5; val p = levels[lv]
        val prof = if (k == 0) lv else LIB + KeyLibrary.byLevel[lv][k - 1]
        KeySpec("k3-%03d".format(n + 1), lv + 1, prof, p.view, p.angle, 9100L + n * 7919L, p.locks, true)
    }

    fun handle(spec: KeySpec): KeyHandle = handles[spec.id.substringBefore("-r").takeLast(3).toInt() % handles.size]
    fun isV3(task: KeyTask) = task.id.startsWith("k3-")

    /**
     * A new task of the same level after a defeat: the next of the other four tasks of the level (another key, section and set of locks), with
     * a fresh seed so even a repeated family gets other wrong locks and another place of the right one.
     */
    fun replacement(prev: KeySpec, round: Int): KeyTask? {
        val baseId = prev.id.substringBefore("-r")
        val peers = specs.filter { it.level == prev.level }
        val at = peers.indexOfFirst { it.id == baseId }
        for (k in 1 until peers.size) {
            val b = peers[(at + k) % peers.size]
            val s = KeySpec("${b.id}-r$round", b.level, b.profile, b.view, b.angle, b.seed * 31 + round * 7919L, b.locks, true)
            generate(s, SearchBudget(200_000, 30_000))?.let { return it }
        }
        return null
    }

    private fun generate(spec: KeySpec, budget: SearchBudget): KeyTask? =
        if (spec.profile >= LIB) KeyLibrary.generate(spec, spec.profile - LIB, budget) else KeyGenerator.generate(spec, budget, KeyBits.all[spec.profile])

    fun spec(id: String): KeySpec? = specs.firstOrNull { it.id.equals(id.trim(), true) }

    private const val CACHE = 6
    private val cache = object : LinkedHashMap<String, KeyTask>(16, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, KeyTask>?) = size > CACHE
    }

    /** Builds (or returns the cached) task; heavy, so call off the main thread. Null if the budget ran out. */
    fun task(spec: KeySpec, budget: SearchBudget = SearchBudget(200_000, 30_000)): KeyTask? {
        synchronized(cache) { cache[spec.id]?.let { return it } }
        val t = generate(spec, budget) ?: return null
        synchronized(cache) { cache[spec.id] = t }
        return t
    }
}

/** One painted face of the key in screen units. [shade] is the light 0..1; [holes] are cut out of [poly]. */
class KeyFace(val poly: List<P>, val shade: Double, val holes: List<List<P>> = emptyList(), val cap: Boolean = false)

/** All faces of the key from far to near, in screen units, and its box. [scale] maps field units of the section to scene units. */
class KeyScene(val faces: List<KeyFace>, val cam: KeyCamera, val scale: Double, val minX: Double, val minY: Double, val maxX: Double, val maxY: Double) {
    val width get() = maxX - minX
    val height get() = maxY - minY

    /** Screen position of a point of the section (field units) on the tip face; used to put hint markers on the key. */
    fun onTip(p: P): P = cam.screen((p.x - KeyGeom.C) * scale, (p.y - KeyGeom.C) * scale, 0.0)
}

/**
 * The key as one spatial object. Bit, shaft, collars and bow share one XYZ frame (u right, v down, w along the axis from the tip to the handle),
 * one [KeyCamera] and one light; the section of the bit is the very contour that makes the lock. Every screen point is [KeyCamera.screen] of a
 * 3D point; nothing is placed by hand. Pieces do not overlap along w, so far-to-near order is the order of decreasing w.
 */
object KeyModel {
    const val SECTION_SCALE = 0.56
    const val BIT_LEN = 28.0
    private const val SEG = 32

    /** The classic isometric-like view: the axis goes up to the right at about 30 degrees and the tip face looks at the player. */
    val ISO = KeyCamera(32.0, 22.0)

    private val light = doubleArrayOf(-0.55, -0.75)
    private fun lit(nu: Double, nv: Double) = (0.5 + 0.5 * (nu * light[0] + nv * light[1])).coerceIn(0.0, 1.0)

    private class Piece(val w: Double, val faces: List<KeyFace>)

    fun scene(section: List<P>, handle: KeyHandle, cam: KeyCamera = ISO): KeyScene {
        val pieces = ArrayList<Piece>()
        pieces.add(bow(handle, cam))
        for ((w0, w1, r) in COLLARS) pieces.add(cyl(w0, w1, r, cam))
        for ((w0, w1) in NECKS) pieces.add(cyl(w0, w1, SHAFT_R, cam, cap = false))
        pieces.add(cyl(BIT_LEN - 2.0, SHAFT_END, SHAFT_R, cam, cap = false))
        pieces.add(bit(section, cam))
        val faces = pieces.sortedByDescending { it.w }.flatMap { it.faces }
        var x0 = Double.MAX_VALUE; var y0 = Double.MAX_VALUE; var x1 = -Double.MAX_VALUE; var y1 = -Double.MAX_VALUE
        for (f in faces) for (p in f.poly) { x0 = minOf(x0, p.x); y0 = minOf(y0, p.y); x1 = max(x1, p.x); y1 = max(y1, p.y) }
        return KeyScene(faces, cam, SECTION_SCALE, x0, y0, x1, y1)
    }

    private const val SHAFT_R = 4.6
    private const val SHAFT_END = 80.0
    private val COLLARS = listOf(Triple(80.0, 84.0, 7.4), Triple(86.0, 89.0, 6.2), Triple(91.0, 95.0, 7.2))
    private val NECKS = listOf(84.0 to 86.0, 89.0 to 91.0, 95.0 to 99.0)
    private const val BOW_W0 = 99.0
    private const val BOW_W1 = 107.0
    private const val BOW_R = 24.0

    private fun bit(section: List<P>, cam: KeyCamera): Piece {
        val b = KeyIso.bit(section, BIT_LEN, cam, SECTION_SCALE)
        val faces = b.walls.map { KeyFace(it.quad, it.shade) } + KeyFace(b.front, 0.66, cap = true)
        return Piece(0.0, faces)
    }

    /** A cylinder on the key axis; its tip-side end is drawn as a flat cap when it is wider than what lies in front of it. */
    private fun cyl(w0: Double, w1: Double, r: Double, cam: KeyCamera, cap: Boolean = true): Piece {
        class W(val f: KeyFace, val z: Double)
        val walls = ArrayList<W>()
        for (i in 0 until SEG) {
            val a0 = 2 * PI * i / SEG; val a1 = 2 * PI * (i + 1) / SEG; val am = (a0 + a1) / 2
            val nu = cos(am); val nv = sin(am)
            if (cam.facing(nu, nv) >= -1e-6) continue
            val q = listOf(
                cam.screen(r * cos(a0), r * sin(a0), w0), cam.screen(r * cos(a1), r * sin(a1), w0),
                cam.screen(r * cos(a1), r * sin(a1), w1), cam.screen(r * cos(a0), r * sin(a0), w1),
            )
            walls.add(W(KeyFace(q, lit(nu, nv)), cam.depth(r * nu, r * nv, (w0 + w1) / 2)))
        }
        val faces = ArrayList<KeyFace>(walls.sortedByDescending { it.z }.map { it.f })
        if (cap) faces.add(KeyFace(List(SEG) { cam.screen(r * cos(2 * PI * it / SEG), r * sin(2 * PI * it / SEG), w0) }, 0.62, cap = true))
        return Piece(w0, faces)
    }

    private fun bow(style: KeyHandle, cam: KeyCamera): Piece {
        val outer = ring(style, BOW_R); val inner = ring(style, BOW_R * innerK(style))
        val faces = ArrayList<KeyFace>()
        fun walls(r: List<P>, inward: Boolean) {
            val sgn = (if (KeyGeom.shoelace(r) > 0) 1.0 else -1.0) * (if (inward) -1.0 else 1.0)
            class W(val f: KeyFace, val z: Double)
            val out = ArrayList<W>()
            for (i in r.indices) {
                val a = r[i]; val b = r[(i + 1) % r.size]
                val ex = b.x - a.x; val ey = b.y - a.y; val l = hypot(ex, ey)
                if (l < 1e-9) continue
                val nu = ey / l * sgn; val nv = -ex / l * sgn
                if (cam.facing(nu, nv) >= -1e-6) continue
                val q = listOf(cam.screen(a.x, a.y, BOW_W0), cam.screen(b.x, b.y, BOW_W0), cam.screen(b.x, b.y, BOW_W1), cam.screen(a.x, a.y, BOW_W1))
                out.add(W(KeyFace(q, lit(nu, nv)), cam.depth((a.x + b.x) / 2, (a.y + b.y) / 2, (BOW_W0 + BOW_W1) / 2)))
            }
            faces.addAll(out.sortedByDescending { it.z }.map { it.f })
        }
        walls(outer, false)
        walls(inner, true)
        faces.add(KeyFace(outer.map { cam.screen(it.x, it.y, BOW_W0) }, 0.7, listOf(inner.map { cam.screen(it.x, it.y, BOW_W0) }), cap = true))
        return Piece(BOW_W0, faces)
    }

    private fun innerK(s: KeyHandle) = when (s) { KeyHandle.RING -> 0.58; KeyHandle.LOZENGE -> 0.52; KeyHandle.CLOVER -> 0.5; KeyHandle.QUATREFOIL -> 0.5 }

    /** The outline of a bow in the section plane, star-shaped about the shaft axis, scaled to the outer radius [rad]. */
    fun ring(style: KeyHandle, rad: Double, n: Int = 72): List<P> {
        val raw: (Double) -> Double = when (style) {
            KeyHandle.RING -> { _ -> 1.0 }
            KeyHandle.LOZENGE -> { t -> 1.0 / (abs(cos(t)).pow(1.6) + (abs(sin(t)) / 0.74).pow(1.6)).pow(1 / 1.6) }
            KeyHandle.CLOVER -> lobes(listOf(-90.0, 30.0, 150.0))
            KeyHandle.QUATREFOIL -> lobes(listOf(-135.0, -45.0, 45.0, 135.0))
        }
        val rs = DoubleArray(n) { raw(2 * PI * it / n) }
        val mx = rs.max()
        return List(n) { val t = 2 * PI * it / n; P(rad * rs[it] / mx * cos(t), rad * rs[it] / mx * sin(t)) }
    }

    /** Union of round lobes that all contain the origin: the exit distance of a ray from the origin is the largest over the lobes. */
    private fun lobes(dirs: List<Double>): (Double) -> Double {
        val cs = dirs.map { 0.58 * cos(Math.toRadians(it)) to 0.58 * sin(Math.toRadians(it)) }
        val rho = 0.68
        return { t ->
            val dx = cos(t); val dy = sin(t)
            cs.maxOf { (cx, cy) -> val d = cx * dx + cy * dy; d + sqrt(d * d - (cx * cx + cy * cy) + rho * rho) }
        }
    }
}
