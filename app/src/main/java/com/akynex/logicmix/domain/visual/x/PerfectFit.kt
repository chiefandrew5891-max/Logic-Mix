package com.akynex.logicmix.domain.visual.x

import com.akynex.logicmix.domain.visual.place.Cell
import com.akynex.logicmix.domain.visual.place.Lattice
import com.akynex.logicmix.domain.visual.place.Placement
import com.akynex.logicmix.domain.visual.place.normalize
import com.akynex.logicmix.domain.visual.place.shapeOf
import kotlin.random.Random

/**
 * Perfect Fit: fill every cell of one or more containers with non-overlapping pieces from a larger set. Extra pieces may stay
 * unused; [maxPieces] (0 = no limit) caps how many pieces may be on the board; reflections only when [mirrorAllowed].
 * [reference] is one valid layout (self checks only); every exact filling is accepted.
 */
class PerfectFitPuzzle(
    override val id: String, override val difficulty: Int, override val genVersion: Int,
    val containers: List<List<Cell>>, val pieces: List<List<Cell>>, val mirrorAllowed: Boolean, val maxPieces: Int,
    val reference: Map<Int, Placement>,
) : VxPuzzle {
    override val mechanic get() = VxMechanic.PERFECT_FIT

    /** All container cells (containers never touch each other, so a connected piece lies in exactly one). */
    val area: Set<Cell> by lazy(LazyThreadSafetyMode.NONE) { containers.flatten().toSet() }

    class Orientation(val rot: Int, val flip: Boolean, val cells: List<Cell>)

    /** Distinct oriented shapes of each piece, normalised and sorted by (y, x); plain rotations first. Precomputed once. */
    val orientations: List<List<Orientation>> by lazy(LazyThreadSafetyMode.NONE) {
        pieces.map { cells ->
            val seen = HashSet<List<Cell>>(); val out = ArrayList<Orientation>()
            for (f in if (mirrorAllowed) listOf(false, true) else listOf(false)) for (r in 0 until 4) {
                val s = shapeOf(Lattice.SQUARE, cells, r, f)
                if (seen.add(s)) out += Orientation(r, f, s)
            }
            out
        }
    }

    fun cellsOf(piece: Int, pl: Placement): List<Cell> = shapeOf(Lattice.SQUARE, pieces[piece], pl.rot, pl.flip).map { Cell(it.x + pl.ox, it.y + pl.oy) }

    /** UI data: exact outlines of the containers and of each piece at its stored orientation. */
    val containerOutlines: List<Poly?> by lazy(LazyThreadSafetyMode.NONE) { containers.map { CellGeo.outline(it) } }
    val pieceOutlines: List<Poly?> by lazy(LazyThreadSafetyMode.NONE) { pieces.map { CellGeo.outline(it) } }

    override val signature get() = "pfit|$difficulty|$mirrorAllowed|$maxPieces|" +
        containers.joinToString("/") { c -> c.sortedWith(compareBy({ it.y }, { it.x })).joinToString(",") { "${it.x}.${it.y}" } } + "|" +
        pieces.joinToString("/") { c -> c.joinToString(",") { "${it.x}.${it.y}" } } + "|" +
        reference.toSortedMap().entries.joinToString(";") { "${it.key}.${it.value.rot}.${if (it.value.flip) 1 else 0}.${it.value.ox}.${it.value.oy}" }
}

sealed interface PfAct {
    data class Place(val piece: Int, val pl: Placement) : PfAct
    data class Remove(val piece: Int) : PfAct
}

data class PfState(val placed: Map<Int, Placement> = emptyMap())

enum class PfFit { OK, BAD_INDEX, MIRROR_NOT_ALLOWED, OUTSIDE, OVERLAP, LIMIT }

class PfSearch(val solutions: List<Map<Int, Placement>>, val gaveUp: Boolean)

object PerfectFitRules : VxRules<PerfectFitPuzzle, PfState, PfAct> {
    override fun initial(p: PerfectFitPuzzle) = PfState()

    fun occupied(p: PerfectFitPuzzle, s: PfState, except: Int? = null): Set<Cell> =
        s.placed.filterKeys { it != except }.flatMap { (i, pl) -> p.cellsOf(i, pl) }.toSet()

