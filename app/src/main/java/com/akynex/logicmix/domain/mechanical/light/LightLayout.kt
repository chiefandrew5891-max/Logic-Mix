package com.akynex.logicmix.domain.mechanical.light

/**
 * Where everything stands in the shared world and how it fits the field. World units: one floor cell is 1, one height
 * level is [HS]. Every object (floor, pedestals, rocks, gems, beam) is projected with the same axonometric formula of
 * [GemProjection], so the whole picture has one projection. The bounds come from the task alone and cover the
 * worst case of every gem (any rotation) and the beam, so nothing can leave the field.
 */
class LightLayout(val task: LightTask, val library: GemLibrary, private val extraBounds: List<V3> = emptyList()) {
    companion object {
        /** Height of the top of a pedestal at level [h]. */
        fun capTop(h: Int) = h * HS + PLINTH
        const val HS = 0.8
        const val PLINTH = 0.18
        const val FLOOR = 0.3
        const val GEM = 0.34
        const val GLOW = 0.12

        /** World scale of the supplied device models and the distance from the optical centre to their beam anchors. */
        const val DEVICE_SCALE = 0.32
        const val SUN_ANCHOR = 0.475 * DEVICE_SCALE
        const val ORB_ANCHOR = 0.7 * DEVICE_SCALE
    }

    /** Height of the top of a pedestal at level [h]. */
    fun top(h: Int) = capTop(h)

    /** Height of the beam / gem centre for height level [z]. */
    fun beamZ(z: Int) = top(z) + 0.96 * GEM

    /** Drawn height of the logical world height [zl] (see [LightWorld.z]); a straight line stays straight. */
    fun zOf(zl: Double) = beamZ(0) + (zl - LightWorld.z(0)) * (HS / 0.5)

    fun gemRadius(cut: GemCut) = library.mesh(cut).radius * GEM
    fun world(x: Double, y: Double, z: Double) = V3(x, y, z)
    fun centre(p: Pedestal) = V3(p.x + 0.5, p.y + 0.5, beamZ(p.h))
    fun point(p: P3) = V3(p.x + 0.5, p.y + 0.5, zOf(p.z))

    /** Distance from a gem centre to the tip of its port arrow, and to the root, in logical units. */
    val ARROW_FAR = 0.66
    val ARROW_NEAR = 0.32
    val STUB_FROM = 0.3
    val STUB_TO = 0.85

    fun along(c: P3, d: Dir3, r: Double): P3 {
        val v = LightWorld.vec(d); val l = Math.sqrt(v.x * v.x + v.y * v.y + v.z * v.z)
        return P3(c.x + v.x / l * r, c.y + v.y / l * r, c.z + v.z / l * r)
    }

    /** Drawn direction of [d] as a unit world vector (the height part is stretched like everything else in the picture). */
    fun drawnDir(c: P3, d: Dir3): V3 {
        val a = point(c); val b = point(along(c, d, 1.0))
        val v = V3(b.x - a.x, b.y - a.y, b.z - a.z)
        return v * (1.0 / Math.sqrt(v.dot(v)))
    }

    /** The short static stub of the source: from the surface of its lens a little way along its direction. */
    fun stub(src: LightSource): Pair<V3, V3> {
        val p = task.pedestals[src.slot]
        val c = LightWorld.centre(p.x, p.y, p.h)
        return centre(p) + drawnDir(c, src.dir) * SUN_ANCHOR to point(along(c, src.dir, STUB_TO))
    }

    /** The marker of a port on pedestal [p]: an arrow from [from] to [to]; an entrance points into the gem, an exit away from it. */
    fun portArrow(p: Pedestal, dir: Dir3, entrance: Boolean): Pair<V3, V3> {
        val c = LightWorld.centre(p.x, p.y, p.h)
        val outer = point(along(c, dir, ARROW_FAR)); val inner = point(along(c, dir, ARROW_NEAR))
        return if (entrance) outer to inner else inner to outer
    }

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
        fun arrowBox(p: Pedestal, d: Dir3) {
            val c = LightWorld.centre(p.x, p.y, p.h)
            val a = point(along(c, d, ARROW_FAR + 0.1)); pts.add(unit(a))
        }
        task.gems.forEach { g ->
            val slots = if (g.fixed || !task.canMove) listOf(g.startSlot) else task.freeSlots
            val m = library.mesh(g.cut)
            val r = gemRadius(g.cut)
            slots.forEach { s ->
                val p = task.pedestals[s]
                cube(p.x + 0.5 - r, p.y + 0.5 - r, p.x + 0.5 + r, p.y + 0.5 + r, beamZ(p.h) + m.minZ * GEM, beamZ(p.h) + m.maxZ * GEM)
                for (yaw in 0..3) { g.entrances(yaw).forEach { arrowBox(p, it) }; g.exits(yaw).forEach { arrowBox(p, it) } }
            }
        }
        task.sources.forEach { src ->
            val p = task.pedestals[src.slot]
            arrowBox(p, src.dir)
            pts.add(unit(point(along(LightWorld.centre(p.x, p.y, p.h), src.dir, STUB_TO + 0.1))))
        }
        task.receivers.forEach { arrowBox(task.pedestals[it.slot], it.port) }
        (task.sources.map { it.slot } + task.receivers.map { it.slot }).forEach { s ->
            val p = task.pedestals[s]
            cube(p.x + 0.5 - 0.42, p.y + 0.5 - 0.42, p.x + 0.5 + 0.42, p.y + 0.5 + 0.42, beamZ(p.h) - 0.5, beamZ(p.h) + 0.5)
        }
        val lo = beamZ(0) - HS / 2 - GLOW; val hi = beamZ(task.levels - 1) + HS / 2 + GLOW
        cube(0.0 - GLOW, 0.0 - GLOW, task.width + GLOW, task.depth + GLOW, lo, hi)
        // the island is drawn from every side: keep the whole turn inside the field
        for (v in extraBounds) for (yaw in 0 until 360 step 15) pts.add(unit(view(v, yaw.toDouble())))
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
     * The drawn beam as straight pieces between the surfaces of the objects it meets: it leaves the emitter lens, enters
     * and leaves each gem on its surface and ends on the aperture of the receiver, the obstacle or the field edge.
     */
    fun beamSegments(trace: Trace): List<Pair<V3, V3>> {
        val pts = trace.points
        val out = ArrayList<Pair<V3, V3>>()
        for (i in 0 until pts.size - 1) {
            val a = pts[i]; val b = pts[i + 1]
            val dx = b.x - a.x; val dy = b.y - a.y; val dz = b.z - a.z
            val l = Math.sqrt(dx * dx + dy * dy + dz * dz)
            if (l < 1e-9) continue
            val endsOnCentre = i + 1 < pts.size - 1 || trace.end == TraceEnd.REACHED
            val a3 = point(a); val b3 = point(b)
            val drawn = Math.sqrt((b3.x - a3.x).let { it * it } + (b3.y - a3.y).let { it * it } + (b3.z - a3.z).let { it * it })
            val last = i + 1 == pts.size - 1
            // the first piece starts on the lens of the emitter, the last one ends on the aperture of the receiver
            val s = if (i == 0) SUN_ANCHOR / drawn else 0.3 / l
            val e = if (!endsOnCentre) 1.0 else if (trace.end == TraceEnd.REACHED && last) 1 - ORB_ANCHOR / drawn else 1 - 0.3 / l
            if (s >= e) continue
            out.add(point(P3(a.x + dx * s, a.y + dy * s, a.z + dz * s)) to point(P3(a.x + dx * e, a.y + dy * e, a.z + dz * e)))
        }
        return out
    }

