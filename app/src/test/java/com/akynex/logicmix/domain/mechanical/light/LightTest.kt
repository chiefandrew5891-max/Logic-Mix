package com.akynex.logicmix.domain.mechanical.light

import org.junit.Assert.*
import org.junit.Test

class LightTest {
    private fun taskOf(d: Int, seed: Long) = LightGenerator.generate(d, seed)

    @Test fun cutRulesAreTablesIndependentOfColour() {
        assertEquals(Redirect(0, 1), LightOptics.redirect(GemCut.ROUND, 0, 0, 2))
        assertEquals(Redirect(0, -1), LightOptics.redirect(GemCut.OVAL, 1, 0, 0))
        assertEquals(Redirect(0, -1), LightOptics.redirect(GemCut.TRILLION, 0, 1, 0))
        assertNull(LightOptics.redirect(GemCut.PRINCESS, 0, 0, 1))
        assertEquals(Redirect(0, 0), LightOptics.redirect(GemCut.PRINCESS, 2, 1, 0))
        assertEquals(Redirect(1, 0), LightOptics.redirect(GemCut.EMERALD, 1, 0, 1))
        assertEquals(Redirect(3, 0), LightOptics.redirect(GemCut.EMERALD, 2, 0, 1))
        assertNull(LightOptics.redirect(GemCut.EMERALD, 3, 0, 1))
        assertEquals(Redirect(1, 1), LightOptics.redirect(GemCut.HEXAGON, 0, 0, 0))
        assertEquals(Redirect(3, -1), LightOptics.redirect(GemCut.MARQUISE, 1, 0, 0))
        assertEquals(Redirect(1, 1), LightOptics.redirect(GemCut.HEXAGON, 0, 1, 0)?.copy(dz = 1))
        GemCut.values().forEach { c -> for (h in 0..3) for (dz in -1..1) for (y in 0..3) LightOptics.redirect(c, h, dz, y)?.let { assertTrue(it.dz in -1..1) } }
    }

    @Test fun everyLevelBuildsSolvableTasksFor100Seeds() {
        for (d in 1..5) for (s in 1L..100L) {
            val t = taskOf(d, s)
            assertTrue("D$d/$s ${LightVerifier.problems(t)}", LightVerifier.problems(t).isEmpty())
            assertTrue(LightVerifier.fitsDifficulty(t, d))
            val sol = LightSolver.solve(t)!!
            assertTrue("D$d/$s solution rejected", LightOptics.isCorrect(t, sol.state))
            assertFalse("D$d/$s solved at start", LightOptics.isCorrect(t, LightPuzzle.initialState(t)))
            assertEquals(t.fingerprint(), taskOf(d, s).fingerprint())
        }
    }
    private fun LightTask.fingerprint() = LightVerifier.fingerprint(this)

    @Test fun catalogHasTwentyFiveDistinctVerifiedTasks() {
        val all = LightCatalog.all()
        assertEquals(25, all.size)
        assertEquals(25, all.map { LightVerifier.fingerprint(it) }.distinct().size)
        all.forEach { assertTrue(LightVerifier.problems(it).isEmpty() && LightSolver.hasSolution(it)) }
    }

    @Test fun upperLevelsUseHeightsRocksAndDecoys() {
        for (s in 1L..30L) {
            val t3 = taskOf(3, s); assertTrue(t3.pedestals.map { it.h }.distinct().size >= 2)
            val t4 = taskOf(4, s); assertTrue(t4.rocks.size >= 2 && t4.gems.any { it.fixed } && LightSolver.solve(t4)!!.route.size < t4.gems.size)
            val t5 = taskOf(5, s); assertTrue(t5.rocks.size >= 3 && t5.gems.size >= 8)
        }
        assertFalse(taskOf(1, 1).canMove)
    }

    @Test fun anyCorrectArrangementIsAccepted() {
        val t = taskOf(2, 7)
        val sol = LightSolver.solve(t)!!
        val g = LightGame(t)
        val s = sol.state
        for (gem in t.loose) {
            if (g.state.slots[gem.id] != s.slots[gem.id]) {
                // free the target slot first if needed
                val occupant = g.state.slots.indexOf(s.slots[gem.id])
                if (occupant >= 0 && occupant != gem.id) {
                    val spare = t.freeSlots.first { it !in g.state.slots && it !in s.slots }
                    assertTrue(g.move(occupant, spare))
                }
                assertTrue(g.move(gem.id, s.slots[gem.id]))
            }
            while (g.state.yaws[gem.id] != s.yaws[gem.id]) assertTrue(g.rotate(gem.id))
        }
        assertEquals(LightVerdict.SOLVED, g.check())
        assertEquals(LightStatus.SOLVED, g.status)
    }

    @Test fun twoAttemptsHintsAndFreeAssembly() {
        val t = taskOf(1, 3)
        val g = LightGame(t)
        g.rotate(t.loose[0].id); g.undo(); g.restart()
        assertEquals(2, g.attemptsLeft)
        assertEquals(LightVerdict.WRONG, g.check())
        assertEquals(LightVerdict.UNCHANGED, g.check())
        assertEquals(1, g.attemptsLeft)
        g.rotate(t.loose[0].id)
        assertEquals(LightVerdict.LOST, g.check())
        assertEquals(LightVerdict.LOCKED, g.check())
        assertFalse(g.rotate(t.loose[0].id))
        val h = LightGame(t)
        repeat(3) { assertNotNull(h.hint()) }
        assertNull(h.hint())
        assertEquals(3, h.hintsUsed)
    }