    fun diagnose(p: PerfectFitPuzzle, s: PfState, piece: Int, pl: Placement): PfFit {
        if (piece !in p.pieces.indices || pl.rot !in 0..3) return PfFit.BAD_INDEX
        if (pl.flip && !p.mirrorAllowed) return PfFit.MIRROR_NOT_ALLOWED
        val cells = p.cellsOf(piece, pl)
        if (cells.any { it !in p.area }) return PfFit.OUTSIDE
        val occ = HashSet<Cell>()
        for ((i, q) in s.placed) if (i != piece) occ += p.cellsOf(i, q)
        if (cells.any { it in occ }) return PfFit.OVERLAP
        if (p.maxPieces > 0 && piece !in s.placed && s.placed.size >= p.maxPieces) return PfFit.LIMIT
        return PfFit.OK
    }

    override fun apply(p: PerfectFitPuzzle, s: PfState, a: PfAct): PfState? = when (a) {
        is PfAct.Remove -> if (a.piece in s.placed) PfState(s.placed - a.piece) else null
        is PfAct.Place -> if (s.placed[a.piece] == a.pl || diagnose(p, s, a.piece, a.pl) != PfFit.OK) null else PfState(s.placed + (a.piece to a.pl))
    }

    override fun isSolved(p: PerfectFitPuzzle, s: PfState) = occupied(p, s).size == p.area.size && s.placed.keys.sumOf { p.pieces[it].size } == p.area.size

    /** Exact-cover search from [start]: always fills the first free cell (by y, x), so every filling is found once. Bounded by [nodeLimit]. */
    fun search(p: PerfectFitPuzzle, start: Map<Int, Placement>, cap: Int, nodeLimit: Int): PfSearch {
        val placed = LinkedHashMap(start)
        val occ = HashSet<Cell>()
        for ((i, pl) in placed) occ += p.cellsOf(i, pl)
        val order = p.area.sortedWith(compareBy({ it.y }, { it.x }))
        val found = ArrayList<Map<Int, Placement>>()
        var nodes = 0
        var gaveUp = false

        fun rec() {
            if (found.size >= cap || gaveUp) return
            val c0 = order.firstOrNull { it !in occ }
            if (c0 == null) { found += LinkedHashMap(placed); return }
            if (++nodes > nodeLimit) { gaveUp = true; return }
            if (p.maxPieces > 0 && placed.size >= p.maxPieces) return
            val twins = HashSet<List<Cell>>()
            for (i in p.pieces.indices) {
                if (i in placed || !twins.add(p.orientations[i].minBy { it.cells.toString() }.cells)) continue
                for (o in p.orientations[i]) {
                    val dx = c0.x - o.cells[0].x; val dy = c0.y - o.cells[0].y
                    val cells = o.cells.map { Cell(it.x + dx, it.y + dy) }
                    if (cells.any { it !in p.area || it in occ }) continue
                    placed[i] = Placement(o.rot, o.flip, dx, dy); occ += cells
                    rec()
                    placed.remove(i); occ -= cells.toSet()
                    if (found.size >= cap || gaveUp) return
                }
            }
        }
        rec()
        return PfSearch(found, gaveUp)
    }

    private const val HINT_NODES = 20000

    /** 1: the first free cell to work on (items = x, y); 2: a piece that covers it in some completion (piece); 3: its turn (piece; rot, mirrored). */
    override fun hint(p: PerfectFitPuzzle, s: PfState, level: Int): VxHint? {
        val occ = occupied(p, s)
        val c0 = p.area.sortedWith(compareBy({ it.y }, { it.x })).firstOrNull { it !in occ } ?: return null
        val found = search(p, s.placed, 1, HINT_NODES)
        val sol = found.solutions.firstOrNull()
        if (sol == null) {
            if (level != 1 || found.gaveUp) return null
            val i = s.placed.keys.sorted().firstOrNull { k -> search(p, s.placed - k, 1, HINT_NODES).solutions.isNotEmpty() } ?: return null
            return VxHint(1, "pfit.hint.remove", listOf(i))
        }
        val piece = sol.entries.first { (i, pl) -> i !in s.placed && c0 in p.cellsOf(i, pl) }.key
        val pl = sol.getValue(piece)
        val o = p.orientations[piece].first { it.rot == pl.rot && it.flip == pl.flip }
        return when (level) {
            1 -> VxHint(1, "pfit.hint.region", listOf(c0.x, c0.y))
            2 -> VxHint(2, "pfit.hint.piece", listOf(piece))
            else -> if (o.rot == 0 && !o.flip) null else VxHint(3, "pfit.hint.turn", listOf(piece), listOf(o.rot, if (o.flip) 1 else 0))
        }
    }

    override fun encode(p: PerfectFitPuzzle, s: PfState) = s.placed.toSortedMap().entries.joinToString(";") { "${it.key}:${it.value.rot},${if (it.value.flip) 1 else 0},${it.value.ox},${it.value.oy}" }

