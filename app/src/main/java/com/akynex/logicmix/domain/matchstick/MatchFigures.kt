package com.akynex.logicmix.domain.matchstick

import kotlin.random.Random

/**
 * Matchstick figures on a lattice of unit edges (one slot per edge, state = Long mask of occupied slots).
 * SQUARE: [a] columns x [b] rows of unit squares. TRIANGLE: a big triangle of side [a] made of unit triangles.
 * Vertices use integer coordinates; on the triangle lattice (i, j) is drawn at x = i + j / 2, y = j * sqrt(3) / 2.
 */
enum class LatticeKind { SQUARE, TRIANGLE }

class Lattice(val kind: LatticeKind, val a: Int, val b: Int = 0) {
    /** Edge endpoints as vertex coordinates (x1, y1, x2, y2). */
    val edges: List<IntArray>
    /** Unit cells (unit square or unit triangle) as lists of edge slots. */
    val cells: List<IntArray>
    /** Counted figures (squares of every size or triangles of every size) as required-edge masks. */
    val polys: List<Long>
    val size get() = edges.size

    private val index = HashMap<List<Int>, Int>()

    init {
        val e = ArrayList<IntArray>()
        fun add(x1: Int, y1: Int, x2: Int, y2: Int) {
            index[key(x1, y1, x2, y2)] = e.size
            e.add(intArrayOf(x1, y1, x2, y2))
        }
        if (kind == LatticeKind.SQUARE) {
            for (y in 0..b) for (x in 0 until a) add(x, y, x + 1, y)
            for (y in 0 until b) for (x in 0..a) add(x, y, x, y + 1)
        } else {
            for (j in 0..a) for (i in 0 until a - j) add(i, j, i + 1, j)
            for (i in 0..a) for (j in 0 until a - i) add(i, j, i, j + 1)
            for (i in 0 until a) for (j in 0 until a - i) add(i + 1, j, i, j + 1)
        }
        edges = e
        cells = buildCells()
        polys = buildPolys()
    }

    private fun key(x1: Int, y1: Int, x2: Int, y2: Int): List<Int> =
        if (x1 < x2 || (x1 == x2 && y1 <= y2)) listOf(x1, y1, x2, y2) else listOf(x2, y2, x1, y1)

    private fun edge(x1: Int, y1: Int, x2: Int, y2: Int) = index.getValue(key(x1, y1, x2, y2))

    /** Unit edges along a straight run of [n] steps. */
    private fun run(x: Int, y: Int, dx: Int, dy: Int, n: Int): Long {
        var m = 0L
        for (k in 0 until n) m = m or (1L shl edge(x + k * dx, y + k * dy, x + (k + 1) * dx, y + (k + 1) * dy))
        return m
    }

    private fun buildCells(): List<IntArray> = buildList {
        if (kind == LatticeKind.SQUARE) {
            for (y in 0 until b) for (x in 0 until a) {
                add(intArrayOf(edge(x, y, x + 1, y), edge(x, y + 1, x + 1, y + 1), edge(x, y, x, y + 1), edge(x + 1, y, x + 1, y + 1)))
            }
        } else {
            for (i in 0 until a) for (j in 0 until a - i) {
                add(intArrayOf(edge(i, j, i + 1, j), edge(i, j, i, j + 1), edge(i + 1, j, i, j + 1)))
                if (i + j + 2 <= a) {
                    add(intArrayOf(edge(i + 1, j, i + 1, j + 1), edge(i, j + 1, i + 1, j + 1), edge(i + 1, j, i, j + 1)))
                }
            }
        }
    }

    private fun buildPolys(): List<Long> = buildList {
        if (kind == LatticeKind.SQUARE) {
            for (k in 1..minOf(a, b)) for (y in 0..b - k) for (x in 0..a - k) {
                add(run(x, y, 1, 0, k) or run(x, y + k, 1, 0, k) or run(x, y, 0, 1, k) or run(x + k, y, 0, 1, k))
            }
        } else {
            for (k in 1..a) for (i in 0..a - k) for (j in 0..a - k - i) {
                add(run(i, j, 1, 0, k) or run(i, j, 0, 1, k) or run(i + k, j, -1, 1, k))
                if (i + j + 2 * k <= a) add(run(i, j + k, 1, 0, k) or run(i + k, j, 0, 1, k) or run(i + k, j, -1, 1, k))
            }
        }
    }

    /** Number of complete squares / triangles (of every size) formed by [mask]. */
    fun count(mask: Long): Int = polys.count { mask and it == it }

