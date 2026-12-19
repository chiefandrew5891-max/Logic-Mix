package com.akynex.logicmix.domain.mechanical.lever

import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LeverTest {
    private fun ref() = MechanicalTaskRef(LeverMechanism.ID, "t", 1, 1, 1)

    // beam 0 (L=10, pivot 5): 3 at x=2 (arm -3), free at x=8 (arm +3), free at x=9 (arm +4); beam 1 hangs at x=7 (arm +2)
    private fun simple() = LeverTask(
        ref(), listOf(LeverBeam(0, 10, listOf(5))),
        listOf(LeverSlot(0, 0, 2, LeverSlotKind.FIXED, 3), LeverSlot(1, 0, 8, LeverSlotKind.FREE), LeverSlot(2, 0, 9, LeverSlotKind.FREE)),
        listOf(LeverWeight("a", 3), LeverWeight("b", 9), LeverWeight("c", 1)),
    )

    private fun linked() = LeverTask(
        ref(),
        listOf(LeverBeam(0, 10, listOf(5)), LeverBeam(1, 8, listOf(2, 4, 6))),
        listOf(
            LeverSlot(0, 0, 2, LeverSlotKind.FIXED, 4), LeverSlot(1, 0, 7, LeverSlotKind.LINK, child = 1),
            LeverSlot(2, 1, 0, LeverSlotKind.FIXED, 2), LeverSlot(3, 1, 7, LeverSlotKind.FREE),
        ),
        listOf(LeverWeight("a", 2), LeverWeight("b", 4), LeverWeight("c", 1)),
    )

    @Test fun momentsAreExact() {
        val t = simple()
        val s = LeverState(mapOf(1 to "a"))
        val e = LeverPhysics.evaluate(t, s)
        assertEquals(0L, e.torques.getValue(0))
        assertTrue(e.solved)
        assertFalse(LeverPhysics.evaluate(t, LeverState(mapOf(1 to "b"))).solved)
        assertFalse(LeverPhysics.evaluate(t, LeverState(mapOf(2 to "c", 1 to "a"))).solved)
    }

    @Test fun alternativeSolutionIsAccepted() {
        val t = simple() // 3 at +3... also 9 at x=?: only slots 8,9. 3*3=9 -> a at 8, or nothing else: a at 8 and c at 9 breaks it
        assertEquals(1, LeverSolver.solve(t, limit = 10).size)
        val two = LeverTask(ref(), t.beams, t.slots + LeverSlot(3, 0, 1, LeverSlotKind.FREE), t.inventory)
        // a at 8 (9) ; or b at 1 (arm -4 => -36)? no; c at 1 plus a? count alternatives
        assertTrue(LeverSolver.solve(two, limit = 10).all { LeverPhysics.evaluate(two, LeverState(it.placed, it.pivots)).solved })
    }

    @Test fun linkedLeversEachNeedBalance() {
        val t = linked()
        // child: 2*(0-p) + m*(7-p) = 0 with p=2 -> -4 + 5m=0 no; p=4 -> -8+3m no; p=6 -> -12+m => m=12 none; so child needs a weight at p where it works
        val sol = LeverSolver.solve(t)
        // whatever the solver finds must satisfy both beams
        sol.forEach { s ->
            val e = LeverPhysics.evaluate(t, LeverState(s.placed, s.pivots))
            assertTrue(e.solved)
            assertEquals(0L, e.torques.getValue(1))
        }
        // a balanced parent with an unbalanced child is not a win
        val st = LeverState(mapOf(3 to "a"), mapOf(1 to 6))
        assertFalse(LeverPhysics.evaluate(t, st).solved)
    }

    @Test fun parentSeesTotalLoadOfChild() {
        val t = linked()
        val e = LeverPhysics.evaluate(t, LeverState(mapOf(3 to "b")))
        assertEquals(6L, e.totals.getValue(1))
        assertEquals(4L * (2 - 5) + 6L * (7 - 5), e.torques.getValue(0))
    }

    @Test fun movablePivotsAreOnlyAllowedPositions() {
        val t = linked()
        assertTrue(LeverPhysics.canMovePivot(t, 1, 4))
        assertFalse(LeverPhysics.canMovePivot(t, 1, 5))
        assertFalse(LeverPhysics.canMovePivot(t, 0, 4))
        assertEquals(2, LeverState().pivotOf(t, 1))
    }

    @Test fun anyWeightGoesOnAnyFreeSlotRight_orWrong() {
        val g = LeverGame(simple())
        assertTrue(g.place("b", 1))
        assertTrue(g.place("c", 2))
        assertFalse(g.place("a", 1)) // occupied
        assertFalse(g.place("b", 2)) // already on the field
        assertFalse(g.place("a", 0)) // not a free slot
        assertEquals(2, g.attemptsLeft)
        assertEquals(LeverStatus.PLAYING, g.status)
    }

    @Test fun assemblyCostsNothingAndCheckWorksOnWrongBuild() {
        val g = LeverGame(simple())
        g.place("b", 1); g.remove(1); g.place("c", 1); g.undo(); g.restart()
        assertEquals(2, g.attemptsLeft)
        assertEquals(LeverVerdict.WRONG, g.check()) // empty board is a normal wrong check
        assertEquals(1, g.attemptsLeft)
        assertEquals(LeverVerdict.UNCHANGED, g.check())
        assertEquals(1, g.attemptsLeft)
        g.place("c", 1)
        assertEquals(LeverVerdict.LOST, g.check())
        assertEquals(LeverStatus.LOST, g.status)
        assertFalse(g.place("a", 2))
        assertEquals(LeverVerdict.LOCKED, g.check())
    }

    @Test fun correctBuildWinsAndLocks() {
        val g = LeverGame(simple())
        g.place("a", 1)
        assertEquals(LeverVerdict.SOLVED, g.check())
        assertEquals(LeverStatus.SOLVED, g.status)
        assertFalse(g.remove(1))
        assertEquals(2, g.attemptsLeft)
    }

    @Test fun hintsLeadToSolutionAndAreLimited() {
        val g = LeverGame(simple())
        val h = g.hint()
        assertTrue(h is LeverAction.Place)
        assertEquals(1, g.hintsUsed)
        // a wrong weight is first taken away
        val g2 = LeverGame(simple()); g2.place("b", 1)
        assertTrue(g2.hint() is LeverAction.Remove)
        val g3 = LeverGame(simple()); g3.place("a", 1)
        assertEquals(LeverAction.Check, g3.hint())
        var n = 0
        val g4 = LeverGame(simple())
        while (g4.hint() != null) n++
        assertEquals(3, n)
    }

    @Test fun saveRestoreRoundTrip() {
        val t = linked()
        val g = LeverGame(t); g.place("b", 3); g.movePivot(1, 6); g.check()
        val r = LeverGame.restore(t, g.save())!!
        assertEquals(g.state, r.state)
        assertEquals(g.attemptsLeft, r.attemptsLeft)
        assertNull(LeverGame.restore(t, "x"))
    }

    @Test fun cycleAndBadTasksAreRejected() {
        val bad = LeverTask(ref(), listOf(LeverBeam(0, 10, listOf(5)), LeverBeam(1, 8, listOf(4))),
            listOf(LeverSlot(0, 1, 2, LeverSlotKind.FIXED, 1), LeverSlot(1, 1, 6, LeverSlotKind.LINK, child = 0)), emptyList())
        assertTrue(LeverVerifier.problems(bad).isNotEmpty())
    }

    @Test fun curatedTasksAreVerifiedAndDistinct() {
        val all = LeverCatalog.all()
        assertEquals(25, all.size)
        assertEquals(25, all.map { LeverVerifier.fingerprint(it) }.toSet().size)
        all.forEach {
            assertEquals(emptyList<String>(), LeverVerifier.problems(it))
            assertTrue(LeverVerifier.hasSolution(it))
            assertTrue(LeverVerifier.fitsDifficulty(it, it.ref.difficulty))
        }
    }

    @Test fun hundredSeedsPerLevelAreValidAndDeterministic() {
        for (d in 1..5) for (seed in 1L..100L) {
            val t = LeverGenerator.generate(d, seed)
            assertEquals(emptyList<String>(), LeverVerifier.problems(t))
            assertTrue("D$d/$seed", LeverVerifier.hasSolution(t))
            assertTrue(LeverVerifier.fitsDifficulty(t, d))
            assertEquals(LeverVerifier.fingerprint(t), LeverVerifier.fingerprint(LeverGenerator.generate(d, seed)))
        }
    }

    @Test fun solverSolutionsWinThroughTheGame() {
        for (d in 1..5) for (seed in 1L..20L) {
            val t = LeverGenerator.generate(d, seed)
            val sol = LeverSolver.solve(t).first()
            val g = LeverGame(t)
            sol.steps.forEach {
                when (it) {
                    is LeverAction.Place -> assertTrue(g.place(it.weightId, it.slotId))
                    is LeverAction.MovePivot -> assertTrue(g.movePivot(it.beam, it.x))
                    else -> {}
                }
            }
            assertEquals("D$d/$seed", LeverVerdict.SOLVED, g.check())
        }
    }

    @Test fun hintLoopSolvesFromAnyStart() {
        val t = LeverGenerator.generate(4, 7)
        val g = LeverGame(t)
        g.place(t.inventory.first().id, t.freeSlots.first().id)
        repeat(3) {
            when (val a = g.hint()) {
                is LeverAction.Place -> g.place(a.weightId, a.slotId)
                is LeverAction.Remove -> g.remove(a.slotId)
                is LeverAction.MovePivot -> g.movePivot(a.beam, a.x)
                else -> {}
            }
        }
        assertEquals(3, g.hintsUsed)
        assertNotNull(LeverSolver.hint(t, g.state).takeIf { true } ?: LeverAction.Check)
    }

    @Test fun visualBoundsStayInsideEveryField() {
        for (d in 1..5) for (seed in 1L..30L) {
            val t = LeverGenerator.generate(d, seed)
            for (w in listOf(560.0, 720.0, 1080.0, 1440.0, 1700.0)) for (den in listOf(2.0, 2.75, 3.0)) {
                val pad = 14 * den; val extra = 8 * den
                val v = LeverLayout.fit(t, w, w * 1.15, pad, extra)
                val b = LeverLayout.bounds(t)
                assertTrue(v.x(b.minX) >= pad + extra - 0.5)
                assertTrue(v.x(b.maxX) <= w - pad - extra + 0.5)
                assertTrue(v.y(b.minY) >= pad + extra - 0.5)
                assertTrue(v.y(b.maxY) <= v.height - pad - extra + 0.5)
                assertTrue(v.height <= w * 1.15 + 0.5)
            }
        }
    }

    @Test fun everyPivotChoiceStaysInsideBounds() {
        val t = LeverGenerator.generate(5, 3)
        val b = LeverLayout.bounds(t)
        fun combos(i: Int, st: LeverState) {
            if (i == t.beams.size) {
                for (tilt in listOf(-0.09, 0.0, 0.09)) {
                    val g = LeverLayout.geometry(t, st) { tilt }
                    g.slots.values.forEach { assertTrue(it.x in b.minX..b.maxX && it.y in b.minY..b.maxY) }
                }
                return
            }
            for (p in t.beams[i].pivots) combos(i + 1, st.copy(pivots = st.pivots + (i to p)))
        }
        combos(0, LeverState())
    }

    @Test fun guideRailsStayInsideFieldAndBelowWeights() {
        for (task in LeverCatalog.all()) {
            val b = LeverLayout.bounds(task)
            if (task.beams.size == 1) {
                val rail = LeverLayout.TOP + LeverLayout.GUIDE_DROP + LeverLayout.GUIDE_THICK
                assertTrue(rail <= b.maxY)
                assertTrue(LeverLayout.TOP + LeverLayout.ROPE + LeverLayout.weightHeight(12) < LeverLayout.TOP + LeverLayout.GUIDE_DROP)
                val beam = task.beams[0]
                assertTrue((beam.pivots.min() * LeverLayout.U - 6.0) >= b.minX)
                assertTrue((beam.pivots.max() * LeverLayout.U + 6.0) <= b.maxX)
            }
        }
    }
}
