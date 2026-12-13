package com.akynex.logicmix.domain.visual.paradox

import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.visual.place.Placement

/** A rigid piece: a simple polygon with integer vertices, stored together with a convex decomposition used for exact overlap tests. */
class ParShape(val id: Int, val color: Int, val outline: List<IPt>, val parts: List<List<IPt>>) {
    val area: Q get() = area(outline)

    /** [flip] mirrors first, then [rot] quarter turns; the result is moved so its bounding box starts at ([tx], [ty]). */
    fun oriented(rot: Int, flip: Boolean, tx: Int = 0, ty: Int = 0): Oriented {
        val turns = ((rot % 4) + 4) % 4
        fun map(p: IPt): IPt {
            var x = if (flip) -p.x else p.x
            var y = p.y
            repeat(turns) { val nx = -y; y = x; x = nx }
            return IPt(x, y)
        }
        val o = outline.map(::map)
        val mx = o.minOf { it.x }
        val my = o.minOf { it.y }
        fun place(p: IPt) = IPt(p.x - mx + tx, p.y - my + ty)
        return Oriented(o.map(::place), parts.map { part -> part.map(::map).map(::place) })
    }

    fun at(p: Placement): Oriented = oriented(p.rot, p.flip, p.ox, p.oy)
}

class Oriented(val outline: List<IPt>, val parts: List<List<IPt>>) {
    val width: Int get() = outline.maxOf { it.x } - outline.minOf { it.x }
    val height: Int get() = outline.maxOf { it.y } - outline.minOf { it.y }
    val key: Set<IPt> get() = outline.toSet()
}

/** A region of the sheet: a polygon plus a convex decomposition. */
class Region(val outline: List<IPt>, val parts: List<List<IPt>>) {
    val area: Q get() = area(outline)
    val maxX: Int get() = outline.maxOf { it.x }
    val maxY: Int get() = outline.maxOf { it.y }
    val minX: Int get() = outline.minOf { it.x }
    val minY: Int get() = outline.minOf { it.y }
}

enum class ParadoxKind { MISSING_SQUARE, SQUARE_TO_RECTANGLE }

/** A thin region that explains the paradox (a sliver between two slightly different slopes). [label] picks the caption. */
class Sliver(val outline: List<IPt>, val gain: Boolean)

/**
 * One area paradox. The same [shapes] make the [reference] composition and the one the player builds on [board].
 * [solution] is one valid way to build it (used for hints); every other legal arrangement is accepted as well.
 * [distinctFrom] lists pieces of which at least one must lie elsewhere than in the reference, so copying the sample is not a solution.
 */
class ParadoxPuzzle(
    val id: String,
    val difficulty: Int,
    val kind: ParadoxKind,
    val shapes: List<ParShape>,
    val board: Region,
    val referenceOutline: List<IPt>,
    val reference: Map<Int, Placement>,
    val solution: Map<Int, Placement>,
    val distinctFrom: List<Int> = emptyList(),
    /** True when the reference is the full figure and the player's figure shows an extra empty cell; false for the opposite direction. */
    val gapAppears: Boolean,
    val slivers: List<Sliver>,
    /** Straight reference line (two points) that the pieces' edges deviate from, used by the explanation drawing. */
    val apparentLine: Pair<IPt, IPt>,
) {
    fun shape(id: Int): ParShape = shapes.first { it.id == id }
    val piecesArea: Q get() = shapes.fold(Q.ZERO) { s, p -> s + p.area }
    val freeArea: Q get() = board.area - piecesArea
}

/** Immutable game state; an action returns a new state, or null when the move is illegal (the piece returns to the tray). */
data class ParadoxGame(
    val puzzle: ParadoxPuzzle,
    val placed: Map<Int, Placement> = emptyMap(),
    val history: List<Map<Int, Placement>> = emptyList(),
    val hintsUsed: Int = 0,
) {
    /** Every piece is on the board, nothing overlaps, and the arrangement is not just the sample again. */
    val solved: Boolean get() = placed.size == puzzle.shapes.size && differsFromReference()

    /** All pieces are down legally but it is the sample composition itself. */
    val copiedSample: Boolean get() = placed.size == puzzle.shapes.size && !differsFromReference()

    private fun differsFromReference(): Boolean =
        puzzle.distinctFrom.isEmpty() || puzzle.distinctFrom.any { id ->
            val p = placed[id] ?: return@any false
            val r = puzzle.reference[id] ?: return@any true
            puzzle.shape(id).at(p).key != puzzle.shape(id).at(r).key
        }

    fun canPlace(pieceId: Int, p: Placement): Boolean {
        val shape = puzzle.shape(pieceId)
        val o = shape.at(p)
        var inside = Q.ZERO
        for (part in o.parts) for (b in puzzle.board.parts) inside += overlapArea(part, b)
        if (inside != shape.area) return false
        for ((id, q) in placed) {
            if (id == pieceId) continue
            val other = puzzle.shape(id).at(q)
            for (a in o.parts) for (b in other.parts) if (!overlapArea(a, b).isZero) return false
        }
        return true
    }

    fun place(pieceId: Int, p: Placement): ParadoxGame? {
        if (solved || !canPlace(pieceId, p)) return null
        return copy(placed = placed + (pieceId to p), history = history + listOf(placed))
    }

    fun remove(pieceId: Int): ParadoxGame? =
        if (solved || pieceId !in placed) null else copy(placed = placed - pieceId, history = history + listOf(placed))

    fun undo(): ParadoxGame? = if (solved || history.isEmpty()) null else copy(placed = history.last(), history = history.dropLast(1))

    fun reset(): ParadoxGame? = if (solved || placed.isEmpty()) null else copy(placed = emptyMap(), history = history + listOf(placed))

    /** Puts one piece on its reference position and takes out whatever was in the way. */
    fun hint(): ParadoxGame? {
        if (solved || hintsUsed >= HintPolicy.DEFAULT_MAX) return null
        val target = puzzle.shapes.firstOrNull { placed[it.id] != puzzle.solution[it.id] } ?: return null
        val sol = puzzle.solution[target.id] ?: return null
        val o = target.at(sol)
        val keep = placed.filter { (id, q) ->
            id != target.id && puzzle.shape(id).at(q).parts.none { a -> o.parts.any { b -> !overlapArea(a, b).isZero } }
        }
        return copy(placed = keep + (target.id to sol), history = history + listOf(placed), hintsUsed = hintsUsed + 1)
    }

    fun encode(): String = "h$hintsUsed|" + placed.entries.sortedBy { it.key }.joinToString(";") { (id, p) -> "$id,${p.rot},${if (p.flip) 1 else 0},${p.ox},${p.oy}" }

    companion object {
        fun restore(puzzle: ParadoxPuzzle, raw: String?): ParadoxGame {
            val fresh = ParadoxGame(puzzle)
            if (raw == null) return fresh
            return runCatching {
                var game = fresh.copy(hintsUsed = raw.substringBefore('|').removePrefix("h").toInt())
                raw.substringAfter('|').split(';').filter { it.isNotBlank() }.forEach { part ->
                    val f = part.split(',').map { it.toInt() }
                    game = game.place(f[0], Placement(f[1], f[2] == 1, f[3], f[4])) ?: return fresh
                }
                game.copy(history = emptyList())
            }.getOrDefault(fresh)
        }
    }
}