    /** Edges bordering exactly one of [chosen] cells: the outline of a picture. */
    fun outline(chosen: Collection<Int>): Long {
        val use = IntArray(size)
        for (c in chosen) for (e in cells[c]) use[e]++
        var m = 0L
        for (i in use.indices) if (use[i] == 1) m = m or (1L shl i)
        return m
    }

    /** Every edge of [chosen] cells: a full mesh such as the classic "grid of squares" puzzles. */
    fun mesh(chosen: Collection<Int>): Long {
        var m = 0L
        for (c in chosen) for (e in cells[c]) m = m or (1L shl e)
        return m
    }

    /** A random edge-connected set of [n] cells. */
    fun blob(random: Random, n: Int): List<Int> {
        val adjacent = cells.indices.map { i ->
            cells.indices.filter { j -> j != i && cells[i].any { it in cells[j] } }
        }
        val picked = linkedSetOf(random.nextInt(cells.size))
        while (picked.size < minOf(n, cells.size)) {
            val frontier = picked.flatMap { adjacent[it] }.filter { it !in picked }
            if (frontier.isEmpty()) break
            picked.add(frontier[random.nextInt(frontier.size)])
        }
        return picked.toList()
    }
}

enum class FigureRule {
    /** Move exactly [FigurePuzzle.maxMoves] sticks so that the figure has exactly [FigurePuzzle.goal] counted shapes. */
    MOVE_COUNT,
    /** Remove exactly [FigurePuzzle.maxMoves] sticks so that exactly [FigurePuzzle.goal] counted shapes remain. */
    REMOVE_COUNT,
    /** Move sticks until the figure equals the picture stored in [FigurePuzzle.target]. */
    PICTURE,
}

/** A stick relocation; [to] = -1 removes the stick. */
data class FigMove(val from: Int, val to: Int)

class FigurePuzzle(
    val index: Int,
    val lattice: Lattice,
    val rule: FigureRule,
    val start: Long,
    val maxMoves: Int,
    val goal: Int,
    val target: Long,
) {
    val id: String get() = "matchfig-${index + 1}"
    val countsTriangles get() = lattice.kind == LatticeKind.TRIANGLE

    fun isGoal(mask: Long): Boolean = when (rule) {
        FigureRule.PICTURE -> mask == target
        else -> lattice.count(mask) == goal
    }
}

object FigureSolver {
    private fun bits(mask: Long, size: Int, set: Boolean) = (0 until size).filter { (mask shr it and 1L == 1L) == set }

    /** All masks reachable from [from] by exactly [moves] relocations (or removals) with the given rule. */
    fun reach(lattice: Lattice, from: Long, moves: Int, remove: Boolean): Set<Long> =
        reachSlots(lattice.size, from, moves, remove)

    fun reachSlots(size: Int, from: Long, moves: Int, remove: Boolean = false): Set<Long> {
        val out = HashSet<Long>()
        val full = bits(from, size, true)
        val empty = bits(from, size, false)
        fun choose(list: List<Int>, k: Int, start: Int, acc: Long, each: (Long) -> Unit) {
            if (k == 0) { each(acc); return }
            for (i in start..list.size - k) choose(list, k - 1, i + 1, acc or (1L shl list[i]), each)
        }
        choose(full, moves, 0, 0L) { removed ->
            val base = from and removed.inv()
            if (remove) out.add(base) else choose(empty, moves, 0, 0L) { added -> out.add(base or added) }
        }
        return out
    }

    /** Fewest moves (<= [limit]) to a goal state, with the goal mask; null when none exists. */
    fun nearestGoal(p: FigurePuzzle, from: Long, limit: Int): Pair<Int, Long>? {
        if (p.rule == FigureRule.PICTURE) {
            val d = java.lang.Long.bitCount(from and p.target.inv())
            return if (d <= limit) d to p.target else null
        }
        for (k in 1..limit) {
            val hit = reach(p.lattice, from, k, p.rule == FigureRule.REMOVE_COUNT).firstOrNull { p.isGoal(it) }
            if (hit != null) return k to hit
        }
        return null
    }

    fun firstMove(p: FigurePuzzle, from: Long, limit: Int): FigMove? {
        val (_, goal) = nearestGoal(p, from, limit) ?: return null
        val sources = bits(from and goal.inv(), p.lattice.size, true)
        val dests = bits(goal and from.inv(), p.lattice.size, true)
        val s = sources.firstOrNull() ?: return null
        return FigMove(s, if (p.rule == FigureRule.REMOVE_COUNT) -1 else dests[0])
    }
}

