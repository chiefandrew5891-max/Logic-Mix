package com.akynex.logicmix.domain.game.nummech

import org.junit.Assert.*
import org.junit.Test

class NumMechTest {
    @Test fun jugsClassic8_5_3() {
        val d = WaterJugsDef(listOf(8, 5, 3), listOf(8, 0, 0), listOf(4, 4, 0), true, null, 3, 0)
        assertEquals(7, WaterJugsSolver.solve(d)!!.size)
        var g = WaterJugsGame(d, d.start)
        for (a in WaterJugsSolver.solve(d)!!) g = g.apply(a)!!
        assertTrue(g.solved)
        assertEquals(listOf(3, 5, 0), WaterJugsRules.step(d, d.start, JugAction.Pour(0, 1)))
        assertNull(g.undo().undo().apply(JugAction.Fill(0)))
    }
    @Test fun jugsCodecUndoHint() {
        val d = WaterJugsGenerator.generate(3, 7)!!
        var g = WaterJugsGame(d, d.start).apply(WaterJugsSolver.solve(d)!!.first())!!
        assertEquals(g, WaterJugsGame.restore(d, g.encode()))
        assertEquals(0, g.undo().moves); assertEquals(0, g.reset().moves)
        assertNotNull(g.hint())
    }
    @Test fun jugsGeneratorDeterministicAndSolvable() {
        val seen = HashSet<Any>()
        for (diff in 1..5) for (s in 1L..30L) {
            val a = WaterJugsGenerator.generate(diff, s * 31 + diff) ?: continue
            assertEquals(a, WaterJugsGenerator.generate(diff, s * 31 + diff))
            assertNotNull(WaterJugsSolver.solve(a)); seen.add(a.copy(seed = 0))
        }
        assertTrue("unique=${seen.size}", seen.size >= 100)
    }
    @Test fun bridgeClassic() {
        val d = BridgeDef(listOf(1, 2, 5, 10), 17, 3, 0)
        assertEquals(17, BridgeSolver.solve(d)!!.first)
        var g = BridgeGame(d)
        for (c in BridgeSolver.solve(d)!!.second) g = g.apply(c)!!
        assertTrue(g.solved); assertEquals(g, BridgeGame.restore(d, g.encode()))
        assertNull(BridgeGame(d).apply(Cross(7))) // три человека
        assertNull(BridgeGame(d).apply(Cross(0)))
    }
    @Test fun bridgeHintFromCurrentState() {
        val d = BridgeDef(listOf(1, 2, 5, 10), 17, 3, 0)
        val bad = BridgeGame(d).apply(Cross(0b1100))!! // 5 и 10 -> 10 мин, лимит уже недостижим
        assertNull(bad.hint())
        assertNotNull(BridgeGame(d).hint())
    }
    @Test fun bridgeGenerator() {
        var ok = 0
        for (diff in 1..5) for (s in 1L..30L) {
            val a = BridgeGenerator.generate(diff, s) ?: continue
            assertEquals(a, BridgeGenerator.generate(diff, s)); ok++
        }
        assertTrue("ok=$ok", ok >= 100)
    }
    @Test fun hourglass4_7_9() {
        val d = HourglassDef(listOf(4, 7), 9, 3, 0)
        val sol = HourglassSolver.solve(d)!!
        var g = HourglassGame(d)
        for (a in sol) g = g.apply(a)!!
        assertTrue(g.solved); assertEquals(g, HourglassGame.restore(d, g.encode()))
        assertEquals(0, g.reset().moves)
    }
    @Test fun hourglassSimultaneousEnd() {
        val d = HourglassDef(listOf(3, 3), 6, 1, 0)
        var g = HourglassGame(d).apply(HourAction.Flip(0))!!.apply(HourAction.Flip(1))!!.apply(HourAction.Advance)!!
        assertEquals(3, g.state.time); assertTrue(HourglassRules.running(g.state).isEmpty())
        assertNull(g.apply(HourAction.Advance))
    }
    @Test fun hourglassGenerator() {
        var ok = 0
        for (diff in 1..5) for (s in 1L..20L) {
            val a = HourglassGenerator.generate(diff, s) ?: continue
            assertEquals(a, HourglassGenerator.generate(diff, s)); ok++
        }
        assertTrue("ok=$ok", ok >= 60)
    }
}
