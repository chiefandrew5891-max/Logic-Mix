package com.akynex.logicmix.domain.mechanical.liquidmaze

import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef
import com.akynex.logicmix.domain.mechanical.hydraulic.Rat

object LiquidMazeMechanism {
    const val ID = "ml.liquid_maze"
}

enum class LmOutlet { NONE, OPEN, DRAIN, PLUG }

/**
 * A glass vessel of unit cross-section (so a height in cm equals a volume in cm³).
 * [base] is the height of its bottom above the floor, [threshold] the height of the side outlet above the bottom.
 * OPEN passes the overflow to vessel [target], DRAIN to a drain, PLUG is a permanently closed outlet, NONE has no outlet.
 */
data class LmVessel(
    val capacity: Int,
    val initial: Int,
    val base: Int,
    val outlet: LmOutlet = LmOutlet.NONE,
    val threshold: Int = 0,
    val target: Int = -1,
) {
    val rim: Int get() = base + capacity
    val outletY: Int get() = base + threshold
    val overflows: Boolean get() = outlet == LmOutlet.OPEN || outlet == LmOutlet.DRAIN
}

/** A constant feed from the source reservoir into vessel [target] at [rate] cm³/s while the supply lasts. */
data class LmFeed(val target: Int, val rate: Int)

/** Answer option: the set of vessels that are full first; an empty set means "no vessel fills". */
typealias LmOption = List<Int>

data class LmTask(
    val ref: MechanicalTaskRef,
    val vessels: List<LmVessel>,
    val feeds: List<LmFeed>,
    val supply: Int,
    /** Column of each vessel, left to right. */
    val slots: List<Int>,
    val options: List<LmOption>,
) {
    val optionCount: Int get() = options.size
}

data class LmSegment(
    val t0: Rat,
    val t1: Rat,
    val volStart: List<Rat>,
    val volEnd: List<Rat>,
    val supplyStart: Rat,
    val supplyEnd: Rat,
    /** Flow leaving each vessel through its side outlet during this segment (cm³/s). */
    val outflow: List<Rat>,
)

data class LmSolution(val answer: List<Int>, val segments: List<LmSegment>, val endTime: Rat, val drained: Rat, val delivered: Rat) {
    val none: Boolean get() = answer.isEmpty()
}

/** Exact event simulation; independent of the generator. Stops at the first moment any vessel is full, or when the supply is gone. */
object LiquidMazeSolver {
    fun solve(vessels: List<LmVessel>, feeds: List<LmFeed>, supply: Int): LmSolution {
        val n = vessels.size
        var vol = List(n) { Rat.of(vessels[it].initial.toLong()) }
        var src = Rat.of(supply.toLong())
        var t = Rat.ZERO
        var drained = Rat.ZERO
        var delivered = Rat.ZERO
        val segs = ArrayList<LmSegment>()
        val feedSum = feeds.sumOf { it.rate }
        for (step in 0 until 1000) {
            val full = (0 until n).filter { vol[it] >= Rat.of(vessels[it].capacity.toLong()) }
            if (full.isNotEmpty()) return LmSolution(full, segs, t, drained, delivered)
            if (src.isZero || feedSum == 0) return LmSolution(emptyList(), segs, t, drained, delivered)
            // An outlet always leads to a higher index, so one pass in index order is a topological order.
            val inflow = Array(n) { Rat.ZERO }
            feeds.forEach { inflow[it.target] = inflow[it.target] + Rat.of(it.rate.toLong()) }
            val out = Array(n) { Rat.ZERO }
            val overflowing = BooleanArray(n)
            for (i in 0 until n) {
                val v = vessels[i]
                if (v.overflows && vol[i] >= Rat.of(v.threshold.toLong())) {
                    overflowing[i] = true
                    out[i] = inflow[i]
                    if (v.outlet == LmOutlet.OPEN) inflow[v.target] = inflow[v.target] + out[i]
                }
            }
            var dt = src / Rat.of(feedSum.toLong())
            for (i in 0 until n) {
                if (overflowing[i] || inflow[i].isZero) continue
                val v = vessels[i]
                val goal = if (v.overflows) v.threshold else v.capacity
                val d = (Rat.of(goal.toLong()) - vol[i]) / inflow[i]
                if (d < dt) dt = d
            }
            val newVol = List(n) { if (overflowing[it]) vol[it] else vol[it] + inflow[it] * dt }
            val used = Rat.of(feedSum.toLong()) * dt
            val newSrc = src - used
            val outNow = List(n) { out[it] }
            for (i in 0 until n) if (overflowing[i] && vessels[i].outlet == LmOutlet.DRAIN) drained = drained + out[i] * dt
            delivered = delivered + used
            if (!dt.isZero) segs += LmSegment(t, t + dt, vol, newVol, src, newSrc, outNow)
            t = t + dt
            vol = newVol
            src = newSrc
        }
        return LmSolution(emptyList(), segs, t, drained, delivered)
    }

    fun solve(task: LmTask) = solve(task.vessels, task.feeds, task.supply)
}
