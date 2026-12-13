package com.akynex.logicmix.domain.visual.dissect

import com.akynex.logicmix.domain.visual.x.Assembly
import com.akynex.logicmix.domain.visual.x.AssemblyHints
import com.akynex.logicmix.domain.visual.x.Fit
import com.akynex.logicmix.domain.visual.x.Geo
import com.akynex.logicmix.domain.visual.x.PieceDef
import com.akynex.logicmix.domain.visual.x.Pl
import com.akynex.logicmix.domain.visual.x.Poly
import com.akynex.logicmix.domain.visual.x.Pt
import com.akynex.logicmix.domain.visual.x.Q2
import com.akynex.logicmix.domain.visual.x.SearchBudget
import com.akynex.logicmix.domain.visual.x.VxHint
import com.akynex.logicmix.domain.visual.x.VxRules

/**
 * Exact rules of Dissection v2: free chord cuts between boundary grid points, rigid rearrangement (rotation, optional mirror, translation),
 * victory by geometry only (every piece inside the target, no overlap, areas add up). Nothing here depends on the reference solution.
 */
object DissectRules : VxRules<DissectPuzzle, DState, DAct> {
    /** Node limit of one assembly search; the [SearchBudget] adds a wall-clock limit and cooperative cancellation. */
    const val SEARCH_NODES = 6000

    fun defaultBudget() = SearchBudget(SEARCH_NODES * 4, 250)

    override fun initial(p: DissectPuzzle) = DState(emptyList(), listOf(p.source))

    fun assemblyOf(p: DissectPuzzle, pieces: List<Poly>) = Assembly(p.target, pieces.map { PieceDef(it, p.rots, p.mirror) })

    /** Points that divide every edge of a polygon into [divs] equal parts (anchors for snapping of rotated pieces). */
    fun edgePoints(poly: Poly, divs: Int): List<Pt> {
        val out = ArrayList<Pt>(poly.size * divs)
        for (i in poly.pts.indices) {
            val a = poly.pts[i]; val b = poly.pts[(i + 1) % poly.size]
            val d = b - a
            for (k in 0 until divs) {
                val f = Q2.of(k, 0, divs)
                out += Pt(a.x + d.x * f, a.y + d.y * f)
            }
        }
        return out
    }

    /**
     * The cutting points of an (unrotated) sheet piece: every vertex and every boundary point on the lattice of step 1/[g].
     * All vertices of the pieces of one task lie on that lattice, so cuts never leave it. Order is stable.
     */
    fun gridPoints(poly: Poly, g: Int): List<Pt> {
        val out = ArrayList<Pt>()
        for (i in poly.pts.indices) {
            val a = poly.pts[i]; val b = poly.pts[(i + 1) % poly.size]
            val x1 = lat(a.x, g); val y1 = lat(a.y, g); val x2 = lat(b.x, g); val y2 = lat(b.y, g)
            if (x1 == null || y1 == null || x2 == null || y2 == null) { out += edgePoints(poly, g).filterIndexed { j, _ -> j / g == i }; continue }
            val dx = x2 - x1; val dy = y2 - y1
            var n = java.math.BigInteger.valueOf(dx).gcd(java.math.BigInteger.valueOf(dy)).toLong()
            if (n == 0L) n = 1
            for (k in 0 until n) out += Pt(Q2.of(x1 + dx / n * k, 0, g.toLong()), Q2.of(y1 + dy / n * k, 0, g.toLong()))
        }
        return out
    }

    private fun lat(v: Q2, g: Int): Long? {
        if (v.b != 0L) return null
        val num = v.a * g
        return if (num % v.d == 0L) num / v.d else null
    }

    private inline fun <T> exact(block: () -> T?): T? = try { block() } catch (_: ArithmeticException) { null }