    /** A drawn piece of light: the two ends of the straight piece and the logical colour mask it carries. */
    class FlowPiece(val a: V3, val b: V3, val colour: Int)

    /**
     * The drawn branches of a [flow]: every beam leaves the lens of its emitter or the surface of a gem and ends on a
     * gem, on the aperture of a receiver, or where an obstacle or the field edge stops it.
     */
    fun flowPieces(flow: LightFlow): List<FlowPiece> {
        val out = ArrayList<FlowPiece>()
        for (sg in flow.segments) {
            val a = sg.from; val b = sg.to
            val dx = b.x - a.x; val dy = b.y - a.y; val dz = b.z - a.z
            val l = Math.sqrt(dx * dx + dy * dy + dz * dz)
            if (l < 1e-9) continue
            val a3 = point(a); val b3 = point(b)
            val drawn = Math.sqrt((b3.x - a3.x).let { it * it } + (b3.y - a3.y).let { it * it } + (b3.z - a3.z).let { it * it })
            val fromSource = task.sources.any { it.slot == sg.fromSlot && it.dir == sg.dir }
            val s = if (fromSource) SUN_ANCHOR / drawn else 0.3 / l
            val e = when {
                !sg.accepted -> 1.0
                task.isReceiver(sg.toSlot) -> 1 - ORB_ANCHOR / drawn
                else -> 1 - 0.3 / l
            }
            if (s >= e) continue
            out.add(FlowPiece(point(P3(a.x + dx * s, a.y + dy * s, a.z + dz * s)), point(P3(a.x + dx * e, a.y + dy * e, a.z + dz * e)), sg.colour))
        }
        return out
    }

    /** The point [v] as the camera that has turned by [yaw] degrees around the vertical axis through the field centre sees it. */
    fun view(v: V3, yaw: Double): V3 {
        if (yaw == 0.0) return v
        val cx = task.width / 2.0; val cy = task.depth / 2.0
        val r = GemProjection.rotateYaw(V3(v.x - cx, v.y - cy, v.z), yaw)
        return V3(r.x + cx, r.y + cy, r.z)
    }

    /** Fixed axonometric projection of the (possibly turned) world; [yaw] is the camera angle. */
    fun screen(v: V3, f: Fit, yaw: Double = 0.0): V2 = unit(view(v, yaw)).let { V2(f.ox + it.x * f.scale, f.oy + it.y * f.scale) }

    /** The screen point of the field centre: it does not move when the camera turns. */
    fun anchor(f: Fit): V2 = screen(V3(task.width / 2.0, task.depth / 2.0, 0.0), f)

    /** Drawing order key of an object standing on cell ([x], [y]): the farther from the viewer, the smaller. */
    fun depth(x: Int, y: Int, yaw: Double): Double = view(V3(x + 0.5, y + 0.5, 0.0), yaw).let { it.x + it.y }

    /** The pedestal whose centre, seen by [cam], is nearest to [at] within [reach] pixels; -1 if none. */
    fun pick(at: V2, f: Fit, cam: LightCamera, reach: Double): Int {
        var best = -1; var bestD = Double.MAX_VALUE
        task.pedestals.forEachIndexed { i, p ->
            val c = cam.map(screen(centre(p), f, cam.yaw))
            val d = Math.hypot(c.x - at.x, c.y - at.y)
            if (d <= reach * cam.zoom.coerceAtLeast(1.0) && d <= bestD) { best = i; bestD = d }
        }
        return best
    }
}
