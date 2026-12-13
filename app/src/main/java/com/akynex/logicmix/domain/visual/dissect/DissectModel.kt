package com.akynex.logicmix.domain.visual.dissect

import com.akynex.logicmix.domain.visual.x.Geo
import com.akynex.logicmix.domain.visual.x.Pl
import com.akynex.logicmix.domain.visual.x.Poly
import com.akynex.logicmix.domain.visual.x.Pt
import com.akynex.logicmix.domain.visual.x.Q2
import com.akynex.logicmix.domain.visual.x.Region
import com.akynex.logicmix.domain.visual.x.VxMechanic
import com.akynex.logicmix.domain.visual.x.VxPuzzle

/**
 * One cut: the straight chord between two points on the boundary of [piece]. The endpoints are stored in sorted order, so the same
 * chord is always the same value and always splits a piece into the same two halves (the left half keeps the index, the right is appended).
 */
data class Chord(val piece: Int, val a: Pt, val b: Pt) {
    fun encode() = "$piece:${a.encode()}:${b.encode()}"

    companion object {
        fun of(piece: Int, p: Pt, q: Pt) = if (p <= q) Chord(piece, p, q) else Chord(piece, q, p)

        fun decode(raw: String): Chord? {
            val f = raw.split(':')
            if (f.size != 3) return null
            return of(f[0].toIntOrNull() ?: return null, Pt.decode(f[1]) ?: return null, Pt.decode(f[2]) ?: return null)
        }
    }
}

/**
 * Dissection v2. The source is a convex polygon; the player cuts it with straight chords between exact boundary points
 * ([divs] equal divisions of every edge), then rearranges the pieces (rotations from [rots], 45 degree steps, mirror only if [mirror])
 * into the equal-area [target]. All geometry is exact (Q(sqrt 2)); the player's cuts are free, so any cut set that assembles wins.
 * [refCuts] / [refPlacement] are one proven solution used for hints and self checks only.
 */
class DissectPuzzle(
    override val id: String, override val difficulty: Int, override val genVersion: Int,
    val family: String, val source: Poly, val target: Region, val divs: Int, val maxCuts: Int,
    val rots: List<Int>, val mirror: Boolean, val refCuts: List<Chord>, val refPlacement: List<Pl>,
) : VxPuzzle {
    override val mechanic get() = VxMechanic.DISSECTION

    val sourceArea: Q2 get() = source.area

    /** The smallest piece a cut may create: 2 % of the sheet. */
    val minPieceArea: Q2 get() = sourceArea * Q2.of(1, 0, 50)

    /** Early levels show every cutting point and (D1) the seams of the target; later levels show nothing but the nearest point under the finger. */
    val showDots get() = difficulty <= 2
    val showSeams get() = difficulty == 1

    /** Outline loops of the target (the outer loop is counter-clockwise), for drawing. */
    val targetLoops: List<List<Pt>> get() = target.loops

    override val signature: String
        get() = "dsq|$id|$difficulty|$family|$divs|$maxCuts|${rots.joinToString(".")}|$mirror|" + Geo.key(source) + "|" + target.encode() +
            "|" + refCuts.joinToString(";") { it.encode() } + "|" + refPlacement.joinToString(";") { it.encode() }
}

/** [pieces] derive from [cuts]; [turn] holds the loose orientation of every piece (rot + 8 * flip), [placed] the exact placements in the target. */
data class DState(
    val cuts: List<Chord>, val pieces: List<Poly>, val assembling: Boolean = false,
    val placed: Map<Int, Pl> = emptyMap(), val turn: Map<Int, Int> = emptyMap(),
) {
    fun rotOf(piece: Int) = (turn[piece] ?: 0) % 8
    fun flipOf(piece: Int) = (turn[piece] ?: 0) >= 8
}

sealed interface DAct {
    data class Cut(val piece: Int, val a: Pt, val b: Pt) : DAct
    data object Finish : DAct
    data object Back : DAct
    data class Place(val piece: Int, val pl: Pl) : DAct
    data class Remove(val piece: Int) : DAct
    data class Turn(val piece: Int, val rot: Int, val flip: Boolean) : DAct
}

enum class CutCheck { OK, WRONG_PHASE, LIMIT, BAD_POINT, SAME_EDGE, TOO_SMALL }

enum class Verdict { FOUND, NOT_FOUND, UNKNOWN }
