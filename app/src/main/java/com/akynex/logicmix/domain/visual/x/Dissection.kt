package com.akynex.logicmix.domain.visual.x

import kotlin.random.Random

/** A permitted cutting line: the infinite line through two lattice points. */
class CutLine(val a: Pt, val b: Pt) {
    fun encode() = a.encode() + ">" + b.encode()
}

data class DCut(val piece: Int, val line: Int)

/**
 * Dissection: phase 1 cuts the source figure along permitted lines (at most [maxCuts]); phase 2 assembles the resulting pieces
 * into the target figure. The player picks the cuts, so every cut set that can be assembled wins; [refCuts] and [refPlacement]
 * are only one valid solution (self checks and hints).
 */
class DissectionPuzzle(
    override val id: String, override val difficulty: Int, override val genVersion: Int,
    val source: Poly, val target: Region, val lines: List<CutLine>, val maxCuts: Int, val mirrorAllowed: Boolean,
    val refCuts: List<DCut>, val refPlacement: List<Pl>,
) : VxPuzzle {
    override val mechanic get() = VxMechanic.DISSECTION
    val sourceArea: Q2 get() = source.area

    /** UI data: the target outline and the cut lines clipped to the source outline (animation start/end points of a cut). */
    val targetOutline: List<Pt>? get() = target.loops.singleOrNull()

    fun cutSegment(line: Int, piece: Poly): Pair<Pt, Pt>? {
        val l = lines[line]
        val parts = Geo.splitConvex(piece, l.a, l.b) ?: return null
        val shared = parts.first.pts.filter { v -> parts.second.pts.contains(v) }
        return if (shared.size >= 2) shared.first() to shared.last() else null
    }

    override val signature get() = "diss|$difficulty|$maxCuts|$mirrorAllowed|" + Geo.key(source) + "|" + lines.joinToString(";") { it.encode() } + "|" + target.encode() +
        "|" + refCuts.joinToString(";") { "${it.piece}.${it.line}" } + "|" + refPlacement.joinToString(";") { it.encode() }
}

sealed interface DsAct {
    data class Cut(val piece: Int, val line: Int) : DsAct
    data object Finish : DsAct
    data class Place(val piece: Int, val pl: Pl) : DsAct
    data class Remove(val piece: Int) : DsAct
}

/** [pieces] is derived from [cuts] (the left half keeps the index of the cut piece, the right half is appended). */
data class DsState(val cuts: List<DCut>, val pieces: List<Poly>, val assembling: Boolean = false, val placed: Map<Int, Pl> = emptyMap())

object DissectionRules : VxRules<DissectionPuzzle, DsState, DsAct> {
    private val ROTS = listOf(0, 2, 4, 6)

    override fun initial(p: DissectionPuzzle) = DsState(emptyList(), listOf(p.source))

    fun assemblyOf(p: DissectionPuzzle, pieces: List<Poly>) = Assembly(p.target, pieces.map { PieceDef(it, ROTS, p.mirrorAllowed) })

    /** The pieces after cutting [piece] along [line], or null when the cut is not allowed (degenerate, too small, or area not conserved). */
    fun cut(p: DissectionPuzzle, pieces: List<Poly>, piece: Int, line: Int): List<Poly>? {
        if (piece !in pieces.indices || line !in p.lines.indices) return null
        val (l, r) = Geo.splitConvex(pieces[piece], p.lines[line].a, p.lines[line].b) ?: return null
        if (l.area + r.area != pieces[piece].area) return null
        val minArea = p.sourceArea * Q2.of(1, 0, 50)
        if (l.area < minArea || r.area < minArea) return null
        return pieces.toMutableList().also { it[piece] = l; it.add(r) }
    }

    override fun apply(p: DissectionPuzzle, s: DsState, a: DsAct): DsState? = when (a) {
        is DsAct.Cut -> if (s.assembling || s.cuts.size >= p.maxCuts) null else cut(p, s.pieces, a.piece, a.line)?.let { DsState(s.cuts + DCut(a.piece, a.line), it) }
        DsAct.Finish -> if (s.assembling || s.cuts.isEmpty()) null else s.copy(assembling = true)
        is DsAct.Remove -> if (s.assembling && a.piece in s.placed) s.copy(placed = s.placed - a.piece) else null
        is DsAct.Place -> if (!s.assembling || s.placed[a.piece] == a.pl || diagnose(p, s, a.piece, a.pl) != Fit.OK) null else s.copy(placed = s.placed + (a.piece to a.pl))
    }

