package com.akynex.logicmix.domain.visual.x

import kotlin.random.Random

enum class MosKind(val sides: Int) { SQUARE(4), TRIANGLE(3), HEX(6) }

/**
 * A finite patch of one regular tiling. Sides of a cell are numbered counter-clockwise; [adjCell] / [adjSide] give the neighbour
 * across each side (-1 on the border) and the side of that neighbour that faces back. Centres are UI metadata only
 * (unit edge length, y grows downwards).
 */
class MosGrid(val kind: MosKind, val adjCell: Array<IntArray>, val adjSide: Array<IntArray>, val centers: List<Pair<Double, Double>>) {
    val size get() = adjCell.size
    val sides get() = kind.sides
}

object MosGrids {
    private const val H3 = 0.8660254037844386

    fun build(kind: MosKind, a: Int, b: Int): MosGrid = when (kind) {
        MosKind.SQUARE -> grid(kind, a * b, (0 until a * b).map { (it % b + 0.5) to (it / b + 0.5) }) { c, side ->
            val r = c / b; val q = c % b
            when (side) { 0 -> if (q + 1 < b) c + 1 else -1; 1 -> if (r > 0) c - b else -1; 2 -> if (q > 0) c - 1 else -1; else -> if (r + 1 < a) c + b else -1 } to (side + 2) % 4
        }
        MosKind.TRIANGLE -> grid(kind, a * b, (0 until a * b).map { c ->
            val r = c / b; val q = c % b
            (q * 0.5 + 0.5) to (if ((r + q) % 2 == 0) r * H3 + 2 * H3 / 3 else r * H3 + H3 / 3)
        }) { c, side ->
            val r = c / b; val q = c % b; val up = (r + q) % 2 == 0
            val (nr, nq) = when (side) {
                0 -> if (up) r + 1 to q else r - 1 to q
                1 -> if (up) r to q + 1 else r to q - 1
                else -> if (up) r to q - 1 else r to q + 1
            }
            (if (nr in 0 until a && nq in 0 until b) nr * b + nq else -1) to side
        }
        MosKind.HEX -> {
            val rad = a
            val coords = ArrayList<Pair<Int, Int>>()
            for (r in -rad..rad) for (q in -rad..rad) if (kotlin.math.abs(q + r) <= rad) coords += q to r
            val index = coords.withIndex().associate { it.value to it.index }
            val d = listOf(1 to 0, 1 to -1, 0 to -1, -1 to 0, -1 to 1, 0 to 1)
            grid(kind, coords.size, coords.map { (q, r) -> Math.sqrt(3.0) * (q + r / 2.0) to 1.5 * r }) { c, side ->
                val (q, r) = coords[c]
                (index[q + d[side].first to r + d[side].second] ?: -1) to (side + 3) % 6
            }
        }
    }

    private fun grid(kind: MosKind, n: Int, centers: List<Pair<Double, Double>>, nb: (Int, Int) -> Pair<Int, Int>): MosGrid {
        val adj = Array(n) { c -> IntArray(kind.sides) { nb(c, it).first } }
        val back = Array(n) { c -> IntArray(kind.sides) { nb(c, it).second } }
        return MosGrid(kind, adj, back, centers)
    }
}

/** Edge code = symbol (bits 0-2) | colour << 3 | polarity << 6 (0 none, 1 plus, 2 minus). Which parts must match is the puzzle's [MosaicPuzzle.mask]. */
object MosEdge {
    const val SYMBOL = 1; const val COLOR = 2; const val DIRECTION = 4
    fun code(sym: Int, color: Int, pol: Int) = sym or (color shl 3) or (pol shl 6)
    fun symbol(c: Int) = c and 7
    fun color(c: Int) = (c shr 3) and 7
    fun polarity(c: Int) = (c shr 6) and 3
    fun negate(c: Int) = when (polarity(c)) { 1 -> code(symbol(c), color(c), 2); 2 -> code(symbol(c), color(c), 1); else -> c }

