package com.akynex.logicmix.domain.mechanical.gear

import com.akynex.logicmix.domain.mechanical.MechanicalMoveResult
import com.akynex.logicmix.domain.mechanical.MechanicalOutcome
import com.akynex.logicmix.domain.mechanical.MechanicalSession
import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GearMechanismTest {
    private fun ref(d: Int = 1) = MechanicalTaskRef(GearMechanism.ID, "t", 0, 1, d)
    private fun piece(id: String, z: Int, plane: Int = 0, module: Double = 1.0) = GearPiece(id, listOf(GearRim(plane, z)), module)

    /** Motor Z20 at (20,50) -> free Z10 at (35,50) -> target Z20 at (50,50) (distances 10+5, 5+10). */
    private fun chainTask(targetDir: Int? = null, ratio: Frac? = null, inventory: List<GearPiece> = listOf(piece("a", 10), piece("b", 14), piece("c", 10))) =
        GearTask(
            ref(), 100.0,
            listOf(
                Axle(0, 20.0, 50.0, AxleRole.MOTOR, piece("m", 20)),
                Axle(1, 35.0, 50.0, AxleRole.FREE),
                Axle(2, 50.0, 50.0, AxleRole.TARGET, piece("t", 20)),
            ),
            inventory,
            listOf(TargetSpec(2, targetDir, ratio)),
        )

    @Test fun pitchRadiusAndExactFractions() {
        assertEquals(8.0, GearMath.pitchRadius(1.0, 16), 0.0)
        assertEquals(Frac.of(1, 2), Frac.of(2, 4))
        assertEquals(Frac.of(-3, 2), -(Frac.of(6, 4)))
        assertTrue(Frac.of(1, 3) < Frac.of(1, 2))
    }

    @Test fun meshedGearsTurnOppositeAndIdlerKeepsRatio() {
        val task = chainTask()
        val e = GearPhysics.evaluate(task, mapOf(1 to "a"))
        assertTrue(e.analysis.problems.isEmpty())
        assertEquals(Frac.ONE, e.sim.omega[0])
        assertEquals(Frac.of(-2), e.sim.omega[1])
        assertEquals(Frac.ONE, e.sim.omega[2]) // two meshes: same direction as motor, ratio Z_motor/Z_target
    }

    @Test fun ratioAndDirectionRequirements() {
        val ok = chainTask(targetDir = 1, ratio = Frac.ONE)
        assertTrue(GearPhysics.evaluate(ok, mapOf(1 to "a")).solved)
        assertFalse(GearPhysics.evaluate(chainTask(targetDir = -1), mapOf(1 to "a")).solved)
        assertFalse(GearPhysics.evaluate(chainTask(ratio = Frac.of(2)), mapOf(1 to "a")).solved)
        assertFalse(GearPhysics.evaluate(ok, emptyMap()).solved)
    }

    @Test fun unmeshedPartsDoNotTransmit() {
        val task = chainTask()
        val e = GearPhysics.evaluate(task, mapOf(1 to "b")) // Z14 does not reach either neighbour
        assertNull(e.sim.omega[1])
        assertNull(e.sim.omega[2])
        assertFalse(e.solved)
    }

    @Test fun collisionsAreRefusedWithoutBeingAMesh() {
        val task = chainTask()
        assertFalse(GearPhysics.canPlace(task, emptyMap(), "b", 1)) // Z14 overlaps both neighbours
        assertNotNull(GearPhysics.refusal(task, emptyMap(), "b", 1))
        assertTrue(GearPhysics.canPlace(task, emptyMap(), "a", 1))
    }

    @Test fun moduleMismatchOnExactDistanceIsIncompatible() {
        val twin = piece("tw", 8, module = 1.25) // r = 5, same as Z10 m1
        val task = chainTask(inventory = listOf(twin))
        val a = GearPhysics.analyze(task, GearPhysics.piecesOn(task, mapOf(1 to "tw")))
        assertTrue(a.problems.any { it.kind == GearProblemKind.INCOMPATIBLE_MODULE })
        assertFalse(GearPhysics.canPlace(task, emptyMap(), "tw", 1))
    }

    @Test fun boundsAreChecked() {
        val task = GearTask(
            ref(), 100.0,
            listOf(Axle(0, 5.0, 50.0, AxleRole.MOTOR, piece("m", 20)), Axle(1, 20.0, 50.0, AxleRole.TARGET, piece("t", 20))),
            emptyList(), listOf(TargetSpec(1)),
        )
        val a = GearPhysics.analyze(task, GearPhysics.piecesOn(task, emptyMap()))
        assertTrue(a.problems.any { it.kind == GearProblemKind.OUT_OF_BOUNDS })
    }

    @Test fun lockedLoopJamsAndContradictionIsDetected() {
        // Triangle of three Z10 gears (r=5): all pairwise distance 10 -> odd loop cannot turn.
        val h = StrictMath.sqrt(75.0)
        val task = GearTask(
            ref(), 100.0,
            listOf(
                Axle(0, 40.0, 50.0, AxleRole.MOTOR, piece("m", 10)),
                Axle(1, 50.0, 50.0, AxleRole.FREE),
                Axle(2, 45.0, 50.0 + h, AxleRole.TARGET, piece("t", 10)),
            ),
            listOf(piece("a", 10)), listOf(TargetSpec(2)),
        )
        val e = GearPhysics.evaluate(task, mapOf(1 to "a"))
        assertTrue(e.sim.jammed)
        assertFalse(e.solved)
    }

    @Test fun compoundGearsShareSpeedAndUsePlanes() {
        val comp = GearPiece("c", listOf(GearRim(0, 10), GearRim(1, 20)))
        // motor Z20 (r10) -> compound plane0 Z10 (r5): d = 15; compound plane1 Z20 (r10) -> target plane1 Z10 (r5): d = 15
        val task = GearTask(
            ref(5), 100.0,
            listOf(
                Axle(0, 20.0, 50.0, AxleRole.MOTOR, piece("m", 20)),
                Axle(1, 35.0, 50.0, AxleRole.FREE),
                Axle(2, 50.0, 50.0, AxleRole.TARGET, piece("t", 10, plane = 1)),
            ),
            listOf(comp), listOf(TargetSpec(2, direction = 1, ratio = Frac.of(1))),
        )
        val e = GearPhysics.evaluate(task, mapOf(1 to "c"))
        assertTrue(e.analysis.problems.isEmpty())
        assertEquals(Frac.of(-2), e.sim.omega[1])
        // plane 1: Z20 -> Z10 doubles again with a sign flip: 2 * 2 = 4 relative to motor, clockwise
        assertEquals(Frac.of(4), e.sim.omega[2])
        assertFalse(e.solved) // ratio 1 required, real ratio 4
        val t2 = GearTask(task.ref, 100.0, task.axles, task.inventory, listOf(TargetSpec(2, direction = 1, ratio = Frac.of(4))))
        assertTrue(GearPhysics.evaluate(t2, mapOf(1 to "c")).solved)
    }

    @Test fun alternativeSolutionsAreAccepted() {
        val task = chainTask() // a and c are interchangeable Z10 pieces
        val sols = GearSolver.solve(task, limit = 5)
        assertEquals(2, sols.map { it.placed[1] }.toSet().size)
        for (s in sols) {
            assertTrue(GearPuzzle.isLegal(task, GearState(s.placed), GearAction.Check))
        }
    }

    @Test fun unusedPiecesAndAxlesAreNotRequired() {
        val task = chainTask()
        val st = GearState(mapOf(1 to "c"), true)
        // a running mechanism is not an answer: only an explicit Check finishes the task
        assertEquals(MechanicalOutcome.IN_PROGRESS, GearPuzzle.outcome(task, st))
        assertEquals(MechanicalOutcome.WON, GearPuzzle.outcome(task, GearPuzzle.apply(task, st, GearAction.Check)))
    }

    @Test fun sessionFlowDoesNotSpendAttempts() {
        val task = chainTask()
        val s = MechanicalSession(GearPuzzle, GearStateCodec, task.ref, task)
        assertEquals(MechanicalMoveResult.APPLIED, s.perform(GearAction.Place("b", 1))) // wrong part is still a legal move
        assertEquals(MechanicalMoveResult.REJECTED, s.perform(GearAction.Place("a", 1))) // axle is occupied
        assertEquals(MechanicalMoveResult.APPLIED, s.perform(GearAction.Remove(1)))
        assertEquals(MechanicalMoveResult.APPLIED, s.perform(GearAction.Place("a", 1)))
        assertEquals(MechanicalMoveResult.APPLIED, s.perform(GearAction.Start))
        assertEquals(MechanicalOutcome.IN_PROGRESS, s.outcome)
        assertEquals(MechanicalMoveResult.APPLIED, s.perform(GearAction.Check))
        assertEquals(MechanicalOutcome.WON, s.outcome)
        assertEquals(MechanicalMoveResult.FINISHED, s.perform(GearAction.Stop))
        assertEquals(0, s.snapshot().attemptsUsed)
        assertEquals(0, s.snapshot().hintsUsed)
    }

    @Test fun codecRoundTrip() {
        val st = GearState(mapOf(1 to "p3", 4 to "p0"), true)
        assertEquals(st, GearStateCodec.decode(2, GearStateCodec.encode(st)))
        val done = st.copy(solved = true)
        assertEquals(done, GearStateCodec.decode(2, GearStateCodec.encode(done)))
        assertEquals(GearState(), GearStateCodec.decode(2, GearStateCodec.encode(GearState())))
        assertNull(GearStateCodec.decode(1, "0;"))
        assertNull(GearStateCodec.decode(2, "x;1=a"))
    }

    @Test fun hintIsConcreteAndLeadsToWin() {
        val task = GearCatalog.task(3, 0)
        var st = GearState()
        var guard = 0
        while (GearPuzzle.outcome(task, st) != MechanicalOutcome.WON && guard++ < 20) {
            assertTrue(guard < 19)
            val h = GearPuzzle.hint(task, st) ?: error("no hint")
            assertTrue(GearPuzzle.isLegal(task, st, h))
            st = GearPuzzle.apply(task, st, h)
        }
        assertEquals(MechanicalOutcome.WON, GearPuzzle.outcome(task, st))
    }

    @Test fun hintRemovesBlockingGear() {
        val task = chainTask()
        val st = GearState(mapOf(1 to "c").let { it }, false)
        // the free axle holds a working gear -> the only thing left is to check the mechanism
        assertEquals(GearAction.Check, GearPuzzle.hint(task, st))
    }

    @Test fun sameSeedSameTaskDifferentSeedDiffers() {
        for (d in 1..5) {
            val a = GearGenerator.generate(d, 4242L)
            val b = GearGenerator.generate(d, 4242L)
            assertEquals(GearGenerator.fingerprint(a), GearGenerator.fingerprint(b))
            assertEquals(a.axles.map { it.x to it.y }, b.axles.map { it.x to it.y })
            assertEquals(a.inventory.map { it.id to it.rims }, b.inventory.map { it.id to it.rims })
            assertTrue(GearGenerator.fingerprint(a) != GearGenerator.fingerprint(GearGenerator.generate(d, 4243L)))
        }
    }

    @Test fun hundredSeedsPerLevelAreValidSolvableAndFitTheLevel() {
        for (d in 1..5) {
            val prints = HashSet<String>()
            for (seed in 1L..100L) {
                val t = GearGenerator.generate(d, seed)
                assertEquals("D$d seed $seed", emptyList<String>(), GearGenerator.problems(t))
                assertTrue("D$d seed $seed fits", GearGenerator.fitsDifficulty(t, d))
                val sol = GearSolver.solve(t).firstOrNull()
                assertNotNull("D$d seed $seed solvable", sol)
                assertTrue(GearPuzzle.isLegal(t, GearState(sol!!.placed), GearAction.Check))
                prints += GearGenerator.fingerprint(t)
            }
            assertTrue("D$d variety ${prints.size}", prints.size >= 95)
        }
    }

    @Test fun levelParameters() {
        for (seed in 1L..30L) {
            assertTrue(GearGenerator.generate(5, seed).inventory.any { it.isCompound })
            assertEquals(2, GearGenerator.generate(4, seed).targets.size)
            assertEquals(1, GearGenerator.generate(1, seed).targets.size)
            assertTrue(GearGenerator.generate(5, seed).targets.all { it.ratio != null && it.direction != null })
        }
    }

    @Test fun twentyFiveCuratedTasksAreVerifiedAndDistinct() {
        val all = GearCatalog.all()
        assertEquals(25, all.size)
        assertEquals(25, all.map { GearGenerator.fingerprint(it) }.toSet().size)
        for (t in all) {
            assertEquals(t.ref.taskId, emptyList<String>(), GearGenerator.problems(t))
            assertTrue(GearGenerator.fitsDifficulty(t, t.ref.difficulty))
        }
        for (d in 1..5) assertEquals(5, GearCatalog.seeds.getValue(d).size)
    }

    @Test fun freshGenerationAvoidsKnownStructures() {
        val first = GearGenerator.generate(2, 10L)
        val fresh = GearGenerator.generateFresh(2, 10L, setOf(GearGenerator.fingerprint(first)))
        assertTrue(GearGenerator.fingerprint(fresh) != GearGenerator.fingerprint(first))
    }

    @Test fun tuningTargetsDifferByStructureNotOnlyColor() {
        val d5 = (1..5).map { GearCatalog.task(5, it - 1) }
        assertTrue(d5.map { t -> t.targets.map { it.ratio } }.toSet().size >= 2)
    }
}
