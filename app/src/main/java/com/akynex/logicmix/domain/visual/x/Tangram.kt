package com.akynex.logicmix.domain.visual.x

import kotlin.random.Random

/** The classic seven tangram pieces (total area 32 = a square of side 4*sqrt2); small triangle legs are 2. */
object TanPieces {
    val names = listOf("bigA", "bigB", "medium", "smallA", "smallB", "square", "parallelogram")
    private fun q(a: Int, b: Int = 0) = Q2.of(a, b)
    private fun tri(x: Q2, y: Q2) = Geo.ccw(listOf(Pt(Q2.ZERO, Q2.ZERO), Pt(x, Q2.ZERO), Pt(Q2.ZERO, y)))

    val defs: List<PieceDef> by lazy(LazyThreadSafetyMode.NONE) {
        val rots = (0 until 8).toList()
        listOf(
            PieceDef(tri(q(4), q(4)), rots, false), PieceDef(tri(q(4), q(4)), rots, false),
            PieceDef(tri(q(0, 2), q(0, 2)), rots, false),
            PieceDef(tri(q(2), q(2)), rots, false), PieceDef(tri(q(2), q(2)), rots, false),
            PieceDef(Geo.poly(0, 0, 2, 0, 2, 2, 0, 2), rots, false),
            PieceDef(Geo.poly(0, 0, 2, 0, 4, 2, 2, 2), rots, true),
        )
    }
    const val PARALLELOGRAM = 6
    val twins = listOf(listOf(0, 1), listOf(3, 4))
}

/**
 * Tangram: lay all seven pieces inside the silhouette without overlap. [reference] is only one valid arrangement (it defines the
 * silhouette and is used for self checks); the rules accept every arrangement that fills the silhouette.
 */
class TangramPuzzle(
    override val id: String, override val difficulty: Int, override val genVersion: Int,
    val reference: List<Pl>,
) : VxPuzzle {
    override val mechanic get() = VxMechanic.TANGRAM
    val assembly: Assembly by lazy(LazyThreadSafetyMode.NONE) { Assembly(region, TanPieces.defs) }
    val referencePolys: List<Poly> by lazy(LazyThreadSafetyMode.NONE) { reference.mapIndexed { i, pl -> Geo.place(TanPieces.defs[i].base, pl.rot, pl.flip, pl.t) } }
    val region: Region by lazy(LazyThreadSafetyMode.NONE) { Region(referencePolys) }

    /** UI data: the silhouette outline (counter-clockwise), its convex parts, and snap targets for D1-D3. */
    val outline: List<Pt> get() = region.loops.single()
    val snapEnabled get() = difficulty <= 3
    val snapPoints: List<Pt> get() = if (snapEnabled) region.vertices else emptyList()

    /** Pieces whose outline the UI may draw as a landmark (reference piece indices): more at D1, fewer at D2, none later. */
    val landmarks: List<Int> get() = when (difficulty) { 1 -> listOf(0, 2, 6); 2 -> listOf(0); else -> emptyList() }

    override val signature get() = "tan|$difficulty|" + reference.joinToString(";") { it.encode() }
}

sealed interface TanAct {
    data class Place(val piece: Int, val pl: Pl) : TanAct
    data class Remove(val piece: Int) : TanAct
}

data class TanState(val placed: Map<Int, Pl> = emptyMap())

object TangramRules : VxRules<TangramPuzzle, TanState, TanAct> {
    override fun initial(p: TangramPuzzle) = TanState()

    /** Why a placement would be refused (also used for the "explain the mistake" hint in the UI). */
    fun diagnose(p: TangramPuzzle, s: TanState, piece: Int, pl: Pl): Fit? {
        if (piece !in TanPieces.defs.indices) return null
        val def = TanPieces.defs[piece]
        if (pl.rot !in 0..7 || (pl.flip && !def.canFlip)) return null
        val others = s.placed.filterKeys { it != piece }.mapValues { (i, q) -> p.assembly.polyOf(i, q) }
        return p.assembly.check(others, piece, p.assembly.polyOf(piece, pl))
    }