    /** Two sides facing each other fit when the constrained parts agree (directed edges need opposite polarity). */
    fun compat(a: Int, b: Int, mask: Int): Boolean {
        if (symbol(a) != symbol(b)) return false
        if (mask and COLOR != 0 && color(a) != color(b)) return false
        return if (mask and DIRECTION != 0) polarity(a) != 0 && polarity(a) + polarity(b) == 3 else polarity(a) == polarity(b)
    }

    /** Colour-blind-safe pattern name per colour index: a different glyph drawn on the edge in addition to the hue. */
    val COLOR_GLYPHS = listOf("dots", "stripes", "cross", "waves", "diamonds", "rings", "triangles", "zigzag")
    val SYMBOL_NAMES = listOf("leaf", "star", "drop", "moon", "key", "eye", "wing", "flame")
}

/**
 * Mosaic: tiles (each a list of edge codes, counter-clockwise) fill a patch of a square, triangle or hexagon tiling so that all
 * neighbouring edges fit. A tile may be rotated (when [rotatable]) and mirrored (when [mirror]); [extra] tiles are decoys that
 * look like real ones with one altered edge. Fixed cells carry anchors. Mismatches are allowed on the board but counted.
 */
class MosaicPuzzle(
    override val id: String, override val difficulty: Int, override val genVersion: Int,
    val kind: MosKind, val gridA: Int, val gridB: Int, val mask: Int, val rotatable: Boolean, val mirror: Boolean,
    val tiles: List<List<Int>>, val extra: Set<Int>, val fixed: Set<Int>, val ref: List<Int>,
) : VxPuzzle {
    override val mechanic get() = VxMechanic.MOSAIC
    val grid: MosGrid = MosGrids.build(kind, gridA, gridB)
    val sides get() = kind.sides
    val cellCount get() = grid.size
    val tileCount get() = tiles.size

    // Placement code helpers: ((tile * 2 + flip) * sides + rot)
    fun code(tile: Int, rot: Int, flip: Int) = (tile * 2 + flip) * sides + rot
    fun tileOf(code: Int) = code / (2 * sides)
    fun flipOf(code: Int) = (code / sides) % 2
    fun rotOf(code: Int) = code % sides

    /** Precomputed: edges of every tile for every allowed turn/mirror, index flip * sides + rot. */
    private val oriented: Array<Array<IntArray>> = Array(tiles.size) { t ->
        Array(2 * sides) { k ->
            val flip = k / sides; val rot = k % sides
            val base = tiles[t]
            val f = IntArray(sides) { i -> if (flip == 1) MosEdge.negate(base[sides - 1 - i]) else base[i] }
            IntArray(sides).also { out -> for (i in 0 until sides) out[(i + rot) % sides] = f[i] }
        }
    }

    fun edges(tile: Int, rot: Int, flip: Int): IntArray = oriented[tile][flip * sides + rot]

    /** UI: the symbols/colours/polarities of a tile edge. */
    fun symbolOf(edge: Int) = MosEdge.symbol(edge)
    fun colorOf(edge: Int) = MosEdge.color(edge)
    fun polarityOf(edge: Int) = MosEdge.polarity(edge)
    fun center(cell: Int) = grid.centers[cell]

    override val signature get() = "mos|$difficulty|$kind|$gridA|$gridB|$mask|$rotatable|$mirror|" + tiles.joinToString(";") { it.joinToString(".") } +
        "|" + extra.sorted().joinToString(".") + "|" + fixed.sorted().joinToString(".") + "|" + ref.joinToString(".")
}

class MsState(val cells: List<Int>, val conflicts: Int) {
    override fun equals(other: Any?) = other is MsState && cells == other.cells
    override fun hashCode() = cells.hashCode()
}

sealed interface MsAct {
    data class Place(val tile: Int, val cell: Int, val rot: Int, val flip: Int) : MsAct
    data class Remove(val cell: Int) : MsAct
}

class MsPlace(val cell: Int, val tile: Int, val rot: Int, val flip: Int)

object MosaicRules : VxRules<MosaicPuzzle, MsState, MsAct> {
    fun startCells(p: MosaicPuzzle) = List(p.cellCount) { if (it in p.fixed) p.ref[it] else -1 }

