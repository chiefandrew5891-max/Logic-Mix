package com.akynex.logicmix.domain.mechanical.lever

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class LeverPt(val x: Double, val y: Double)

/** Where every beam pivot and every slot of a task is, in board units (y grows downwards). */
class LeverGeometry(val pivots: List<LeverPt>, val slots: Map<Int, LeverPt>)

class LeverBounds(val minX: Double, val maxX: Double, val minY: Double, val maxY: Double)

/** Framing of the lever field: derived from the task only, so it never moves while weights, supports or beams change. */
class LeverViewport(val scale: Double, val height: Double, private val originX: Double, private val originY: Double) {
    fun x(u: Double) = (u - originX) * scale
    fun y(u: Double) = (u - originY) * scale
}

object LeverLayout {
    const val U = 10.0          // distance between marks
    const val ROW = 34.0        // vertical step between a beam and the beam hanging from it
    const val TOP = 12.0        // height of the root beam below the ceiling rail
    const val ROPE = 5.0        // string from a beam to the weight it carries
    const val EDGE = 6.0        // room beyond a beam end for a weight hanging there
    const val MAX_TILT_DEG = 5.0
    private const val TILT_ALLOWANCE = 5.0

    fun weightWidth(mass: Int) = 6.0 + min(mass, 12) * 0.28
    fun weightHeight(mass: Int) = 8.0 + min(mass, 12) * 0.7
    private val maxWeightHeight = weightHeight(12)

    /** Guide rail of a single standing lever: below the lowest possible weight, so it never crosses a hanging weight. */
    val GUIDE_DROP = ROPE + maxWeightHeight + 4.0
    const val GUIDE_THICK = 2.6
    /** Guide rail of a movable hanging beam runs parallel to it this far above its axis. */
    const val RAIL_UP = 5.6

    /** Positions for the given support choices; [angle] (radians, clockwise on screen) tilts a beam about its pivot. */
    fun geometry(task: LeverTask, state: LeverState, angle: (Int) -> Double = { 0.0 }): LeverGeometry {
        val pivots = arrayOfNulls<LeverPt>(task.beams.size)
        val slots = HashMap<Int, LeverPt>()
        fun place(beam: Int, at: LeverPt) {
            pivots[beam] = at
            val p = state.pivotOf(task, beam)
            val a = angle(beam)
            for (s in task.slotsOf(beam)) {
                val d = (s.x - p) * U
                val pt = LeverPt(at.x + d * cos(a), at.y + d * sin(a))
                slots[s.id] = pt
                if (s.kind == LeverSlotKind.LINK) place(s.child, LeverPt(pt.x, pt.y + ROW))
            }
        }
        place(0, LeverPt(state.pivotOf(task, 0) * U, TOP))
        return LeverGeometry(pivots.map { it ?: LeverPt(0.0, 0.0) }, slots)
    }

    /** Interval of the left end of each beam over every allowed support choice. */
    private fun leftRanges(task: LeverTask): Array<DoubleArray> {
        val out = Array(task.beams.size) { doubleArrayOf(0.0, 0.0) }
        fun walk(beam: Int) {
            for (s in task.slotsOf(beam)) if (s.kind == LeverSlotKind.LINK) {
                val c = task.beams[s.child]
                out[s.child] = doubleArrayOf(
                    out[beam][0] + s.x * U - c.pivots.max() * U,
                    out[beam][1] + s.x * U - c.pivots.min() * U,
                )
                walk(s.child)
            }
        }
        walk(0)
        return out
    }

    /** Horizontal extent of every beam over all support choices, including room for end weights. */
    private fun spans(task: LeverTask): List<Pair<Double, Double>> {
        val left = leftRanges(task)
        return task.beams.map { b -> (left[b.id][0] - EDGE) to (left[b.id][1] + b.length * U + EDGE) }
    }

    /** Beams of one row would draw over each other for some choice of supports. */
    fun overlaps(task: LeverTask): Boolean {
        val sp = spans(task)
        for (a in task.beams.indices) for (b in a + 1 until task.beams.size) {
            if (task.depth(a) != task.depth(b)) continue
            if (sp[a].first < sp[b].second && sp[b].first < sp[a].second) return true
        }
        return false
    }

    /** Everything the picture can ever contain: all beams at all support choices, ropes, the heaviest weights and the settle animation. */
    fun bounds(task: LeverTask): LeverBounds {
        val sp = spans(task)
        var maxDepth = 0
        for (b in task.beams) maxDepth = max(maxDepth, task.depth(b.id))
        var bottom = TOP + maxDepth * ROW + TILT_ALLOWANCE * (maxDepth + 1) + ROPE + maxWeightHeight
        if (task.beams.size == 1) bottom = max(bottom, TOP + GUIDE_DROP + GUIDE_THICK)
        return LeverBounds(sp.minOf { it.first }, sp.maxOf { it.second }, 0.0 - TILT_ALLOWANCE, bottom)
    }

    fun fit(task: LeverTask, width: Double, maxHeight: Double, padPx: Double, extraPx: Double): LeverViewport {
        val b = bounds(task)
        val spanX = max(b.maxX - b.minX, 60.0)
        val spanY = max(b.maxY - b.minY, 40.0)
        val margin = 2 * (padPx + extraPx)
        val s = min((width - margin) / spanX, (maxHeight - margin) / spanY)
        val h = spanY * s + margin
        val cx = (b.minX + b.maxX) / 2
        val cy = (b.minY + b.maxY) / 2
        return LeverViewport(s, h, cx - width / (2 * s), cy - h / (2 * s))
    }

    /** Settle animation after a win: a damped swing about level, ending exactly level. [t] in seconds. */
    fun swing(t: Double, depth: Int): Double {
        val a = Math.toRadians(MAX_TILT_DEG) * Math.exp(-2.6 * t) * sin(7.0 * t + depth * 0.7)
        return if (t > 2.4) 0.0 else a
    }
}
