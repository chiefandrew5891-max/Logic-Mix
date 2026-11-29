package com.akynex.logicmix.domain.game.nummech

import org.junit.Assert.*
import org.junit.Test

class NumMech5Test {
    @Test fun kakuroCombos() {
        assertEquals(listOf(0b101), KakuroRules.combos(2, 4)) // 1+3
        assertEquals(1, KakuroRules.combos(3, 6).size)
        assertTrue(KakuroRules.combos(2, 20).isEmpty())
    }
    @Test fun kakuroGenerator() {
        var ok = 0; val keys = HashSet<String>(); val t0 = System.currentTimeMillis()
        for (diff in 1..5) for (s in 1L..6L) {
            val t1 = System.currentTimeMillis()
            val a = KakuroGenerator.generate(diff, s)
            if (a == null) { println("kakuro null d=$diff s=$s"); continue }
            assertEquals(a, KakuroGenerator.generate(diff, s))
            val r = KakuroSolver.count(a, List(a.white.size) { 0 }, 2); assertEquals(1, r.count)
            assertTrue(KakuroRules.check(a, r.solution!!)); ok++; keys.add(a.dedupKey)
            println("kakuro d=$diff s=$s ms=${System.currentTimeMillis() - t1}")
        }
        println("kakuro ok=$ok keys=${keys.size} ms=${System.currentTimeMillis() - t0}")
        assertTrue(ok >= 20)
    }
}

class NumMech6Test {
    // S=0 E=1 N=2 D=3 M=4 O=5 R=6 Y=7
    private val sendMore = CryptDef(8, listOf(listOf(0, 1, 2, 3), listOf(4, 5, 6, 1)), listOf(4, 5, 2, 1, 7), false, 5, 0)
    @Test fun cryptClassicSendMoreMoney() {
        val (c, sol) = CryptSolver.count(sendMore)
        assertEquals(1, c)
        assertEquals(listOf(9, 5, 6, 7, 1, 0, 8, 2), (0..7).map { sol!![it]!! })
        assertEquals(9567L + 1085L, CryptRules.num(sendMore.result, sol!!))
    }
    @Test fun cryptGameRules() {
        var g = CryptGame(sendMore)
        assertNull(g.apply(CryptAction.Assign(4, 0))) // M — ведущий
        g = g.apply(CryptAction.Assign(4, 1))!!
        assertNull(g.apply(CryptAction.Assign(0, 1))) // цифра занята
        g = g.apply(CryptAction.Assign(5, 0))!!
        assertTrue(g.hint() is CryptAction.Assign)
        assertTrue(CryptGame(sendMore).apply(CryptAction.Assign(4, 5))!!.hint() is CryptAction.Unassign)
        assertEquals(g, CryptGame.restore(sendMore, g.encode()))
        assertEquals(0, g.reset().moves); assertEquals(1, g.undo().moves)
        var k = 0; var h = CryptGame(sendMore)
        while (!h.solved && k++ < 30) h = h.apply(h.hint()!!)!!
        assertTrue(h.solved)
    }
    @Test fun cryptGenerator() {
        var ok = 0; val keys = HashSet<String>(); var maxSym = 0; val t0 = System.currentTimeMillis()
        for (diff in 1..5) for (s in 1L..12L) {
            val a = CryptGenerator.generate(diff, s) ?: continue
            assertEquals(a, CryptGenerator.generate(diff, s))
            assertTrue(a.symbols <= 10); assertEquals(1, CryptSolver.count(a).first); ok++; keys.add(a.dedupKey); maxSym = maxOf(maxSym, a.symbols)
        }
        println("crypt per-diff=${(1..5).map { d -> (1L..12L).count { CryptGenerator.generate(d, it) != null } }} ok=$ok keys=${keys.size} maxSym=$maxSym ms=${System.currentTimeMillis() - t0}")
        assertTrue("ok=$ok", ok >= 50)
    }
}
