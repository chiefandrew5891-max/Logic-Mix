package com.akynex.logicmix.domain.mechanical.light

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** A point of the world in logical units: x, y in cells (a cell centre is an integer), z the real height. */
data class P3(val x: Double, val y: Double, val z: Double)

/** The single world of Light Path: every height, radius and box used by the tracer, the generator and the drawing. */
object LightWorld {
    /** Real height of the optical centre on level [h]. */
    fun z(h: Int) = 0.58 + 0.5 * h

    /** Top of a pedestal that carries level [h]. */
    fun pedestalTop(h: Int) = z(h) - 0.18

    /** A rock of level [h] stops every beam that is lower than this. */
    fun rockTop(h: Int) = z(h) + 0.3

    const val PEDESTAL_HALF = 0.35
    const val ROCK_HALF = 0.42

    /** A gem, the emitter and the receiver are balls of this radius around the optical centre. */
    const val BODY = 0.3

    /** A beam enters a gem only when it passes this close to the optical centre. */
    const val CORE = 0.05

    fun centre(x: Int, y: Int, h: Int) = P3(x.toDouble(), y.toDouble(), z(h))
    fun vec(d: Dir3) = P3(d.x.toDouble(), d.y.toDouble(), 0.5 * d.h)
}

enum class TraceEnd { REACHED, BLOCKED, ABSORBED, LEFT, LOOP }

/**
 * The beam: [points] from the emitter centre through every gem centre it entered to its last point; [hits] are the gem
 * ids in order. The last point is on the obstacle or the field boundary where the beam stopped.
 */
class Trace(val points: List<P3>, val hits: List<Int>, val end: TraceEnd)

/** The first thing a straight beam meets. */
sealed class Hit(val t: Double) {
    class Gem(val slot: Int, val onAxis: Boolean, t: Double) : Hit(t)
    class Receiver(val onAxis: Boolean, t: Double) : Hit(t)
    class Source(t: Double) : Hit(t)
    class Solid(t: Double) : Hit(t)
    class Edge(t: Double) : Hit(t)
}

/**
 * The discrete optical model. A beam is a straight ray from the centre of a device along a primitive direction. It
 * stops at the first real obstacle: a pedestal, a rock, a gem body, the receiver or the field edge. A gem that the beam
 * reaches exactly through its optical centre lets it in only if the beam travels against the gem's entrance port; then
 * the beam leaves along the exit port. Both ports turn with the gem. Heights are real: a gem one level off the line of
 * the beam is simply missed. Colour and cut never matter.
 */
object LightOptics {
    const val MAX_HITS = 40

    private fun centreOf(task: LightTask, slot: Int): P3 = task.pedestals[slot].let { LightWorld.centre(it.x, it.y, it.h) }

    private fun length(d: P3) = sqrt(d.x * d.x + d.y * d.y + d.z * d.z)

    /** Distance along the unit ray where it first enters the ball, and the miss distance at the nearest approach; null if it misses. */
    private fun ball(o: P3, d: P3, len: Double, c: P3): Pair<Double, Double>? {
        val ux = d.x / len; val uy = d.y / len; val uz = d.z / len
        val ox = c.x - o.x; val oy = c.y - o.y; val oz = c.z - o.z
        val along = ox * ux + oy * uy + oz * uz
        if (along <= 1e-9) return null
        val px = ox - ux * along; val py = oy - uy * along; val pz = oz - uz * along
        val miss = sqrt(px * px + py * py + pz * pz)
        if (miss > LightWorld.BODY) return null
        val entry = along - sqrt(max(0.0, LightWorld.BODY * LightWorld.BODY - miss * miss))
        return max(entry, 1e-9) to miss
    }

    /** Ray against an axis-aligned box; the entry distance along the unit ray or null. */
    private fun box(o: P3, d: P3, len: Double, x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double): Double? {
        var lo = 0.0; var hi = Double.MAX_VALUE
        fun slab(p: Double, v: Double, a: Double, b: Double): Boolean {
            val u = v / len
            if (abs(u) < 1e-12) return p in a..b
            var t0 = (a - p) / u; var t1 = (b - p) / u
            if (t0 > t1) { val s = t0; t0 = t1; t1 = s }
            lo = max(lo, t0); hi = min(hi, t1)
            return lo <= hi
        }
        if (!slab(o.x, d.x, x0, x1) || !slab(o.y, d.y, y0, y1) || !slab(o.z, d.z, z0, z1)) return null
        return if (hi > 1e-9) lo else null
    }

    /** Where the ray leaves the field: the footprint of the board and a band a little above the top level and below the floor. */
    fun edge(task: LightTask, o: P3, dir: Dir3): Double {
        val d = LightWorld.vec(dir); val len = length(d)
        var hi = Double.MAX_VALUE
        fun slab(p: Double, v: Double, a: Double, b: Double) {
            val u = v / len
            if (abs(u) < 1e-12) return
            hi = min(hi, max((a - p) / u, (b - p) / u))
        }
        slab(o.x, d.x, -0.5, task.width - 0.5)
        slab(o.y, d.y, -0.5, task.depth - 0.5)
        slab(o.z, d.z, LightWorld.z(0) - 0.25, LightWorld.z(task.levels - 1) + 0.25)
        return hi
    }