    fun diagnose(p: DissectionPuzzle, s: DsState, piece: Int, pl: Pl): Fit? {
        if (piece !in s.pieces.indices || pl.rot !in ROTS || (pl.flip && !p.mirrorAllowed)) return null
        val asm = assemblyOf(p, s.pieces)
        val others = s.placed.filterKeys { it != piece }.mapValues { (i, q) -> asm.polyOf(i, q) }
        return asm.check(others, piece, asm.polyOf(piece, pl))
    }

    override fun isSolved(p: DissectionPuzzle, s: DsState) =
        s.assembling && s.placed.size == s.pieces.size && s.pieces.fold(Q2.ZERO) { t, q -> t + q.area } == p.target.area

    /** Whether the pieces of [state] can be assembled into the target (bounded exact search). */
    fun assemblable(p: DissectionPuzzle, pieces: List<Poly>, budget: SearchBudget? = null): Boolean = assemblyOf(p, pieces).solve(emptyMap(), 6000, budget).solution != null

    override fun hint(p: DissectionPuzzle, s: DsState, level: Int): VxHint? = hint(p, s, level, null)

    override fun hint(p: DissectionPuzzle, s: DsState, level: Int, budget: SearchBudget?): VxHint? {
        if (s.assembling) {
            val onRef = s.cuts == p.refCuts
            return AssemblyHints.hint(assemblyOf(p, s.pieces), s.placed, level, "diss", if (onRef) p.refPlacement else null, budget)
        }
        // Cutting phase: first follow the reference cuts if the player is on that path, otherwise look for a cut that works.
        val onPath = s.cuts == p.refCuts.take(s.cuts.size)
        val next: DCut?; val remaining: Int
        if (onPath && s.cuts.size < p.refCuts.size) { next = p.refCuts[s.cuts.size]; remaining = p.refCuts.size - s.cuts.size }
        else if (s.cuts.isNotEmpty() && assemblable(p, s.pieces, budget)) return if (level == 1) VxHint(1, "diss.hint.finish") else null
        else if (onPath) return if (level == 1) VxHint(1, "diss.hint.finish") else null
        else if (s.cuts.size < p.maxCuts) {
            next = s.pieces.indices.flatMap { i -> p.lines.indices.map { DCut(i, it) } }.firstOrNull { c -> cut(p, s.pieces, c.piece, c.line)?.let { assemblable(p, it, budget) } == true }
            remaining = 1
            if (next == null) return null
        } else return null
        return when (level) {
            1 -> VxHint(1, "diss.hint.line", listOf(next.line))
            2 -> VxHint(2, "diss.hint.piece", listOf(next.line, next.piece))
            else -> VxHint(3, "diss.hint.count", params = listOf(remaining))
        }
    }

    override fun encode(p: DissectionPuzzle, s: DsState) =
        s.cuts.joinToString(",") { "${it.piece}.${it.line}" } + "/" + (if (s.assembling) "1" else "0") + "/" + s.placed.toSortedMap().entries.joinToString(";") { "${it.key}:${it.value.encode()}" }

    override fun decode(p: DissectionPuzzle, raw: String): DsState? {
        val f = raw.split('/')
        if (f.size != 3 || f[1] !in listOf("0", "1")) return null
        var st = initial(p)
        if (f[0].isNotEmpty()) for (c in f[0].split(',')) {
            val g = c.split('.')
            if (g.size != 2) return null
            st = apply(p, st, DsAct.Cut(g[0].toIntOrNull() ?: return null, g[1].toIntOrNull() ?: return null)) ?: return null
        }
        if (f[1] == "1") st = apply(p, st, DsAct.Finish) ?: return null
        if (f[2].isNotEmpty()) for (e in f[2].split(';')) {
            val g = e.split(':')
            if (g.size != 2) return null
            st = apply(p, st, DsAct.Place(g[0].toIntOrNull() ?: return null, Pl.decode(g[1]) ?: return null)) ?: return null
        }
        return st
    }

    override fun solution(p: DissectionPuzzle): List<DsAct> =
        p.refCuts.map { DsAct.Cut(it.piece, it.line) } + DsAct.Finish + p.refPlacement.mapIndexed { i, pl -> DsAct.Place(i, pl) }
}

