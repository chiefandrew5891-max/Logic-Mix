package com.akynex.logicmix.domain.mechanical.liquidmaze

import com.akynex.logicmix.domain.mechanical.MechanicalRegistry
import com.akynex.logicmix.domain.mechanical.hydraulic.Rat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidMazeTest {
    private fun r(n: Int, d: Int = 1) = Rat.of(n, d)

    private fun chain(outlet: LmOutlet, supply: Int): LmSolution {
        val v = listOf(LmVessel(4, 0, 2, outlet, 2, if (outlet == LmOutlet.OPEN) 1 else -1), LmVessel(3, 0, 0))
        return LiquidMazeSolver.solve(v, listOf(LmFeed(0, 1)), supply)
    }

    @Test fun overflowFillsTheLowerVesselFirst() {
        val s = chain(LmOutlet.OPEN, 20)
        assertEquals(listOf(1), s.answer)
        assertEquals(r(5), s.endTime)
    }

    @Test fun plugKeepsLiquidInTheVessel() {
        val s = chain(LmOutlet.PLUG, 20)
        assertEquals(listOf(0), s.answer)
        assertEquals(r(4), s.endTime)
    }

    @Test fun supplyThatRunsOutGivesNoVessel() {
        assertTrue(chain(LmOutlet.OPEN, 4).none)
    }

    @Test fun equalVesselsTie() {
        val v = listOf(LmVessel(3, 0, 0), LmVessel(3, 0, 0))
        assertEquals(listOf(0, 1), LiquidMazeSolver.solve(v, listOf(LmFeed(0, 1), LmFeed(1, 1)), 20).answer)
    }

    @Test fun drainLosesLiquidButConservesVolume() {
        val v = listOf(LmVessel(4, 0, 1, LmOutlet.DRAIN, 2), LmVessel(5, 0, 0))
        val s = LiquidMazeSolver.solve(v, listOf(LmFeed(0, 1), LmFeed(1, 1)), 20)
        assertEquals(listOf(1), s.answer)
        val last = s.segments.last()
        val total = last.volEnd.fold(Rat.ZERO) { a, b -> a + b } + s.drained + last.supplyEnd
        assertEquals(r(20), total)
        assertTrue(s.drained.compareTo(Rat.ZERO) > 0)
    }

    @Test fun physicsRejectsUpwardOverflow() {
        val v = listOf(LmVessel(4, 0, 0, LmOutlet.OPEN, 2, 1), LmVessel(3, 0, 0))
        val task = LmTask(com.akynex.logicmix.domain.mechanical.MechanicalTaskRef(LiquidMazeMechanism.ID, "x", 1, 1, 1), v, listOf(LmFeed(0, 1)), 10, listOf(0, 1), listOf(listOf(0), listOf(1), emptyList()))
        assertTrue(LiquidMazeVerifier.problems(task).any { it.contains("rise") })
    }

    @Test fun generatorIsDeterministicAndValidOnManySeeds() {
        for (d in 1..5) {
            var none = 0
            for (seed in 1L..100L) {
                val t = LiquidMazeGenerator.generate(d, seed)
                assertEquals(t, LiquidMazeGenerator.generate(d, seed))
                assertEquals("D$d seed $seed", emptyList<String>(), LiquidMazeVerifier.problems(t))
                assertTrue("D$d seed $seed", LiquidMazeVerifier.fitsDifficulty(t, d))
                assertTrue(LiquidMazeVerifier.hasSolution(t))
                if (LiquidMazeSolver.solve(t).none) none++
            }
            assertTrue("D$d has both kinds of answers ($none none)", none in 1..99)
        }
    }

    @Test fun catalogHasTwentyFiveDistinctTasks() {
        val all = LiquidMazeCatalog.all()
        assertEquals(25, all.size)
        assertEquals(25, all.map { LiquidMazeVerifier.fingerprint(it) }.toSet().size)
        all.forEach { assertTrue(LiquidMazeVerifier.problems(it).isEmpty()) }
    }

    @Test fun liquidLevelsStayWithinVessels() {
        for (t in LiquidMazeCatalog.all()) {
            val s = LiquidMazeSolver.solve(t)
            s.segments.forEach { seg ->
                seg.volEnd.forEachIndexed { i, v ->
                    assertTrue(v.compareTo(r(t.vessels[i].capacity)) <= 0)
                    if (t.vessels[i].overflows) assertTrue(v.compareTo(r(t.vessels[i].threshold)) <= 0 || v.compareTo(r(t.vessels[i].initial)) <= 0)
                }
            }
        }
    }

    @Test fun gameRulesTwoAttemptsThreeHints() {
        val t = LiquidMazeCatalog.task(1, 0)
        val right = LiquidMazeRules.correctOption(t)
        val wrong = (0 until t.optionCount).filter { it != right }
        val g = LiquidMazeGame(t)
        assertTrue(g.choose(wrong[0]))
        assertEquals(LmVerdict.WRONG, g.check())
        assertEquals(LmVerdict.UNCHANGED, g.check())
        assertEquals(1, g.attemptsLeft)
        var hints = 0
        while (g.hint() != null) hints++
        assertEquals(3, hints)
        val restored = LiquidMazeGame.restore(t, g.save())
        assertNotNull(restored)
        assertEquals(g.attemptsUsed, restored!!.attemptsUsed)
        assertEquals(g.state, restored.state)
        val h = LiquidMazeGame(t)
        h.choose(right)
        assertEquals(LmVerdict.SOLVED, h.check())
        assertFalse(h.choose(wrong[0]))
    }

    @Test fun registered() {
        assertNotNull(MechanicalRegistry.modules[LiquidMazeMechanism.ID])
    }
}