    override fun decode(p: PerfectFitPuzzle, raw: String): PfState? {
        var st = PfState()
        if (raw.isNotEmpty()) for (e in raw.split(';')) {
            val f = e.split(':'); val g = f.getOrNull(1)?.split(',') ?: return null
            if (f.size != 2 || g.size != 4 || g[1] !in listOf("0", "1")) return null
            val pl = Placement(g[0].toIntOrNull() ?: return null, g[1] == "1", g[2].toIntOrNull() ?: return null, g[3].toIntOrNull() ?: return null)
            st = apply(p, st, PfAct.Place(f[0].toIntOrNull() ?: return null, pl)) ?: return null
        }
        return st
    }

    override fun solution(p: PerfectFitPuzzle): List<PfAct> = p.reference.toSortedMap().map { (i, pl) -> PfAct.Place(i, pl) }
}

object PerfectFitMechanic : VxMechanicDef<PerfectFitPuzzle, PfState, PfAct>(VxMechanic.PERFECT_FIT, PerfectFitRules) {
    private const val CHECK_NODES = 200000

    private fun isRect(c: Collection<Cell>): Boolean {
        val w = c.maxOf { it.x } - c.minOf { it.x } + 1; val h = c.maxOf { it.y } - c.minOf { it.y } + 1
        return w * h == c.size
    }

    private fun touching(a: Collection<Cell>, b: Collection<Cell>) = a.any { c -> b.any { kotlin.math.abs(it.x - c.x) <= 1 && kotlin.math.abs(it.y - c.y) <= 1 } }

    override fun problems(p: PerfectFitPuzzle): List<String> {
        val out = mutableListOf<String>()
        if (p.containers.any { !CellGeo.connected(it.toSet()) || it.isEmpty() }) return listOf("container is not one piece")
        for (i in p.containers.indices) for (j in i + 1 until p.containers.size) if (touching(p.containers[i], p.containers[j])) out += "containers touch"
        if (p.pieces.any { it.size < 2 || !CellGeo.connected(it.toSet()) }) out += "degenerate piece"
        val ref = p.reference
        val st = PerfectFitRules.let { r -> var s = PfState(); for (a in r.solution(p)) s = r.apply(p, s, a) ?: run { out += "reference placement rejected"; return out }; s }
        if (!PerfectFitRules.isSolved(p, st)) out += "reference does not fill the containers"
        val extras = p.pieces.size - ref.size
        val found = PerfectFitRules.search(p, emptyMap(), 30, CHECK_NODES)
        if (found.solutions.isEmpty()) out += "search finds no solution"
        val turned = ref.any { (_, pl) -> pl.rot != 0 || pl.flip }
        val rectOnly = p.containers.all { isRect(it) }
        when (p.difficulty) {
            1 -> if (turned || !rectOnly || p.containers.size != 1 || extras != 0) out += "D1 must be a small rectangle with no turns"
            2 -> if (!turned || !rectOnly || extras != 0 || found.solutions.size < 2) out += "D2 needs a turn and several placements"
            3 -> if (rectOnly || p.containers.size != 1 || extras != 0) out += "D3 needs an irregular container"
            4 -> if (rectOnly || extras < 2) out += "D4 needs extra pieces"
            5 -> if (p.containers.size != 2 || extras < 2 || p.maxPieces != ref.size) out += "D5 needs two containers, extras and a limit"
        }
        // Extras must be believable: each fits somewhere in the empty containers, and none is a copy of a needed piece.
        for (i in p.pieces.indices) if (i !in ref.keys) {
            if (p.orientations[i].none { o -> p.area.any { a -> o.cells.all { Cell(it.x + a.x - o.cells[0].x, it.y + a.y - o.cells[0].y) in p.area } } }) out += "extra piece $i can never be placed"
            if (ref.keys.any { r -> p.orientations[r].any { it.cells == p.orientations[i][0].cells } }) out += "extra piece $i copies a needed piece"
        }
        return out
    }

    private fun grow(rnd: Random, n: Int, w: Int, h: Int, offX: Int = 0): Set<Cell>? {
        val cells = linkedSetOf(Cell(offX + rnd.nextInt(w), rnd.nextInt(h)))
        var guard = 0
        while (cells.size < n && guard++ < 300) {
            val c = cells.elementAt(rnd.nextInt(cells.size))
            val nb = listOf(Cell(c.x + 1, c.y), Cell(c.x - 1, c.y), Cell(c.x, c.y + 1), Cell(c.x, c.y - 1)).filter { it.x in offX until offX + w && it.y in 0 until h && it !in cells }
            if (nb.isNotEmpty()) cells += nb[rnd.nextInt(nb.size)]
        }
        return if (cells.size == n) cells else null
    }

