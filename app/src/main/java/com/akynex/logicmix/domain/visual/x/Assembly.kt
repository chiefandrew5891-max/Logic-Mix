package com.akynex.logicmix.domain.visual.x

/** A movable rigid piece: its base outline and which transformations the rules allow (rotations in 45-degree steps). */
class PieceDef(val base: Poly, val rots: List<Int>, val canFlip: Boolean) {
    /** Distinct orientations (smallest rotation / no flip first) relative to the base polygon, translated to the origin. */
    val orientations: List<Orient> by lazy(LazyThreadSafetyMode.NONE) {
        val seen = HashSet<String>()
        val out = ArrayList<Orient>()
        for (f in if (canFlip) listOf(false, true) else listOf(false)) for (k in rots) {
            val p = Geo.place(base, k, f, Pt(Q2.ZERO, Q2.ZERO))
            if (seen.add(Geo.key(p))) out += Orient(k, f, p)
        }
        out
    }

    /** Pieces with equal base shape and rules are interchangeable. */
    val twinKey: String by lazy(LazyThreadSafetyMode.NONE) { Geo.key(base) + "#" + rots.joinToString(".") + "#" + canFlip }
}

class Orient(val rot: Int, val flip: Boolean, val poly: Poly)

/** A placement of a piece: transform of the base outline plus a translation. */
data class Pl(val rot: Int, val flip: Boolean, val t: Pt) {
    fun encode() = "$rot,${if (flip) 1 else 0},${t.x.encode()},${t.y.encode()}"

    companion object {
        fun decode(raw: String): Pl? {
            val f = raw.split(',')
            if (f.size != 4) return null
            val rot = f[0].toIntOrNull() ?: return null
            if (f[1] != "0" && f[1] != "1") return null
            return Pl(rot, f[1] == "1", Pt(Q2.decode(f[2]) ?: return null, Q2.decode(f[3]) ?: return null))
        }
    }
}

enum class Fit { OK, OUTSIDE, OVERLAP }

class SolveOut(val solution: Map<Int, Pl>?, val gaveUp: Boolean)

/**
 * Placement rules and a bounded exact search shared by Tangram and the assembly phase of Dissection. Geometry is the truth:
 * a piece is legal when its interior lies inside the region and does not overlap another piece (touching is fine).
 */
class Assembly(val region: Region, val pieces: List<PieceDef>) {
    fun polyOf(i: Int, pl: Pl) = Geo.place(pieces[i].base, pl.rot, pl.flip, pl.t)

    fun check(placed: Map<Int, Poly>, i: Int, poly: Poly): Fit {
        if (!region.covers(poly)) return Fit.OUTSIDE
        for ((j, q) in placed) if (j != i && Geo.overlaps(poly, q)) return Fit.OVERLAP
        return Fit.OK
    }

    private val corners: List<Pt> by lazy(LazyThreadSafetyMode.NONE) { Geo.convexCorners(region.loops).sorted() }

    /**
     * Completes [start] (piece index -> placement) to a placement of every piece, searching at most [limit] nodes.
     * Every convex corner of the region must be a vertex of the piece covering it, which keeps the search small.
     */
    fun solve(start: Map<Int, Pl>, limit: Int = 4000, budget: SearchBudget? = null): SolveOut {
        val placed = LinkedHashMap<Int, Pl>(start)
        val polys = LinkedHashMap<Int, Poly>()
        for ((i, pl) in placed) polys[i] = polyOf(i, pl)
        if (polys.any { (i, p) -> check(polys, i, p) != Fit.OK }) return SolveOut(null, false)
        var nodes = 0
        var gaveUp = false

        fun rec(): Boolean {
            if (placed.size == pieces.size) return true
            if (++nodes > limit || budget?.tick() == false) { gaveUp = true; return false }
            val uncovered = corners.firstOrNull { c -> polys.values.none { Geo.contains(it, c) } }
            val triedTwins = HashSet<String>()
            for (i in pieces.indices) {
                if (i in placed || !triedTwins.add(pieces[i].twinKey)) continue
                for (o in pieces[i].orientations) {
                    val anchors = if (uncovered != null) o.poly.pts.map { uncovered - it }
                    else polys.values.flatMap { q -> q.pts }.toSortedSet().flatMap { a -> o.poly.pts.map { a - it } }.distinct()
                    for (t in anchors) {
                        // The node limit alone does not bound the time of one node, so the budget is also checked per candidate.
                        if (budget?.tick() == false) { gaveUp = true; return false }
                        val poly = Geo.translate(o.poly, t)
                        if (check(polys, i, poly) != Fit.OK) continue
                        placed[i] = Pl(o.rot, o.flip, t); polys[i] = poly
                        if (rec()) return true
                        placed.remove(i); polys.remove(i)
                        if (gaveUp) return false
                    }
                }
                // With an open corner every solution covers it with some piece, but a given piece may be unusable here; keep going.
            }
            return false
        }

        val ok = rec()
        return if (ok) SolveOut(LinkedHashMap(placed), false) else SolveOut(null, gaveUp)
    }