/** Immutable play state mirroring [MatchGame]: undo restores the previous mask. */
class FigureGame(val puzzle: FigurePuzzle, val current: Long, private val history: List<Long>, val hintsUsed: Int) {
    constructor(puzzle: FigurePuzzle) : this(puzzle, puzzle.start, emptyList(), 0)

    val movesUsed get() = history.size
    val movesLeft get() = puzzle.maxMoves - history.size
    val solved get() = history.isNotEmpty() && puzzle.isGoal(current)
    val failed get() = !solved && movesLeft <= 0
    val canUndo get() = history.isNotEmpty()
    val removeOnly get() = puzzle.rule == FigureRule.REMOVE_COUNT
    val counted get() = puzzle.lattice.count(current)

    private fun occupied(i: Int) = i in 0 until puzzle.lattice.size && current shr i and 1L == 1L

    fun canRemove(at: Int) = removeOnly && !solved && movesLeft > 0 && occupied(at)

    fun canMove(from: Int, to: Int) =
        !removeOnly && !solved && movesLeft > 0 && from != to && occupied(from) &&
            to in 0 until puzzle.lattice.size && !occupied(to)

    fun move(from: Int, to: Int): FigureGame {
        if (!canMove(from, to)) return this
        return FigureGame(puzzle, (current and (1L shl from).inv()) or (1L shl to), history + current, hintsUsed)
    }

    fun remove(at: Int): FigureGame {
        if (!canRemove(at)) return this
        return FigureGame(puzzle, current and (1L shl at).inv(), history + current, hintsUsed)
    }

    fun undo(): FigureGame =
        if (history.isEmpty()) this else FigureGame(puzzle, history.last(), history.dropLast(1), hintsUsed)

    fun reset(): FigureGame = FigureGame(puzzle, puzzle.start, emptyList(), hintsUsed)

    fun hintMove(): FigMove? = FigureSolver.firstMove(puzzle, current, movesLeft)

    fun withHint(): FigureGame = FigureGame(puzzle, current, history, hintsUsed + 1)
}

object FigurePuzzles {
    const val COUNT = 140

    private val lattices = HashMap<String, Lattice>()
    private fun lattice(kind: LatticeKind, a: Int, b: Int = 0) =
        lattices.getOrPut("$kind$a,$b") { Lattice(kind, a, b) }

    fun byId(id: String): FigurePuzzle? =
        id.removePrefix("matchfig-").toIntOrNull()?.let { it - 1 }?.takeIf { it in 0 until COUNT }?.let(::build)

    /**
     * Deterministic per level. Rules rotate (picture, move-count, remove-count) and the lattice alternates
     * between squares and triangles; difficulty (moves, field size, picture size) rises across the 140 levels.
     */
    fun build(index: Int): FigurePuzzle {
        val d = index / (COUNT - 1f)
        val rule = FigureRule.entries[index % 3]
        val triangles = (index / 3) % 2 == 1
        val moves = 1 + (d * 2.99f).toInt()
        var attempt = 0
        while (true) {
            val random = Random(index * 104729L + 31 + attempt++ * 977L)
            val lat = when {
                triangles -> lattice(LatticeKind.TRIANGLE, if (d < 0.3f) 3 else if (rule == FigureRule.MOVE_COUNT) 3 else 4)
                d < 0.25f -> lattice(LatticeKind.SQUARE, 3, 2)
                d < 0.65f -> lattice(LatticeKind.SQUARE, 3, 3)
                else -> lattice(LatticeKind.SQUARE, 4, 3)
            }
            val p = when (rule) {
                FigureRule.PICTURE -> picture(index, lat, moves, d, random)
                FigureRule.MOVE_COUNT -> counting(index, lat, moves, d, random, remove = false)
                FigureRule.REMOVE_COUNT -> counting(index, lat, moves, d, random, remove = true)
            }
            if (p != null) return p
        }
    }

    private fun picture(index: Int, lat: Lattice, moves: Int, d: Float, random: Random): FigurePuzzle? {
        val n = if (lat.kind == LatticeKind.SQUARE) 4 + (d * 4).toInt() else 5 + (d * 4).toInt()
        val target = lat.outline(lat.blob(random, n))
        val sticks = java.lang.Long.bitCount(target)
        if (sticks <= moves + 2) return null
        val full = (0 until lat.size).filter { target shr it and 1L == 1L }.shuffled(random).take(moves)
        val free = (0 until lat.size).filter { target shr it and 1L == 0L }.shuffled(random).take(moves)
        if (free.size < moves) return null
        var start = target
        full.forEach { start = start and (1L shl it).inv() }
        free.forEach { start = start or (1L shl it) }
        return FigurePuzzle(index, lat, FigureRule.PICTURE, start, moves, 0, target)
    }

