package com.akynex.logicmix.domain.mechanical.hydraulic

import kotlin.math.sqrt

/** Outer size of a drawn cylinder in scene units. */
class HydBox(val width: Double, val height: Double)

/** Sizes of the tank and the receiving vessels of a fill task, all from one scale [k]: volume = height * width² / k. */
class HydFillGeometry(val tank: HydBox, val vessels: List<HydBox>, val k: Double)

/**
 * Parametric geometry shared by every hydraulic picture, so sizes follow the task numbers and are not chosen by eye.
 * A cylinder of volume V = pi * r² * h is drawn with width w (the diameter) and height h related by V = h * w² / k for one common
 * scale k per task: equal widths give heights proportional to V, equal heights give widths proportional to sqrt(V).
 * Pure functions, no Compose, so they are unit-tested.
 */
object HydraulicGeometry {
    /** Share of the tank capacity above the supply: the full tank is never drawn brim-full. */
    private val HEADROOM_NUM = 5L
    private val HEADROOM_DEN = 4L

    /** The total liquid a fill task needs from the pump (what the receiving vessels take until the last of them is full). */
    fun fillNeed(task: HydTask): Rat {
        var sum = Rat.ZERO
        for (v in task.vessels) sum += (v.capacity - v.initial)
        return sum
    }

    /** Supply drawn in the tank of a fill task: exactly what the pump delivers during the shown strokes (rounded up to whole cm³), so the tank never runs dry on screen. */
    fun fillSupply(task: HydTask): Rat = Rat.of((task.pump * HydraulicPhysics.showStrokes(task)).ceil())

    /** Supply of the main tank for any kind of task. */
    fun supply(task: HydTask): Rat = when (task.kind) {
        HydKind.FILL_FORECAST, HydKind.EVENT_ORDER -> fillSupply(task)
        else -> task.supply
    }

    /** Full capacity of the main tank: always above the supply and a whole number of cm³. */
    fun tankCapacity(supply: Rat): Rat = Rat.of((supply * Rat.of(HEADROOM_NUM, HEADROOM_DEN)).ceil().coerceAtLeast(supply.ceil() + 1))

    /** Height of the liquid as a share (0..1) of the inner height of a constant-section cylinder: exactly current / capacity. */
    fun fillFraction(current: Rat, capacity: Rat): Double =
        if (capacity <= Rat.ZERO) 0.0 else (current / capacity).toDouble().coerceIn(0.0, 1.0)

    fun heightFor(volume: Double, width: Double, k: Double): Double = volume * k / (width * width)

    fun widthFor(volume: Double, height: Double, k: Double): Double = sqrt(volume * k / height)

    /**
     * Sizes of a tank and vessels with one scale: the tank gets [tankWidth] and at most [tankMaxHeight]; vessels share one width
     * (their heights are proportional to their capacities, the tallest at most [vesselMaxHeight]) kept within [minWidth]..[maxWidth].
     */
    fun fill(
        capacities: List<Double>,
        tankCapacity: Double,
        tankWidth: Double,
        tankMaxHeight: Double,
        vesselMaxHeight: Double,
        minWidth: Double,
        maxWidth: Double,
    ): HydFillGeometry {
        val maxCap = capacities.maxOrNull() ?: 1.0
        var k = tankMaxHeight * tankWidth * tankWidth / tankCapacity
        var wv = sqrt(maxCap * k / vesselMaxHeight)
        if (wv > maxWidth) {
            wv = maxWidth
            k = vesselMaxHeight * wv * wv / maxCap
        } else if (wv < minWidth) wv = minWidth
        return HydFillGeometry(
            HydBox(tankWidth, heightFor(tankCapacity, tankWidth, k)),
            capacities.map { HydBox(wv, heightFor(it, wv, k)) },
            k,
        )
    }

    /** Diameter of a working piston: its area fixes it, so the area ratio is the ratio of the squared diameters. */
    fun pistonWidth(area: Rat, maxArea: Rat, maxWidth: Double): Double = maxWidth * sqrt((area / maxArea).toDouble())

    /** Travel of a piston (cm) to scene units, one scale for all drives of a task. */
    fun travel(x: Double, maxStroke: Double, maxTravel: Double): Double = x * maxTravel / maxStroke
}
