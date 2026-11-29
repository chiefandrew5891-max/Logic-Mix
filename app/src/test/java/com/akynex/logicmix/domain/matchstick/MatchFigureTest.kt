package com.akynex.logicmix.domain.matchstick

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchFigureTest {
    @Test fun latticeCountsSquaresAndTrianglesOfEverySize() {
        val sq = Lattice(LatticeKind.SQUARE, 3, 3)
        assertEquals(24, sq.size)
        assertEquals(14, sq.count(sq.mesh(sq.cells.indices.toList()))) // 9 + 4 + 1
        val tri = Lattice(LatticeKind.TRIANGLE, 3)
        assertEquals(18, tri.size)
        assertEquals(13, tri.count(tri.mesh(tri.cells.indices.toList()))) // 9 up/down unit + 3 size-2 + 1 size-3
    }

    @Test fun everyFigureLevelIsSolvableInExactlyItsMovesAndNotStartedSolved() {
        for (i in 0 until FigurePuzzles.COUNT) {
            val p = FigurePuzzles.build(i)
            assertFalse("start solved ${p.id}", p.isGoal(p.start))
            assertEquals(p.id, p.id, FigurePuzzles.byId(p.id)!!.id)
            var g = FigureGame(p)
            var steps = 0
            while (!g.solved && steps <= p.maxMoves) {
                val m = g.hintMove() ?: break
                g = if (m.to < 0) g.remove(m.from) else g.move(m.from, m.to)
                steps++
            }
            assertTrue("unsolvable ${p.id}", g.solved)
            assertEquals("not minimal ${p.id}", p.maxMoves, g.movesUsed)
        }
    }

    @Test fun figureLevelsAreDeterministicAndMixRules() {
        assertEquals(FigurePuzzles.build(17).start, FigurePuzzles.build(17).start)
        val rules = (0 until FigurePuzzles.COUNT).map { FigurePuzzles.build(it).rule }.toSet()
        assertEquals(FigureRule.entries.toSet(), rules)
        assertEquals(1, FigurePuzzles.build(0).maxMoves)
        assertEquals(3, FigurePuzzles.build(FigurePuzzles.COUNT - 1).maxMoves)
    }

    @Test fun gameRulesUndoResetAndRemoveOnly() {
        val remove = (0 until FigurePuzzles.COUNT).map { FigurePuzzles.build(it) }.first { it.rule == FigureRule.REMOVE_COUNT }
        val g = FigureGame(remove)
        val at = (0 until remove.lattice.size).first { g.canRemove(it) }
        assertFalse(g.canMove(at, 0))
        val after = g.remove(at)
        assertTrue(after.canUndo)
        assertEquals(remove.start, after.undo().current)
        assertEquals(remove.start, after.reset().current)
    }

    @Test fun scheduleKeepsEveryEquationAndMixesFiguresFromTheStart() {
        assertEquals(MatchPuzzles.COUNT + FigurePuzzles.COUNT + ShapeLibrary.COUNT, MatchLevels.total)
        val ids = (0 until MatchLevels.total).map { MatchLevels.levelId(it) }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue((1..MatchPuzzles.COUNT).all { "matchstick-$it" in ids })
        assertTrue((1..FigurePuzzles.COUNT).all { "matchfig-$it" in ids })
        assertTrue((1..ShapeLibrary.COUNT).all { "matchshape-$it" in ids })
        assertTrue(MatchLevels.levelAt(0) is MatchLevel.Figure)
        assertTrue(MatchLevels.levelAt(1) is MatchLevel.Equation)
        val first10 = ids.take(10)
        assertEquals(3, first10.count { it.startsWith("matchfig-") })
        assertEquals(3, first10.count { it.startsWith("matchstick-") })
        assertEquals(4, first10.count { it.startsWith("matchshape-") })
        assertNotNull(MatchLevels.firstUnsolvedPosition(emptySet()))
        assertEquals(null, MatchLevels.firstUnsolvedPosition(ids.toSet()))
        // earlier equation progress is respected
        assertEquals(0, MatchLevels.firstUnsolvedPosition(setOf("matchstick-1")))
    }
}
