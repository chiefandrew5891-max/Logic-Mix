package com.akynex.logicmix.domain.visual.silhouette

import com.akynex.logicmix.domain.visual.mosaic.MPt
import com.akynex.logicmix.domain.visual.x.VxHint
import com.akynex.logicmix.domain.visual.x.VxRules
import kotlin.math.hypot

/** A piece on the board: its pivot position in milli board units. */
data class SilPl(val xm: Int, val ym: Int) {
    val x get() = xm / 1000.0
    val y get() = ym / 1000.0
}

/**
 * [orient] holds every piece's current orientation (in the tray as well as on the board), [pos] its board position or null while it waits in the tray.
 * [solved] is evaluated once per state object: it is the full geometric check and must not run per frame.
 */
class SilState(val orient: List<Int>, val pos: List<SilPl?>) {
    var solvedCache: Boolean? = null

    override fun equals(other: Any?) = other is SilState && orient == other.orient && pos == other.pos
    override fun hashCode() = orient.hashCode() * 31 + pos.hashCode()
}

sealed class SilAct {
    /** Drop (or move) piece [i] with its pivot at ([xm], [ym]); the rules apply the soft snap. */
    data class Place(val i: Int, val xm: Int, val ym: Int) : SilAct()
    data class Pick(val i: Int) : SilAct()
    data class Turn(val i: Int, val dir: Int) : SilAct()
    data class Flip(val i: Int) : SilAct()
}

/**
 * The single source of truth. Victory is purely geometric: every piece is on the board, every piece lies inside the silhouette and no two pieces overlap
 * (tolerances in [SilGeo]); because the piece areas add up to the silhouette area this means full coverage. Colours and ids play no part, so swapping
 * congruent pieces, or any other valid tiling with these pieces, wins as well.
 */
object SilRules : VxRules<SilPuzzle, SilState, SilAct> {
    /** Soft snap radius in board units, and the extra margin allowed around the silhouette for free placement. */
    const val SNAP = 6.0
    const val MARGIN = 30.0

    private fun hash(id: String, i: Int): Int {
        var h = 17
        for (c in id) h = h * 31 + c.code
        h = h * 31 + i * 7919 + 13
        h = h xor (h ushr 15); h *= 0x2c1b3c6d; h = h xor (h ushr 12)
        return h and 0x7fffffff
    }

    /** Every piece starts in the tray, turned away from its solution orientation (when the piece can be turned at all). */
    override fun initial(p: SilPuzzle): SilState {
        val n = p.turns
        val orient = p.pieces.indices.map { i ->
            val h = hash(p.id, i)
            val rot = if (n > 1) 1 + h % (n - 1) else 0
            val m = if (p.mirror && (h / 7) % 3 == 0) 1 else 0
            rot * 2 + m
        }
        return SilState(orient, p.pieces.map { null })
    }

    fun worldPoly(p: SilPuzzle, s: SilState, i: Int): List<MPt>? =
        s.pos[i]?.let { SilGeo.transform(p.pieces[i].poly, it.x, it.y, p.rotStep, s.orient[i]) }

    private fun occupied(p: SilPuzzle, s: SilState, except: Int, slot: Int): Boolean {
        val sp = p.solution[slot]
        return s.pos.indices.any { k ->
            k != except && s.pos[k]?.let { abs(it.xm - sp.xm) <= 2 && abs(it.ym - sp.ym) <= 2 } == true && p.fits[k].any { it.slot == slot && it.orient == s.orient[k] }
        }
    }

    private fun abs(v: Int) = if (v < 0) -v else v

    /** The solution slot piece [i] could occupy at ([xm], [ym]) in its current orientation, nearest first; null if none is within [SNAP]. */
    fun snapSlot(p: SilPuzzle, s: SilState, i: Int, xm: Int, ym: Int): Int? {
        var best: Int? = null; var bd = SNAP
        for (f in p.fits[i]) {
            if (f.orient != s.orient[i]) continue
            val d = hypot(p.solution[f.slot].x - xm / 1000.0, p.solution[f.slot].y - ym / 1000.0)
            if (d <= bd && !occupied(p, s, i, f.slot)) { bd = d; best = f.slot }
        }
        return best
    }

    /** The slot where piece [i] currently sits exactly, if any. */
    fun slotOf(p: SilPuzzle, s: SilState, i: Int): Int? {
        val pl = s.pos[i] ?: return null
        return p.fits[i].firstOrNull { f ->
            f.orient == s.orient[i] && abs(p.solution[f.slot].xm - pl.xm) <= 2 && abs(p.solution[f.slot].ym - pl.ym) <= 2
        }?.slot
    }

    private fun clampPl(p: SilPuzzle, xm: Int, ym: Int): SilPl =
        SilPl(xm.coerceIn((-MARGIN * 1000).toInt(), ((p.width + MARGIN) * 1000).toInt()), ym.coerceIn((-MARGIN * 1000).toInt(), ((p.height + MARGIN) * 1000).toInt()))

    private fun placed(p: SilPuzzle, s: SilState, i: Int, orient: Int, xm: Int, ym: Int): SilState {
        val o = s.orient.toMutableList().also { it[i] = orient }
        val tmp = SilState(o, s.pos)
        val c = clampPl(p, xm, ym)
        val slot = snapSlot(p, tmp, i, c.xm, c.ym)
        val pl = if (slot == null) c else SilPl(p.solution[slot].xm, p.solution[slot].ym)
        return SilState(o, s.pos.toMutableList().also { it[i] = pl })
    }

