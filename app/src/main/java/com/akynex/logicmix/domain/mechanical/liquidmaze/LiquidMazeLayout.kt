package com.akynex.logicmix.domain.mechanical.liquidmaze

import kotlin.math.max
import kotlin.math.min

data class LmPt(val x: Double, val y: Double)

enum class LmPipeKind { FEED, OVERFLOW, DRAIN }

/** A transparent tube as a polyline in cm (y up). [from] is -1 for the source, [to] is -1 for a drain. */
data class LmPipe(val kind: LmPipeKind, val from: Int, val to: Int, val pts: List<LmPt>, val rate: Int = 0)

data class LmLayout(
    val vesselX: List<Double>,
    val pipes: List<LmPipe>,
    val width: Double,
    val sourceX: Double,
    val sourceW: Double,
    val sourceBottom: Double,
    val sourceH: Double,
    val maxY: Double,
)

/** Pure geometry of a task: the same numbers drive the drawing and the validity check (no pipe through a vessel or across another pipe). */
object LiquidMazeLayout {
    const val VESSEL_W = 2.0
    const val SLOT_W = 3.6
    const val SOURCE_H = 2.2

    fun build(task: LmTask): LmLayout = build(task.vessels, task.feeds, task.slots)

    fun build(vessels: List<LmVessel>, feeds: List<LmFeed>, slots: List<Int>): LmLayout {
        val n = vessels.size
        val x = List(n) { slots[it] * SLOT_W }
        val width = n * SLOT_W - (SLOT_W - VESSEL_W)
        val maxRim = vessels.maxOf { it.rim }.toDouble()
        val srcBottom = maxRim + 2.6
        val incoming = IntArray(n)
        fun arrival(t: Int): Double = x[t] + 0.4 + 0.4 * incoming[t]++
        val pipes = ArrayList<LmPipe>()
        for (f in feeds) {
            val ax = arrival(f.target)
            pipes += LmPipe(LmPipeKind.FEED, -1, f.target, listOf(LmPt(ax, srcBottom), LmPt(ax, vessels[f.target].rim.toDouble())), f.rate)
        }
        for (i in 0 until n) {
            val v = vessels[i]
            when (v.outlet) {
                LmOutlet.OPEN -> {
                    val t = v.target
                    val ax = arrival(t)
                    val wall = if (x[t] > x[i]) x[i] + VESSEL_W else x[i]
                    pipes += LmPipe(
                        LmPipeKind.OVERFLOW, i, t,
                        listOf(LmPt(wall, v.outletY.toDouble()), LmPt(ax, v.outletY.toDouble()), LmPt(ax, vessels[t].rim.toDouble())),
                    )
                }
                LmOutlet.DRAIN -> {
                    val right = slots[i] < n - 1 || slots[i] == 0
                    val wall = if (right) x[i] + VESSEL_W else x[i]
                    val dx = wall + if (right) 0.6 else -0.6
                    pipes += LmPipe(LmPipeKind.DRAIN, i, -1, listOf(LmPt(wall, v.outletY.toDouble()), LmPt(dx, v.outletY.toDouble()), LmPt(dx, 0.0)))
                }
                else -> Unit
            }
        }
        return LmLayout(x, pipes, width, 0.0, width, srcBottom, SOURCE_H, srcBottom + SOURCE_H)
    }

    /** Human-readable problems of a layout: pipes through vessels, crossing pipes, pipes running upward. */
    fun problems(task: LmTask): List<String> = problems(task.vessels, build(task))

    fun problems(vessels: List<LmVessel>, layout: LmLayout): List<String> {
        val out = ArrayList<String>()
        val segs = ArrayList<Triple<Int, LmPt, LmPt>>()
        layout.pipes.forEachIndexed { pi, p ->
            for (k in 0 until p.pts.size - 1) segs += Triple(pi, p.pts[k], p.pts[k + 1])
        }
        for ((pi, a, b) in segs) {
            vessels.forEachIndexed { vi, v ->
                val vx = layout.vesselX[vi]
                val xl = min(a.x, b.x)
                val xr = max(a.x, b.x)
                val yl = min(a.y, b.y)
                val yr = max(a.y, b.y)
                val inside = xr > vx + 0.05 && xl < vx + LiquidMazeLayout.VESSEL_W - 0.05 && yr > v.base + 0.05 && yl < v.rim - 0.05
                if (inside) out += "pipe $pi crosses vessel $vi"
            }
        }
        for (i in segs.indices) for (j in i + 1 until segs.size) {
            if (segs[i].first == segs[j].first) continue
            if (touch(segs[i].second, segs[i].third, segs[j].second, segs[j].third)) out += "pipes ${segs[i].first} and ${segs[j].first} meet"
        }
        return out
    }

    private fun touch(a: LmPt, b: LmPt, c: LmPt, d: LmPt, m: Double = 0.25): Boolean {
        val ax0 = min(a.x, b.x) - m
        val ax1 = max(a.x, b.x) + m
        val ay0 = min(a.y, b.y) - m
        val ay1 = max(a.y, b.y) + m
        val cx0 = min(c.x, d.x)
        val cx1 = max(c.x, d.x)
        val cy0 = min(c.y, d.y)
        val cy1 = max(c.y, d.y)
        return cx1 >= ax0 && cx0 <= ax1 && cy1 >= ay0 && cy0 <= ay1
    }
}
