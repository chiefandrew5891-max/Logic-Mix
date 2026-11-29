package com.akynex.logicmix.domain.game.nummech

import org.junit.Assert.*
import org.junit.Test

class NumMech2Test {
    @Test fun scalesBasics() {
        val d = BalanceScalesDef(ScaleKind.EQUALIZE, 7, listOf(1, 2, 4, 8), null, emptyList(), 1, 0)
        var g = BalanceScalesGame(d)
        assertEquals(-1, g.tilt)
        for (w in listOf(0, 1, 2)) g = g.apply(ScaleAction.Place(w, 2))!!
        assertTrue(g.solved); assertEquals(g, BalanceScalesGame.restore(d, g.encode()))
        assertEquals(0, g.reset().moves); assertFalse(g.undo().solved)
        assertEquals(1, ScaleSolver.minWeights(d.copy(itemMass = 8)))
    }
    @Test fun scalesSubsetNoLeftPan() {
        val d = BalanceScalesDef(ScaleKind.SUBSET, 5, listOf(1, 4, 3), null, emptyList(), 1, 0)
        assertNull(BalanceScalesGame(d).apply(ScaleAction.Place(0, 1)))
        assertNotNull(BalanceScalesGame(d).hint())
    }
    @Test fun scalesHintFromState() {
        val d = BalanceScalesDef(ScaleKind.SUBSET, 5, listOf(1, 4, 3, 9), null, emptyList(), 1, 0)
        val bad = BalanceScalesGame(d).apply(ScaleAction.Place(3, 2))!! // 9 > 5, решение невозможно
        assertNull(bad.hint())
        assertNotNull(bad.undo().hint())
    }
    @Test fun scalesGenerator() {
        val keys = HashSet<String>(); val kinds = HashSet<ScaleKind>()
        for (diff in 1..5) for (s in 1L..40L) {
            val a = BalanceScalesGenerator.generate(diff, s) ?: continue
            assertEquals(a, BalanceScalesGenerator.generate(diff, s))
            assertNotNull(ScaleSolver.solve(a, List(a.weights.size) { 0 }))
            if (a.kind == ScaleKind.HIDDEN) assertEquals(setOf(a.itemMass), ScaleRules.hiddenCandidates(a.clues, 6 + 2 * diff))
            keys.add(a.dedupKey); kinds.add(a.kind)
        }
        assertEquals(ScaleKind.values().toSet(), kinds); assertTrue("keys=${keys.size}", keys.size >= 150)
    }
    @Test fun coinPlannerClassics() {
        assertEquals(2, CoinPlanner(8).minWeighings(CoinMode.LIGHT)) // 3+3+2
        assertEquals(3, CoinPlanner(27).minWeighings(CoinMode.HEAVY))
        assertEquals(3, CoinPlanner(12).minWeighings(CoinMode.UNKNOWN))
        assertNotEquals(3, CoinPlanner(13).minWeighings(CoinMode.UNKNOWN))
    }
    @Test fun coinFullPlayThroughAllHidden() {
        for (n in listOf(3, 8, 12)) for (mode in CoinMode.values()) {
            val k = CoinPlanner(n).minWeighings(mode) ?: continue
            for (c in 0 until n) for (heavy in listOf(false, true)) {
                if (mode == CoinMode.LIGHT && heavy || mode == CoinMode.HEAVY && !heavy) continue
                val d = CounterfeitDef(n, mode, k, c, heavy, 1, 0)
                var g = CounterfeitGame(d)
                while (g.hyps.size > 1) g = g.apply(g.hint()!!)!!
                g = g.apply(g.hint()!!)!!
                assertTrue(g.solved); assertTrue(g.moves <= k)
                assertEquals(g, CounterfeitGame.restore(d, g.encode()))
            }
        }
    }
    @Test fun coinRules() {
        val d = CounterfeitDef(4, CoinMode.LIGHT, 2, 2, false, 1, 0)
        var g = CounterfeitGame(d)
        assertNull(g.apply(CoinAction.Weigh(setOf(0), setOf(0))))
        assertNull(g.apply(CoinAction.Weigh(setOf(0, 1), setOf(2))))
        assertNull(g.apply(CoinAction.Accuse(2, null))) // угадывание без подтверждения не принимается
        g = g.apply(CoinAction.Weigh(setOf(0), setOf(2)))!!
        assertEquals(1, g.weighings.last().third) // левая тяжелее: 2 легче
        assertEquals(setOf(4), g.hyps)
        assertEquals(1, g.undo().moves) // взвешивание не откатывается
        val m = g.apply(CoinAction.Mark(1))!!; assertEquals(setOf(1), m.excluded); assertEquals(emptySet<Int>(), m.undo().excluded)
        assertNull(g.apply(CoinAction.Accuse(1, null)))
        assertTrue(g.apply(CoinAction.Accuse(2, null))!!.solved)
    }
    @Test fun coinDraftArrangementIsSavedAndNotAMove() {
        val d = CounterfeitDef(6, CoinMode.LIGHT, 2, 4, false, 1, 0)
        var g = CounterfeitGame(d)
        assertNull(g.apply(CoinAction.Arrange(setOf(0, 1), setOf(1))))
        g = g.apply(CoinAction.Arrange(setOf(0, 1), setOf(2)))!!
        assertEquals(0, g.moves); assertFalse(g.undo() != g)
        val r = CounterfeitGame.restore(d, g.encode())!!
        assertEquals(setOf(0, 1) to setOf(2), r.draft)
        g = g.apply(CoinAction.Arrange(setOf(0), setOf(2)))!!.apply(CoinAction.Weigh(setOf(0), setOf(2)))!!
        val w = CounterfeitGame.restore(d, g.encode())!!
        assertEquals(1, w.moves); assertEquals(g.draft, w.draft)
        assertEquals(CounterfeitGame(d), g.reset()) // reset clears the placement but never returns a weighing through undo
        assertEquals(1, g.undo().moves)
    }
    @Test fun coinFailedAndHintNull() {
        val d = CounterfeitDef(9, CoinMode.LIGHT, 2, 4, false, 1, 0)
        val g = CounterfeitGame(d).apply(CoinAction.Weigh(setOf(0), setOf(1)))!!.apply(CoinAction.Weigh(setOf(2), setOf(3)))!!
        assertTrue(g.failed); assertNull(g.hint())
    }
    @Test fun coinGenerator() {
        val keys = HashSet<String>()
        for (diff in 1..5) for (s in 1L..40L) {
            val a = CounterfeitGenerator.generate(diff, s) ?: continue
            assertEquals(a, CounterfeitGenerator.generate(diff, s)); keys.add(a.dedupKey)
        }
        assertTrue("keys=${keys.size}", keys.size >= 25)
    }
}