    override fun apply(p: SilPuzzle, s: SilState, a: SilAct): SilState? {
        val r: SilState = when (a) {
            is SilAct.Place -> {
                if (a.i !in p.pieces.indices) return null
                placed(p, s, a.i, s.orient[a.i], a.xm, a.ym)
            }
            is SilAct.Pick -> {
                if (a.i !in p.pieces.indices || s.pos[a.i] == null) return null
                SilState(s.orient, s.pos.toMutableList().also { it[a.i] = null })
            }
            is SilAct.Turn -> {
                if (a.i !in p.pieces.indices || a.dir == 0) return null
                val m = s.orient[a.i] % 2
                val rot = ((s.orient[a.i] / 2 + a.dir) % p.turns + p.turns) % p.turns
                val o = rot * 2 + m
                val pl = s.pos[a.i]
                if (pl == null) SilState(s.orient.toMutableList().also { it[a.i] = o }, s.pos) else placed(p, s, a.i, o, pl.xm, pl.ym)
            }
            is SilAct.Flip -> {
                if (a.i !in p.pieces.indices || !p.mirror) return null
                val o = s.orient[a.i] xor 1
                val pl = s.pos[a.i]
                if (pl == null) SilState(s.orient.toMutableList().also { it[a.i] = o }, s.pos) else placed(p, s, a.i, o, pl.xm, pl.ym)
            }
        }
        return if (r == s) null else r
    }

    override fun isSolved(p: SilPuzzle, s: SilState): Boolean {
        s.solvedCache?.let { return it }
        val v = compute(p, s)
        s.solvedCache = v
        return v
    }

    private fun compute(p: SilPuzzle, s: SilState): Boolean {
        if (s.pos.any { it == null }) return false
        val polys = p.pieces.indices.map { worldPoly(p, s, it)!! }
        val probes = p.pieces.indices.map { i ->
            val pl = s.pos[i]!!
            SilGeo.transform(p.pieces[i].interior, pl.x, pl.y, p.rotStep, s.orient[i])
        }
        for (i in polys.indices) if (!SilGeo.inside(polys[i], probes[i], p.outerPoly)) return false
        for (i in polys.indices) for (j in i + 1 until polys.size) if (SilGeo.overlap(polys[i], probes[i], polys[j], probes[j])) return false
        return true
    }

    /**
     * The piece to help with: the first piece that is not sitting in a slot, with a free slot it fits (its own when free). Hints never move a piece.
     * Level 1 "piece" [i]; level 2 "area" [i] + [slot]; level 3 "turn" [i] + [orientation to use].
     */
    override fun hint(p: SilPuzzle, s: SilState, level: Int): VxHint? {
        val taken = HashSet<Int>()
        for (i in p.pieces.indices) slotOf(p, s, i)?.let { taken += it }
        for (i in p.pieces.indices) {
            if (slotOf(p, s, i) != null) continue
            val options = p.fits[i].filter { it.slot !in taken }
            val f = options.firstOrNull { it.slot == i && it.orient == 0 } ?: options.firstOrNull() ?: continue
            return when (level) {
                1 -> VxHint(1, "piece", listOf(i))
                2 -> VxHint(2, "area", listOf(i), listOf(f.slot))
                3 -> if (s.orient[i] == f.orient && s.pos[i] != null) null else VxHint(3, "turn", listOf(i), listOf(f.orient))
                else -> null
            }
        }
        return null
    }

    /** a/b/c with a = orientations, b = positions ("_" = tray); no '|' or '~'. */
    override fun encode(p: SilPuzzle, s: SilState): String =
        s.orient.joinToString(",") + "/" + s.pos.joinToString(",") { it?.let { pl -> "${pl.xm}:${pl.ym}" } ?: "_" }

    override fun decode(p: SilPuzzle, raw: String): SilState? = runCatching {
        val f = raw.split('/')
        if (f.size != 2) return@runCatching null
        val orient = f[0].split(',').map { it.toInt() }
        val pos = f[1].split(',').map { e ->
            if (e == "_") null else e.split(':').let { SilPl(it[0].toInt(), it[1].toInt()) }
        }
        val lim = (MARGIN * 1000).toInt()
        if (orient.size != p.pieces.size || pos.size != p.pieces.size) return@runCatching null
        if (orient.any { !p.legalOrient(it) }) return@runCatching null
        if (pos.any { it != null && (it.xm < -lim || it.xm > (p.width * 1000).toInt() + lim || it.ym < -lim || it.ym > (p.height * 1000).toInt() + lim) }) return@runCatching null
        SilState(orient, pos)
    }.getOrNull()

    /** Some action sequence that solves the task (self checks only): turn every piece to its solution orientation and drop it on its slot. */
    override fun solution(p: SilPuzzle): List<SilAct> {
        val s0 = initial(p)
        val out = ArrayList<SilAct>()
        for (i in p.pieces.indices) {
            val o = s0.orient[i]
            repeat((p.turns - o / 2) % p.turns) { out += SilAct.Turn(i, 1) }
            if (o % 2 == 1) out += SilAct.Flip(i)
            out += SilAct.Place(i, p.solution[i].xm, p.solution[i].ym)
        }
        return out
    }
}
