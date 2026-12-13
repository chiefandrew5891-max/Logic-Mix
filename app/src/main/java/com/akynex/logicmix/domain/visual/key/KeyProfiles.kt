package com.akynex.logicmix.domain.visual.key

import com.akynex.logicmix.domain.visual.comp.P
import com.akynex.logicmix.domain.visual.comp.Region
import com.akynex.logicmix.domain.visual.key.KeyShape.Circle
import com.akynex.logicmix.domain.visual.key.KeyShape.Ellipse
import com.akynex.logicmix.domain.visual.key.KeyShape.Rect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A ready profile: the recipe, the normalised hole contour (the canonical outline of both lock and key) and its measured symmetry. */
class KeyProfile(val def: KeyDef, val norm: KeyNorm, val hole: Region, val raw: Region) {
    val id get() = def.id
    val probe: KeyProbe by lazy { KeyProbe(hole.rings[0]) }

    /** Deviation from the mirror image over all turns: below the visibility threshold of a level the profile is mirror-symmetric for that level. */
    val mirrorDev: Double by lazy { KeyGeom.mirrorDeviation(hole) }
    val rotOrder: Int by lazy { KeyGeom.rotationalOrder(hole) }
}

/**
 * The 30 base profiles, six per level (D1..D5), each built from its own recipe of shapes: classic and offset keyholes, warded blades, stairs,
 * crosses, arrowheads, hooks, S-waves, multi-lobed polar contours, a spiral, notched and toothed discs, propellers and technical sections.
 * No profile is a turn, mirror or recolouring of another; [KeyProfiles.all] is checked for that by the tests.
 */
object KeyProfiles {
    private fun poly(vararg v: Double) = KeyShape.Poly(List(v.size / 2) { P(v[2 * it], v[2 * it + 1]) })
    private fun rpoly(r: Double, vararg v: Double): KeyShape { val pts = List(v.size / 2) { P(v[2 * it], v[2 * it + 1]) }; return KeyShape.RPoly(pts, List(pts.size) { r }) }
    private fun add(s: KeyShape, x: Double = 0.0, y: Double = 0.0, rot: Double = 0.0) = KeyPart(true, s, x, y, rot)
    private fun cut(s: KeyShape, x: Double = 0.0, y: Double = 0.0, rot: Double = 0.0) = KeyPart(false, s, x, y, rot)
    private fun rim(deg: Double, r: Double) = P(r * cos(Math.toRadians(deg)), r * sin(Math.toRadians(deg)))
    private fun polarR(p: KeyShape.Polar, deg: Double) = p.r0 * (1.0 + p.harm.sumOf { it.amp * cos(it.k * Math.toRadians(deg) + it.phase) })
    private fun addAt(s: KeyShape, deg: Double, r: Double) = rim(deg, r).let { add(s, it.x, it.y, deg) }
    private fun cutAt(s: KeyShape, deg: Double, r: Double) = rim(deg, r).let { cut(s, it.x, it.y, deg) }
    private fun tri(d: Double) = poly(-d, 0.0, d * 0.4, -d * 0.7, d * 0.4, d * 0.7)

    private val trefoil = KeyShape.Polar(30.0, listOf(Harm(3, 0.28, 0.4), Harm(2, 0.1, 1.3)))
    private val pinwheel = KeyShape.Polar(28.0, listOf(Harm(4, 0.3, 0.0), Harm(8, 0.12, 1.57)))
    private val trilobe = KeyShape.Polar(28.0, listOf(Harm(3, 0.3, 0.2), Harm(5, 0.15, 1.1), Harm(2, 0.1, 2.4)))
    private val flower = KeyShape.Polar(30.0, listOf(Harm(5, 0.3, 0.0)))
    private fun at(p: KeyShape.Polar, deg: Double) = polarR(p, deg)

