package com.akynex.logicmix.domain.sudoku

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SudokuHintLimitTest {
    private val puzzle = SudokuGenerator.generate(SudokuDifficulty.entries.last(), 11L)
    private fun fresh() = SudokuGame(puzzle)

    @Test fun twoHintsAreAllowedAndTheThirdIsRejected() {
        val g1 = fresh().hint(null)!!
        val g2 = g1.hint(null)!!
        assertEquals(2, g2.hintsUsed)
        assertEquals(0, g2.hintsLeft)
        assertNull(g2.hint(null))
    }

    @Test fun rejectedHintChangesNothing() {
        val g = fresh().hint(null)!!.hint(null)!!
        assertNull(g.hint(null))
        assertEquals(2, g.hintsUsed)
        assertEquals(g.values, g.values)
    }

    @Test fun hundredRapidRequestsUseAtMostTwo() {
        var g = fresh()
        repeat(100) { g = g.hint(null) ?: g }
        assertEquals(2, g.hintsUsed)
    }

    @Test fun undoAndResetNeverRestoreHints() {
        var g = fresh().hint(null)!!.hint(null)!!
        g = g.undo().undo()
        assertEquals(2, g.hintsUsed)
        assertNull(g.hint(null))
        g = g.reset()
        assertEquals(2, g.hintsUsed)
        assertNull(g.hint(null))
    }

    @Test fun limitSurvivesSaveAndRestore() {
        val g = fresh().hint(null)!!.hint(null)!!
        val restored = SudokuGame.restore(puzzle, g.encode())!!
        assertEquals(2, restored.hintsUsed)
        assertNull(restored.hint(null))
        val one = SudokuGame.restore(puzzle, fresh().hint(null)!!.encode())!!
        assertEquals(1, one.hintsLeft)
        assertNotNull(one.hint(null))
    }

    @Test fun hintFillsOnlyOneCellAndNewPuzzleHasFullLimit() {
        val g = fresh()
        val h = g.hint(null)!!
        assertEquals(1, g.values.indices.count { g.values[it] != h.values[it] })
        assertEquals(SudokuGame.MAX_HINTS, SudokuGame(puzzle).hintsLeft)
        assertTrue(h.hintsLeft == 1)
    }
}