    /** Adjacent filled cells whose touching edges do not fit, as (cell, neighbour) with cell < neighbour. */
    fun conflictPairs(p: MosaicPuzzle, cells: List<Int>): List<Pair<Int, Int>> = buildList {
        for (c in 0 until p.cellCount) {
            val cc = cells[c]; if (cc < 0) continue
            val e = p.edges(p.tileOf(cc), p.rotOf(cc), p.flipOf(cc))
            for (s in 0 until p.sides) {
                val nb = p.grid.adjCell[c][s]
                if (nb <= c || cells[nb] < 0) continue
                val nn = cells[nb]
                val f = p.edges(p.tileOf(nn), p.rotOf(nn), p.flipOf(nn))
                if (!MosEdge.compat(e[s], f[p.grid.adjSide[c][s]], p.mask)) add(c to nb)
            }
        }
    }

    private fun stateOf(p: MosaicPuzzle, cells: List<Int>) = MsState(cells, conflictPairs(p, cells).size)

    override fun initial(p: MosaicPuzzle) = stateOf(p, startCells(p))

    fun usedTiles(p: MosaicPuzzle, cells: List<Int>) = cells.filter { it >= 0 }.map { p.tileOf(it) }.toSet()

    override fun apply(p: MosaicPuzzle, s: MsState, a: MsAct): MsState? = when (a) {
        is MsAct.Place -> {
            val ok = a.cell in 0 until p.cellCount && a.cell !in p.fixed && s.cells[a.cell] < 0 &&
                a.tile in 0 until p.tileCount && a.tile !in usedTiles(p, s.cells) &&
                a.rot in 0 until p.sides && (p.rotatable || a.rot == 0) && (a.flip == 0 || (a.flip == 1 && p.mirror))
            if (!ok) null else stateOf(p, s.cells.toMutableList().also { it[a.cell] = p.code(a.tile, a.rot, a.flip) })
        }
        is MsAct.Remove -> if (a.cell !in 0 until p.cellCount || a.cell in p.fixed || s.cells[a.cell] < 0) null
        else stateOf(p, s.cells.toMutableList().also { it[a.cell] = -1 })
    }

    override fun isSolved(p: MosaicPuzzle, s: MsState) = s.conflicts == 0 && s.cells.none { it < 0 }

    // ---- budgeted completion search (hints only) ----

    /** First placement of some completion of [cells], or null when none exists or the budget ran out. */
    fun solve(p: MosaicPuzzle, cells: List<Int>, budget: SearchBudget): MsPlace? {
        val grid = cells.toIntArray()
        val used = BooleanArray(p.tileCount).also { u -> for (c in grid) if (c >= 0) u[p.tileOf(c)] = true }
        val flips = if (p.mirror) 2 else 1
        val rots = if (p.rotatable) p.sides else 1
        var first: MsPlace? = null
        fun dfs(depth: Int): Boolean {
            var cell = -1; var bestN = -1
            for (c in grid.indices) if (grid[c] < 0) {
                val n = p.grid.adjCell[c].count { it >= 0 && grid[it] >= 0 }
                if (n > bestN) { bestN = n; cell = c }
            }
            if (cell < 0) return conflictPairs(p, grid.toList()).isEmpty()
            for (t in 0 until p.tileCount) {
                if (used[t]) continue
                for (f in 0 until flips) for (r in 0 until rots) {
                    if (!budget.tick()) return false
                    val e = p.edges(t, r, f)
                    var fits = true
                    for (s in 0 until p.sides) {
                        val nb = p.grid.adjCell[cell][s]
                        if (nb < 0 || grid[nb] < 0) continue
                        val g = p.edges(p.tileOf(grid[nb]), p.rotOf(grid[nb]), p.flipOf(grid[nb]))
                        if (!MosEdge.compat(e[s], g[p.grid.adjSide[cell][s]], p.mask)) { fits = false; break }
                    }
                    if (!fits) continue
                    grid[cell] = p.code(t, r, f); used[t] = true
                    if (dfs(depth + 1)) { if (depth == 0) first = MsPlace(cell, t, r, f); return true }
                    grid[cell] = -1; used[t] = false
                    if (budget.stopped) return false
                }
            }
            return false
        }
        return if (dfs(0)) first else null
    }