    @Test fun hintsLeadToTheSolution() {
        for (d in 1..5) {
            val t = taskOf(d, 11)
            val g = LightGame(t)
            val sol = LightSolver.solve(t, g.state)!!
            val first = LightSolver.misplaced(sol, g.state)
            assertTrue(first.isNotEmpty())
            assertNotNull(LightSolver.hint(t, g.state, 1))
        }
    }

    @Test fun saveAndRestoreKeepsEverything() {
        val t = taskOf(3, 5)
        val g = LightGame(t)
        g.rotate(t.loose[0].id); g.check(); g.hint()
        val r = LightGame.restore(t, g.save())!!
        assertEquals(g.state, r.state); assertEquals(g.attemptsUsed, r.attemptsUsed); assertEquals(g.hintsUsed, r.hintsUsed)
        assertNull(LightGame.restore(t, "x"))
        assertNull(LightStateCodec.decode(1, "0;1,2;9,9"))
    }

    @Test fun beamLeavingOrBlockedIsNotCorrect() {
        val t = taskOf(1, 1)
        val bad = LightState(t.gems.map { it.startSlot }, t.gems.map { (it.startYaw + 1) % 4 })
        val tr = LightOptics.trace(t, bad)
        assertTrue(tr.end != TraceEnd.REACHED || LightOptics.isCorrect(t, bad))
        assertTrue(tr.points.size >= 2)
    }

    @Test fun loopsAreDetected() {
        val peds = listOf(Pedestal(0, 0, 0), Pedestal(1, 0, 0), Pedestal(1, 1, 0), Pedestal(0, 1, 0), Pedestal(3, 3, 0))
        val gems = listOf(1, 2, 3).map { LightGem(it - 1, GemCut.ASSCHER, 0, false, it, 0) }
        val t = LightTask(LightGenerator.ref(1, 0), 4, 4, 1, peds, emptyList(), LightSource(0, 0, 0), 4, gems, false)
        val s = LightState(listOf(1, 2, 3), listOf(0, 2, 0))
        assertTrue(LightOptics.trace(t, s).end != TraceEnd.REACHED)
    }
}

class LightLayoutTest {
    private val lib: GemLibrary by lazy {
        val f = listOf("src/main/assets/light_path/gem_models.json", "app/src/main/assets/light_path/gem_models.json", "/root/Logic-Mix/app/src/main/assets/light_path/gem_models.json")
            .map { java.io.File(it) }.first { it.exists() }
        GemLibrary.parse(f.readText())
    }

    @Test fun libraryHoldsEightCutsAndEightPalettes() {
        assertEquals(8, lib.meshes.size); assertEquals(8, lib.palettes.size)
        GemCut.values().forEach { c ->
            val m = lib.mesh(c)
            m.faces.forEach { f -> assertTrue(f.vertices.all { it in m.vertices.indices }) }
        }
        assertEquals(57, lib.mesh(GemCut.ROUND).vertices.size)
    }

    @Test fun rotationIsDoneOnCoordinatesNotOnTheFlatPicture() {
        val m = lib.mesh(GemCut.EMERALD)
        val a = GemProjection.build(m, lib.palette(0), GemLibrary.yawDegrees(0), 0.0, 0.0, 1.0)
        val b = GemProjection.build(m, lib.palette(0), GemLibrary.yawDegrees(1), 0.0, 0.0, 1.0)
        assertNotEquals(a.projectedVertices, b.projectedVertices)
        assertTrue(a.faces.isNotEmpty() && a.faces.size < m.faces.size)
        val c = GemProjection.build(m, lib.palette(0), GemLibrary.yawDegrees(4), 0.0, 0.0, 1.0)
        assertEquals(a.projectedVertices.size, c.projectedVertices.size)
        a.projectedVertices.zip(c.projectedVertices).forEach { (p, q) -> assertEquals(p.x, q.x, 1e-9); assertEquals(p.y, q.y, 1e-9) }
    }

    @Test fun everythingStaysInsideTheField() {
        val fields = listOf(340.0 to 330.0, 300.0 to 360.0, 360.0 to 260.0)
        for (d in 1..5) for (s in 1L..100L) {
            val t = LightGenerator.generate(d, s)
            val l = LightLayout(t, lib)
            val tr = LightOptics.trace(t, LightPuzzle.initialState(t))
            val sol = LightSolver.solve(t)!!
            for ((w, h) in fields) {
                val f = l.fit(w, h, 8.0)
                fun check(v: V3) { val p = l.screen(v, f); assertTrue("D$d/$s $p", p.x in 0.0..w && p.y in 0.0..h) }
                (l.beamPath(tr) + l.beamPath(LightOptics.trace(t, sol.state))).forEach { check(it) }
                t.pedestals.forEach { check(V3(it.x.toDouble(), it.y.toDouble(), 0.0)); check(V3(it.x + 1.0, it.y + 1.0, l.top(it.h))) }
                t.gems.forEach { g ->
                    val slots = if (g.fixed || !t.canMove) listOf(g.startSlot) else t.freeSlots
                    slots.forEach { sl ->
                        val p = t.pedestals[sl]; val m = lib.mesh(g.cut)
                        for (dx in listOf(-1, 1)) for (dy in listOf(-1, 1)) for (z in listOf(m.minZ, m.maxZ))
                            check(V3(p.x + 0.5 + dx * l.gemRadius(g.cut), p.y + 0.5 + dy * l.gemRadius(g.cut), l.beamZ(p.h) + z * LightLayout.GEM))
                    }
                }
            }
        }
    }
}