    /** Why a cut is (not) allowed in state [s]; [CutCheck.OK] means [apply] will accept it. */
    fun checkCut(p: DissectPuzzle, s: DState, piece: Int, a: Pt, b: Pt): CutCheck {
        if (s.assembling) return CutCheck.WRONG_PHASE
        if (s.cuts.size >= p.maxCuts) return CutCheck.LIMIT
        return checkChord(p, s.pieces, piece, a, b)
    }

    fun checkChord(p: DissectPuzzle, pieces: List<Poly>, piece: Int, a: Pt, b: Pt): CutCheck {
        if (piece !in pieces.indices || a == b) return CutCheck.BAD_POINT
        return exact {
            val poly = pieces[piece]
            val grid = gridPoints(poly, p.divs)
            if (a !in grid || b !in grid) return@exact CutCheck.BAD_POINT
            val (l, r) = Geo.splitConvex(poly, minOf(a, b), maxOf(a, b)) ?: return@exact CutCheck.SAME_EDGE
            if (l.area + r.area != poly.area) return@exact CutCheck.BAD_POINT
            if (l.area < p.minPieceArea || r.area < p.minPieceArea) CutCheck.TOO_SMALL else CutCheck.OK
        } ?: CutCheck.BAD_POINT
    }

    /** The pieces after the cut (left half keeps the index, the right half is appended), or null when the cut is not allowed. */
    fun cut(p: DissectPuzzle, pieces: List<Poly>, c: Chord): List<Poly>? {
        if (checkChord(p, pieces, c.piece, c.a, c.b) != CutCheck.OK) return null
        val (l, r) = exact { Geo.splitConvex(pieces[c.piece], minOf(c.a, c.b), maxOf(c.a, c.b)) } ?: return null
        return pieces.toMutableList().also { it[c.piece] = l; it.add(r) }
    }

    override fun apply(p: DissectPuzzle, s: DState, a: DAct): DState? = when (a) {
        is DAct.Cut -> {
            val c = Chord.of(a.piece, a.a, a.b)
            if (s.assembling || s.cuts.size >= p.maxCuts) null
            else cut(p, s.pieces, c)?.let { DState(s.cuts + c, it) }
        }
        DAct.Finish -> if (s.assembling || s.cuts.isEmpty()) null else s.copy(assembling = true, placed = emptyMap(), turn = emptyMap())
        DAct.Back -> if (s.assembling) s.copy(assembling = false, placed = emptyMap(), turn = emptyMap()) else null
        is DAct.Remove -> if (s.assembling && a.piece in s.placed) s.copy(placed = s.placed - a.piece) else null
        is DAct.Turn -> when {
            !s.assembling || a.piece !in s.pieces.indices || a.piece in s.placed || a.rot !in p.rots || (a.flip && !p.mirror) -> null
            else -> (a.rot + if (a.flip) 8 else 0).let { v -> if (s.turn[a.piece] ?: 0 == v) null else s.copy(turn = s.turn + (a.piece to v)) }
        }
        is DAct.Place -> if (!s.assembling || s.placed[a.piece] == a.pl || diagnose(p, s, a.piece, a.pl) != Fit.OK) null
        else s.copy(placed = s.placed + (a.piece to a.pl), turn = s.turn + (a.piece to (a.pl.rot + if (a.pl.flip) 8 else 0)))
    }

    fun diagnose(p: DissectPuzzle, s: DState, piece: Int, pl: Pl): Fit? {
        if (piece !in s.pieces.indices || pl.rot !in p.rots || (pl.flip && !p.mirror)) return null
        return exact {
            val asm = assemblyOf(p, s.pieces)
            val others = s.placed.filterKeys { it != piece }.mapValues { (i, q) -> asm.polyOf(i, q) }
            asm.check(others, piece, asm.polyOf(piece, pl))
        }
    }

    override fun isSolved(p: DissectPuzzle, s: DState) =
        s.assembling && s.placed.size == s.pieces.size && s.pieces.fold(Q2.ZERO) { t, q -> t + q.area } == p.target.area