    /** Reference guidance while the player agrees with the reference, otherwise a bounded search. */
    private fun guide(p: MosaicPuzzle, cells: List<Int>, b: SearchBudget): MsPlace? {
        if (cells.indices.all { cells[it] < 0 || cells[it] == p.ref[it] }) {
            val c = cells.indexOfFirst { it < 0 }
            if (c < 0) return null
            val code = p.ref[c]
            return MsPlace(c, p.tileOf(code), p.rotOf(code), p.flipOf(code))
        }
        return solve(p, cells, b)
    }

    private fun worstCell(p: MosaicPuzzle, conf: List<Pair<Int, Int>>): Int? {
        val count = IntArray(p.cellCount)
        for ((a, b) in conf) { count[a]++; count[b]++ }
        return (0 until p.cellCount).filter { it !in p.fixed && count[it] > 0 }.maxByOrNull { count[it] }
    }

    override fun hint(p: MosaicPuzzle, s: MsState, level: Int) = hint(p, s, level, null)

    override fun hint(p: MosaicPuzzle, s: MsState, level: Int, budget: SearchBudget?): VxHint? {
        if (isSolved(p, s)) return null
        val b = budget ?: SearchBudget(40000, 200)
        val conf = conflictPairs(p, s.cells)
        if (conf.isNotEmpty()) {
            if (level == 1) return VxHint(1, "mos.hint.mismatch", listOf(conf[0].first, conf[0].second))
            val rem = worstCell(p, conf) ?: return null
            if (level == 2) return VxHint(2, "mos.hint.rethink", listOf(rem))
            val g = guide(p, s.cells.toMutableList().also { it[rem] = -1 }, b) ?: return null
            return VxHint(3, "mos.hint.turn", listOf(g.tile, g.cell), listOf(g.rot, g.flip))
        }
        val g = guide(p, s.cells, b)
        if (g == null) {
            if (b.stopped || level != 1) return null
            for (c in 0 until p.cellCount) if (s.cells[c] >= 0 && c !in p.fixed) {
                if (guide(p, s.cells.toMutableList().also { it[c] = -1 }, b) != null) return VxHint(1, "mos.hint.rethink", listOf(c))
                if (b.stopped) return null
            }
            return null
        }
        return when (level) {
            1 -> VxHint(1, "mos.hint.cell", listOf(g.cell))
            2 -> VxHint(2, "mos.hint.tile", listOf(g.cell, g.tile))
            else -> VxHint(3, "mos.hint.turn", listOf(g.tile, g.cell), listOf(g.rot, g.flip))
        }
    }

    override fun encode(p: MosaicPuzzle, s: MsState) = s.cells.joinToString(",")

    override fun decode(p: MosaicPuzzle, raw: String): MsState? {
        val cells = raw.split(',').map { it.toIntOrNull() ?: return null }
        if (cells.size != p.cellCount) return null
        val seen = HashSet<Int>()
        for ((i, c) in cells.withIndex()) {
            if (c == -1) { if (i in p.fixed) return null; continue }
            if (c < 0 || p.tileOf(c) >= p.tileCount) return null
            if (!p.rotatable && p.rotOf(c) != 0) return null
            if (!p.mirror && p.flipOf(c) != 0) return null
            if (!seen.add(p.tileOf(c))) return null
            if (i in p.fixed && c != p.ref[i]) return null
        }
        return stateOf(p, cells)
    }

    override fun solution(p: MosaicPuzzle): List<MsAct> =
        (0 until p.cellCount).filter { it !in p.fixed }.map { MsAct.Place(p.tileOf(p.ref[it]), it, p.rotOf(p.ref[it]), p.flipOf(p.ref[it])) }
}

object MosaicMechanic : VxMechanicDef<MosaicPuzzle, MsState, MsAct>(VxMechanic.MOSAIC, MosaicRules) {
    private class Cfg(val kind: MosKind, val a: Int, val b: Int, val rot: Boolean, val mir: Boolean, val mask: Int, val symbols: Int, val colors: Int, val fixed: Int, val extras: Int)