    /** Splits the cells into connected parts of [lo]..[hi] cells; null if a leftover cannot be absorbed. */
    private fun partition(rnd: Random, cells: Set<Cell>, lo: Int, hi: Int): List<Set<Cell>>? {
        val left = cells.toMutableSet()
        val parts = ArrayList<Set<Cell>>()
        fun nbrs(c: Cell) = listOf(Cell(c.x + 1, c.y), Cell(c.x - 1, c.y), Cell(c.x, c.y + 1), Cell(c.x, c.y - 1))
        while (left.isNotEmpty()) {
            val start = left.minWith(compareBy({ nbrs(it).count { n -> n in left } }, { rnd.nextInt(1000) }))
            val target = lo + rnd.nextInt(hi - lo + 1)
            val part = linkedSetOf(start); left -= start
            while (part.size < target) {
                val opts = part.flatMap { nbrs(it) }.filter { it in left }.distinct()
                if (opts.isEmpty()) break
                val pick = opts.minWith(compareBy({ nbrs(it).count { n -> n in left } }, { rnd.nextInt(1000) }))
                part += pick; left -= pick
            }
            if (part.size < lo) return null
            parts += part
        }
        return parts
    }

    override fun generateOnce(d: Int, rnd: Random, id: String, genVersion: Int): GenOut<PerfectFitPuzzle> {
        val mirrorOk = false
        val containers: List<Set<Cell>> = when (d) {
            1 -> listOf(rect(listOf(2 to 3, 3 to 2, 3 to 3, 2 to 4)[rnd.nextInt(4)], 0))
            2 -> listOf(rect(listOf(3 to 4, 4 to 3, 3 to 5, 4 to 4)[rnd.nextInt(4)], 0))
            3 -> listOf(grow(rnd, 10 + rnd.nextInt(5), 5, 5) ?: return GenOut.reject("container"))
            4 -> listOf(grow(rnd, 12 + rnd.nextInt(5), 5, 5) ?: return GenOut.reject("container"))
            else -> listOf(grow(rnd, 7 + rnd.nextInt(3), 4, 4) ?: return GenOut.reject("container"), grow(rnd, 7 + rnd.nextInt(3), 4, 4, 6) ?: return GenOut.reject("container"))
        }
        val parts = containers.flatMap { c -> partition(rnd, c, if (d == 1) 2 else 3, if (d == 1) 3 else 4) ?: return GenOut.reject("partition") }
        if (parts.size > 6) return GenOut.reject("too many pieces")
        val pieceShapes = ArrayList<List<Cell>>(); val refRaw = ArrayList<Placement>()
        for (part in parts) {
            val r = if (d == 1) 0 else rnd.nextInt(4)
            val shown = shapeOf(Lattice.SQUARE, part.toList(), r, false)
            pieceShapes += shown
            val mx = part.minOf { it.x }; val my = part.minOf { it.y }
            refRaw += Placement((4 - r) % 4, false, mx, my)
        }
        val extraCount = if (d >= 4) 2 + rnd.nextInt(2) else 0
        val extras = ArrayList<List<Cell>>()
        var guard = 0
        while (extras.size < extraCount && guard++ < 40) {
            val e = grow(rnd, 3 + rnd.nextInt(3), 3, 3) ?: continue
            val shape = normalize(e)
            fun same(a: List<Cell>, b: List<Cell>) = (0 until 4).any { r -> shapeOf(Lattice.SQUARE, a, r, false) == normalize(b) || shapeOf(Lattice.SQUARE, a, r, true) == normalize(b) }
            if ((pieceShapes + extras).none { same(it, shape) }) extras += shape
        }
        if (extras.size < extraCount) return GenOut.reject("no distinct extra pieces")
        val all = pieceShapes + extras
        val order = all.indices.shuffled(rnd)
        val pieces = order.map { all[it] }
        val ref = LinkedHashMap<Int, Placement>()
        for ((newIdx, oldIdx) in order.withIndex()) if (oldIdx < pieceShapes.size) ref[newIdx] = refRaw[oldIdx]
        val maxPieces = if (d == 5) parts.size else 0
        return GenOut.ok(PerfectFitPuzzle(id, d, genVersion, containers.map { c -> c.sortedWith(compareBy({ it.y }, { it.x })) }, pieces, mirrorOk, maxPieces, ref))
    }

    private fun rect(wh: Pair<Int, Int>, offX: Int): Set<Cell> = buildSet { for (y in 0 until wh.second) for (x in 0 until wh.first) add(Cell(offX + x, y)) }
}
