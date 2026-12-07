package com.akynex.logicmix.domain.matchstick

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StickHitTest {
    // "+" at (100,100): horizontal first (slot 7), vertical second (slot 8) - both share the same centre.
    private val h = HitSeg(80f, 100f, 120f, 100f)
    private val v = HitSeg(100f, 80f, 100f, 120f)
    private val plus = listOf(h, v)

    @Test fun touchOnVerticalArmPicksVertical() {
        assertEquals(1, StickHit.pick(100f, 85f, plus, 40f))
        assertEquals(1, StickHit.pick(101f, 118f, plus, 40f))
    }

    @Test fun touchOnHorizontalArmPicksHorizontal() {
        assertEquals(0, StickHit.pick(84f, 100f, plus, 40f))
        assertEquals(0, StickHit.pick(118f, 101f, plus, 40f))
    }

    @Test fun exactCentreTieGoesToTheStickDrawnOnTop() {
        assertEquals(1, StickHit.pick(100f, 100f, plus, 40f))
    }

    @Test fun diagonalAndNearbySticksAreIndependent() {
        val d1 = HitSeg(0f, 0f, 40f, 40f)
        val d2 = HitSeg(40f, 0f, 0f, 40f)
        assertEquals(0, StickHit.pick(5f, 5f, listOf(d1, d2), 10f))
        assertEquals(1, StickHit.pick(35f, 5f, listOf(d1, d2), 10f))
    }

    @Test fun nothingWithinRadiusPicksNothing() {
        assertNull(StickHit.pick(300f, 300f, plus, 40f))
        assertNull(StickHit.pick(0f, 0f, emptyList(), 40f))
    }

    @Test fun distanceIsToTheBodyNotTheCentre() {
        assertEquals(0f, StickHit.distance(80f, 100f, h), 1e-4f)
        assertTrue(StickHit.distance(100f, 85f, h) > StickHit.distance(100f, 85f, v))
    }

    @Test fun plusToMinusRemovesTheVerticalStickAndKeepsTheHorizontal() {
        val plusState = MatchSlots.encode(5, true, 1, 7)
        val puzzle = MatchPuzzle(0, plusState, 1)
        // lift the vertical stick (OP_V) onto a free slot: the horizontal one must stay, operator becomes "-"
        val free = (0 until MatchSlots.COUNT).first { plusState shr it and 1 == 0 }
        val g = MatchGame(puzzle).move(MatchSlots.OP_V, free)
        assertEquals(1, g.current shr MatchSlots.OP_H and 1)
        assertEquals(0, g.current shr MatchSlots.OP_V and 1)
        assertEquals(1, g.movesUsed)
        // undo and reset restore both sticks
        assertEquals(plusState, g.undo().current)
        assertEquals(plusState, g.reset().current)
    }

    @Test fun everyBoardTouchOnEitherOperatorStickIsSelectableAndMovable() {
        // moving the horizontal stick instead leaves the vertical one: that is the other, independent legal choice
        val plusState = MatchSlots.encode(5, true, 1, 7)
        val free = (0 until MatchSlots.COUNT).first { plusState shr it and 1 == 0 }
        val g = MatchGame(MatchPuzzle(0, plusState, 1)).move(MatchSlots.OP_H, free)
        assertEquals(0, g.current shr MatchSlots.OP_H and 1)
        assertEquals(1, g.current shr MatchSlots.OP_V and 1)
    }
}
