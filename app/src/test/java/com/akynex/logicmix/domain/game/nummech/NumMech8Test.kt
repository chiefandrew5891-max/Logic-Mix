package com.akynex.logicmix.domain.game.nummech

import org.junit.Assert.*
import org.junit.Test

class NumMech8Test {
    private fun defs(m: NumMechanic) = NumMechCatalog.entries.filter { it.mechanic == m }.map { NumMechCatalog.define(it)!! }

    @Test fun jugsHintsWinEveryCatalogEntry() {
        for (d in defs(NumMechanic.WATER_JUGS).map { it as WaterJugsDef }) {
            var g = WaterJugsGame(d, d.start); var n = 0
            while (!g.solved && n++ < 200) g = g.apply(g.hint()!!)!!
            assertTrue(d.toString(), g.solved)
            assertEquals(g.moves, g.encode().split("|").size - 1)
            assertEquals(g, WaterJugsGame.restore(d, g.encode()))
            assertEquals(0, g.reset().moves)
            assertNull(WaterJugsGame.restore(d, "x|y"))
        }
    }

    @Test fun bridgeHintsWinWithinLimit() {
        for (d in defs(NumMechanic.BRIDGE_TORCH).map { it as BridgeDef }) {
            var g = BridgeGame(d); var n = 0
            while (!g.solved && n++ < 50) g = g.apply(g.hint()!!)!!
            assertTrue(g.solved)
            assertEquals(g, BridgeGame.restore(d, g.encode()))
            val u = g.undo(); assertEquals(g.moves - 1, u.moves); assertFalse(u.solved)
            assertNull(BridgeGame(d).apply(Cross(0)))
            assertNull(BridgeGame.restore(d, "99999"))
        }
    }

    @Test fun hourglassHintsWin() {
        for (d in defs(NumMechanic.HOURGLASSES).map { it as HourglassDef }) {
            var g = HourglassGame(d); var n = 0
            while (!g.solved && n++ < 100) g = g.apply(g.hint()!!)!!
            assertTrue(g.solved)
            assertEquals(g, HourglassGame.restore(d, g.encode()))
            assertEquals(g.moves - 1, g.undo().moves)
            assertNull(HourglassGame.restore(d, "Z"))
        }
    }

    /** Regression 3C.7: the first tap on a glass changed only an invisible flag, so nothing moved on screen. */
    @Test fun hourglassesStartWithSandBelowAndFirstFlipPutsItAbove() {
        for (d in defs(NumMechanic.HOURGLASSES).map { it as HourglassDef }) {
            val g0 = HourglassGame(d)
            for (i in d.caps.indices) assertEquals(0, HourglassRules.sandUp(g0.state, i))
            assertTrue(HourglassRules.running(g0.state).isEmpty())
            assertNull(g0.apply(HourAction.Advance))
            for (i in d.caps.indices) {
                val g1 = g0.apply(HourAction.Flip(i))!!
                assertNotEquals(g0.state, g1.state)
                assertEquals(1, g1.moves)
                assertEquals(0, g1.state.time)
                assertEquals(d.caps[i], HourglassRules.sandUp(g1.state, i))
                for (j in d.caps.indices) if (j != i) assertEquals(0, HourglassRules.sandUp(g1.state, j))
                assertNotNull(g1.apply(HourAction.Advance))
                assertEquals(g0.state, g1.undo().state)
            }
        }
    }

    @Test fun hourglassesPartialFlipKeepsSandAndAllTasksSolve() {
        for (d in defs(NumMechanic.HOURGLASSES).map { it as HourglassDef }) {
            var g = HourglassGame(d).apply(HourAction.Flip(0))!!.apply(HourAction.Advance)!!
            val before = HourglassRules.sandUp(g.state, 0)
            val g2 = g.apply(HourAction.Flip(0))!!
            assertEquals(d.caps[0] - before, HourglassRules.sandUp(g2.state, 0))
            g = HourglassGame(d); var n = 0
            while (!g.solved && n++ < 100) g = g.apply(g.hint()!!)!!
            assertTrue(g.solved)
            assertEquals(g, HourglassGame.restore(d, g.encode()))
            assertEquals(0, HourglassRules.sandUp(g.reset().state, 0))
        }
    }
}
