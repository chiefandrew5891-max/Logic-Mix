package com.akynex.logicmix.domain.mechanical.light

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** ML-04.6: the SPLITTER, COLOR and COMBINED kinds of Light Path. */
class LightNetTest {
    private val extra = LightCatalog.extra()

    private fun withSources(t: LightTask, s: List<LightSource>) =
        LightTask(t.ref, t.width, t.depth, t.levels, t.pedestals, t.rocks, s[0], t.receiver, t.gems, t.canMove, s.drop(1), t.extraReceivers, t.kind)

    private fun randomState(t: LightTask, rnd: Random): LightState {
        val free = t.freeSlots.shuffled(rnd)
        val loose = t.loose.map { it.id }
        val slots = t.gems.map { it.startSlot }.toMutableList()
        loose.forEachIndexed { i, g -> if (i < free.size) slots[g] = free[i] }
        return LightState(slots, t.gems.mapIndexed { i, g -> if (g.fixed) g.startYaw else rnd.nextInt(4) })
    }

    @Test fun fifteenNewDemoTasksAreSolvableAndStartUnsolved() {
        assertEquals(15, extra.size)
        assertEquals(15, extra.map { it.ref.taskId }.toSet().size)
        for (t in extra) {
            assertTrue(t.ref.taskId, LightVerifier.problems(t).isEmpty())
            assertTrue(t.ref.taskId, LightNetGenerator.fits(t, t.ref.difficulty))
            assertFalse(t.ref.taskId, LightOptics.isCorrect(t, LightPuzzle.initialState(t)))
            val sol = LightSolver.solve(t)!!
            assertTrue(t.ref.taskId, LightOptics.isCorrect(t, sol.state))
            assertEquals(t.ref.taskId, t.kind, LightKind.values().first { it.tag == t.ref.taskId.split('-')[1] })
        }
    }

    @Test fun kindsCoverTheirLevels() {
        val by = extra.groupBy { it.kind to it.ref.difficulty }.mapValues { it.value.size }
        assertEquals(2, by[LightKind.SPLITTER to 2]); assertEquals(2, by[LightKind.SPLITTER to 3]); assertEquals(1, by[LightKind.SPLITTER to 4])
        assertEquals(2, by[LightKind.COLOR to 3]); assertEquals(2, by[LightKind.COLOR to 4]); assertEquals(1, by[LightKind.COLOR to 5])
        assertEquals(2, by[LightKind.COMBINED to 4]); assertEquals(3, by[LightKind.COMBINED to 5])
    }

    @Test fun generationIsDeterministicAndWorksAtEveryLevel() {
        for (kind in listOf(LightKind.SPLITTER, LightKind.COLOR, LightKind.COMBINED)) for (d in LightNetGenerator.minLevel(kind)..5) for (seed in 1L..4L) {
            val a = LightGenerator.generate(kind, d, seed); val b = LightGenerator.generate(kind, d, seed)
            assertEquals(LightVerifier.fingerprint(a), LightVerifier.fingerprint(b))
            assertTrue("$kind D$d $seed", LightSolver.hasSolution(a))
            assertTrue(LightVerifier.problems(a).isEmpty())
        }
    }

    @Test fun solvedSplitterTaskLightsEveryReceiverAndKeepsColour() {
        for (t in extra.filter { it.kind == LightKind.SPLITTER }) {
            val f = LightOptics.flow(t, LightSolver.solve(t)!!.state)
            assertTrue(f.solved); assertFalse(f.truncated)
            assertEquals(t.receivers.map { it.slot }.toSet(), f.lit.keys)
            assertTrue(f.lit.values.all { it == LightColor.WHITE })
        }
    }

    @Test fun additiveMixingCoversAllRgbCombinations() {
        val r = LightColor.RED; val g = LightColor.GREEN; val b = LightColor.BLUE
        assertEquals(r or g, LightColor.mix(r, g)); assertEquals(r or b, LightColor.mix(r, b)); assertEquals(g or b, LightColor.mix(g, b))
        assertEquals(LightColor.WHITE, LightColor.mix(LightColor.mix(r, g), b))
        for (x in 0..7) for (y in 0..7) assertEquals(x or y, LightColor.mix(x, y))
    }

    @Test fun mergerOutputIsTheMixOfItsSources() {
        val t = extra.first { it.kind == LightKind.COLOR && it.ref.difficulty == 3 }
        val state = LightSolver.solve(t)!!.state
        for (a in LightColor.primaries) for (b in LightColor.primaries) {
            val srcs = t.sources
            val tt = withSources(t, srcs.mapIndexed { i, s -> if (i == 0) s.copy(color = a) else if (i == 1) s.copy(color = b) else s })
            val f = LightOptics.flow(tt, state)
            assertEquals(a or b, f.lit[t.receivers[0].slot])
        }
    }

    @Test fun resultDoesNotDependOnProcessingOrder() {
        val rnd = Random(7)
        for (t in extra) {
            val tr = withSources(t, t.sources.reversed())
            val sol = LightSolver.solve(t)!!.state
            val states = listOf(sol) + List(15) { randomState(t, rnd) }
            for (s in states) {
                val a = LightOptics.flow(t, s); val b = LightOptics.flow(t, s, lifo = true); val c = LightOptics.flow(tr, s)
                assertEquals(a.lit, b.lit); assertEquals(a.lit, c.lit); assertEquals(a.solved, b.solved); assertEquals(a.solved, c.solved)
                assertEquals(a.segments.size, b.segments.size); assertEquals(a.segments.size, c.segments.size)
            }
        }
    }

    @Test fun flowTerminatesWithinBudgetOnArbitraryPlacements() {
        val rnd = Random(11)
        for (t in extra) repeat(40) {
            val f = LightOptics.flow(t, randomState(t, rnd))
            assertTrue(f.segments.size <= 4 * 600)
        }
    }

    @Test fun classicFlowAgreesWithSingleBeamTrace() {
        val rnd = Random(3)
        for (t in LightCatalog.all()) {
            val states = listOf(LightPuzzle.initialState(t), LightSolver.solve(t)!!.state) + List(10) { randomState(t, rnd) }
            for (s in states) assertEquals(LightOptics.trace(t, s).end == TraceEnd.REACHED, LightOptics.flow(t, s).solved)
        }
    }

    @Test fun theTwentyFiveClassicTasksStayClassic() {
        val all = LightCatalog.all()
        assertEquals(25, all.size)
        assertTrue(all.all { it.kind == LightKind.CLASSIC && it.sources.size == 1 && it.receivers.size == 1 && it.coloured.not() })
    }

    @Test fun gameSavesAndRestoresNewKinds() {
        for (t in extra) {
            val g = LightGame(t)
            val raw = g.save()
            val back = LightGame.restore(t, raw)!!
            assertEquals(raw, back.save())
        }
    }

    @Test fun hintsLeadEveryBranchingTaskToTheWin() {
        for (t in extra) {
            var s = LightPuzzle.initialState(t)
            var steps = 0
            while (!LightOptics.isCorrect(t, s) && steps < 60) {
                val a = LightPuzzle.hint(t, s) ?: break
                assertTrue(LightPuzzle.isLegal(t, s, a))
                s = LightPuzzle.apply(t, s, a); steps++
            }
            assertTrue("${t.ref.taskId} after $steps hints", LightOptics.isCorrect(t, s))
        }
    }
}
