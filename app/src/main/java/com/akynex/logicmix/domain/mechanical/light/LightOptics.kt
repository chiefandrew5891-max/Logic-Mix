package com.akynex.logicmix.domain.mechanical.light

/** How a gem changes a beam that enters it: [turn] quarter turns counter-clockwise and the new vertical step. */
data class Redirect(val turn: Int, val dz: Int)

enum class TraceEnd { REACHED, BLOCKED, ABSORBED, LEFT, LOOP }

/** The beam as lattice points from the emitter on; [hits] are the gem ids it passed through, in order. */
class Trace(val points: List<Pt>, val hits: List<Int>, val end: TraceEnd)

/**
 * The discrete optical model. A beam moves one lattice step at a time: one step in X or Y and a vertical step of
 * -1, 0 or +1. A gem sits exactly on a lattice point; it is entered with some heading and reacts according to its cut
 * and to the heading relative to the way the gem faces. Every rule is a plain table, nothing depends on the colour.
 *
 *  - Round: lifts the beam one step, any heading.      - Oval: lowers it one step, any heading.
 *  - Trillion: flips the vertical step.                - Princess: only along its axis, flattens the beam.
 *  - Emerald: one-sided mirror, left turn when the beam comes along its facing, right turn when it comes from its left.
 *  - Asscher: two-sided mirror ("/" or "\" by rotation).
 *  - Hexagon: climbing mirror (like Emerald, plus one step up).  - Marquise: diving mirror (plus one step down).
 */
object LightOptics {
    const val MAX_STEPS = 400

    fun redirect(cut: GemCut, heading: Int, dz: Int, yaw: Int): Redirect? {
        val rel = Math.floorMod(heading - yaw, 4)
        fun up(v: Int) = minOf(1, v + 1)
        fun down(v: Int) = maxOf(-1, v - 1)
        return when (cut) {
            GemCut.ROUND -> Redirect(0, up(dz))
            GemCut.OVAL -> Redirect(0, down(dz))
            GemCut.TRILLION -> Redirect(0, -dz)
            GemCut.PRINCESS -> if (rel % 2 == 0) Redirect(0, 0) else null
            GemCut.EMERALD -> when (rel) { 0 -> Redirect(1, dz); 1 -> Redirect(3, dz); else -> null }
            GemCut.ASSCHER -> Redirect(if (rel % 2 == 0) 1 else 3, dz)
            GemCut.HEXAGON -> when (rel) { 0 -> Redirect(1, up(dz)); 1 -> Redirect(3, up(dz)); else -> null }
            GemCut.MARQUISE -> when (rel) { 0 -> Redirect(1, down(dz)); 1 -> Redirect(3, down(dz)); else -> null }
        }
    }

    /** Whether a gem of [cut] changes the vertical step; used to describe and to classify tasks. */
    fun changesHeight(cut: GemCut) = cut in setOf(GemCut.ROUND, GemCut.OVAL, GemCut.TRILLION, GemCut.HEXAGON, GemCut.MARQUISE, GemCut.PRINCESS)

    fun solid(task: LightTask, p: Pt): Boolean =
        task.pedestals.any { it.x == p.x && it.y == p.y && p.z < it.h } || task.rocks.any { it.x == p.x && it.y == p.y && p.z <= it.h }

    fun inside(task: LightTask, p: Pt) = p.x in 0 until task.width && p.y in 0 until task.depth && p.z in 0 until task.levels

    fun trace(task: LightTask, state: LightState): Trace {
        val gemAt = HashMap<Int, Int>()
        task.gems.forEach { gemAt[state.slots[it.id]] = it.id }
        var pos = task.sourcePoint
        var heading = task.source.heading
        var dz = task.source.dz
        val points = arrayListOf(pos)
        val hits = arrayListOf<Int>()
        val seen = HashSet<String>()
        repeat(MAX_STEPS) {
            val next = Pt(pos.x + Heading.dx(heading), pos.y + Heading.dy(heading), pos.z + dz)
            points.add(next)
            if (!inside(task, next)) return Trace(points, hits, TraceEnd.LEFT)
            if (solid(task, next)) return Trace(points, hits, TraceEnd.BLOCKED)
            val slot = task.slotAtPoint(next)
            if (slot == task.receiverSlot) return Trace(points, hits, TraceEnd.REACHED)
            if (slot == task.source.slot) return Trace(points, hits, TraceEnd.BLOCKED)
            val g = if (slot >= 0) gemAt[slot] else null
            if (g != null) {
                val gem = task.gems[g]
                val r = redirect(gem.cut, heading, dz, state.yaws[g]) ?: return Trace(points, hits, TraceEnd.ABSORBED)
                hits.add(g)
                heading = Math.floorMod(heading + r.turn, 4)
                dz = r.dz
            }
            if (!seen.add("${next.x},${next.y},${next.z},$heading,$dz")) return Trace(points, hits, TraceEnd.LOOP)
            pos = next
        }
        return Trace(points, hits, TraceEnd.LOOP)
    }

    fun isCorrect(task: LightTask, state: LightState) = trace(task, state).end == TraceEnd.REACHED
}
