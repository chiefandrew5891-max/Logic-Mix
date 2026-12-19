package com.akynex.logicmix.domain.mechanical.gear

/**
 * Framing of the gear field. It is computed from the task alone, so the picture never changes size or position while
 * parts are placed, hints show, gears turn or the win rings appear. Every axle gets the room of the largest part that
 * could be put on it (wrong builds included) plus the turn arrow, rings and markers drawn around it.
 */
class GearViewport(
    val scale: Double,
    val height: Double,
    private val originX: Double,
    private val originY: Double,
) {
    fun x(unitX: Double) = (unitX - originX) * scale
    fun y(unitY: Double) = (unitY - originY) * scale

    companion object {
        /** Turn arrow radius beyond the gear, and the ring of a free axle (board units). */
        const val ARROW_UNITS = 3.0
        const val FREE_AXLE_RING_UNITS = 6.5
        const val FIXED_DEFAULT_REACH = 8.0
        private const val MIN_SPAN_X = 50.0
        private const val MIN_SPAN_Y = 40.0

        /** Board-unit half extent of everything drawn around [axle]. */
        fun extent(task: GearTask, axle: Axle): Double {
            val inventoryReach = task.inventory.maxOfOrNull { it.reach } ?: 0.0
            return if (axle.role == AxleRole.FREE) maxOf(inventoryReach, FREE_AXLE_RING_UNITS) + 1.5
            else maxOf(axle.fixed?.reach ?: FIXED_DEFAULT_REACH, FIXED_DEFAULT_REACH) + ARROW_UNITS
        }

        /**
         * @param padPx inner margin from the frame; @param extraPx constant pixel allowance for stroke widths and arrow heads.
         * @param maxHeight upper bound of the field height.
         */
        fun fit(task: GearTask, width: Double, maxHeight: Double, padPx: Double, extraPx: Double): GearViewport {
            var x0 = Double.MAX_VALUE; var x1 = -Double.MAX_VALUE; var y0 = Double.MAX_VALUE; var y1 = -Double.MAX_VALUE
            for (a in task.axles) {
                val e = extent(task, a)
                x0 = minOf(x0, a.x - e); x1 = maxOf(x1, a.x + e); y0 = minOf(y0, a.y - e); y1 = maxOf(y1, a.y + e)
            }
            val cx = (x0 + x1) / 2
            val cy = (y0 + y1) / 2
            val spanX = maxOf(x1 - x0, MIN_SPAN_X)
            val spanY = maxOf(y1 - y0, MIN_SPAN_Y)
            val margin = 2 * (padPx + extraPx)
            val s = minOf((width - margin) / spanX, (maxHeight - margin) / spanY)
            val h = spanY * s + margin
            return GearViewport(s, h, cx - width / (2 * s), cy - h / (2 * s))
        }
    }
}
