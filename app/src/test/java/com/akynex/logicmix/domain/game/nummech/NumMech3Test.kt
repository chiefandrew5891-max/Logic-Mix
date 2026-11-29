package com.akynex.logicmix.domain.game.nummech

import org.junit.Assert.*
import org.junit.Test

class NumMech3Test {
    private fun small() = HashiDef(3, 3, listOf(Island(0, 0, 2), Island(2, 0, 3), Island(2, 2, 1)), 1, 0)
    @Test fun hashiSmallSolveAndRules() {
        val d = small(); val t = HashiTopology(d)
        val r = HashiSolver.solve(d, t)
        assertEquals(1, r.count); assertEquals(listOf(2, 1), r.solution)
        var g = HashiGame(d)
        g = g.apply(0)!!; assertFalse(g.solved); g = g.apply(0)!!.apply(1)!!
        assertTrue(g.solved); assertEquals(g, HashiGame.restore(d, g.encode()))
        assertEquals(2, g.degree(0)); assertEquals(0, g.reset().moves)
    }
    @Test fun hashiCrossingBlockedAndConnectivity() {
        // крест: два пересекающихся ребра нельзя
        val d = HashiDef(5, 5, listOf(Island(0, 2, 1), Island(4, 2, 1), Island(2, 0, 1), Island(2, 4, 1)), 1, 0)
        val t = HashiTopology(d); var g = HashiGame(d).apply(0)!!
        assertNull(g.apply(1))
        // две отдельные пары: степени верны, но граф несвязен
        assertFalse(HashiValidator.check(HashiDef(5, 1, listOf(Island(0, 0, 1), Island(2, 0, 1), Island(3, 0, 1), Island(4, 0, 1)), 1, 0).let { it }, HashiTopology(HashiDef(5, 1, listOf(Island(0, 0, 1), Island(2, 0, 1), Island(3, 0, 1), Island(4, 0, 1)), 1, 0)), listOf(1, 0, 0)))
    }
    @Test fun hashiHintTowardsSolution() {
        val d = small(); var g = HashiGame(d)
        var guard = 0
        while (!g.solved && guard++ < 20) g = g.apply(g.hint()!!)!!
        assertTrue(g.solved)
    }
    @Test fun hashiGenerator() {
        var ok = 0; val keys = HashSet<String>()
        val t0 = System.currentTimeMillis()
        for (diff in 1..5) for (s in 1L..6L) {
            val a = HashiGenerator.generate(diff, s) ?: continue
            assertEquals(a, HashiGenerator.generate(diff, s))
            val t = HashiTopology(a)
            assertEquals(1, HashiSolver.solve(a, t).count)
            assertTrue(a.islands.all { it.n in 1..8 }); ok++; keys.add(a.dedupKey)
        }
        println("hashi ok=$ok keys=${keys.size} ms=${System.currentTimeMillis() - t0}")
        assertTrue("ok=$ok", ok >= 25)
    }
}

