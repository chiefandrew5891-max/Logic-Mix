package com.akynex.logicmix.domain.matchstick

import kotlin.math.hypot

/** A stick as a pixel-space segment, kept free of UI types so touch picking is unit tested on the JVM. */
data class HitSeg(val ax: Float, val ay: Float, val bx: Float, val by: Float)

object StickHit {
    /** Distances closer than this (px) count as a tie. */
    const val TIE_EPS = 0.5f

    fun distance(px: Float, py: Float, s: HitSeg): Float {
        val dx = s.bx - s.ax
        val dy = s.by - s.ay
        val len2 = dx * dx + dy * dy
        val t = if (len2 == 0f) 0f else (((px - s.ax) * dx + (py - s.ay) * dy) / len2).coerceIn(0f, 1f)
        return hypot(px - (s.ax + t * dx), py - (s.ay + t * dy))
    }

    /**
     * Index (into [candidates]) of the stick whose body is closest to the touch, within [radius].
     * Crossing sticks share a centre, so the distance to the body (not the centre) separates them; an exact tie goes to the
     * stick drawn last (highest position in [candidates]), i.e. the one visible on top.
     */
    fun pick(px: Float, py: Float, candidates: List<HitSeg>, radius: Float): Int? {
        if (candidates.isEmpty()) return null
        val d = FloatArray(candidates.size) { distance(px, py, candidates[it]) }
        val min = d.min()
        if (min > radius) return null
        return d.indices.last { d[it] <= min + TIE_EPS }
    }
}
