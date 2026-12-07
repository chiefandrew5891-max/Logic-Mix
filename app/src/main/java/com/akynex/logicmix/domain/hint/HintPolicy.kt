package com.akynex.logicmix.domain.hint

/**
 * Shared hint allowance. Every game model that can reveal or play part of a solution enforces it itself,
 * so repeated taps (or a UI that forgets to disable the button) can never solve a puzzle through hints.
 */
object HintPolicy {
    const val DEFAULT_MAX = 3
    const val SUDOKU_MAX = 2

    fun left(used: Int, max: Int = DEFAULT_MAX): Int = (max - used).coerceAtLeast(0)
}
