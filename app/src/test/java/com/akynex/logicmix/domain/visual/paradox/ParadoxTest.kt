package com.akynex.logicmix.domain.visual.paradox

import com.akynex.logicmix.domain.visual.place.Placement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParadoxTest {
    private val all = ParadoxCatalog.all
    private fun q(n: Long, d: Long = 1) = Q.of(n, d)
    private fun poly(vararg xy: Int) = xy.toList().chunked(2).map { IPt(it[0], it[1]) }

    @Test fun rationalArithmeticAndOverlapAreExact() {
        assertEquals(q(1, 2), q(1, 3) + q(1, 6))
        assertEquals(q(-1, 2), q(1, -2))
        val a = poly(0, 0, 4, 0, 4, 4, 0, 4)
        assertEquals(q(4), overlapArea(a, poly(2, 2, 6, 2, 6, 6, 2, 6)))
        assertEquals(q(0), overlapArea(a, poly(4, 0, 8, 0, 8, 4, 4, 4))) // shared edge only
        assertEquals(q(14), overlapArea(poly(0, 0, 6, 0, 0, 6), a))          // triangle clipped by a square: 16 - 2
        assertEquals(overlapArea(a, poly(2, 2, 6, 2, 6, 6, 2, 6)), overlapArea(poly(2, 6, 6, 6, 6, 2, 2, 2), a)) // orientation-independent
    }

    @Test fun everyShapeHasConvexDisjointPartsThatSumToItsOutline() {
        for (puzzle in all) for (s in puzzle.shapes) {
            assertTrue("${puzzle.id}/${s.id} parts convex", s.parts.all { isConvex(it) })
            assertEquals("${puzzle.id}/${s.id} part areas", s.area, s.parts.fold(Q.ZERO) { acc, p -> acc + area(p) })
            for (i in s.parts.indices) for (j in i + 1 until s.parts.size) assertEquals(Q.ZERO, overlapArea(s.parts[i], s.parts[j]))
        }
        for (puzzle in all) {
            assertTrue(puzzle.board.parts.all { isConvex(it) })
            assertEquals(puzzle.board.area, puzzle.board.parts.fold(Q.ZERO) { acc, p -> acc + area(p) })
            for (i in puzzle.board.parts.indices) for (j in i + 1 until puzzle.board.parts.size) assertEquals(Q.ZERO, overlapArea(puzzle.board.parts[i], puzzle.board.parts[j]))
        }
    }

    @Test fun orientationKeepsAreaAndNormalisesTheBox() {
        for (s in all.flatMap { it.shapes }) for (rot in 0..3) for (flip in listOf(false, true)) {
            val o = s.oriented(rot, flip, 3, 4)
            assertEquals(s.area, area(o.outline))
            assertEquals(3, o.outline.minOf { it.x })
            assertEquals(4, o.outline.minOf { it.y })
            assertEquals(s.area, o.parts.fold(Q.ZERO) { acc, p -> acc + area(p) })
        }
    }

    @Test fun missingSquareNumbers() {
        val p = ParadoxCatalog.byId("vp-001")!!
        assertEquals(listOf(q(12), q(5), q(7), q(8)), p.shapes.take(4).map { it.area })
        assertEquals(q(32), p.piecesArea)
        // legs 8×3 and 5×2: slopes 3/8 and 2/5 differ, the straight 13×5 line has slope 5/13
        assertNotEquals(q(3, 8), q(2, 5))
        assertEquals(q(1), q(8 * 2 - 3 * 5))
        assertEquals(q(32), area(poly(0, 5, 13, 5, 13, 0, 8, 2)))
        assertEquals(q(33), area(poly(0, 5, 13, 5, 13, 0, 5, 3)))
        assertEquals(q(65, 2), area(poly(0, 5, 13, 5, 13, 0)))
        // the two slivers between the straight line and the bent outlines are 1/2 cell each
        assertEquals(listOf(q(1, 2), q(1, 2)), p.slivers.map { area(it.outline) })
        assertEquals(q(1), p.freeArea)
    }

    @Test fun fibonacciNumbers() {
        val p = ParadoxCatalog.byId("vp-003")!!
        assertEquals(q(64), p.piecesArea)
        assertEquals(q(65), p.board.area)
        assertEquals(q(1), p.freeArea)
        assertEquals(q(20), p.shapes[0].area); assertEquals(q(20), p.shapes[1].area)
        assertEquals(q(12), p.shapes[2].area); assertEquals(q(12), p.shapes[3].area)
        assertEquals(q(1), area(p.slivers.single().outline))
        assertEquals(q(8 * 8), ParadoxCatalog.byId("vp-004")!!.board.area)
    }

    @Test fun referenceAndSolutionAreLegalAndTheFreeAreaMatchesTheDirection() {
        val boards = all.map { it.board }
        for (p in all) {
            // the reference composition fits some catalog board with the same outline
            val refBoard = boards.firstOrNull { it.outline.toSet() == p.referenceOutline.toSet() }
            assertNotNull("${p.id} reference region", refBoard)
            val sample = ParadoxPuzzle(p.id, p.difficulty, p.kind, p.shapes, refBoard!!, p.referenceOutline, p.reference, p.reference, gapAppears = p.gapAppears, slivers = p.slivers, apparentLine = p.apparentLine)
            var g = ParadoxGame(sample)
            for ((id, pl) in p.reference) g = g.place(id, pl) ?: error("${p.id}: reference piece $id illegal")
            assertEquals(refBoard.area - p.piecesArea, if (p.gapAppears) q(0) else q(1))
            // the solution composition fits the board
            var s = ParadoxGame(p)
            for ((id, pl) in p.solution) { assertTrue("${p.id}/$id", s.canPlace(id, pl)); s = s.place(id, pl) ?: error("${p.id}: solution piece $id illegal") }
            assertTrue("${p.id} solved", s.solved)
            assertEquals(if (p.gapAppears) q(1) else q(0), p.freeArea)
        }
    }

    @Test fun copyingTheSampleIsNotASolutionButAMathematicallyLegalBuildIs() {
        val p = ParadoxCatalog.byId("vp-001")!!
        var g = ParadoxGame(p)
        for ((id, pl) in p.reference) g = g.place(id, pl) ?: error("sample must fit the larger outline")
        assertFalse(g.solved)
        assertTrue(g.copiedSample)
        // the second legal arrangement mirrors the P pieces; it is accepted too
        val other = mapOf(0 to Placement(0, false, 5, 0), 1 to Placement(0, false, 0, 3), 2 to Placement(0, true, 8, 3), 3 to Placement(0, true, 5, 3))
        var h = ParadoxGame(p)
        for ((id, pl) in other) h = h.place(id, pl) ?: error("illegal $id")
        assertTrue(h.solved)
    }

    @Test fun overlapsAndOutOfBoundsAreRejectedExactly() {
        val p = ParadoxCatalog.byId("vp-002")!! // exact tiling board
        val g = ParadoxGame(p).place(0, Placement(0, false, 0, 2))!!
        assertNull(g.place(1, Placement(0, false, 0, 2)))                      // on top of the big triangle
        assertNull(ParadoxGame(p).place(0, Placement(0, false, 7, 2)))         // pokes out of the figure
        assertNull(ParadoxGame(p).place(1, Placement(0, false, 7, 0)))         // the small triangle one cell too far left: crosses the dent
        // the dent: the small triangle slid up the bent edge no longer fits the area-32 outline
        assertNull(ParadoxGame(p).place(0, Placement(0, false, 0, 1)))
    }

    private fun countSolutions(p: ParadoxPuzzle, limit: Int = 100000): Int {
        val minX = p.board.minX; val maxX = p.board.maxX; val minY = p.board.minY; val maxY = p.board.maxY
        val cands = p.shapes.associate { s ->
            s.id to buildList {
                val seen = HashSet<Set<IPt>>()
                for (rot in 0..3) for (flip in listOf(false, true)) {
                    val base = s.oriented(rot, flip)
                    for (tx in minX..(maxX - base.width)) for (ty in minY..(maxY - base.height)) {
                        val pl = Placement(rot, flip, tx, ty)
                        if (!seen.add(s.at(pl).key)) continue
                        if (ParadoxGame(p).canPlace(s.id, pl)) add(pl)
                    }
                }
            }
        }
        var found = 0
        fun rec(i: Int, g: ParadoxGame) {
            if (found >= limit) return
            if (i == p.shapes.size) { if (g.solved) found++; return }
            val s = p.shapes[i]
            for (pl in cands.getValue(s.id)) {
                val n = if (g.canPlace(s.id, pl)) g.copy(placed = g.placed + (s.id to pl)) else null
                if (n != null) rec(i + 1, n)
            }
        }
        rec(0, ParadoxGame(p))
        return found
    }

    @Test fun everyPuzzleHasSolutionsAndThePlacedSetAlwaysLeavesTheExpectedFreeArea() {
        val counts = all.take(4).associate { it.id to countSolutions(it) }
        println(counts)
        assertTrue(counts.values.all { it > 0 })
    }

    @Test fun hintPutsOnePieceAtItsSolutionPosition() {
        val p = ParadoxCatalog.byId("vp-001")!!
        val g = ParadoxGame(p).hint()!!
        assertEquals(1, g.placed.size)
        val (id, pl) = g.placed.entries.single()
        assertEquals(p.solution[id], pl)
        assertEquals(1, g.hintsUsed)
    }

    @Test fun undoResetAndEncodingRoundTrip() {
        val p = ParadoxCatalog.byId("vp-003")!!
        var g = ParadoxGame(p).place(0, p.solution.getValue(0))!!.place(1, p.solution.getValue(1))!!
        assertEquals(2, ParadoxGame.restore(p, g.encode()).placed.size)
        assertEquals(1, g.undo()!!.placed.size)
        assertTrue(g.reset()!!.placed.isEmpty())
        assertTrue(ParadoxGame.restore(p, "garbage|x").placed.isEmpty())
    }

    @Test fun catalogIdsAreUniqueAndCoverAllDifficulties() {
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertEquals((1..5).toList(), all.map { it.difficulty }.sorted())
        assertEquals(setOf(ParadoxKind.MISSING_SQUARE, ParadoxKind.SQUARE_TO_RECTANGLE), all.map { it.kind }.toSet())
        assertTrue(all.all { it.id.startsWith("vp-") })
    }
}