object DissectionMechanic : VxMechanicDef<DissectionPuzzle, DsState, DsAct>(VxMechanic.DISSECTION, DissectionRules) {
    /** Line indices whose single cut of the whole figure already gives pieces that assemble into the target. */
    fun workingSingleCuts(p: DissectionPuzzle): List<Int> = p.lines.indices.filter { j ->
        DissectionRules.cut(p, listOf(p.source), 0, j)?.let { DissectionRules.assemblable(p, it) } == true
    }

    override fun problems(p: DissectionPuzzle): List<String> {
        val out = mutableListOf<String>()
        if (p.source.area.sign() <= 0 || p.target.area != p.source.area) return listOf("target area differs from the source")
        if (p.lines.isEmpty() || p.refCuts.isEmpty() || p.refCuts.size > p.maxCuts) return listOf("bad cut budget")
        val seg = p.lines.map { it.a to it.b }
        if (seg.toSet().size != seg.size || p.lines.any { it.a == it.b }) out += "duplicate or empty cutting line"
        // Area is conserved at every step of the reference and no part is degenerate.
        var pieces = listOf(p.source)
        for (c in p.refCuts) {
            pieces = DissectionRules.cut(p, pieces, c.piece, c.line) ?: return out + "reference cut is not allowed"
            if (pieces.fold(Q2.ZERO) { t, q -> t + q.area } != p.sourceArea) out += "area changed by a cut"
        }
        if (p.refPlacement.size != pieces.size) return out + "reference placement does not match the pieces"
        if (p.target.loops.size != 1) out += "target is not one figure"
        if (Geo.congruent(p.source, p.target.outline ?: p.source, listOf(0, 2, 4, 6), true)) out += "target equals the source"
        // Relative to the first piece, so turning the whole arrangement does not count as a turned assembly.
        val turned = p.refPlacement.any { it.rot != p.refPlacement[0].rot || it.flip != p.refPlacement[0].flip }
        when (p.difficulty) {
            1 -> if (p.maxCuts != 1 || turned) out += "D1 needs one cut and a plain slide"
            2 -> if (p.maxCuts != 1 || !turned) out += "D2 needs one cut and a turned assembly"
            3 -> if (p.maxCuts != 2 || p.refCuts.size != 2 || workingSingleCuts(p).isNotEmpty()) out += "D3 needs exactly two cuts"
            4 -> if (p.maxCuts != 1 || workingSingleCuts(p).size < 2) out += "D4 needs several working cuts"
            5 -> if (p.maxCuts != 3 || p.refCuts.size != 3 || workingSingleCuts(p).isNotEmpty()) out += "D5 needs three cuts"
        }
        return out
    }

    private fun boundaryPoints(src: Poly): Map<Pt, Set<Int>> {
        val out = linkedMapOf<Pt, MutableSet<Int>>()
        for (i in src.pts.indices) {
            val a = src.pts[i]; val b = src.pts[(i + 1) % src.size]
            val dx = (b.x - a.x).a.toInt(); val dy = (b.y - a.y).a.toInt()
            var g = kotlin.math.abs(dx); var h = kotlin.math.abs(dy); while (h != 0) { val t = g % h; g = h; h = t }
            for (k in 0..g) out.getOrPut(Pt.of(a.x.a.toInt() + dx / g * k, a.y.a.toInt() + dy / g * k)) { mutableSetOf() }.add(i)
        }
        return out
    }

    private fun source(rnd: Random, d: Int): Poly {
        val kind = if (d == 4) rnd.nextInt(2) else rnd.nextInt(4)
        val w = 3 + rnd.nextInt(3); val h = 2 + rnd.nextInt(2)
        return when (kind) {
            0 -> Geo.poly(0, 0, w, 0, w, h, 0, h)
            1 -> { val s = 2 + rnd.nextInt(2); Geo.poly(0, 0, s * 2, 0, s * 2, s * 2, 0, s * 2) }
            2 -> Geo.poly(0, 0, w, 0, 0, h)
            else -> Geo.poly(0, 0, w, 0, w - 1 - rnd.nextInt(2), h, 0, h)
        }
    }