    val defs: List<KeyDef> = listOf(
        // D1
        KeyDef("kp-01", "classic", "keyhole", listOf(add(Circle(21.0), 0.0, -14.0), add(poly(-8.0, 0.0, 8.0, 0.0, 17.0, 40.0, -17.0, 40.0)), cut(Circle(5.0), 21.0, -12.0), cut(Rect(6.0, 10.0), -15.0, 30.0))),
        KeyDef("kp-02", "block-tab", "warded", listOf(add(Rect(30.0, 76.0)), add(Rect(16.0, 12.0), 20.0, -24.0), cut(Rect(10.0, 14.0), -15.0, 14.0))),
        KeyDef("kp-03", "bitten-lollipop", "round", listOf(add(Circle(26.0), 0.0, -8.0), cut(Circle(11.0), 25.0, -8.0), add(Rect(14.0, 36.0), -4.0, 28.0))),
        KeyDef("kp-04", "drop-fin", "curved", listOf(add(KeyShape.Bez("M 0 -40 C 20 -20 26 2 14 22 C 8 32 -8 32 -14 22 C -26 2 -20 -20 0 -40 Z")), add(poly(12.0, -2.0, 36.0, 8.0, 12.0, 20.0)), cut(Circle(5.0), -17.0, 8.0))),
        KeyDef("kp-05", "rounded-L", "stepped", listOf(add(rpoly(6.0, -18.0, -38.0, 6.0, -38.0, 6.0, 12.0, 34.0, 12.0, 34.0, 38.0, -18.0, 38.0)), add(Circle(9.0), -18.0, -10.0))),
        KeyDef("kp-06", "horned-oval", "round", listOf(add(Ellipse(20.0, 34.0)), add(poly(-10.0, -26.0, 8.0, -26.0, 0.0, -46.0)), cut(Rect(8.0, 14.0), 20.0, 10.0))),
        // D2
        KeyDef("kp-07", "double-ward", "warded", listOf(add(Rect(28.0, 78.0)), add(Rect(14.0, 10.0), 20.0, -26.0), add(Rect(10.0, 10.0), 18.0, 4.0), cut(Rect(10.0, 16.0), -14.0, -6.0), cut(Rect(10.0, 8.0), -14.0, 26.0))),
        KeyDef("kp-08", "trefoil", "lobed", listOf(add(trefoil), cutAt(Circle(8.0), 0.0, at(trefoil, 0.0)), addAt(Circle(8.0), 180.0, at(trefoil, 180.0)), cutAt(Rect(7.0, 11.0), 95.0, at(trefoil, 95.0)))),
        KeyDef("kp-09", "s-blade", "wave", listOf(add(KeyShape.Wave(80.0, 24.0, 14.0, 1.0, 0.0)), cut(Circle(6.0), 26.0, -20.0), add(Rect(10.0, 12.0), -26.0, 20.0))),
        KeyDef("kp-10", "stairs", "stepped", listOf(add(poly(-22.0, -40.0, -22.0, 40.0, 24.0, 40.0, 24.0, 18.0, 14.0, 18.0, 14.0, -2.0, 4.0, -2.0, 4.0, -22.0, -6.0, -22.0, -6.0, -40.0)), add(Circle(14.0), -22.0, 0.0))),
        KeyDef("kp-11", "uneven-plus", "cross", listOf(add(rpoly(4.0, -12.0, -40.0, 12.0, -40.0, 12.0, -12.0, 40.0, -12.0, 40.0, 12.0, 12.0, 12.0, 12.0, 40.0, -12.0, 40.0, -12.0, 12.0, -40.0, 12.0, -40.0, -12.0, -12.0, -12.0)), cut(Circle(8.0), 40.0, 0.0), add(Rect(14.0, 8.0), 0.0, 42.0))),
        KeyDef("kp-12", "arrowhead", "diagonal", listOf(add(poly(0.0, -42.0, 30.0, -6.0, 12.0, -6.0, 12.0, 40.0, -12.0, 40.0, -12.0, -6.0, -30.0, -6.0)), cut(poly(-16.0, 20.0, -16.0, 36.0, -2.0, 28.0)), add(Circle(5.0), 12.0, 16.0))),
        // D3
        KeyDef("kp-13", "hook", "curved", listOf(add(KeyShape.Bez("M -12 -40 C 22 -42 38 -26 36 -6 C 34 12 16 20 10 34 L 0 42 L -6 40 C 2 26 16 14 16 -6 C 16 -18 6 -24 -12 -24 Z")), cut(Rect(10.0, 10.0), 36.0, -10.0, 20.0), add(Circle(7.0), 15.0, 12.0), cut(Circle(6.0), 30.0, 15.0))),
        KeyDef("kp-14", "pinwheel", "lobed", listOf(add(pinwheel), cutAt(Circle(5.0), 20.0, at(pinwheel, 20.0)), addAt(Circle(6.0), 130.0, at(pinwheel, 130.0)))),
        KeyDef("kp-15", "notched-disc", "notched", listOf(add(Circle(30.0)), cutAt(Rect(12.0, 12.0), 20.0, 30.0), cutAt(tri(10.0), 125.0, 30.0), cutAt(Circle(6.0), 200.0, 30.0), addAt(Rect(10.0, 12.0), 290.0, 30.0))),
        KeyDef("kp-16", "wave-bar", "wave", listOf(add(KeyShape.Wave(84.0, 22.0, 10.0, 1.5, 0.6)), add(Rect(14.0, 10.0), 21.0, -32.0), cut(Circle(5.0), -1.0, 22.0))),
        KeyDef("kp-17", "comma", "curved", listOf(add(Circle(20.0), -6.0, -14.0), add(KeyShape.Bez("M 8 -8 C 30 6 26 30 0 42 C 14 24 10 12 -2 4 Z")), cut(Circle(5.0), -26.0, -14.0))),
        KeyDef("kp-18", "zigzag", "stepped", listOf(add(poly(-26.0, -40.0, 8.0, -40.0, 8.0, -20.0, 26.0, -20.0, 26.0, 0.0, 8.0, 0.0, 8.0, 20.0, 26.0, 20.0, 26.0, 40.0, -26.0, 40.0)), cut(Circle(8.0), -26.0, 0.0), add(Rect(8.0, 12.0), 8.0, -46.0))),
        // D4
        KeyDef("kp-19", "trilobe", "lobed", listOf(add(trilobe), cutAt(Rect(9.0, 14.0), 70.0, at(trilobe, 70.0)), addAt(Circle(5.0), 250.0, at(trilobe, 250.0)))),
        KeyDef("kp-20", "ward-cross", "warded", listOf(add(Rect(24.0, 78.0)), add(Rect(36.0, 16.0), 14.0, -8.0), cut(Circle(9.0), 28.0, -8.0), add(Rect(12.0, 12.0), -18.0, 30.0), cut(Rect(8.0, 10.0), -12.0, -30.0))),
        KeyDef("kp-21", "s-wave-notch", "wave", listOf(add(KeyShape.Wave(84.0, 20.0, 16.0, 1.0, 1.0)), cut(tri(8.0), -2.0, 4.0, 180.0), add(Circle(9.0), 16.0, 32.0))),
        KeyDef("kp-22", "snail", "spiral", listOf(add(KeyShape.Spiral(14.0, 40.0)), cutAt(Circle(6.0), 200.0, 14.0 + 26.0 * 200 / 360), addAt(Rect(10.0, 10.0), 90.0, 14.0 + 26.0 * 90 / 360))),
        KeyDef("kp-23", "toothed-crescent", "notched", listOf(add(Circle(32.0)), cut(Circle(26.0), 12.0, -4.0), addAt(Circle(9.0), 205.0, 31.0), addAt(Circle(4.0), 245.0, 32.0), addAt(Circle(6.5), 278.0, 32.0))),
        KeyDef("kp-24", "diagonal-tower", "diagonal", listOf(add(poly(-14.0, -42.0, 14.0, -34.0, 14.0, -6.0, 30.0, 10.0, 30.0, 42.0, -30.0, 42.0, -30.0, 14.0, -14.0, -2.0)), cut(Circle(6.0), -30.0, 28.0), add(Rect(10.0, 12.0), 14.0, -20.0))),
        // D5
        KeyDef("kp-25", "five-petal", "lobed", listOf(add(flower), cutAt(Circle(4.5), 0.0, at(flower, 0.0)), cutAt(Rect(7.0, 14.0), 144.0, at(flower, 144.0)), addAt(Circle(8.0), 36.0, at(flower, 36.0)))),
        KeyDef("kp-26", "uneven-ward", "warded", listOf(add(Rect(30.0, 78.0)), add(Rect(12.0, 10.0), 20.0, -24.0), add(Rect(12.0, 10.0), -20.0, -18.0), add(Rect(8.0, 8.0), 18.5, 18.0), cut(Rect(8.0, 10.0), 15.0, 6.0), cut(Rect(8.0, 10.0), -15.0, 12.0))),
        KeyDef("kp-27", "wavy-keyhole", "wave", listOf(add(Circle(18.0), 0.0, -22.0), add(KeyShape.Wave(50.0, 14.0, 6.0, 1.3, 0.0), 0.0, 12.0), add(Rect(30.0, 10.0), 0.0, 38.0), cut(Circle(5.0), 18.0, -22.0))),
        KeyDef("kp-28", "multi-slot", "notched", listOf(add(Circle(32.0)), cutAt(tri(9.0), 20.0, 32.0), cutAt(Circle(6.0), 75.0, 32.0), cutAt(Rect(8.0, 10.0), 140.0, 32.0), cutAt(tri(7.0), 205.0, 32.0), cutAt(Circle(4.0), 262.0, 32.0), cutAt(Rect(6.0, 12.0), 335.0, 32.0))),
        KeyDef("kp-29", "propeller", "lobed", listOf(add(Ellipse(36.0, 11.0), 0.0, 0.0, 25.0), add(Ellipse(28.0, 10.0), 0.0, 0.0, 100.0), add(Circle(13.0)), cut(Circle(4.0), 30.0, 14.0))),
        KeyDef("kp-30", "technical", "warded", listOf(add(KeyShape.RPoly(listOf(P(-20.0, -40.0), P(20.0, -40.0), P(20.0, 40.0), P(-20.0, 40.0)), listOf(10.0, 10.0, 0.0, 0.0))), add(poly(17.0, -18.0, 34.0, -10.0, 34.0, 6.0, 17.0, 14.0)), cut(Rect(10.0, 10.0), -20.0, -4.0), cut(Circle(7.0), -20.0, 24.0), add(Ellipse(7.0, 12.0), 20.0, 30.0), cut(Rect(8.0, 8.0), 3.0, -40.0))),
    )

    /** Level of the profile in the catalog: six consecutive recipes per level. */
    fun levelOf(index: Int) = index / 6 + 1

    fun build(def: KeyDef): KeyProfile? {
        val raw = KeyBuilder.raw(def.parts) ?: return null
        val norm = KeyBuilder.norm(raw)
        return KeyProfile(def, norm, norm.apply(raw), raw)
    }

    val all: List<KeyProfile> by lazy { defs.map { requireNotNull(build(it)) { "profile ${it.id} does not make one simple ring" } } }

    fun byId(id: String) = all.firstOrNull { it.id == id }
}