    override fun apply(p: TangramPuzzle, s: TanState, a: TanAct): TanState? = when (a) {
        is TanAct.Remove -> if (a.piece in s.placed) TanState(s.placed - a.piece) else null
        is TanAct.Place -> if (s.placed[a.piece] == a.pl || diagnose(p, s, a.piece, a.pl) != Fit.OK) null else TanState(s.placed + (a.piece to a.pl))
    }

    override fun isSolved(p: TangramPuzzle, s: TanState): Boolean =
        s.placed.size == TanPieces.defs.size && s.placed.keys.fold(Q2.ZERO) { t, i -> t + TanPieces.defs[i].base.area } == p.region.area

    override fun hint(p: TangramPuzzle, s: TanState, level: Int) = hint(p, s, level, null)

    override fun hint(p: TangramPuzzle, s: TanState, level: Int, budget: SearchBudget?) =
        AssemblyHints.hint(p.assembly, s.placed, level, "tan", p.reference, budget)

    override fun encode(p: TangramPuzzle, s: TanState) = s.placed.toSortedMap().entries.joinToString(";") { "${it.key}:${it.value.encode()}" }

    override fun decode(p: TangramPuzzle, raw: String): TanState? {
        val out = LinkedHashMap<Int, Pl>()
        if (raw.isNotEmpty()) for (e in raw.split(';')) {
            val f = e.split(':')
            if (f.size != 2) return null
            val i = f[0].toIntOrNull() ?: return null
            val pl = Pl.decode(f[1]) ?: return null
            if (i in out || diagnose(p, TanState(out), i, pl) != Fit.OK) return null
            out[i] = pl
        }
        return TanState(out)
    }

    override fun solution(p: TangramPuzzle): List<TanAct> = p.reference.mapIndexed { i, pl -> TanAct.Place(i, pl) }
}

/** Structural measures that define the difficulty bands (reasoning load, not vertex count alone). */
class TangramMetrics(val outlineVerts: Int, val ratio: Double, val symmetries: Int, val anchors: Int, val turns: Int, val mirrored: Boolean)

object TangramMeasure {
    fun of(p: TangramPuzzle): TangramMetrics? {
        val loops = p.region.loops
        if (loops.size != 1) return null
        val outline = Poly(loops[0])
        val (lo, hi) = Geo.bounds(outline)
        val ratio = ((hi.x - lo.x) * (hi.y - lo.y)).toDouble() / p.region.area.toDouble()
        val polys = p.referencePolys
        // A piece is an "anchor" when one of its whole edges lies on the silhouette boundary: it can be recognised from outside.
        val anchors = polys.indices.count { i ->
            val a = polys[i]
            a.pts.indices.any { k -> polys.indices.none { j -> j != i && Geo.edgeShared(a.pts[k], a.pts[(k + 1) % a.size], polys[j]) } }
        }
        return TangramMetrics(loops[0].size, ratio, Geo.symmetries(outline), anchors, p.reference.map { it.rot }.toSet().size, p.reference[TanPieces.PARALLELOGRAM].flip)
    }

    /** Null when the silhouette belongs in difficulty [d]; otherwise the reason it does not. */
    fun band(d: Int, m: TangramMetrics): String? = when (d) {
        1 -> if (m.ratio > 1.45 || m.outlineVerts > 11) "D1 not compact" else null
        2 -> if (m.ratio > 1.8 || m.outlineVerts > 13) "D2 not simple" else null
        3 -> if (m.symmetries != 1 || m.outlineVerts < 8) "D3 needs an asymmetric silhouette" else null
        4 -> if (m.symmetries != 1 || m.anchors > 6 || m.turns < 4) "D4 needs few landmarks and varied turns" else null
        5 -> if (m.symmetries != 1 || m.anchors > 5 || m.turns < 5 || !m.mirrored) "D5 needs minimal landmarks" else null
        else -> "bad difficulty"
    }
}