    /**
     * Snap data for the UI: the legal placement of [piece] (given orientation) whose translation is closest to the wanted one,
     * within [radius] world units. Candidates put a point of the piece's grid on a grid point of the target outline or of a placed piece.
     * Only a handful of nearest candidates are verified exactly; call it when a drag ends or at a few preview ticks, never per pixel.
     */
    fun snap(p: DissectPuzzle, s: DState, piece: Int, rot: Int, flip: Boolean, wantX: Double, wantY: Double, radius: Double): Pl? {
        if (!s.assembling || piece !in s.pieces.indices || rot !in p.rots || (flip && !p.mirror)) return null
        return exact {
            val asm = assemblyOf(p, s.pieces)
            val orient = Geo.place(asm.pieces[piece].base, rot, flip, Pt(Q2.ZERO, Q2.ZERO))
            val others = s.placed.filterKeys { it != piece }.mapValues { (i, q) -> asm.polyOf(i, q) }
            val anchors = LinkedHashSet<Pt>()
            for (loop in p.target.loops) anchors += edgePoints(Poly(loop), 2)
            for (q in others.values) anchors += edgePoints(q, 2)
            val mine = edgePoints(orient, 2)
            val r2 = radius * radius
            class Cand(val t: Pt, val d: Double)
            val cands = ArrayList<Cand>()
            val ad = anchors.map { it to (it.x.toDouble() to it.y.toDouble()) }
            for (v in mine) {
                val vx = v.x.toDouble(); val vy = v.y.toDouble()
                for ((a, xy) in ad) {
                    val dx = xy.first - vx - wantX; val dy = xy.second - vy - wantY
                    val d = dx * dx + dy * dy
                    if (d <= r2) cands += Cand(a - v, d)
                }
            }
            cands.sortBy { it.d }
            val seen = HashSet<Pt>()
            var tried = 0
            for (c in cands) {
                if (!seen.add(c.t)) continue
                if (++tried > 12) break
                if (asm.check(others, piece, Geo.translate(orient, c.t)) == Fit.OK) return@exact Pl(rot, flip, c.t)
            }
            null
        }
    }

    /** Whether the pieces can be assembled into the target. [Verdict.NOT_FOUND] only says the bounded search found nothing; it is no proof. */
    fun assemblable(p: DissectPuzzle, pieces: List<Poly>, budget: SearchBudget? = null, nodes: Int = SEARCH_NODES): Verdict {
        val out = exact { assemblyOf(p, pieces).solve(emptyMap(), nodes, budget) } ?: return Verdict.UNKNOWN
        return when {
            out.solution != null -> Verdict.FOUND
            out.gaveUp || budget?.stopped == true -> Verdict.UNKNOWN
            else -> Verdict.NOT_FOUND
        }
    }

    override fun hint(p: DissectPuzzle, s: DState, level: Int): VxHint? = hint(p, s, level, null)

    override fun hint(p: DissectPuzzle, s: DState, level: Int, budget: SearchBudget?): VxHint? {
        val b = budget ?: defaultBudget()
        if (s.assembling) {
            val onRef = s.cuts == p.refCuts
            return AssemblyHints.hint(assemblyOf(p, s.pieces), s.placed, level, "dsa", if (onRef) p.refPlacement else null, b)
        }
        val next: Chord?
        if (s.cuts == p.refCuts.take(s.cuts.size)) {
            if (s.cuts.size >= p.refCuts.size) return if (level == 1) VxHint(1, "dsc.hint.finish") else null
            next = p.refCuts[s.cuts.size]
        } else {
            if (s.cuts.isEmpty()) return null
            when (assemblable(p, s.pieces, b)) {
                Verdict.FOUND -> return if (level == 1) VxHint(1, "dsc.hint.finish") else null
                Verdict.UNKNOWN -> return null
                Verdict.NOT_FOUND -> Unit
            }
            if (s.cuts.size >= p.maxCuts) return if (level == 1) VxHint(1, "dsc.hint.undo", listOf(s.cuts.size - 1)) else null
            next = findCut(p, s.pieces, b)
            if (next == null) return if (level == 1 && !b.stopped) VxHint(1, "dsc.hint.undo", listOf(s.cuts.size - 1)) else null
        }
        val grid = gridPoints(s.pieces[next.piece], p.divs)
        val ia = grid.indexOf(next.a); val ib = grid.indexOf(next.b)
        if (ia < 0 || ib < 0) return null
        return when (level) {
            1 -> VxHint(1, "dsc.hint.area", listOf(next.piece))
            2 -> VxHint(2, "dsc.hint.point", listOf(next.piece, ia))
            else -> VxHint(3, "dsc.hint.direction", listOf(next.piece, ia, ib))
        }
    }