    /** Legal translations that put a vertex of the oriented piece on a vertex of the region or of another placed piece (snap data). */
    fun snapOffsets(placed: Map<Int, Poly>, i: Int, rot: Int, flip: Boolean): List<Pt> {
        val base = Geo.place(pieces[i].base, rot, flip, Pt(Q2.ZERO, Q2.ZERO))
        val anchors = (region.vertices + placed.filterKeys { it != i }.values.flatMap { it.pts }).toSortedSet()
        val out = LinkedHashSet<Pt>()
        for (a in anchors) for (v in base.pts) {
            val t = a - v
            if (check(placed, i, Geo.translate(base, t)) == Fit.OK) out += t
        }
        return out.toList()
    }
}

/** Builds random edge-connected arrangements; used only by generators. */
object Arrange {
    /** Legal placements of [def] that do not overlap [placed] and share an edge segment with it. */
    fun attach(placed: List<Poly>, def: PieceDef): List<Pl> {
        val anchors = placed.flatMap { it.pts }.toSortedSet()
        val out = ArrayList<Pl>()
        val seen = HashSet<String>()
        for (o in def.orientations) for (a in anchors) for (v in o.poly.pts) {
            val t = a - v
            val poly = Geo.translate(o.poly, t)
            if (!seen.add(o.rot.toString() + o.flip + t.encode())) continue
            if (placed.any { Geo.overlaps(poly, it) }) continue
            if (placed.none { Geo.sharesEdge(poly, it) }) continue
            out += Pl(o.rot, o.flip, t)
        }
        return out
    }
}

/** State dependent hints for assembly puzzles (Tangram, Dissection phase 2). Numeric only; nothing is ever placed for the player. */
object AssemblyHints {
    const val SEARCH_LIMIT = 3000

    /** Default fallback budget of a hint: bounded in nodes and in wall-clock time. */
    fun defaultBudget() = SearchBudget(SEARCH_LIMIT * 4, 250)
    private const val GRID = 4

    /**
     * Completes [placed] with the reference layout when every placed piece sits where some interchangeable reference piece sits
     * (cheap, no search); null otherwise.
     */
    private fun guide(asm: Assembly, placed: Map<Int, Pl>, reference: List<Pl>): Map<Int, Pl>? {
        val free = reference.indices.toMutableList()
        val out = LinkedHashMap<Int, Pl>()
        for ((i, pl) in placed.toSortedMap()) {
            val poly = asm.polyOf(i, pl)
            val j = free.firstOrNull { asm.pieces[it].twinKey == asm.pieces[i].twinKey && asm.polyOf(it, reference[it]) == poly } ?: return null
            free.remove(j); out[i] = pl
        }
        for (i in asm.pieces.indices) if (i !in out) {
            val j = free.firstOrNull { asm.pieces[it].twinKey == asm.pieces[i].twinKey } ?: return null
            free.remove(j); out[i] = reference[j]
        }
        return out
    }

    /**
     * 1: which piece to place next ([prefix].hint.piece, items = piece); 2: roughly where ([prefix].hint.area, items = piece, column, row
     * of a 4x4 grid over the region); 3: how to orient it ([prefix].hint.turn, items = piece, params = 45-degree steps, mirrored 0/1).
     * When the current layout cannot be completed, level 1 names a piece whose removal helps ([prefix].hint.rethink). Run off the main thread.
     */
    fun hint(asm: Assembly, placed: Map<Int, Pl>, level: Int, prefix: String, reference: List<Pl>? = null, budget: SearchBudget? = null): VxHint? {
        val b = budget ?: defaultBudget()
        val guided = reference?.let { guide(asm, placed, it) }
        val found = if (guided != null) SolveOut(guided, false) else asm.solve(placed, SEARCH_LIMIT, b)
        val sol = found.solution
        if (sol == null) {
            if (level != 1 || found.gaveUp || b.stopped) return null
            val i = placed.keys.sorted().firstOrNull { k -> asm.solve(placed - k, SEARCH_LIMIT, b).solution != null } ?: return null
            return VxHint(1, "$prefix.hint.rethink", listOf(i))
        }
        val next = sol.keys.filter { it !in placed }.sortedWith(compareByDescending<Int> { asm.pieces[it].base.area }.thenBy { it }).firstOrNull() ?: return null
        val pl = sol.getValue(next)
        return when (level) {
            1 -> VxHint(1, "$prefix.hint.piece", listOf(next))
            2 -> {
                val (lo, hi) = Geo.bounds(Poly(asm.region.vertices))
                val poly = asm.polyOf(next, pl)
                val (plo, phi) = Geo.bounds(poly)
                fun cell(c: Double, a: Double, b: Double) = (((c - a) / (b - a)) * GRID).toInt().coerceIn(0, GRID - 1)
                val cx = (plo.x.toDouble() + phi.x.toDouble()) / 2; val cy = (plo.y.toDouble() + phi.y.toDouble()) / 2
                VxHint(2, "$prefix.hint.area", listOf(next, cell(cx, lo.x.toDouble(), hi.x.toDouble()), cell(cy, lo.y.toDouble(), hi.y.toDouble())))
            }
            else -> if (pl.rot == 0 && !pl.flip) null else VxHint(3, "$prefix.hint.turn", listOf(next), listOf(pl.rot, if (pl.flip) 1 else 0))
        }
    }
}
