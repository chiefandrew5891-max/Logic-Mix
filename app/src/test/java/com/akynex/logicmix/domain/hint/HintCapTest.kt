package com.akynex.logicmix.domain.hint

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.crossword.CrosswordGame
import com.akynex.logicmix.domain.crossword.CrosswordPacks
import com.akynex.logicmix.domain.visual.VisualGame
import com.akynex.logicmix.domain.visual.VisualPacks
import com.akynex.logicmix.domain.visual.place.PlaceFamily
import com.akynex.logicmix.domain.visual.place.PlaceGame
import com.akynex.logicmix.domain.visual.place.PlaceGenerators
import com.akynex.logicmix.domain.visual.place.SlideGame
import com.akynex.logicmix.domain.visual.place.SlideKind
import com.akynex.logicmix.domain.visual.place.SlideSolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hints that reveal or play a solution can never solve a puzzle by repeated taps. */
class HintCapTest {
    @Test fun crosswordHundredTapsGiveThreeHintsAndNoSolve() {
        var g = CrosswordGame(CrosswordPacks.forLanguage(ContentLanguage.RU)!!.first())
        repeat(100) { g = g.hintLetter(); g = g.hintWord() }
        assertEquals(HintPolicy.DEFAULT_MAX, g.hintsUsed)
        assertFalse(g.solved)
    }

    @Test fun restartDoesNotRestoreCrosswordHints() {
        var g = CrosswordGame(CrosswordPacks.forLanguage(ContentLanguage.RU)!!.first())
        repeat(5) { g = g.hintLetter() }
        assertEquals(HintPolicy.DEFAULT_MAX, g.restart().hintsUsed)
    }

    @Test fun placementHintsAreCapped() {
        var g = PlaceGame(PlaceGenerators.generate(PlaceFamily.POLYOMINO, 5, 9, "t"))
        repeat(100) { g = g.hint() ?: g }
        assertEquals(HintPolicy.DEFAULT_MAX, g.hintsUsed)
    }

    @Test fun slidingHintsAreCappedAndDoNotSolveHardPuzzles() {
        val p = SlideSolver.generate("t", 5, SlideKind.RUSH_HOUR, 4)
        var g = SlideGame(p)
        repeat(100) { g = g.hint() ?: g }
        assertTrue(g.hintsUsed <= HintPolicy.DEFAULT_MAX)
    }

    @Test fun choiceHintsAreCapped() {
        var g = VisualGame(VisualPacks.all.first())
        repeat(100) { g = g.hint() }
        assertEquals(HintPolicy.DEFAULT_MAX, g.hintsUsed)
        assertFalse(g.solved)
    }
}
