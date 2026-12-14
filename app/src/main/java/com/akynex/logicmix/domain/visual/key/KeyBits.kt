package com.akynex.logicmix.domain.visual.key

import com.akynex.logicmix.domain.visual.comp.P
import com.akynex.logicmix.domain.visual.key.KeyShape.Circle
import com.akynex.logicmix.domain.visual.key.KeyShape.Rect

/**
 * V3 cross-sections of the working part of a key ("bit"): a block with steps, square, trapezoid and half-round grooves, diagonal guides and wavy
 * channels. Same recipe model as [KeyProfiles], so the mutation generator and the validator are shared. Features sit on the outline so every
 * groove is open to the edge (one simple ring) and every mutation stays a mechanical change.
 */
object KeyBits {
    private fun poly(vararg v: Double) = KeyShape.Poly(List(v.size / 2) { P(v[2 * it], v[2 * it + 1]) })
    private fun rpoly(r: Double, vararg v: Double): KeyShape { val pts = List(v.size / 2) { P(v[2 * it], v[2 * it + 1]) }; return KeyShape.RPoly(pts, List(pts.size) { r }) }
    private fun add(s: KeyShape, x: Double = 0.0, y: Double = 0.0, rot: Double = 0.0) = KeyPart(true, s, x, y, rot)
    private fun cut(s: KeyShape, x: Double = 0.0, y: Double = 0.0, rot: Double = 0.0) = KeyPart(false, s, x, y, rot)
    private fun slot(len: Double, w: Double, amp: Double, ph: Double = 0.0) = KeyShape.Wave(len, w, amp, 1.0, ph)

    val defs: List<KeyDef> = listOf(
        KeyDef("kb-01", "step-bit", "block", listOf(
            add(Rect(34.0, 78.0)), cut(Rect(14.0, 18.0), -17.0, -24.0), cut(Rect(14.0, 22.0), 17.0, 20.0), add(Rect(12.0, 14.0), -20.0, 10.0))),
        KeyDef("kb-02", "wave-slot-bit", "channel", listOf(
            add(Rect(38.0, 80.0)), cut(slot(40.0, 9.0, 5.0), -6.0, 12.0, 90.0), add(Rect(14.0, 18.0), 22.0, -20.0), cut(Rect(10.0, 12.0), 19.0, 30.0))),
        KeyDef("kb-03", "comb-bit", "stepped", listOf(
            add(poly(-18.0, -40.0, 8.0, -40.0, 8.0, -28.0, 20.0, -28.0, 20.0, -8.0, 12.0, -8.0, 12.0, 12.0, 22.0, 12.0, 22.0, 40.0, -18.0, 40.0)),
            cut(Circle(9.0), -18.0, -12.0), cut(poly(-26.0, 12.0, -10.0, 16.0, -10.0, 28.0, -26.0, 32.0)), add(Rect(8.0, 10.0), -22.0, -30.0))),
        KeyDef("kb-04", "diagonal-guide-bit", "diagonal", listOf(
            add(rpoly(5.0, -20.0, -40.0, 20.0, -40.0, 20.0, 40.0, -20.0, 40.0)), cut(Rect(8.0, 34.0), -20.0, -16.0, 40.0), cut(Circle(8.0), 20.0, -24.0),
            cut(poly(14.0, 0.0, 30.0, -4.0, 30.0, 16.0, 14.0, 12.0)), add(Rect(10.0, 16.0), -22.0, 22.0), add(Rect(6.0, 8.0), -27.0, 30.0))),
        KeyDef("kb-05", "multi-step-wave-bit", "complex", listOf(
            add(Rect(36.0, 82.0)), add(Circle(14.0), -18.0, -30.0), cut(slot(36.0, 9.0, 6.0, 0.0), 8.0, -4.0, 90.0), cut(Rect(10.0, 22.0), -18.0, 18.0),
            cut(Circle(7.0), 18.0, 26.0), add(Rect(12.0, 10.0), -22.0, 38.0), cut(Rect(12.0, 8.0), 18.0, -34.0))))

    val all: List<KeyProfile> by lazy { defs.map { requireNotNull(KeyProfiles.build(it)) { "bit ${it.id} does not make one simple ring" } } }
}
