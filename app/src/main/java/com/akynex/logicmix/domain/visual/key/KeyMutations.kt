package com.akynex.logicmix.domain.visual.key

import com.akynex.logicmix.domain.visual.comp.P
import com.akynex.logicmix.domain.visual.comp.Region
import com.akynex.logicmix.domain.visual.key.KeyShape.Circle
import com.akynex.logicmix.domain.visual.key.KeyShape.Ellipse
import com.akynex.logicmix.domain.visual.key.KeyShape.Rect
import java.util.Random
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Why a wrong option is wrong: [kind] is the controlled change, [detail] the parameters (for the debug and technical catalog). */
class KeyReason(val kind: String, val detail: String)

/** A wrong key: the changed recipe, its region in the field frame (before the view and the turn are applied) and the reason. */
class KeyCand(val def: KeyDef, val region: Region, val reason: KeyReason)

/**
 * Controlled single changes of a profile recipe. Every mutant keeps the base's centre and scale, so nothing but the changed feature differs in
 * size or position; only mutants that are still one simple ring inside the frame, with an area within 20% of the base, are returned.
 */
object KeyMutations {
    val kinds = listOf("move_feature", "resize_feature", "turn_feature", "remove_feature", "add_feature", "swap_shape", "curvature")

    fun make(pr: KeyProfile, rnd: Random, kind: String = kinds[rnd.nextInt(kinds.size)], mech: Boolean = false): KeyCand? {
        val parts = pr.def.parts
        val feats = parts.indices.drop(1)
        if (feats.isEmpty() && kind != "curvature") return null
        val cx = pr.norm.cx; val cy = pr.norm.cy
        val np = parts.toMutableList()
        val detail: String
        when (kind) {
            "move_feature" -> {
                val i = feats[rnd.nextInt(feats.size)]; val p = parts[i]
                val ux = p.x - cx; val uy = p.y - cy; val l = hypot(ux, uy).coerceAtLeast(1e-6)
                val m = (5.0 + rnd.nextDouble() * 14.0) * (if (rnd.nextBoolean()) 1 else -1)
                val tangential = rnd.nextInt(3) != 0
                val (dx, dy) = if (tangential) P(-uy / l * m, ux / l * m) else P(ux / l * m * 0.7, uy / l * m * 0.7)
                np[i] = p.copy(x = p.x + dx, y = p.y + dy)
                detail = "part $i moved by %.1f (${if (tangential) "along" else "across"} the edge)".format(m)
            }
            "resize_feature" -> {
                val i = feats[rnd.nextInt(feats.size)]; val p = parts[i]
                val f = doubleArrayOf(0.35, 0.5, 1.8, 2.4, 3.0)[rnd.nextInt(5)]
                val axis = rnd.nextInt(3)
                np[i] = when (axis) { 0 -> p.copy(sx = p.sx * f); 1 -> p.copy(sy = p.sy * f); else -> p.copy(sx = p.sx * f, sy = p.sy * f) }
                detail = "part $i ${arrayOf("depth", "width", "size")[axis]} x%.2f".format(f)
            }
            "turn_feature" -> {
                val i = feats[rnd.nextInt(feats.size)]; val p = parts[i]
                val a = (if (mech) doubleArrayOf(90.0) else doubleArrayOf(25.0, 45.0, 70.0, 90.0))[rnd.nextInt(if (mech) 1 else 4)] * (if (rnd.nextBoolean()) 1 else -1)
                np[i] = p.copy(rot = p.rot + a)
                detail = "part $i turned by %.0f degrees".format(a)
            }
            "remove_feature" -> {
                val i = feats[rnd.nextInt(feats.size)]
                np.removeAt(i)
                detail = "part $i removed (${if (parts[i].add) "a projection" else "a groove"})"
            }
            "add_feature" -> {
                val t = parts[feats[rnd.nextInt(feats.size)]]
                val phi = if (mech) 90.0 * rnd.nextInt(4) else rnd.nextDouble() * 360
                val a = anchor(pr.raw, cx, cy, phi) ?: return null
                val flip = rnd.nextInt(3) == 0
                np.add(t.copy(add = if (flip) !t.add else t.add, x = a.x, y = a.y, rot = phi))
                detail = "${if (flip) "opposite" else "copy"} of a feature added at %.0f degrees".format(phi)
            }
            "swap_shape" -> {
                val i = feats[rnd.nextInt(feats.size)]; val p = parts[i]
                val s = when (val sh = p.shape) {
                    is Circle -> Rect(sh.r * 2.2, sh.r * 2.2)
                    is Rect -> Ellipse(sh.w * 0.6, sh.h * 0.6)
                    is Ellipse -> Rect(sh.rx * 1.6, sh.ry * 1.6)
                    else -> Circle(6.0)
                }
                np[i] = p.copy(shape = s)
                detail = "part $i changed from ${p.shape::class.simpleName} to ${s::class.simpleName}"
            }
            else -> {
                val b = parts[0]
                val s = when (val sh = b.shape) {
                    is KeyShape.Polar -> {
                        val k = rnd.nextInt(sh.harm.size)
                        val h = sh.harm[k]
                        val d = if (rnd.nextBoolean()) h.copy(amp = h.amp * (if (rnd.nextBoolean()) 0.55 else 1.5)) else h.copy(phase = h.phase + 0.6)
                        sh.copy(harm = sh.harm.toMutableList().also { it[k] = d })
                    }
                    is KeyShape.RPoly -> sh.copy(radii = sh.radii.map { if (rnd.nextBoolean()) it * 2.4 + 1.0 else 0.0 })
                    is KeyShape.Wave -> if (rnd.nextBoolean()) sh.copy(amp = sh.amp * (if (rnd.nextBoolean()) 0.6 else 1.4)) else sh.copy(phase = sh.phase + 0.5)
                    is KeyShape.Spiral -> sh.copy(r1 = sh.r1 * (if (rnd.nextBoolean()) 0.85 else 1.1))
                    is Circle -> Ellipse(sh.r * 1.1, sh.r * 0.88)
                    is Ellipse -> Ellipse(sh.rx * 0.88, sh.ry * 1.1)
                    is Rect -> KeyShape.RPoly(sh.ring(), List(4) { 6.0 })
                    is KeyShape.Poly -> KeyShape.RPoly(sh.pts, List(sh.pts.size) { if (it % 2 == 0) 5.0 else 0.0 })
                    is KeyShape.Bez -> return null
                }
                np[0] = b.copy(shape = s)
                detail = "base curvature changed (${b.shape::class.simpleName})"
            }
        }
        val def = pr.def.with(np)
        val raw = KeyBuilder.raw(np) ?: return null
        val region = pr.norm.apply(raw)
        if (KeyGeom.maxRadius(region) > KeyGeom.MAX_R) return null
        val ratio = KeyGeom.area(region.rings[0]) / KeyGeom.area(pr.hole.rings[0])
        if (ratio !in 0.8..1.25) return null
        return KeyCand(def, region, KeyReason(kind, detail))
    }

    /** The outermost point where the ray from the profile centre at [deg] degrees leaves the raw contour. */
    private fun anchor(raw: Region, cx: Double, cy: Double, deg: Double): P? {
        val dx = cos(Math.toRadians(deg)); val dy = sin(Math.toRadians(deg))
        val ring = raw.rings[0]
        var best = -1.0
        for (i in ring.indices) {
            val a = ring[i]; val b = ring[(i + 1) % ring.size]
            val ex = b.x - a.x; val ey = b.y - a.y
            val den = dx * ey - dy * ex
            if (abs(den) < 1e-12) continue
            val t = ((a.x - cx) * ey - (a.y - cy) * ex) / den
            val u = ((a.x - cx) * dy - (a.y - cy) * dx) / den
            if (t > 0 && u in 0.0..1.0 && t > best) best = t
        }
        return if (best < 0) null else P(cx + dx * best, cy + dy * best)
    }

    fun angleOf(p: P, cx: Double, cy: Double) = Math.toDegrees(atan2(p.y - cy, p.x - cx))
}
