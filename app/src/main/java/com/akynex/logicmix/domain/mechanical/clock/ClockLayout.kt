package com.akynex.logicmix.domain.mechanical.clock

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Screen-independent geometry of the dials. All fractions are of the face radius, which itself is [FACE] of half the dial size,
 * so every hand, tick, numeral and angle sector lies inside the dial square by construction.
 */
object ClockLayout {
    /** Face radius as a fraction of half the dial square. */
    const val FACE = 0.94

    /** The bezel ring runs from this fraction of the face radius to the rim (1.0); ticks sit just inside it. */
    const val BEZEL = 0.92
    const val NUMERALS = 0.66
    const val TICK_OUTER = 0.90
    const val HOUR_HAND = 0.46
    const val MINUTE_HAND = 0.74
    const val TAIL = 0.13
    const val ARC = 0.40
    const val HUB = 0.07

    /** Biggest single dial, in whatever unit [width] uses (dp). */
    fun dialSize(count: Int, width: Double, gap: Double): Double {
        val cap = when (count) { 1 -> 250.0; 2 -> 175.0; else -> 118.0 }
        val raw = if (count <= 1) width * 0.9 else (width - gap * (count - 1)) / count
        return min(raw, cap).coerceAtLeast(0.0)
    }

    fun rowWidth(count: Int, size: Double, gap: Double) = count * size + gap * (count - 1).coerceAtLeast(0)

    fun faceRadius(size: Double) = size / 2 * FACE

    /** Offset of a hand tip from the dial centre; [deg] runs clockwise from 12 o'clock. */
    fun tip(size: Double, fraction: Double, deg: Double): Pair<Double, Double> {
        val r = faceRadius(size) * fraction
        val a = Math.toRadians(deg)
        return r * sin(a) to -r * cos(a)
    }

    fun hourDeg(minute: Int) = ClockMath.hourHalf(minute) / 2.0
    fun minuteDeg(minute: Int) = ClockMath.minuteHalf(minute) / 2.0

    /** Sector between the hands as (start, sweep) in degrees clockwise from 12, always the smaller angle. */
    fun sector(minute: Int): Pair<Double, Double> {
        val h = hourDeg(minute)
        val m = minuteDeg(minute)
        val diff = ((m - h) % 360 + 360) % 360
        return if (diff <= 180) h to diff else m to 360 - diff
    }

    /**
     * Minute after dragging the minute hand to a pointer at [angleDeg] (clockwise from 12). The hands stay linked: the move is
     * the shortest way round the dial, so passing 12 changes the hour and the hour hand follows.
     */
    fun dragTo(current: Int, angleDeg: Double): Int {
        val target = ((angleDeg / 6.0).roundToInt() % 60 + 60) % 60
        var diff = target - ClockMath.minute(current)
        if (diff > 30) diff -= 60
        if (diff < -30) diff += 60
        return ClockMath.norm(current + diff)
    }

    /** Dials drawn on the field itself; choice cards of faces and dials draw their own. */
    fun fieldClocks(task: ClockTask): List<ClockSpec> = when (task.goal) {
        is ClockGoal.FaceWithAngle, is ClockGoal.WhichDial -> emptyList()
        else -> task.clocks
    }

    /** Distance of the farthest drawn point of a dial from its centre, in units of half the dial size. */
    fun maxReach(): Double = maxOf(FACE, FACE * MINUTE_HAND, FACE * NUMERALS + 0.0, FACE * TICK_OUTER, hypot(FACE * TAIL, 0.0))
}
