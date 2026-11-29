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
}
