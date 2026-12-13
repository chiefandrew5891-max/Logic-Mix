package com.akynex.logicmix.domain.visual.seq

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Number of palette slots; the renderer maps each index to a themed colour pair. */
const val SEQ_PALETTE = 6

/**
 * Open registry of figure shapes. [period] is the shape's own rotation period in degrees (a square looks the same every 90),
 * [mirrorSym] tells whether a mirror image of the shape is the same shape. Both feed the visual-equivalence signature.
 */
enum class Motif(val period: Int, val mirrorSym: Boolean) {
    PETAL(360, true), TEARDROP(360, true), DIAMOND(180, true), CIRCLE(360, true), CRESCENT(360, true), SQUARE(90, true),
    TRAPEZOID(360, true), TRIANGLE(120, true), ARROW(360, true), LEAF(360, true), COMMA(360, false), BLADE(360, false),
    FLAG(360, false), STAR(72, true), HEART(360, true), CLOVER(90, true), SECTOR(360, true);

    /** Orientation period for one concrete form (a plain circle has no orientation at all; its ovals repeat every 180). */
    fun orientPeriod(form: Int): Int = if (this == CIRCLE) (if (form == 0) 1 else 180) else period
}

/**
 * One independently controllable layer: a ring of [n] identical figures (or one centred figure, or sectors when [r] is 0).
 * Everything a rule may change is a plain value here, so the renderer only ever displays what the model computed.
 * [r] and [base] are fixed geometry in permille of the card radius.
 */
data class SeqLayer(
    val motif: Motif, val n: Int, val r: Int, val base: Int, val colors: List<Int>,
    val rot: Int = 0, val dir: Int = 1, val spin: Int = 0, val flip: Boolean = false,
    val mask: Int = (1 shl n) - 1, val hollow: Boolean = false, val size: Int = 1, val sdir: Int = 1, val form: Int = 0,
) {
    val full: Int get() = (1 shl n) - 1

    /** Visual identity: equal strings mean two layers look the same (symmetry, periodicity and hidden state are all folded in). */
    fun sig(): String {
        val p = motif.orientPeriod(form)
        val fl = flip && !motif.mirrorSym
        val parts = ArrayList<String>(n)
        for (i in 0 until n) if ((mask shr i) and 1 == 1) {
            val pos = if (r == 0) 0 else Math.floorMod(360 * i + rot * n, 360 * n)
            val o = if (p == 1) 0 else Math.floorMod(360 * i + (rot + spin) * n, p * n)
            parts += "$pos.$o.${colors[i]}"
        }
        parts.sort()
        return "$motif/$form/$size/$hollow/$fl/" + parts.joinToString(",")
    }

    /** Tokens used to measure how far two layers are apart (elements and shared attributes), in the same equivalence as [sig]. */
    fun tokens(): Set<String> {
        val p = motif.orientPeriod(form)
        val s = HashSet<String>()
        s += "F$form"; s += "S$size"; s += "H$hollow"; s += "X${flip && !motif.mirrorSym}"
        for (i in 0 until n) if ((mask shr i) and 1 == 1) {
            val pos = if (r == 0) 0 else Math.floorMod(360 * i + rot * n, 360 * n)
            val o = if (p == 1) 0 else Math.floorMod(360 * i + (rot + spin) * n, p * n)
            s += "$pos.$o.${colors[i]}"
        }
        return s
    }
}

data class SeqState(val layers: List<SeqLayer>) {
    fun sig(): String = layers.joinToString("/") { it.sig() }

    /** Number of visible differences to [o] (symmetric difference of element tokens); 0 means visually identical. */
    fun distance(o: SeqState): Int {
        var d = 0
        for (i in layers.indices) {
            val a = layers[i].tokens(); val b = o.layers[i].tokens()
            d += a.count { it !in b } + b.count { it !in a }
        }
        return d
    }
}

/** A drawable element: position and orientation in card units (card radius 1), colour index, and the layer attributes the renderer needs. */
class SeqElem(val x: Double, val y: Double, val rotDeg: Double, val scale: Double, val color: Int, val flip: Boolean, val hollow: Boolean, val form: Int)

object SeqGeom {
    val SIZE_FACTOR = doubleArrayOf(0.72, 0.86, 1.0, 1.18)

    fun elements(l: SeqLayer): List<SeqElem> {
        val out = ArrayList<SeqElem>(l.n)
        val sc = l.base / 1000.0 * SIZE_FACTOR[l.size]
        for (i in 0 until l.n) {
            if ((l.mask shr i) and 1 == 0) continue
            val ang = 360.0 * i / l.n + l.rot
            val rad = l.r / 1000.0
            val th = ang * PI / 180
            out += SeqElem(rad * sin(th), -rad * cos(th), ang + l.spin, sc, l.colors[i], l.flip, l.hollow, l.form)
        }
        return out
    }
}
