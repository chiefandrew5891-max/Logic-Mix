package com.akynex.logicmix.domain.mechanical.light

/**
 * Where everything stands in the shared world and how it fits the field. World units: one floor cell is 1, one height
 * level is [HS]. Every object (floor, pedestals, rocks, gems, beam) is projected with the same axonometric formula of
 * [GemProjection], so the whole picture has one projection. The bounds come from the task alone and cover the
 * worst case of every gem (any rotation) and the beam, so nothing can leave the field.
 */
class LightLayout(val task: LightTask, val library: GemLibrary) {
    companion object {
        const val HS = 0.8
        const val PLINTH = 0.18
        const val FLOOR = 0.3
        const val GEM = 0.34
        const val GLOW = 0.12
    }

    /** Height of the top of a pedestal at level [h]. */
    fun top(h: Int) = h * HS + PLINTH

    /** Height of the beam / gem centre for lattice level [z]. */
    fun beamZ(z: Int) = top(z) + 0.96 * GEM

    fun gemRadius(cut: GemCut) = library.mesh(cut).radius * GEM
    fun world(x: Double, y: Double, z: Double) = V3(x, y, z)
    fun centre(p: Pt) = V3(p.x + 0.5, p.y + 0.5, beamZ(p.z))

    fun unit(v: V3): V2 = GemProjection.project(v, 0.0, 0.0, 1.0)

    /** The projected box (scale 1) that holds the picture. */
    val box: DoubleArray by lazy {
        val pts = ArrayList<V2>()
        fun add(x: Double, y: Double, z: Double) { pts.add(unit(V3(x, y, z))) }
        fun cube(x0: Double, y0: Double, x1: Double, y1: Double, z0: Double, z1: Double) {
            for (x in listOf(x0, x1)) for (y in listOf(y0, y1)) for (z in listOf(z0, z1)) add(x, y, z)
        }
        cube(0.0, 0.0, task.width.toDouble(), task.depth.toDouble(), -FLOOR, 0.0)
        task.pedestals.forEach { cube(it.x + 0.05, it.y + 0.05, it.x + 0.95, it.y + 0.95, 0.0, top(it.h)) }
        task.rocks.forEach { cube(it.x + 0.05, it.y + 0.05, it.x + 0.95, it.y + 0.95, 0.0, top(it.h + 1)) }
        task.gems.forEach { g ->
            val slots = if (g.fixed || !task.canMove) listOf(g.startSlot) else task.freeSlots
            val m = library.mesh(g.cut)
            val r = gemRadius(g.cut)
            slots.forEach { s ->
                val p = task.pedestals[s]
                cube(p.x + 0.5 - r, p.y + 0.5 - r, p.x + 0.5 + r, p.y + 0.5 + r, beamZ(p.h) + m.minZ * GEM, beamZ(p.h) + m.maxZ * GEM)
            }
        }
        val lo = beamZ(0) - HS / 2 - GLOW; val hi = beamZ(task.levels - 1) + HS / 2 + GLOW
        cube(0.0 - GLOW, 0.0 - GLOW, task.width + GLOW, task.depth + GLOW, lo, hi)
        doubleArrayOf(pts.minOf { it.x }, pts.minOf { it.y }, pts.maxOf { it.x }, pts.maxOf { it.y })
    }

    class Fit(val scale: Double, val ox: Double, val oy: Double)

    /** Uniform scale and offset that centre the picture inside a [w] x [h] field with [pad] margin. */
    fun fit(w: Double, h: Double, pad: Double): Fit {
        val bw = box[2] - box[0]; val bh = box[3] - box[1]
        val s = minOf((w - 2 * pad) / bw, (h - 2 * pad) / bh)
        return Fit(s, (w - bw * s) / 2 - box[0] * s, (h - bh * s) / 2 - box[1] * s)
    }

    /**
     * The drawn beam: through every lattice point it reaches. A beam that leaves the field or stops at an obstacle is
     * cut half a step after its last free point, so it never leaves the picture.
     */
    fun beamPath(trace: Trace): List<V3> {
        fun drawable(p: Pt) = LightOptics.inside(task, p) && !LightOptics.solid(task, p)
        val pts = trace.points
        val out = ArrayList<V3>()
        pts.forEach { if (drawable(it)) out.add(centre(it)) }
        val last = pts.last()
        if (pts.size >= 2 && !drawable(last)) {
            val a = centre(pts[pts.size - 2]); val b = centre(last)
            out.add(V3((a.x + b.x) / 2, (a.y + b.y) / 2, (a.z + b.z) / 2))
        }
        return out
    }

    fun screen(v: V3, f: Fit): V2 = unit(v).let { V2(f.ox + it.x * f.scale, f.oy + it.y * f.scale) }
}
