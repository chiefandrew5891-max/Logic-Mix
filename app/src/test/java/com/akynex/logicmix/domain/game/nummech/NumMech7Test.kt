package com.akynex.logicmix.domain.game.nummech

import org.junit.Assert.*
import org.junit.Test

class NumMech7Test {
    @Test fun mazeGenerator() {
        val keys = mutableSetOf<String>(); var ok = 0; val perDiff = IntArray(6); val kinds = mutableSetOf<MazeKind>()
        val t0 = System.currentTimeMillis()
        for (d in 1..5) for (s in 1L..12L) {
            val def = MazeGenerator.generate(d, s) ?: continue
            ok++; perDiff[d]++; kinds += def.kind; keys += def.dedupKey
            val r = MazeSolver.solve(def)
            assertEquals(1, r.count); assertTrue(MazeRules.checkPath(def, r.path!!))
        }
        println("maze ok=$ok perDiff=${perDiff.toList()} keys=${keys.size} kinds=$kinds ms=${System.currentTimeMillis() - t0}")
        assertTrue("ok=$ok", ok >= 48)
        assertEquals(MazeKind.values().toSet(), kinds)
        assertTrue(keys.size >= ok - 2)
    }

    @Test fun mazeGameFlow() {
        val def = (1L..20L).firstNotNullOf { MazeGenerator.generate(3, it) }
        var g = MazeGame(def)
        val sol = MazeSolver.solve(def).path!!
        assertNull(g.apply(MazeStep(def.start)))
        val bad = def.neighbors(def.start).firstOrNull { it != sol[1] && MazeRules.advance(def, MazeRules.initial(def), it) == null }
        if (bad != null) assertNull(g.apply(MazeStep(bad)))
        g = g.apply(MazeStep(sol[1]))!!
        assertEquals(g.start(), g.undo().apply(MazeStep(sol[1]))!!.start())
        assertEquals(MazeGame(def), g.apply(MazeStep(def.start)))
        assertEquals(g, MazeGame.restore(def, g.encode()))
        assertNull(MazeGame.restore(def, "999"))
        var n = 0
        g = g.reset()
        while (!g.solved && n++ < 200) { g = g.apply(g.hint()!!)!! }
        assertTrue(g.solved); assertEquals(sol, g.path); assertNull(g.hint())
        assertTrue(g.reset().path.size == 1)
    }

    @Test fun mazeHintBacktrack() {
        val def = (1L..30L).firstNotNullOf { MazeGenerator.generate(2, it) }
        val sol = MazeSolver.solve(def).path!!
        val wrong = def.neighbors(def.start).filter { it != sol[1] }
            .firstOrNull { MazeRules.advance(def, MazeRules.initial(def), it) != null } ?: return
        val g = MazeGame(def).apply(MazeStep(wrong))!!
        val h = g.hint()
        if (MazeSolver.solve(def, g.path, 1).count == 0) assertEquals(def.start, h!!.cell)
    }
}

private fun MazeGame.start() = path.first()
