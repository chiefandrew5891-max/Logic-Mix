package com.akynex.logicmix.domain.mechanical.light

/**
 * The player's view of the Light Path field: a camera angle around the vertical axis, a zoom and a pan of the picture
 * inside its frame. It never touches the puzzle state. A screen point [p] of the default view appears at
 * [map] (p) after the zoom and pan.
 */
class LightCamera(val yaw: Double = 0.0, val zoom: Double = 1.0, val tx: Double = 0.0, val ty: Double = 0.0) {
    val isDefault: Boolean get() = yaw == 0.0 && zoom == 1.0 && tx == 0.0 && ty == 0.0

    fun map(p: V2) = V2(p.x * zoom + tx, p.y * zoom + ty)

    /**
     * A two-finger step: scale by [dz] and move by [pan] around [centroid], turn the camera by [dYaw] degrees. The
     * field centre [anchor] is kept inside the [w] x [h] frame so the scene can never be lost.
     */
    fun gesture(centroid: V2, dz: Double, dYaw: Double, pan: V2, anchor: V2, w: Double, h: Double): LightCamera {
        val z = (zoom * dz).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val k = z / zoom
        val nx = centroid.x + (tx - centroid.x) * k + pan.x
        val ny = centroid.y + (ty - centroid.y) * k + pan.y
        return LightCamera(norm(yaw + dYaw), z, nx, ny).clamped(anchor, w, h)
    }

    fun panned(dx: Double, dy: Double, anchor: V2, w: Double, h: Double) = LightCamera(yaw, zoom, tx + dx, ty + dy).clamped(anchor, w, h)

    private fun clamped(anchor: V2, w: Double, h: Double): LightCamera {
        val sx = anchor.x * zoom + tx; val sy = anchor.y * zoom + ty
        val cx = sx.coerceIn(0.0, w); val cy = sy.coerceIn(0.0, h)
        return if (cx == sx && cy == sy) this else LightCamera(yaw, zoom, tx + cx - sx, ty + cy - sy)
    }

    /** The camera [f] of the way (0..1) from this one to the default view, turning the short way round. */
    fun towardsDefault(f: Double): LightCamera {
        if (f >= 1.0) return LightCamera()
        val short = norm(yaw).let { if (it > 180.0) it - 360.0 else it }
        return LightCamera(short * (1 - f), zoom + (1.0 - zoom) * f, tx * (1 - f), ty * (1 - f))
    }

    companion object {
        const val MIN_ZOOM = 1.0
        const val MAX_ZOOM = 3.0
        private fun norm(a: Double) = ((a % 360.0) + 360.0) % 360.0
    }
}
