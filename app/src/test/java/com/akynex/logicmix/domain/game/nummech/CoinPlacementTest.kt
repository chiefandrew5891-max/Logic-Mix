package com.akynex.logicmix.domain.game.nummech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CoinPlacementTest {
    private fun place(g: CounterfeitGame, c: Int, pan: Int): CounterfeitGame {
        val (l, r) = coinPlacement(g.draft.first, g.draft.second, c, pan)
        return g.apply(CoinAction.Arrange(l, r)) ?: g
    }

    @Test fun eachSelectedCoinLandsOnItsPan() {
        val def = CounterfeitDef(12, CoinMode.LIGHT, 3, 4, false, 3, 1L)
        for (c in 0 until def.n) for (pan in 1..2) {
            val g = place(CounterfeitGame(def), c, pan)
            assertEquals(if (pan == 1) setOf(c) else emptySet<Int>(), g.draft.first)
            assertEquals(if (pan == 2) setOf(c) else emptySet<Int>(), g.draft.second)
        }
    }

    @Test fun sequentialCoinsOnBothPansStayDistinct() {
        var g = CounterfeitGame(CounterfeitDef(12, CoinMode.HEAVY, 3, 6, true, 3, 2L))
        for (c in listOf(5, 0, 11, 6, 2, 7)) g = place(g, c, if (c < 6) 1 else 2)
        assertEquals(setOf(5, 0, 2), g.draft.first)
        assertEquals(setOf(11, 6, 7), g.draft.second)
        g = place(g, 5, 2) // moving a coin never duplicates it
        assertEquals(setOf(0, 2), g.draft.first)
        assertEquals(setOf(5, 11, 6, 7), g.draft.second)
        g = place(g, 11, 0)
        assertEquals(setOf(5, 6, 7), g.draft.second)
        assertNotNull(g.encode())
    }
}