    private const val S = MosEdge.SYMBOL; private const val C = MosEdge.COLOR; private const val D = MosEdge.DIRECTION

    private fun cfg(d: Int, k: Int): Cfg = when (d) {
        1 -> when (k) { 0 -> Cfg(MosKind.SQUARE, 3, 3, false, false, S or C, 4, 3, 0, 0); 1 -> Cfg(MosKind.SQUARE, 2, 4, false, false, S or C, 4, 3, 0, 0); else -> Cfg(MosKind.SQUARE, 3, 2, false, false, S or C, 4, 3, 0, 0) }
        2 -> when (k) { 0 -> Cfg(MosKind.SQUARE, 3, 3, true, false, S or C, 3, 3, 0, 0); 1 -> Cfg(MosKind.TRIANGLE, 3, 3, true, false, S or C, 3, 3, 0, 0); else -> Cfg(MosKind.SQUARE, 3, 4, true, false, S or C, 3, 3, 0, 0) }
        3 -> when (k) { 0 -> Cfg(MosKind.HEX, 1, 0, true, false, S or C, 3, 2, 2, 0); 1 -> Cfg(MosKind.SQUARE, 4, 3, true, false, S or C, 3, 2, 2, 0); else -> Cfg(MosKind.TRIANGLE, 3, 4, true, false, S or C, 3, 2, 2, 0) }
        4 -> when (k) { 0 -> Cfg(MosKind.SQUARE, 4, 4, true, false, S or D, 4, 1, 2, 2); 1 -> Cfg(MosKind.TRIANGLE, 4, 4, true, false, S or D, 4, 1, 2, 2); else -> Cfg(MosKind.HEX, 2, 0, true, false, S or D, 4, 1, 2, 3) }
        else -> when (k) { 0 -> Cfg(MosKind.SQUARE, 4, 4, true, false, S or C or D, 4, 3, 3, 3); 1 -> Cfg(MosKind.TRIANGLE, 4, 5, true, false, S or C or D, 4, 3, 3, 3); else -> Cfg(MosKind.HEX, 2, 0, true, true, S or C or D, 4, 3, 3, 3) }
    }

    private fun masked(code: Int, mask: Int) = MosEdge.symbol(code) or (if (mask and C != 0) MosEdge.color(code) shl 3 else 0) or (if (mask and D != 0) MosEdge.polarity(code) shl 6 else 0)

    override fun problems(p: MosaicPuzzle): List<String> {
        val out = mutableListOf<String>()
        if (p.tiles.any { it.size != p.sides }) return out + "bad tile"
        if (p.ref.size != p.cellCount || p.ref.any { it < 0 || p.tileOf(it) >= p.tileCount }) return out + "bad reference"
        if (p.ref.map { p.tileOf(it) }.toSet().size != p.cellCount) return out + "reference reuses a tile"
        if (MosaicRules.conflictPairs(p, p.ref).isNotEmpty()) return out + "reference has mismatches"
        if (p.ref.any { (!p.rotatable && p.rotOf(it) != 0) || (!p.mirror && p.flipOf(it) != 0) }) out += "reference uses a forbidden transform"
        if (p.tileCount != p.cellCount + p.extra.size || p.extra.any { e -> p.ref.any { p.tileOf(it) == e } }) out += "decoys do not match the tile set"
        // no two tiles may be interchangeable under the allowed turns and mirrors
        val flips = if (p.mirror) 2 else 1; val rots = if (p.rotatable) p.sides else 1
        loop@ for (i in 0 until p.tileCount) for (j in i + 1 until p.tileCount) {
            val a = p.edges(i, 0, 0).map { masked(it, p.mask) }
            for (f in 0 until flips) for (r in 0 until rots) if (p.edges(j, r, f).map { masked(it, p.mask) } == a) { out += "tiles $i and $j are interchangeable"; break@loop }
        }
        val n = (VxMechanic.parseId(p.id)?.second ?: 1)
        when (p.difficulty) {
            1 -> if (p.rotatable || p.extra.isNotEmpty() || p.fixed.isNotEmpty() || p.mask and D != 0) out += "D1 must be plain"
            2 -> if (!p.rotatable || p.ref.count { p.rotOf(it) != 0 } < 2 || p.fixed.isNotEmpty() || p.extra.isNotEmpty()) out += "D2 needs rotation"
            3 -> if (!p.rotatable || p.fixed.size < 2 || p.extra.isNotEmpty() || p.mask and D != 0) out += "D3 needs anchors and look-alikes"
            4 -> if (p.extra.size < 2 || p.mask and D == 0 || p.fixed.size < 2) out += "D4 needs decoys and directions"
            5 -> if (p.extra.size < 3 || p.mask != (S or C or D) || p.mirror != (n % 3 == 0) || (p.mirror && p.ref.none { p.flipOf(it) == 1 })) out += "D5 needs all constraints"
        }
        return out
    }