    /** A cut of the current pieces after which the pieces can be assembled (bounded search), or null. */
    private fun findCut(p: DissectPuzzle, pieces: List<Poly>, budget: SearchBudget): Chord? {
        for (i in pieces.indices) {
            val grid = gridPoints(pieces[i], p.divs).sorted()
            for (x in grid.indices) for (y in x + 1 until grid.size) {
                if (!budget.tick()) return null
                val c = Chord(i, grid[x], grid[y])
                val cut = cut(p, pieces, c) ?: continue
                if (assemblable(p, cut, budget, 1500) == Verdict.FOUND) return c
                if (budget.stopped) return null
            }
        }
        return null
    }

    override fun encode(p: DissectPuzzle, s: DState) =
        s.cuts.joinToString(";") { it.encode() } + "/" + (if (s.assembling) "1" else "0") + "/" +
            s.placed.toSortedMap().entries.joinToString(";") { "${it.key}=${it.value.encode()}" } + "/" +
            s.turn.toSortedMap().entries.joinToString(";") { "${it.key}=${it.value}" }

    override fun decode(p: DissectPuzzle, raw: String): DState? = runCatching {
        val f = raw.split('/')
        if (f.size != 4 || f[1] !in listOf("0", "1")) return@runCatching null
        var st = initial(p)
        if (f[0].isNotEmpty()) for (c in f[0].split(';')) {
            val ch = Chord.decode(c) ?: return@runCatching null
            st = apply(p, st, DAct.Cut(ch.piece, ch.a, ch.b)) ?: return@runCatching null
        }
        if (f[1] == "1") st = apply(p, st, DAct.Finish) ?: return@runCatching null
        if (f[3].isNotEmpty()) for (e in f[3].split(';')) {
            val g = e.split('=')
            if (g.size != 2 || !st.assembling) return@runCatching null
            val piece = g[0].toIntOrNull() ?: return@runCatching null
            val v = g[1].toIntOrNull() ?: return@runCatching null
            if (piece !in st.pieces.indices || v !in 0..15 || v % 8 !in p.rots || (v >= 8 && !p.mirror)) return@runCatching null
            st = st.copy(turn = st.turn + (piece to v))
        }
        if (f[2].isNotEmpty()) for (e in f[2].split(';')) {
            val g = e.split('=')
            if (g.size != 2) return@runCatching null
            val piece = g[0].toIntOrNull() ?: return@runCatching null
            val turn = st.turn
            st = apply(p, st, DAct.Place(piece, Pl.decode(g[1]) ?: return@runCatching null)) ?: return@runCatching null
            st = st.copy(turn = turn + st.turn.filterKeys { it == piece })
        }
        st
    }.getOrNull()

    override fun solution(p: DissectPuzzle): List<DAct> =
        p.refCuts.map { DAct.Cut(it.piece, it.a, it.b) } + DAct.Finish + p.refPlacement.mapIndexed { i, pl -> DAct.Place(i, pl) }
}