    override fun generateOnce(d: Int, rnd: Random, id: String, genVersion: Int): GenOut<DissectionPuzzle> {
        val n = VxMechanic.parseId(id)?.second ?: 1
        val mirrorOk = d == 5 && n % 3 == 1
        val src = source(rnd, d)
        val bp = boundaryPoints(src)
        val pts = bp.keys.toList()
        val pool = ArrayList<CutLine>()
        for (i in pts.indices) for (j in i + 1 until pts.size) if (bp.getValue(pts[i]).intersect(bp.getValue(pts[j])).isEmpty()) pool += CutLine(pts[i], pts[j])
        if (pool.size < 4) return GenOut.reject("too few cutting lines")
        val k = when (d) { 3 -> 2; 5 -> 3; else -> 1 }
        // Reference cuts.
        var pieces = listOf(src)
        val lines = ArrayList<CutLine>(); val cuts = ArrayList<DCut>()
        val shell = DissectionPuzzle(id, d, genVersion, src, Region(listOf(src)), pool, k, mirrorOk, emptyList(), emptyList())
        repeat(k) {
            var done = false
            for (t in 0 until 12) {
                val li = rnd.nextInt(pool.size); val pi = rnd.nextInt(pieces.size)
                val next = DissectionRules.cut(shell, pieces, pi, li) ?: continue
                val line = pool[li]
                val menuIndex = lines.indexOfFirst { it.a == line.a && it.b == line.b }.let { if (it < 0) { lines += line; lines.size - 1 } else it }
                cuts += DCut(pi, menuIndex); pieces = next; done = true; break
            }
            if (!done) return GenOut.reject("no valid cut")
        }
        // Decoy lines; D4 also gets the mirror partners of the reference lines.
        val decoys = pool.shuffled(rnd).filter { c -> lines.none { it.a == c.a && it.b == c.b } }
        if (d == 4) {
            val (lo, hi) = Geo.bounds(src)
            for (flipX in listOf(true, false)) for (l in lines.toList()) {
                fun m(pt: Pt) = if (flipX) Pt(hi.x + lo.x - pt.x, pt.y) else Pt(pt.x, hi.y + lo.y - pt.y)
                val a = m(l.a); val b = m(l.b)
                val partner = pool.firstOrNull { (it.a == a && it.b == b) || (it.a == b && it.b == a) }
                if (partner != null && lines.none { it.a == partner.a && it.b == partner.b }) lines += partner
            }
        }
        for (c in decoys) { if (lines.size >= 5 + rnd.nextInt(3)) break; if (lines.none { it.a == c.a && it.b == c.b }) lines += c }
        // Target: rearrange the pieces edge to edge.
        val rots = if (d == 1) listOf(0) else listOf(0, 2, 4, 6)
        val defs = pieces.map { PieceDef(it, rots, mirrorOk) }
        val order = pieces.indices.shuffled(rnd)
        val placedPl = arrayOfNulls<Pl>(pieces.size); val placedPoly = ArrayList<Poly>()
        val firstO = defs[order[0]].orientations.let { if (d == 1) it[0] else it[rnd.nextInt(it.size)] }
        placedPl[order[0]] = Pl(firstO.rot, firstO.flip, Pt(Q2.ZERO, Q2.ZERO)); placedPoly += firstO.poly
        for (idx in 1 until order.size) {
            val i = order[idx]
            val cands = Arrange.attach(placedPoly, defs[i])
            if (cands.isEmpty()) return GenOut.reject("no edge-connected placement")
            val c = cands[rnd.nextInt(cands.size)]
            placedPl[i] = c; placedPoly += Geo.place(defs[i].base, c.rot, c.flip, c.t)
        }
        val byIdx = pieces.indices.map { Geo.place(defs[it].base, placedPl[it]!!.rot, placedPl[it]!!.flip, placedPl[it]!!.t) }
        val (lo, _) = Geo.bounds(Poly(byIdx.flatMap { it.pts }))
        val shift = Pt(-lo.x, -lo.y)
        val ref = pieces.indices.map { Pl(placedPl[it]!!.rot, placedPl[it]!!.flip, placedPl[it]!!.t + shift) }
        val target = Region(byIdx.map { Geo.translate(it, shift) })
        return GenOut.ok(DissectionPuzzle(id, d, genVersion, src, target, lines, k, mirrorOk, cuts, ref))
    }
}
