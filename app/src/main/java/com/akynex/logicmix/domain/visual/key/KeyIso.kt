package com.akynex.logicmix.domain.visual.key

import com.akynex.logicmix.domain.visual.comp.P
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Orthographic axonometric camera: [yaw] turns the key about the vertical axis, [pitch] tilts it. Angles in degrees. */
class KeyCamera(val yaw: Double = 32.0, val pitch: Double = 22.0) {
    private val cy = cos(Math.toRadians(yaw)); private val sy = sin(Math.toRadians(yaw))
    private val cp = cos(Math.toRadians(pitch)); private val sp = sin(Math.toRadians(pitch))

    /** Section coordinates u (right), v (down) and w (along the key axis, from the tip to the handle) to the screen; [depth] grows away from the viewer. */
    fun screen(u: Double, v: Double, w: Double): P {
        val x1 = u * cy + w * sy; val z1 = -u * sy + w * cy
        return P(x1, v * cp - z1 * sp)
    }

    fun depth(u: Double, v: Double, w: Double): Double {
        val z1 = -u * sy + w * cy
        return v * sp + z1 * cp
    }

    /** Unit direction of the key axis on the screen, pointing from the tip to the handle. */
    fun axis(): P { val a = screen(0.0, 0.0, 1.0); val l = hypot(a.x, a.y); return P(a.x / l, a.y / l) }

    /** Depth component of a wall normal (nu, nv, 0): negative means the wall faces the viewer. */
    fun facing(nu: Double, nv: Double): Double = nv * sp + (-nu * sy) * cp
}

/** One side wall of the extruded bit: a quad (front edge a0-b0, back edge b1-a1) and its light value 0..1. */
class IsoWall(val quad: List<P>, val shade: Double, val edge: Int)

/** The extruded working part: the tip face, the visible walls ordered far to near, and where the shaft starts. All in screen units (field units). */
class IsoBit(val front: List<P>, val walls: List<IsoWall>, val backCenter: P, val axis: P)

/**
 * Builds the visible faces of a section extruded along the key axis. The section is the same canonical contour that makes the lock hole
 * (turned by the key's roll); the geometry is the section polygon itself, so what is drawn is exactly what is validated.
 */
object KeyIso {
    private val light = doubleArrayOf(-0.55, -0.75)

    fun bit(section: List<P>, length: Double, cam: KeyCamera, scale: Double = 1.0): IsoBit {
        val n = section.size
        val pts = section.map { P((it.x - KeyGeom.C) * scale, (it.y - KeyGeom.C) * scale) }
        val area = KeyGeom.shoelace(pts)
        val sgn = if (area > 0) 1.0 else -1.0
        val front = pts.map { cam.screen(it.x, it.y, 0.0) }
        val back = pts.map { cam.screen(it.x, it.y, length) }
        class W(val w: IsoWall, val z: Double)
        val out = ArrayList<W>()
        for (i in 0 until n) {
            val a = pts[i]; val b = pts[(i + 1) % n]
            val ex = b.x - a.x; val ey = b.y - a.y
            val l = hypot(ex, ey)
            if (l < 1e-9) continue
            val nu = ey / l * sgn; val nv = -ex / l * sgn
            if (cam.facing(nu, nv) >= -1e-6) continue
            val q = listOf(front[i], front[(i + 1) % n], back[(i + 1) % n], back[i])
            val lit = (nu * light[0] + nv * light[1]).let { 0.5 + 0.5 * it }.coerceIn(0.0, 1.0)
            out.add(W(IsoWall(q, lit, i), cam.depth((a.x + b.x) / 2, (a.y + b.y) / 2, length / 2)))
        }
        val c = cam.screen(0.0, 0.0, length)
        return IsoBit(front, out.sortedByDescending { it.z }.map { it.w }, c, cam.axis())
    }
}