class NumMech4Test {
    @Test fun magicBases() {
        val r = kotlin.random.Random(1)
        for (n in 3..5) { val b = MagicRules.base(n, r); assertTrue("n=$n", MagicRules.isMagic(n, b)); repeat(20) { assertTrue(MagicRules.isMagic(n, MagicRules.transform(n, b, r))) } }
        assertEquals(15, MagicDef(3, List(9) { 0 }, true, 1, 0).magic)
        assertEquals(listOf(8, 1, 6, 3, 5, 7, 4, 9, 2).sorted(), (1..9).toList())
    }
    @Test fun magicRulesAndFreeSolutions() {
        val sq = listOf(8, 1, 6, 3, 5, 7, 4, 9, 2)
        assertTrue(MagicRules.isMagic(3, sq))
        assertEquals(8, MagicSolver.count(3, List(9) { 0 }, 100).first) // все 8 квадратов 3×3
        val d = MagicDef(3, sq.mapIndexed { i, v -> if (i in listOf(0, 4, 8)) v else 0 }, true, 1, 0)
        var g = MagicGame(d)
        assertNull(g.apply(MagicAction.Place(0, 3))); assertNull(g.apply(MagicAction.Clear(0)))
        g = g.apply(MagicAction.Place(1, 3))!!
        assertNull(g.apply(MagicAction.Place(2, 3))) // плитка уже на поле
        g = g.apply(MagicAction.Place(1, 1))!! // замена
        assertTrue(3 in g.tiles())
        assertEquals(g, MagicGame.restore(d, g.encode()))
    }
    @Test fun magicHintsAndSolve() {
        val sq = listOf(8, 1, 6, 3, 5, 7, 4, 9, 2)
        val d = MagicDef(3, sq.mapIndexed { i, v -> if (i in listOf(0, 4, 8)) v else 0 }, true, 1, 0)
        var g = MagicGame(d); var k = 0
        while (!g.solved && k++ < 20) g = g.apply(g.hint()!!)!!
        assertTrue(g.solved)
        val bad = MagicGame(d).apply(MagicAction.Place(1, 9))!!
        assertTrue(bad.hint() is MagicAction.Clear)
    }
    @Test fun magicGenerator() {
        var ok = 0; val keys = HashSet<String>(); val sizes = HashSet<Int>()
        val t0 = System.currentTimeMillis()
        for (diff in 1..5) for (s in 1L..15L) {
            val a = MagicGenerator.generate(diff, s) ?: continue
            assertEquals(a, MagicGenerator.generate(diff, s))
            assertEquals(1, MagicSolver.count(a.n, a.givens, 2).first); ok++; keys.add(a.dedupKey); sizes.add(a.n)
        }
        println("magic ok=$ok keys=${keys.size} ms=${System.currentTimeMillis() - t0}")
        assertTrue("ok=$ok", ok >= 70); assertEquals(setOf(3, 4, 5), sizes)
    }
    @Test fun pyramidRulesAndGame() {
        val d = PyramidDef(3, listOf(11, 5, 6, 2, 3, 3), setOf(0, 3), 9, false, 1, 0)
        assertEquals(1, PyramidSolver.count(d, PyramidSolver.known(d)).first)
        var g = PyramidGame(d)
        assertNull(g.apply(PyramidAction.Put(1, 5)))
        g = g.apply(PyramidAction.Put(0, 11))!!.apply(PyramidAction.Put(3, 2))!!
        assertTrue(g.solved); assertEquals(g, PyramidGame.restore(d, g.encode()))
        assertEquals(setOf(0, 1, 4, 5), PyramidGame(d).related(2))
    }
    @Test fun pyramidTilesDuplicatesById() {
        val d = PyramidDef(3, listOf(12, 6, 6, 3, 3, 3), setOf(3, 4), 9, true, 2, 0)
        assertEquals(listOf(3, 3), d.tiles)
        var g = PyramidGame(d).apply(PyramidAction.Put(3, 3, 0))!!
        assertNull(g.apply(PyramidAction.Put(4, 3, 0))) // та же плитка
        g = g.apply(PyramidAction.Put(4, 3, 1))!!
        assertTrue(g.solved); assertEquals(g, PyramidGame.restore(d, g.encode()))
    }
    @Test fun pyramidGenerator() {
        var ok = 0; val keys = HashSet<String>(); val t0 = System.currentTimeMillis()
        for (diff in 1..5) for (s in 1L..25L) {
            val a = PyramidGenerator.generate(diff, s) ?: continue
            assertEquals(a, PyramidGenerator.generate(diff, s))
            assertEquals(1, PyramidSolver.count(a, PyramidSolver.known(a), 2).first)
            var g = PyramidGame(a); var k = 0
            while (!g.solved && k++ < 30) g = g.apply(g.hint()!!)!!
            assertTrue(g.solved); ok++; keys.add(a.dedupKey)
        }
        println("pyramid ok=$ok keys=${keys.size} ms=${System.currentTimeMillis() - t0}")
        assertTrue("ok=$ok", ok >= 110)
    }
}
