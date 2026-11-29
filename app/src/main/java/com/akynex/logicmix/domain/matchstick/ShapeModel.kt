package com.akynex.logicmix.domain.matchstick

import kotlin.math.hypot
import kotlin.math.roundToInt

/** Free-form matchstick boards: every slot is an arbitrary unit segment, so squares, triangles and mixed shapes share one engine. */
data class Pt(val x: Float, val y: Float)

class Seg(val a: Pt, val b: Pt) {
    val center get() = Pt((a.x + b.x) / 2f, (a.y + b.y) / 2f)
    val length get() = hypot(b.x - a.x, b.y - a.y)

    /** Order-independent key (4 x 16 bits), rounded so values that differ by float noise are equal. */
    val key: Long get() {
        fun r(v: Float) = ((v * 1000).roundToInt() + 20000).toLong() and 0xFFFF
        val p = (r(a.x) shl 16) or r(a.y)
        val q = (r(b.x) shl 16) or r(b.y)
        return if (p <= q) (p shl 32) or q else (q shl 32) or p
    }
}

enum class ShapeKind { FLIP_X, FLIP_Y, TURN, CHERRY, MORPH, ROMAN }

/** What counts as a win: a set of accepted arrangements, or a rule evaluated on the mask (Roman equations). */
sealed interface ShapeGoal {
    fun isGoal(mask: Long): Boolean

    /** Fewest moves (<= [limit]) to a goal and one goal mask, or null. */
    fun nearest(mask: Long, limit: Int, size: Int): Pair<Int, Long>?
}

class MaskGoal(val masks: List<Long>) : ShapeGoal {
    override fun isGoal(mask: Long) = mask in masks
    override fun nearest(mask: Long, limit: Int, size: Int): Pair<Int, Long>? =
        masks.map { java.lang.Long.bitCount(mask and it.inv()) to it }.filter { it.first in 1..limit }.minByOrNull { it.first }
}

class RuleGoal(val rule: (Long) -> Boolean) : ShapeGoal {
    override fun isGoal(mask: Long) = rule(mask)
    override fun nearest(mask: Long, limit: Int, size: Int): Pair<Int, Long>? {
        for (k in 1..limit) {
            val hit = FigureSolver.reachSlots(size, mask, k).firstOrNull(rule)
            if (hit != null) return k to hit
        }
        return null
    }
}

class ShapePuzzle(
    val index: Int,
    val kind: ShapeKind,
    val figure: String,
    val other: String?,
    val slots: List<Seg>,
    /** Sticks that never move (the "=" of a Roman equation). */
    val fixed: List<Seg>,
    /** A fixed marker such as the cherry; it is drawn, never moved. */
    val dot: Pt?,
    val start: Long,
    val maxMoves: Int,
    val goal: ShapeGoal,
    val showSlots: Boolean,
) {
    val id: String get() = "matchshape-${index + 1}"
}

/** Immutable play state, same contract as [FigureGame]: undo restores the previous mask, no penalties for experiments. */
class ShapeGame(val puzzle: ShapePuzzle, val current: Long, private val history: List<Long>, val hintsUsed: Int) {
    constructor(puzzle: ShapePuzzle) : this(puzzle, puzzle.start, emptyList(), 0)

    private val size get() = puzzle.slots.size
    val movesUsed get() = history.size
    val movesLeft get() = puzzle.maxMoves - history.size
    val solved get() = history.isNotEmpty() && puzzle.goal.isGoal(current)
    val failed get() = !solved && movesLeft <= 0
    val canUndo get() = history.isNotEmpty()

    private fun occupied(i: Int) = i in 0 until size && current shr i and 1L == 1L

    fun canMove(from: Int, to: Int) =
        !solved && movesLeft > 0 && from != to && occupied(from) && to in 0 until size && !occupied(to)

    fun move(from: Int, to: Int): ShapeGame {
        if (!canMove(from, to)) return this
        return ShapeGame(puzzle, (current and (1L shl from).inv()) or (1L shl to), history + current, hintsUsed)
    }

    fun undo(): ShapeGame =
        if (history.isEmpty()) this else ShapeGame(puzzle, history.last(), history.dropLast(1), hintsUsed)

    fun reset(): ShapeGame = ShapeGame(puzzle, puzzle.start, emptyList(), hintsUsed)

    fun hintMove(): FigMove? {
        val (_, goal) = puzzle.goal.nearest(current, movesLeft, size) ?: return null
        val from = (0 until size).firstOrNull { current shr it and 1L == 1L && goal shr it and 1L == 0L } ?: return null
        val to = (0 until size).firstOrNull { current shr it and 1L == 0L && goal shr it and 1L == 1L } ?: return null
        return FigMove(from, to)
    }

    fun withHint(): ShapeGame = ShapeGame(puzzle, current, history, hintsUsed + 1)
}
