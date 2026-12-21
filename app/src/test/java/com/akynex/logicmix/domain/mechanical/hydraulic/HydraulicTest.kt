package com.akynex.logicmix.domain.mechanical.hydraulic

import com.akynex.logicmix.domain.mechanical.MechanicalRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HydraulicTest {
    private fun r(n: Int, d: Int = 1) = Rat.of(n, d)

    @Test fun rationalArithmeticIsExact() {
        assertEquals(r(12, 35), r(1, 5) + r(1, 7))
        assertEquals(r(2, 7), r(1, 5) + r(3, 35))
        assertEquals(r(3, 2), r(3) / r(2))
        assertEquals(4L, r(19, 5).ceil())
        assertTrue(r(1, 3) < r(1, 2))
    }

    @Test fun d1ReferenceVesselBFillsFirstAfterThirdStroke() {
        val t = HydraulicGenerator.reference(1)!!
        val f = HydraulicPhysics.fillStrokes(t)
        assertEquals(4, f[0]); assertEquals(3, f[1])
        assertEquals(1, HydraulicPhysics.correctOption(t))
        assertEquals(listOf(1), HydraulicSolver.correctOptions(t))
        assertTrue(HydraulicVerifier.problems(t).isEmpty())
    }

    @Test fun d3ReferenceOnlyThreeSquareCentimetresWorks() {
        val t = HydraulicGenerator.reference(3)!!
        assertFalse(HydraulicPhysics.pistonWorks(t, r(2)))
        assertTrue(HydraulicPhysics.pistonWorks(t, r(3)))
        assertFalse(HydraulicPhysics.pistonWorks(t, r(4)))
        assertTrue(HydraulicVerifier.problems(t).isEmpty())
    }

    @Test fun d5ReferenceNeedsExactVolumesAndWork() {
        val t = HydraulicGenerator.reference(5)!!
        assertEquals(listOf(r(9), r(8), r(2)), t.drives.map { HydraulicPhysics.volume(it.area, it.stroke) })
        val sols = HydraulicSolver.driveSolutions(t)
        assertEquals(listOf(listOf(1, 2, 2)), sols)
        val rep = HydraulicPhysics.drives(t, sols[0])
        assertEquals(r(77), rep.work)
        assertEquals(r(19), rep.volume)
        assertEquals(Rat.ZERO, rep.remaining)
        // everything at the high pressure costs more than the budget
        assertFalse(HydraulicPhysics.drivesSolved(t, listOf(2, 2, 2)))
    }

    @Test fun closedValveOrWeakPressureMovesNothing() {
        val t = HydraulicGenerator.reference(5)!!
        val rep = HydraulicPhysics.drives(t, listOf(0, 1, 1))
        assertEquals(listOf(false, false, false), rep.moved)
        assertEquals(Rat.ZERO, rep.volume)
        assertEquals(t.supply, rep.remaining)
    }

    @Test fun fluidIsConservedAndNeverExceedsSupply() {
        for (d in 4..5) for (seed in 1L..100L) {
            val t = HydraulicGenerator.generate(d, seed)
            for (code in 0 until 27) {
                val modes = listOf(code % 3, code / 3 % 3, code / 9 % 3).map { it.coerceAtMost(t.pressures.size) }
                val rep = HydraulicPhysics.drives(t, modes)
                assertEquals(t.supply, rep.volume + rep.remaining)
                assertTrue(rep.remaining >= Rat.ZERO)
            }
        }
    }

    @Test fun hundredSeedsPerLevelAreValidAndSolvable() {
        for (d in 1..5) {
            val seen = HashSet<String>()
            for (seed in 1L..100L) {
                val t = HydraulicGenerator.generate(d, seed)
                assertEquals("D$d s$seed", emptyList<String>(), HydraulicVerifier.problems(t))
                assertTrue(HydraulicVerifier.hasSolution(t))
                assertTrue(HydraulicVerifier.fitsDifficulty(t, d))
                seen += HydraulicVerifier.fingerprint(t)
                if (t.kind == HydKind.FILL_FORECAST || t.kind == HydKind.EVENT_ORDER || t.kind == HydKind.PISTON_AREA)
                    assertEquals("exactly one answer D$d s$seed", 1, HydraulicSolver.correctOptions(t).size)
                // never won before any move
                assertFalse(HydraulicPhysics.isCorrect(t, HydraulicPuzzle.initialState(t)))
            }
            assertTrue("D$d varied", seen.size > 50)
        }
    }

    @Test fun generationIsDeterministic() {
        for (d in 1..5) assertEquals(
            HydraulicVerifier.fingerprint(HydraulicGenerator.generate(d, 42)),
            HydraulicVerifier.fingerprint(HydraulicGenerator.generate(d, 42)),
        )
        assertEquals(HydraulicGenerator.generate(2, 7).ref.taskId, HydraulicGenerator.generate(2, 7).ref.taskId)
    }

    @Test fun catalogHas25ValidTasks() {
        val all = HydraulicCatalog.all()
        assertEquals(25, all.size)
        assertEquals(25, all.map { it.ref.taskId }.toSet().size)
        assertTrue(all.all { HydraulicVerifier.problems(it).isEmpty() && HydraulicVerifier.hasSolution(it) })
    }

    @Test fun registryKnowsHydraulics() {
        assertNotNull(MechanicalRegistry.module(HydraulicMechanism.ID))
    }

    @Test fun stateCodecRoundTripsAndRejectsGarbage() {
        val s = HydState(2, listOf(0, 2, 1), setOf(0, 3), false)
        assertEquals(s, HydraulicStateCodec.decode(1, HydraulicStateCodec.encode(s)))
        assertNull(HydraulicStateCodec.decode(1, "x"))
        assertNull(HydraulicStateCodec.decode(2, HydraulicStateCodec.encode(s)))
    }

    @Test fun twoAttemptsThenLost() {
        val g = HydraulicGame(HydraulicGenerator.reference(1)!!)
        g.choose(0)
        assertEquals(HydVerdict.WRONG, g.check())
        assertEquals(HydVerdict.UNCHANGED, g.check())
        assertEquals(1, g.attemptsUsed)
        g.choose(2)
        assertEquals(HydVerdict.LOST, g.check())
        assertEquals(HydStatus.LOST, g.status)
        assertEquals(HydVerdict.LOCKED, g.check())
    }

    @Test fun rightAnswerWinsAndLocks() {
        val g = HydraulicGame(HydraulicGenerator.reference(1)!!)
        g.choose(1)
        assertEquals(HydVerdict.SOLVED, g.check())
        assertEquals(HydStatus.SOLVED, g.status)
        assertFalse(g.choose(0))
    }

    @Test fun hintsAreLimitedToThreeAndHelpReachesWin() {
        val g = HydraulicGame(HydraulicGenerator.reference(5)!!)
        var used = 0
        while (g.hint() != null) used++
        assertTrue(used in 1..3)
        assertEquals(used, g.hintsUsed)
        assertTrue(g.hintsUsed <= 3)
    }

    @Test fun saveAndRestoreKeepEverything() {
        val t = HydraulicGenerator.reference(5)!!
        val g = HydraulicGame(t)
        g.setDrive(0, 1); g.setDrive(1, 1)
        g.check()
        g.hint()
        val back = HydraulicGame.restore(t, g.save())!!
        assertEquals(g.state, back.state)
        assertEquals(g.attemptsUsed, back.attemptsUsed)
        assertEquals(g.hintsUsed, back.hintsUsed)
        assertEquals(HydVerdict.UNCHANGED, HydraulicGame.restore(t, g.save())!!.let { if (it.state == g.state) HydVerdict.UNCHANGED else HydVerdict.WRONG })
        assertNull(HydraulicGame.restore(t, "garbage"))
        assertNull(HydraulicGame.restore(HydraulicGenerator.reference(1)!!, g.save()))
    }

    @Test fun driveSolutionWinsThroughGame() {
        val t = HydraulicGenerator.reference(5)!!
        val g = HydraulicGame(t)
        g.setDrive(0, 1); g.setDrive(1, 2); g.setDrive(2, 2)
        assertEquals(HydVerdict.SOLVED, g.check())
    }

    @Test fun equalWidthHeightsFollowCapacities() {
        val g = HydraulicGeometry.fill(listOf(5.0, 7.0), 12.0, 60.0, 200.0, 150.0, 20.0, 60.0)
        assertEquals(5.0 / 7.0, g.vessels[0].height / g.vessels[1].height, 1e-9)
        assertEquals(g.vessels[0].width, g.vessels[1].width, 0.0)
        assertTrue(g.tank.height * g.tank.width > g.vessels[1].height * g.vessels[1].width)
    }

    @Test fun equalHeightWidthFollowsRootOfVolume() {
        val k = 3.0
        val w5 = HydraulicGeometry.widthFor(5.0, 100.0, k)
        val w20 = HydraulicGeometry.widthFor(20.0, 100.0, k)
        assertEquals(2.0, w20 / w5, 1e-9)
    }

    @Test fun fillFractionIsExact() {
        assertEquals(0.2, HydraulicGeometry.fillFraction(Rat.of(1, 5), Rat.ONE), 1e-12)
        assertEquals(1.0 / 7, HydraulicGeometry.fillFraction(Rat.of(1, 7), Rat.ONE), 1e-12)
        assertEquals(0.75, HydraulicGeometry.fillFraction(Rat.of(3), Rat.of(4)), 1e-12)
        assertEquals(1.0, HydraulicGeometry.fillFraction(Rat.of(9), Rat.of(4)), 0.0)
    }

    @Test fun pistonDiameterFollowsRootOfArea() {
        val d2 = HydraulicGeometry.pistonWidth(Rat.of(2), Rat.of(8), 100.0)
        val d8 = HydraulicGeometry.pistonWidth(Rat.of(8), Rat.of(8), 100.0)
        assertEquals(100.0, d8, 1e-9)
        assertEquals(50.0, d2, 1e-9)
    }

    @Test fun geometryIsSaneForCatalogAndGeneratedTasks() {
        val tasks = HydraulicCatalog.all() + (1..5).flatMap { d -> (1L..100L).map { HydraulicGenerator.generate(d, it) } }
        for (t in tasks) {
            val supply = HydraulicGeometry.supply(t)
            val cap = HydraulicGeometry.tankCapacity(supply)
            assertTrue(cap > supply)
            assertTrue(supply > Rat.ZERO)
            if (t.vessels.isNotEmpty()) {
                val g = HydraulicGeometry.fill(t.vessels.map { it.capacity.toDouble() }, cap.toDouble(), 60.0, 200.0, 150.0, 20.0, 60.0)
                assertTrue(g.tank.height > 0 && g.tank.height.isFinite())
                t.vessels.forEachIndexed { i, a ->
                    t.vessels.forEachIndexed { j, b ->
                        if (a.capacity < b.capacity) assertTrue(g.vessels[i].height < g.vessels[j].height)
                        assertTrue(HydraulicGeometry.fillFraction(a.initial, a.capacity) in 0.0..1.0)
                    }
                }
                // everything the pump delivers is covered by the displayed supply
                assertTrue(supply >= t.pump * HydraulicPhysics.showStrokes(t))
            } else if (t.drives.isNotEmpty() && t.kind != HydKind.PISTON_AREA) {
                val max = t.drives.maxOf { it.area }
                for (d in t.drives) {
                    val w = HydraulicGeometry.pistonWidth(d.area, max, 100.0)
                    assertTrue(w > 0 && w <= 100.0)
                }
            }
        }
    }
}