object TangramMechanic : VxMechanicDef<TangramPuzzle, TanState, TanAct>(VxMechanic.TANGRAM, TangramRules) {
    override fun problems(p: TangramPuzzle): List<String> {
        val out = mutableListOf<String>()
        if (p.reference.size != 7) return listOf("not seven pieces")
        val polys = p.referencePolys
        if (p.region.area != Q2.of(32)) out += "area is not 32"
        for (i in polys.indices) for (j in i + 1 until polys.size) if (Geo.overlaps(polys[i], polys[j])) out += "reference pieces overlap"
        for ((i, pl) in p.reference.withIndex()) if (pl.flip && !TanPieces.defs[i].canFlip) out += "illegal reflection"
        for (i in 0 until 7) if (polys[i].area != TanPieces.defs[i].base.area) out += "piece area changed"
        val m = TangramMeasure.of(p) ?: return out + "silhouette is not a single loop"
        TangramMeasure.band(p.difficulty, m)?.let { out += it }
        // Alternative solutions: congruent pieces are interchangeable, and the rules must accept the swapped layout.
        for (tw in TanPieces.twins) {
            val sw = p.reference.toMutableList().also { it[tw[0]] = p.reference[tw[1]]; it[tw[1]] = p.reference[tw[0]] }
            var s = TanState()
            for ((i, pl) in sw.withIndex()) s = TangramRules.apply(p, s, TanAct.Place(i, pl)) ?: run { out += "swapped twins ${tw} rejected"; return out }
            if (!TangramRules.isSolved(p, s)) out += "swapped twins do not solve"
        }
        return out
    }

    override fun generateOnce(d: Int, rnd: Random, id: String, genVersion: Int): GenOut<TangramPuzzle> {
        val order = (0 until 7).toMutableList().also { it.shuffle(rnd) }
        val polys = arrayOfNulls<Poly>(7)
        val pls = arrayOfNulls<Pl>(7)
        val first = order[0]
        val o0 = TanPieces.defs[first].orientations.let { it[rnd.nextInt(it.size)] }
        pls[first] = Pl(o0.rot, o0.flip, Pt(Q2.ZERO, Q2.ZERO)); polys[first] = o0.poly
        for (k in 1 until 7) {
            val i = order[k]
            val placed = order.take(k).map { polys[it]!! }
            val cands = Arrange.attach(placed, TanPieces.defs[i])
            if (cands.isEmpty()) return GenOut.reject("no edge-connected placement")
            // D1-D2 prefer compact layouts; D4-D5 prefer pieces buried among their neighbours (few recognisable edges); D3 is random.
            val pick = when {
                d <= 2 -> {
                    val sized = cands.map { it to extent(placed + Geo.place(TanPieces.defs[i].base, it.rot, it.flip, it.t)) }.sortedBy { it.second }
                    val top = sized.take(if (d == 1) 2 else 5)
                    top[rnd.nextInt(top.size)].first
                }
                d >= 4 -> {
                    val scored = cands.shuffled(rnd).map { c ->
                        val poly = Geo.place(TanPieces.defs[i].base, c.rot, c.flip, c.t)
                        c to placed.count { Geo.sharesEdge(poly, it) }
                    }.sortedByDescending { it.second }
                    val top = scored.take(if (d == 4) 6 else 3)
                    top[rnd.nextInt(top.size)].first
                }
                else -> cands[rnd.nextInt(cands.size)]
            }
            pls[i] = pick; polys[i] = Geo.place(TanPieces.defs[i].base, pick.rot, pick.flip, pick.t)
        }
        val all = polys.map { it!! }
        val (lo, _) = Geo.bounds(Poly(all.flatMap { it.pts }))
        val shift = Pt(-lo.x, -lo.y)
        val ref = pls.map { Pl(it!!.rot, it.flip, it.t + shift) }
        return GenOut.ok(TangramPuzzle(id, d, genVersion, ref))
    }

    private fun extent(polys: List<Poly>): Double {
        val (lo, hi) = Geo.bounds(Poly(polys.flatMap { it.pts }))
        return (hi.x - lo.x).toDouble() * (hi.y - lo.y).toDouble()
    }
}