    override fun generateOnce(d: Int, rnd: Random, id: String, genVersion: Int): GenOut<MosaicPuzzle> {
        val k = ((VxMechanic.parseId(id)?.second ?: 1) - 1) % 3
        val cfg = cfg(d, k)
        val grid = MosGrids.build(cfg.kind, cfg.a, cfg.b)
        val n = grid.sides
        val edge = Array(grid.size) { IntArray(n) }
        val dir = cfg.mask and D != 0
        for (c in 0 until grid.size) for (s in 0 until n) {
            val nb = grid.adjCell[c][s]
            val sym = rnd.nextInt(cfg.symbols); val col = rnd.nextInt(cfg.colors)
            if (nb < 0) edge[c][s] = MosEdge.code(sym, col, 0)
            else if (nb > c) {
                val pol = if (dir) 1 + rnd.nextInt(2) else 0
                edge[c][s] = MosEdge.code(sym, col, pol)
                edge[nb][grid.adjSide[c][s]] = MosEdge.code(sym, col, if (pol == 0) 0 else 3 - pol)
            }
        }
        val rot = IntArray(grid.size) { if (cfg.rot) rnd.nextInt(n) else 0 }
        val flip = IntArray(grid.size) { if (cfg.mir) rnd.nextInt(2) else 0 }
        // tile base orientation = inverse of (flip, then rotate) applied to the wanted edges
        val base = (0 until grid.size).map { c ->
            val un = IntArray(n) { i -> edge[c][(i + rot[c]) % n] }
            List(n) { j -> if (flip[c] == 1) MosEdge.negate(un[n - 1 - j]) else un[j] }
        }
        val decoys = (0 until grid.size).shuffled(rnd).take(cfg.extras).map { c ->
            val t = base[c].toMutableList(); val i = rnd.nextInt(n)
            val o = t[i]
            t[i] = if (dir && rnd.nextBoolean()) MosEdge.code(MosEdge.symbol(o), MosEdge.color(o), 3 - MosEdge.polarity(o)) else
                MosEdge.code((MosEdge.symbol(o) + 1 + rnd.nextInt(cfg.symbols - 1)) % cfg.symbols, MosEdge.color(o), MosEdge.polarity(o))
            t.toList()
        }
        // entries: (edges, cell or -1 for a decoy)
        val entries = (base.mapIndexed { c, t -> t to c } + decoys.map { it to -1 }).shuffled(rnd)
        val ref = MutableList(grid.size) { 0 }
        val extra = HashSet<Int>()
        entries.forEachIndexed { ti, (_, c) -> if (c >= 0) ref[c] = (ti * 2 + flip[c]) * n + rot[c] else extra += ti }
        val fixed = (0 until grid.size).shuffled(rnd).take(cfg.fixed).toSet()
        val p = MosaicPuzzle(id, d, genVersion, cfg.kind, cfg.a, cfg.b, cfg.mask, cfg.rot, cfg.mir, entries.map { it.first }, extra, fixed, ref)
        val bad = problems(p)
        return if (bad.isEmpty()) GenOut.ok(p) else GenOut.reject(bad.first())
    }
}