    /** Mesh of random cells; the goal count is one the player can only reach in exactly [moves] moves. */
    private fun counting(index: Int, lat: Lattice, moves: Int, d: Float, random: Random, remove: Boolean): FigurePuzzle? {
        val n = (lat.cells.size * (0.55f + 0.45f * random.nextFloat())).toInt().coerceAtLeast(4)
        val start = lat.mesh(lat.blob(random, n))
        val sticks = java.lang.Long.bitCount(start)
        if (sticks > 26 && moves == 3) return null
        val base = lat.count(start)
        val seen = HashSet<Int>().apply { add(base) }
        for (k in 1 until moves) reach(lat, start, k, remove).forEach { seen.add(lat.count(it)) }
        val goals = reach(lat, start, moves, remove).map { lat.count(it) }.filter { it >= 1 && it !in seen }.distinct().sorted()
        if (goals.isEmpty()) return null
        val goal = goals[random.nextInt(goals.size)]
        return FigurePuzzle(index, lat, if (remove) FigureRule.REMOVE_COUNT else FigureRule.MOVE_COUNT, start, moves, goal, 0L)
    }

    private fun reach(lat: Lattice, start: Long, k: Int, remove: Boolean) = FigureSolver.reach(lat, start, k, remove)
}

/** One slot of the Career/Arcade schedule: an equation level (old ids) or a figure level. */
sealed interface MatchLevel {
    data class Equation(val puzzle: MatchPuzzle) : MatchLevel
    data class Figure(val puzzle: FigurePuzzle) : MatchLevel
    data class Shape(val puzzle: ShapePuzzle) : MatchLevel
}

/**
 * Mixed schedule over four pools: E equations, F lattice figures, S recognisable shapes, R Roman equations.
 * Each block of ten holds 3 E, 3 F, 3 S, 1 R, so every kind shows up from level 1. When a pool runs out the rest
 * of the list is filled from the others. Existing ids (`matchstick-N`, `matchfig-N`) never change, so progress is kept.
 */
object MatchLevels {
    private const val PATTERN = "FESFSERFSE"
    private val sizes = mapOf('E' to MatchPuzzles.COUNT, 'F' to FigurePuzzles.COUNT, 'S' to ShapeLibrary.TASKS.size, 'R' to ShapeLibrary.ROMAN_COUNT)
    val total: Int = sizes.values.sum()

    private val order: List<Pair<Char, Int>> by lazy {
        val next = hashMapOf('E' to 0, 'F' to 0, 'S' to 0, 'R' to 0)
        val out = ArrayList<Pair<Char, Int>>(total)
        var pos = 0
        while (out.size < total) {
            val want = PATTERN[pos++ % PATTERN.length]
            val kind = (listOf(want) + "FESR".toList()).first { next.getValue(it) < sizes.getValue(it) }
            out.add(kind to next.getValue(kind))
            next[kind] = next.getValue(kind) + 1
        }
        out
    }

    fun levelId(position: Int): String {
        val (kind, i) = order[position]
        return when (kind) {
            'F' -> "matchfig-${i + 1}"
            'E' -> "matchstick-${i + 1}"
            'S' -> "matchshape-${i + 1}"
            else -> "matchshape-${ShapeLibrary.TASKS.size + i + 1}"
        }
    }

    fun levelAt(position: Int): MatchLevel {
        val (kind, i) = order[position]
        return when (kind) {
            'F' -> MatchLevel.Figure(FigurePuzzles.build(i))
            'E' -> MatchLevel.Equation(MatchPuzzles.build(i))
            'S' -> MatchLevel.Shape(ShapeLibrary.build(i))
            else -> MatchLevel.Shape(ShapeLibrary.build(ShapeLibrary.TASKS.size + i))
        }
    }

    private val positions: Map<String, Int> by lazy { (0 until total).associateBy { levelId(it) } }

    /** Позиция задания по стабильному id (или null, если такого задания нет). */
    fun positionOfId(id: String): Int? = positions[id]

    fun firstUnsolvedPosition(solved: Set<String>): Int? = (0 until total).firstOrNull { levelId(it) !in solved }

    fun positionOf(level: MatchLevel): Int = when (level) {
        is MatchLevel.Equation -> order.indexOf('E' to level.puzzle.index)
        is MatchLevel.Figure -> order.indexOf('F' to level.puzzle.index)
        is MatchLevel.Shape -> {
            val n = ShapeLibrary.TASKS.size
            val i = level.puzzle.index
            order.indexOf(if (i < n) 'S' to i else 'R' to i - n)
        }
    }
}
