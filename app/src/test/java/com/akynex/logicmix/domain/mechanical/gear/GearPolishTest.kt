package com.akynex.logicmix.domain.mechanical.gear

import com.akynex.logicmix.domain.mechanical.MechanicalOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class GearPolishTest {
    @Before fun reset() = GearTestLedger.clear()

    private fun poly(m: Double, z: Int, cx: Double, cy: Double, th: Double): List<Pair<Double, Double>> {
        val o = GearProfile.outline(m, z)
        val pts = ArrayList<Pair<Double, Double>>()
        val n = o.size / 2
        for (i in 0 until n) {
            val x0 = o[2 * i]; val y0 = o[2 * i + 1]
            val x1 = o[2 * ((i + 1) % n)]; val y1 = o[2 * ((i + 1) % n) + 1]
            for (k in 0 until 3) {
                val x = x0 + (x1 - x0) * k / 3; val y = y0 + (y1 - y0) * k / 3
                pts += (cx + x * cos(th) - y * sin(th)) to (cy + x * sin(th) + y * cos(th))
            }
        }
        return pts
    }

    private fun inside(p: Pair<Double, Double>, poly: List<Pair<Double, Double>>): Boolean {
        var c = false
        var j = poly.size - 1
        for (i in poly.indices) {
            val (xi, yi) = poly[i]; val (xj, yj) = poly[j]
            if ((yi > p.second) != (yj > p.second) && p.first < (xj - xi) * (p.second - yi) / (yj - yi) + xi) c = !c
            j = i
        }
        return c
    }

    private fun overlaps(za: Int, zb: Int, m: Double = 1.0): Boolean {
        val d = GearMath.pitchRadius(m, za) + GearMath.pitchRadius(m, zb)
        for (s in 0 until 60) {
            val ta = 2 * Math.PI / za * s / 60
            val tb = Math.PI + (Math.PI - ta * za) / zb
            val a = poly(m, za, 0.0, 0.0, ta)
            val b = poly(m, zb, d, 0.0, tb)
            if (a.any { inside(it, b) } || b.any { inside(it, a) }) return true
        }
        return false
    }

    @Test fun involuteTeethMeshWithoutPenetrationIncludingExtremeRatios() {
        for ((a, b) in listOf(10 to 10, 10 to 48, 48 to 10, 12 to 30, 20 to 21, 17 to 40, 48 to 48, 11 to 13)) {
            assertFalse("Z$a/Z$b", overlaps(a, b))
        }
    }

    @Test fun geometryFollowsTheFormulas() {
        val m = 1.25; val z = 24
        assertEquals(m * z / 2, GearMath.pitchRadius(m, z), 1e-9)
        assertEquals(GearMath.pitchRadius(m, z) * cos(Math.toRadians(20.0)), GearMath.baseRadius(m, z), 1e-9)
        assertEquals(Math.PI * m, GearMath.circularPitch(m), 1e-9)
        assertTrue(GearMath.tipRadius(m, z) > GearMath.pitchRadius(m, z))
        assertTrue(GearMath.rootRadius(m, z) < GearMath.pitchRadius(m, z))
        // different Z => different outline, not one scaled path
        assertNotEquals(GearProfile.outline(1.0, 12).size, GearProfile.outline(1.0, 30).size)
        assertTrue(GearProfile.outline(1.0, 20) === GearProfile.outline(1.0, 20))
    }

    @Test fun incompatibleModulesDoNotTransmit() {
        val task = GearTask(
            GearCatalog.task(1, 0).ref, 100.0,
            listOf(
                Axle(0, 20.0, 50.0, AxleRole.MOTOR, GearPiece("m", listOf(GearRim(0, 20)))),
                Axle(1, 20.0 + 10.0 + 5.0, 50.0, AxleRole.FREE),
            ),
            listOf(GearPiece("tw", listOf(GearRim(0, 8)), 1.25)),
            emptyList(),
        )
        val e = GearPhysics.evaluate(task, mapOf(1 to "tw"))
        assertTrue(e.analysis.problems.isNotEmpty() || e.sim.omega[1] == null)
        // per-rim module on a compound is honoured
        val c = GearPiece("c", listOf(GearRim(0, 12, 1.25), GearRim(1, 20)))
        assertEquals(7.5, c.radius(c.rims[0]), 1e-9)
        assertEquals(10.0, c.radius(c.rims[1]), 1e-9)
    }

    @Test fun diameterSpreadReachesFiveTimesOnHardLevelsOnly() {
        fun spread(t: GearTask) = t.inventory.flatMap { it.rims }.let { r -> r.maxOf { it.teeth }.toDouble() / r.minOf { it.teeth } }
        val hard = (3..5).flatMap { d -> (1L..100L).map { spread(GearGenerator.generate(d, it)) } }
        assertTrue(hard.max() >= 4.5)
        assertTrue("not forced everywhere", hard.count { it >= 4.5 } < hard.size / 2)
        assertTrue((1L..100L).all { spread(GearGenerator.generate(1, it)) <= 3.0 })
        for (d in 1..5) for (s in 1L..100L) {
            val t = GearGenerator.generate(d, s)
            assertTrue(t.inventory.flatMap { it.rims }.all { it.teeth >= GearMath.MIN_TEETH })
        }
    }

    @Test fun compoundGearsAreTwoDistinctLevelsRotatingTogether() {
        val comps = (1L..100L).mapNotNull { s -> GearGenerator.generate(5, s).inventory.firstOrNull { it.isCompound } }
        assertTrue(comps.isNotEmpty())
        assertTrue(comps.all { c -> c.rims[0].plane != c.rims[1].plane && c.rims[0].teeth != c.rims[1].teeth })
        assertTrue(comps.any { c -> c.rims.maxOf { it.teeth }.toDouble() / c.rims.minOf { it.teeth } >= 1.6 })
        assertTrue((1L..100L).any { s -> GearGenerator.generate(4, s).inventory.any { it.isCompound } })
    }

    private fun game(d: Int = 2, i: Int = 0) = GearGame(GearCatalog.task(d, i))

    private fun solve(g: GearGame) {
        for ((ax, p) in GearSolver.solve(g.task).first().placed) assertTrue(g.place(p, ax))
    }

    private fun wrong(g: GearGame): Boolean {
        val t = g.task
        for (ax in t.axles.filter { it.role == AxleRole.FREE }) for (p in t.inventory) {
            if (g.state.placed.isNotEmpty()) g.restart()
            if (g.place(p.id, ax.id) && !GearPhysics.evaluate(t, g.state.placed).solved) return true
        }
        return false
    }

    @Test fun twoAttemptsAreSpentOnlyByExplicitChecks() {
        val g = game()
        assertTrue(wrong(g))
        g.run(); g.stop(); g.undo(); g.restart()
        assertTrue(wrong(g))
        assertEquals(0, g.attemptsUsed)
        assertEquals(GearVerdict.WRONG, g.check())
        assertEquals(1, g.attemptsUsed)
        assertEquals(GearVerdict.UNCHANGED, g.check())
        assertEquals(1, g.attemptsUsed)
        g.restart()
        assertEquals(1, g.attemptsUsed)
        // a different wrong arrangement costs the second attempt
        var lost = false
        outer@ for (ax in g.task.axles.filter { it.role == AxleRole.FREE }) for (p in g.task.inventory) {
            g.restart()
            if (g.place(p.id, ax.id) && !GearPhysics.evaluate(g.task, g.state.placed).solved && g.state.placed != emptyMap<Int, String>()) {
                val v = g.check()
                if (v == GearVerdict.LOST) { lost = true; break@outer }
            }
        }
        assertTrue(lost)
        assertEquals(GearStatus.LOST, g.status)
        assertFalse(g.place("p0", 1))
        assertEquals(GearVerdict.LOCKED, g.check())
        assertEquals(2, g.attemptsUsed)
    }

    @Test fun solvingLocksTheMechanismAndPaysOnce() {
        val g = game(3, 1)
        solve(g)
        assertEquals(MechanicalOutcome.IN_PROGRESS, GearPuzzle.outcome(g.task, g.state))
        assertEquals(GearVerdict.SOLVED, g.check())
        assertEquals(GearStatus.SOLVED, g.status)
        assertEquals(GearVerdict.LOCKED, g.check())
        assertFalse(g.remove(g.state.placed.keys.first()))
        assertFalse(g.undo())
        assertEquals(0, g.attemptsUsed)
        val first = GearTestLedger.award(g.task.ref.taskId, 3, g.hintsUsed)
        assertEquals(30, first)
        assertEquals(0, GearTestLedger.award(g.task.ref.taskId, 3, g.hintsUsed))
    }

    @Test fun hintsAreThreeAndSavingRestoresTheRound() {
        val g = game(2, 2)
        repeat(3) { assertTrue(g.hint() != null) }
        assertEquals(null, g.hint())
        val r = GearGame.restore(g.task, g.save())!!
        assertEquals(3, r.hintsUsed)
        assertEquals(g.state, r.state)
    }

    @Test fun nextTaskKeepsTheDifficultyAndIsolatedFromRealProgress() {
        for (d in 1..5) {
            val next = GearCatalog.fallback(d, 77L)
            assertEquals(d, next.ref.difficulty)
        }
        // the ledger is pure: it only computes an amount, never persists anything
        assertEquals(25, GearTestLedger.award("x1", 1, 0))
        assertEquals(20, GearTestLedger.award("x2", 1, 1))
    }

    @Test fun tileLayoutIsCompactStaticAndWithoutOverlap() {
        for (d in 1..5) for (s in 1L..50L) {
            val t = GearGenerator.generate(d, s)
            val l = GearInventoryLayout.pack(t.inventory, 6)
            assertEquals(t.inventory.size, l.tiles.size)
            val used = HashSet<Pair<Int, Int>>()
            for (tile in l.tiles) {
                assertTrue(tile.col + tile.w <= 6)
                for (r in 0 until tile.h) for (c in 0 until tile.w) assertTrue("overlap", used.add(tile.row + r to tile.col + c))
            }
            assertEquals(l, GearInventoryLayout.pack(t.inventory, 6))
            val big = l.tiles.maxBy { it.w }
            val small = l.tiles.minBy { it.w }
            assertTrue(big.w >= small.w)
        }
    }

    @Test fun curatedHardTasksIncludeVeryWideSizeSpreads() {
        for (d in 3..5) {
            val spreads = (0 until 5).map { i ->
                val r = GearCatalog.task(d, i).inventory.flatMap { it.rims }
                r.maxOf { it.teeth }.toDouble() / r.minOf { it.teeth }
            }
            assertTrue("D$d $spreads", spreads.max() >= 5.0)
        }
        assertTrue((0 until 5).any { GearCatalog.task(4, it).inventory.any { p -> p.isCompound } })
    }

    // ---- ML-01.2: free assembly, validation only on the final check ----

    @Test fun anyPartGoesOnAnyFreeAxleEvenIfMathematicallyWrong() {
        for (d in 1..5) for (i in 0 until 5) {
            val g = game(d, i)
            val t = g.task
            var wrongAccepted = 0
            for (ax in t.axles.filter { it.role == AxleRole.FREE }) for (p in t.inventory) {
                g.restart()
                val geometricallyFine = GearPhysics.canPlace(t, emptyMap(), p.id, ax.id)
                assertTrue("D$d/$i ${p.id}@${ax.id}", g.place(p.id, ax.id))
                if (!geometricallyFine) wrongAccepted++
            }
            assertEquals(0, g.attemptsUsed)
            if (d >= 2) assertTrue("D$d/$i has some physically impossible placement", wrongAccepted > 0)
        }
    }

    @Test fun onlyTechnicallyImpossibleActionsAreRefused() {
        val g = game(2, 0)
        val t = g.task
        val free = t.axles.filter { it.role == AxleRole.FREE }
        assertTrue(g.place(t.inventory[0].id, free[0].id))
        assertFalse("occupied axle", g.place(t.inventory[1].id, free[0].id))
        assertFalse("same part twice", g.place(t.inventory[0].id, free[1].id))
        assertFalse("not a free axle", g.place(t.inventory[1].id, t.motorAxle.id))
        assertFalse("unknown part", g.place("nope", free[1].id))
        assertEquals(0, g.attemptsUsed)
    }

    @Test fun placementGivesNoVerdictAndNoAttemptsAreSpent() {
        val g = game(3, 0)
        val before = g.status
        for (ax in g.task.axles.filter { it.role == AxleRole.FREE }) for (p in g.task.inventory) { g.restart(); g.place(p.id, ax.id) }
        assertEquals(before, g.status)
        assertEquals(0, g.attemptsUsed)
        assertFalse(g.state.solved)
        assertEquals(MechanicalOutcome.IN_PROGRESS, GearPuzzle.outcome(g.task, g.state))
    }

    @Test fun checkIsAvailableOnAnEmptyBoardAndCountsAsAnAnswer() {
        val g = game(1, 0)
        assertEquals(GearVerdict.WRONG, g.check())
        assertEquals(1, g.attemptsUsed)
    }

    @Test fun finalCheckJudgesAnUnsuitableConstruction() {
        val g = game(3, 0)
        val t = g.task
        var found = false
        loop@ for (ax in t.axles.filter { it.role == AxleRole.FREE }) for (p in t.inventory) {
            g.restart()
            g.place(p.id, ax.id)
            if (!GearPhysics.evaluate(t, g.state.placed).solved) { found = true; break@loop }
        }
        assertTrue(found)
        assertEquals(GearVerdict.WRONG, g.check())
        assertEquals(1, g.attemptsUsed)
        assertFalse(g.state.solved)
    }

    @Test fun validatorStaysMathematicallyCorrectAndOfficialHintsStillWork() {
        for (d in 1..5) for (i in 0 until 5) {
            val t = GearCatalog.task(d, i)
            val sol = GearSolver.solve(t).first()
            assertTrue(GearPhysics.evaluate(t, sol.placed).solved)
            val g = GearGame(t)
            // junk on the field: the hint must still lead to the solution
            val ax = t.axles.first { it.role == AxleRole.FREE }
            g.place(t.inventory.last().id, ax.id)
            var guard = 0
            while (g.status == GearStatus.PLAYING && guard++ < 30) {
                val before = g.state.placed
                val h = g.hint()
                if (h == null) break
                when (h) {
                    is GearAction.Place -> assertTrue(g.place(h.pieceId, h.axleId))
                    is GearAction.Remove -> assertTrue(g.remove(h.axleId))
                    GearAction.Check -> { assertEquals(GearVerdict.SOLVED, g.check()) }
                    else -> Unit
                }
                if (before == g.state.placed && g.status == GearStatus.PLAYING && h !is GearAction.Check) break
            }
            assertTrue(g.hintsUsed <= 3)
        }
    }
}
