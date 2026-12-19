package com.akynex.logicmix.domain.mechanical.gear

import java.util.concurrent.ConcurrentHashMap

/**
 * Involute spur-gear outline (pressure angle 20 degrees) as a closed polygon in logical units around the axle.
 * Tooth 0 is centred on angle 0 and the teeth follow counter-clockwise in maths axes (clockwise on screen, y down).
 *
 * Below the base circle the flank continues radially to the root circle, so small wheels are never undercut; the
 * generator keeps Z >= [GearMath.MIN_TEETH]. Tooth thickness at the pitch circle is slightly under half the pitch
 * (3 % backlash), which leaves a clearance between meshed teeth. Outlines are cached per (teeth, module).
 */
object GearProfile {
    private const val BACKLASH = 0.97
    private const val FLANK_STEPS = 8
    private val cache = ConcurrentHashMap<String, DoubleArray>()

    private fun inv(a: Double) = StrictMath.tan(a) - a

    /** Half of the tooth thickness as an angle at radius [r] for a tooth centred on angle 0. */
    fun halfAngle(module: Double, teeth: Int, r: Double): Double {
        val alpha = Math.toRadians(GearMath.PRESSURE_ANGLE_DEG)
        val pitchHalf = Math.PI / (2.0 * teeth) * BACKLASH
        val baseHalf = pitchHalf + inv(alpha)
        val rb = GearMath.baseRadius(module, teeth)
        val rr = r.coerceAtLeast(rb)
        return baseHalf - inv(StrictMath.acos(rb / rr))
    }

    /** Flat array x0, y0, x1, y1, ... of the closed outline. */
    fun outline(module: Double, teeth: Int): DoubleArray = cache.getOrPut("$teeth@$module") { build(module, teeth) }

    private fun build(module: Double, teeth: Int): DoubleArray {
        val rb = GearMath.baseRadius(module, teeth)
        val ra = GearMath.tipRadius(module, teeth)
        val rf = GearMath.rootRadius(module, teeth)
        val rStart = maxOf(rb, rf)
        val pitchAngle = 2.0 * Math.PI / teeth
        val out = ArrayList<Double>(teeth * 2 * (FLANK_STEPS * 2 + 8))
        fun add(r: Double, a: Double) { out += r * StrictMath.cos(a); out += r * StrictMath.sin(a) }
        val baseHalf = halfAngle(module, teeth, rb)
        for (i in 0 until teeth) {
            val c = i * pitchAngle
            // rising flank, root to tip
            if (rf < rb) add(rf, c - baseHalf)
            for (k in 0..FLANK_STEPS) {
                val r = rStart + (ra - rStart) * k / FLANK_STEPS
                add(r, c - halfAngle(module, teeth, r))
            }
            for (k in FLANK_STEPS downTo 0) {
                val r = rStart + (ra - rStart) * k / FLANK_STEPS
                add(r, c + halfAngle(module, teeth, r))
            }
            if (rf < rb) add(rf, c + baseHalf)
            // root arc to the next tooth
            val from = c + baseHalf
            val to = c + pitchAngle - baseHalf
            for (k in 1..2) add(rf, from + (to - from) * k / 3.0)
        }
        return out.toDoubleArray()
    }
}