    /**
     * The first thing met by the beam that starts at [o] (the centre of the device on [ownSlot], which is ignored) and
     * goes along [dir]. [gemAt] maps a pedestal slot to the gem standing on it.
     */
    fun firstHit(task: LightTask, gemAt: Map<Int, Int>, o: P3, ownSlot: Int, dir: Dir3): Hit {
        val d = LightWorld.vec(dir); val len = length(d)
        var best: Hit = Hit.Edge(edge(task, o, dir))
        fun offer(h: Hit) { if (h.t < best.t) best = h }
        for ((slot, p) in task.pedestals.withIndex()) {
            if (slot == ownSlot) continue
            val occupied = slot == task.receiver.slot || slot == task.source.slot || slot in gemAt
            if (occupied) {
                val b = ball(o, d, len, centreOf(task, slot))
                if (b != null) {
                    val on = b.second <= LightWorld.CORE
                    offer(
                        when (slot) {
                            task.receiver.slot -> Hit.Receiver(on, b.first)
                            task.source.slot -> Hit.Source(b.first)
                            else -> Hit.Gem(slot, on, b.first)
                        },
                    )
                    continue
                }
            }
            box(o, d, len, p.x - LightWorld.PEDESTAL_HALF, p.y - LightWorld.PEDESTAL_HALF, 0.0, p.x + LightWorld.PEDESTAL_HALF, p.y + LightWorld.PEDESTAL_HALF, LightWorld.pedestalTop(p.h))?.let { offer(Hit.Solid(it)) }
        }
        for (r in task.rocks) {
            box(o, d, len, r.x - LightWorld.ROCK_HALF, r.y - LightWorld.ROCK_HALF, 0.0, r.x + LightWorld.ROCK_HALF, r.y + LightWorld.ROCK_HALF, LightWorld.rockTop(r.h))?.let { offer(Hit.Solid(it)) }
        }
        return best
    }

    /** Pedestal slot -> id of the gem standing on it. */
    fun gemAt(task: LightTask, state: LightState): Map<Int, Int> = task.gems.associate { state.slots[it.id] to it.id }

    /** The point [t] along the unit ray from [o]. */
    fun at(o: P3, dir: Dir3, t: Double): P3 {
        val d = LightWorld.vec(dir); val len = length(d)
        return P3(o.x + d.x / len * t, o.y + d.y / len * t, o.z + d.z / len * t)
    }

    fun trace(task: LightTask, state: LightState): Trace {
        val at = gemAt(task, state)
        val src = task.pedestals[task.source.slot]
        var o = LightWorld.centre(src.x, src.y, src.h)
        var own = task.source.slot
        var dir = task.source.dir
        val points = arrayListOf(o)
        val hits = arrayListOf<Int>()
        val seen = HashSet<String>()
        repeat(MAX_HITS) {
            val hit = firstHit(task, at, o, own, dir)
            val end = at(o, dir, hit.t)
            when (hit) {
                is Hit.Edge -> { points.add(end); return Trace(points, hits, TraceEnd.LEFT) }
                is Hit.Solid, is Hit.Source -> { points.add(end); return Trace(points, hits, TraceEnd.BLOCKED) }
                is Hit.Receiver -> {
                    if (hit.onAxis && dir == -task.receiver.port) {
                        val p = task.pedestals[task.receiver.slot]
                        points.add(LightWorld.centre(p.x, p.y, p.h))
                        return Trace(points, hits, TraceEnd.REACHED)
                    }
                    points.add(end)
                    return Trace(points, hits, if (hit.onAxis) TraceEnd.ABSORBED else TraceEnd.BLOCKED)
                }
                is Hit.Gem -> {
                    val g = at.getValue(hit.slot)
                    val gem = task.gems[g]
                    val p = task.pedestals[hit.slot]
                    if (!hit.onAxis) { points.add(end); return Trace(points, hits, TraceEnd.BLOCKED) }
                    if (dir != -gem.entrance(state.yaws[g])) { points.add(end); return Trace(points, hits, TraceEnd.ABSORBED) }
                    if (!seen.add("$g/$dir")) return Trace(points, hits, TraceEnd.LOOP)
                    hits.add(g)
                    o = LightWorld.centre(p.x, p.y, p.h)
                    points.add(o)
                    own = hit.slot
                    dir = gem.exit(state.yaws[g])
                }
            }
        }
        return Trace(points, hits, TraceEnd.LOOP)
    }

    fun isCorrect(task: LightTask, state: LightState) = trace(task, state).end == TraceEnd.REACHED
}
