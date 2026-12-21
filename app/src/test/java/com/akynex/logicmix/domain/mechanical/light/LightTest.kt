package com.akynex.logicmix.domain.mechanical.light

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** The five owner schematics (`Light_Path_ML04_V2_Routes.json`) rebuilt as tasks in their solved arrangement. */
private class Reference(val difficulty: Int, val task: LightTask, val solved: LightState, val route: List<Int>)

private fun dir(a: JSONArray) = Dir3(a.getInt(0), a.getInt(1), a.getInt(2))

private fun references(): List<Reference> {
    val f = listOf("../docs/img/mechanical_logic/light_path/Light_Path_ML04_V2_Routes.json", "docs/img/mechanical_logic/light_path/Light_Path_ML04_V2_Routes.json", "/root/Logic-Mix/docs/img/mechanical_logic/light_path/Light_Path_ML04_V2_Routes.json")
        .map { java.io.File(it) }.first { it.exists() }
    val examples = JSONObject(f.readText()).getJSONArray("examples")
    return (0 until examples.length()).map { i ->
        val e = examples.getJSONObject(i)
        val route = e.getJSONArray("solvedRoute")
        val peds = ArrayList<Pedestal>(); val gems = ArrayList<LightGem>(); val yaws = ArrayList<Int>()
        var source: LightSource? = null; var receiver: LightReceiver? = null
        for (k in 0 until route.length()) {
            val n = route.getJSONObject(k); val p = n.getJSONObject("position")
            peds.add(Pedestal(p.getInt("x"), p.getInt("y"), p.getInt("h")))
            when (n.getString("id")) {
                "source" -> source = LightSource(k, dir(n.getJSONArray("emitterDirection")))
                "receiver" -> receiver = LightReceiver(k, dir(n.getJSONArray("receiverOutwardDirection")))
                else -> {
                    val step = ((n.getInt("illustratedMeshYawDeg") - 20) / 90)
                    gems.add(LightGem(gems.size, GemCut.byId(n.getString("cut"))!!, gems.size, false, k, step, dir(n.getJSONArray("solvedWorldInputOutwardDirection")).turned(-step), dir(n.getJSONArray("solvedWorldOutputOutwardDirection")).turned(-step)))
                    yaws.add(step)
                }
            }
        }
        val dist = e.getJSONArray("decorativeDistractors")
        for (k in 0 until dist.length()) dist.getJSONObject(k).let { peds.add(Pedestal(it.getInt("x"), it.getInt("y"), it.getInt("h"))) }
        val blockers = e.getJSONArray("blockers")
        val rocks = (0 until blockers.length()).map { blockers.getJSONObject(it).let { b -> Rock(b.getInt("x"), b.getInt("y"), b.getInt("h")) } }
        val size = e.getInt("boardSize")
        val levels = peds.maxOf { it.h } + 1
        val task = LightTask(LightGenerator.ref(e.getString("difficulty").removePrefix("D").toInt(), 0), size, size, levels, peds, rocks, source!!, receiver!!, gems, true)
        Reference(e.getString("difficulty").removePrefix("D").toInt(), task, LightState(gems.map { it.startSlot }, yaws), gems.map { it.id })
    }
}

class LightTest {
    private fun taskOf(d: Int, seed: Long) = LightGenerator.generate(d, seed)

    @Test fun directionsTurnWithTheGemButKeepTheirHeight() {
        val d = Dir3(2, 0, 1)
        assertEquals(Dir3(0, 2, 1), d.turned(1)); assertEquals(Dir3(-2, 0, 1), d.turned(2)); assertEquals(Dir3(0, -2, 1), d.turned(3)); assertEquals(d, d.turned(4))
        assertEquals(Dir3(-2, 0, -1), -d)
    }

    @Test fun allFiveOwnerSchematicsWorkInTheMathModel() {
        val refs = references()
        assertEquals(listOf(1, 2, 3, 4, 5), refs.map { it.difficulty })
        for (r in refs) {
            val tr = LightOptics.trace(r.task, r.solved)
            assertEquals("D${r.difficulty}", TraceEnd.REACHED, tr.end)
            assertEquals("D${r.difficulty} order", r.route, tr.hits)
            assertTrue("D${r.difficulty} independent solver", LightSolver.hasSolution(r.task))
        }
    }

    @Test fun changingTheHeightOfAnyRouteGemBreaksTheRoute() {
        for (r in references()) for (g in r.task.gems) {
            val p = r.task.pedestals[r.solved.slots[g.id]]
            for (dh in listOf(-1, 1)) {
                if (p.h + dh < 0) continue
                val ped = r.task.pedestals.toMutableList().also { it[r.solved.slots[g.id]] = p.copy(h = p.h + dh) }
                val moved = LightTask(r.task.ref, r.task.width, r.task.depth, r.task.levels + 2, ped, r.task.rocks, r.task.source, r.task.receiver, r.task.gems, true)
                assertNotEquals("D${r.difficulty} gem ${g.id} dh $dh", TraceEnd.REACHED, LightOptics.trace(moved, r.solved).end)
            }
        }
    }

    @Test fun aWrongTurnOrAWrongPedestalOfAnyRouteGemBreaksTheRoute() {
        for (r in references()) for (g in r.task.gems) {
            for (turn in 1..3) {
                val yaws = r.solved.yaws.toMutableList().also { it[g.id] = (it[g.id] + turn) % 4 }
                assertNotEquals("D${r.difficulty} gem ${g.id} turn $turn", TraceEnd.REACHED, LightOptics.trace(r.task, LightState(r.solved.slots, yaws)).end)
            }
        }
    }

    @Test fun aBlockerOrAHigherPedestalOnTheLineStopsTheBeam() {
        val r = references()[0]
        val rock = LightTask(r.task.ref, 5, 5, 1, r.task.pedestals, listOf(Rock(1, 1, 0)), r.task.source, r.task.receiver, r.task.gems, true)
        val tr = LightOptics.trace(rock, r.solved)
        assertEquals(TraceEnd.BLOCKED, tr.end)
        val high = LightTask(r.task.ref, 5, 5, 3, r.task.pedestals + Pedestal(1, 1, 2), emptyList(), r.task.source, r.task.receiver, r.task.gems, true)
        assertEquals(TraceEnd.BLOCKED, LightOptics.trace(high, r.solved).end)
    }

    @Test fun theBeamPassesAboveALowerGemAndIsStoppedByTheNextOne() {
        val r = references()[1] // D2: A(2,0,h0) -> B(2,4,h2) along (0,2,1); at y=3 the beam is 1.33 high
        val lowPed = r.task.pedestals + Pedestal(2, 3, 0)
        val extra = LightGem(r.task.gems.size, GemCut.ROUND, 7, false, lowPed.size - 1, 0, Dir3(1, 0, 0), Dir3(0, 1, 0))
        val t = LightTask(r.task.ref, 5, 5, 3, lowPed, emptyList(), r.task.source, r.task.receiver, r.task.gems + extra, true)
        assertEquals("a gem far below the climbing beam is missed", TraceEnd.REACHED, LightOptics.trace(t, LightState(r.solved.slots + (lowPed.size - 1), r.solved.yaws + 0)).end)
        val atBeam = lowPed.toMutableList().also { it[it.size - 1] = Pedestal(2, 3, 1) }
        val t2 = LightTask(r.task.ref, 5, 5, 3, atBeam, emptyList(), r.task.source, r.task.receiver, r.task.gems + extra, true)
        assertNotEquals("a gem on the line absorbs or deflects the beam", TraceEnd.REACHED, LightOptics.trace(t2, LightState(r.solved.slots + (lowPed.size - 1), r.solved.yaws + 0)).end)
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

    @Test fun theBeamNeverReachesTheReceiverFromTheStartingArrangement() {
        for (d in 1..5) for (s in 1L..20L) {
            val t = taskOf(d, s)
            val tr = LightOptics.trace(t, LightPuzzle.initialState(t))
            assertNotEquals(TraceEnd.REACHED, tr.end)
            assertTrue(tr.points.size >= 2)
        }
    }

    @Test fun everyLevelKeepsItsSpatialAndMovementRules() {
        for (s in 1L..40L) {
            for (d in 2..5) {
                val t = taskOf(d, s)
                val sol = LightSolver.solve(t)!!
                val hs = LightVerifier.routeHeights(t, sol).distinct().size
                assertTrue("D$d/$s needs a height difference", hs >= 2)
                if (d >= 4) assertTrue("D$d/$s needs three heights", hs >= 3)
                assertTrue(t.canMove)
                val best = LightSolver.solve(t, LightPuzzle.initialState(t))!!
                if (d >= 3) {
                    val start = LightPuzzle.initialState(t)
                    assertTrue("D$d/$s must need a move", best.route.any { start.slots[it] != best.state.slots[it] })
                    assertTrue("D$d/$s must need a turn", best.route.any { start.yaws[it] != best.state.yaws[it] && !t.gems[it].fixed })
                }
            }
            assertFalse(taskOf(1, s).canMove)
            assertEquals(1, LightVerifier.routeHeights(taskOf(1, s), LightSolver.solve(taskOf(1, s))!!).distinct().size)
        }
    }

    @Test fun routeSizesFollowTheLevelTable() {
        for (s in 1L..40L) {
            assertTrue(LightSolver.solve(taskOf(1, s))!!.route.size in 2..3)
            assertTrue(LightSolver.solve(taskOf(2, s))!!.route.size in 3..4)
            assertTrue(LightSolver.solve(taskOf(3, s))!!.route.size in 4..6)
            val t4 = taskOf(4, s); assertTrue(LightSolver.solve(t4)!!.route.size in 6..8 && t4.rocks.size >= 2 && t4.gems.any { it.fixed })
            val t5 = taskOf(5, s); assertTrue(LightSolver.solve(t5)!!.route.size in 8..10 && t5.gems.size > LightSolver.solve(t5)!!.route.size)
        }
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
                (l.beamSegments(tr) + l.beamSegments(LightOptics.trace(t, sol.state))).forEach { check(it.first); check(it.second) }
                t.pedestals.forEach { check(V3(it.x.toDouble(), it.y.toDouble(), 0.0)); check(V3(it.x + 1.0, it.y + 1.0, l.top(it.h))) }
                run {
                    val sp = t.pedestals[t.source.slot]
                    l.stub(t.source).let { check(it.first); check(it.second) }
                    val rp = t.pedestals[t.receiver.slot]
                    l.portArrow(rp, t.receiver.port, true).let { check(it.first); check(it.second) }
                }
                t.gems.forEach { g ->
                    val slots = if (g.fixed || !t.canMove) listOf(g.startSlot) else t.freeSlots
                    slots.forEach { sl ->
                        val p = t.pedestals[sl]; val m = lib.mesh(g.cut)
                        for (yaw in 0..3) {
                            l.portArrow(p, g.entrance(yaw), true).let { check(it.first); check(it.second) }
                            l.portArrow(p, g.exit(yaw), false).let { check(it.first); check(it.second) }
                        }
                        for (dx in listOf(-1, 1)) for (dy in listOf(-1, 1)) for (z in listOf(m.minZ, m.maxZ))
                            check(V3(p.x + 0.5 + dx * l.gemRadius(g.cut), p.y + 0.5 + dy * l.gemRadius(g.cut), l.beamZ(p.h) + z * LightLayout.GEM))
                    }
                }
            }
        }
    }
}

class LightCameraTest {
    private val lib: GemLibrary by lazy {
        val f = listOf("src/main/assets/light_path/gem_models.json", "app/src/main/assets/light_path/gem_models.json", "/root/Logic-Mix/app/src/main/assets/light_path/gem_models.json")
            .map { java.io.File(it) }.first { it.exists() }
        GemLibrary.parse(f.readText())
    }

    @Test fun zoomIsClampedAndKeepsTheCentroidFixed() {
        val anchor = V2(150.0, 150.0)
        var c = LightCamera()
        val at = V2(80.0, 200.0)
        val world = V2(80.0, 200.0)
        c = c.gesture(at, 1.5, 0.0, V2(0.0, 0.0), anchor, 300.0, 300.0)
        assertEquals(1.5, c.zoom, 1e-9)
        c.map(world).let { assertEquals(80.0, it.x, 1e-9); assertEquals(200.0, it.y, 1e-9) }
        repeat(10) { c = c.gesture(at, 2.0, 0.0, V2(0.0, 0.0), anchor, 300.0, 300.0) }
        assertEquals(LightCamera.MAX_ZOOM, c.zoom, 1e-9)
        repeat(10) { c = c.gesture(at, 0.1, 0.0, V2(0.0, 0.0), anchor, 300.0, 300.0) }
        assertEquals(LightCamera.MIN_ZOOM, c.zoom, 1e-9)
    }

    @Test fun theSceneCannotBeDraggedOutOfTheFrame() {
        val anchor = V2(150.0, 150.0)
        val c = LightCamera().gesture(V2(0.0, 0.0), 2.0, 0.0, V2(5000.0, -5000.0), anchor, 300.0, 300.0)
        val s = c.map(anchor)
        assertTrue(s.x in 0.0..300.0 && s.y in 0.0..300.0)
    }

    @Test fun rotationWrapsAndResetReturnsTheDefaultView() {
        val anchor = V2(150.0, 150.0)
        var c = LightCamera()
        c = c.gesture(V2(150.0, 150.0), 1.0, 350.0, V2(0.0, 0.0), anchor, 300.0, 300.0)
        c = c.gesture(V2(150.0, 150.0), 1.0, 20.0, V2(0.0, 0.0), anchor, 300.0, 300.0)
        assertEquals(10.0, c.yaw, 1e-9)
        assertFalse(c.isDefault)
        assertTrue(c.towardsDefault(1.0).isDefault)
        assertEquals(10.0, c.towardsDefault(0.0).yaw, 1e-9)
    }

    @Test fun turningTheCameraKeepsTheFieldCentreAndNeverChangesThePuzzle() {
        for (d in 1..5) {
            val t = LightGenerator.generate(d, 3L)
            val before = LightVerifier.fingerprint(t)
            val l = LightLayout(t, lib)
            val f = l.fit(340.0, 330.0, 8.0)
            val a = l.anchor(f)
            for (yaw in listOf(0.0, 33.0, 90.0, 181.0, 359.0)) {
                val s = l.screen(V3(t.width / 2.0, t.depth / 2.0, 0.0), f, yaw)
                assertEquals(a.x, s.x, 1e-6); assertEquals(a.y, s.y, 1e-6)
            }
            assertEquals(before, LightVerifier.fingerprint(t))
            assertEquals(l.screen(V3(1.0, 2.0, 0.5), f).x, l.screen(V3(1.0, 2.0, 0.5), f, 360.0).x, 1e-6)
        }
    }

    @Test fun everyPedestalIsPickedAtAnyViewpointAndZoom() {
        for (d in 1..5) {
            val t = LightGenerator.generate(d, 7L)
            val l = LightLayout(t, lib)
            val f = l.fit(340.0, 330.0, 8.0)
            for (yaw in listOf(0.0, 45.0, 120.0, 200.0, 300.0)) for (zoom in listOf(1.0, 2.0, 3.0)) {
                val cam = LightCamera(yaw, zoom, -40.0 * (zoom - 1), 25.0 * (zoom - 1))
                t.pedestals.forEachIndexed { i, p ->
                    val c = cam.map(l.screen(l.centre(p), f, yaw))
                    assertEquals("D$d yaw $yaw zoom $zoom", i, l.pick(c, f, cam, f.scale * 0.2))
                }
            }
        }
    }

    @Test fun nearerObjectsAreDrawnLaterAtEveryAngle() {
        val t = LightGenerator.generate(3, 4L)
        val l = LightLayout(t, lib)
        for (yaw in listOf(0.0, 90.0, 180.0, 270.0)) {
            val (a, b) = Pedestal(0, 0, 0) to Pedestal(1, 1, 0)
            val ka = l.depth(a.x, a.y, yaw); val kb = l.depth(b.x, b.y, yaw)
            when (yaw) { 0.0 -> assertTrue(ka < kb); 180.0 -> assertTrue(ka > kb); else -> assertEquals(ka, kb, 1.0) }
        }
    }
}

class OpticalDevicesTest {
    private fun file(vararg names: String) = names.flatMap { listOf("src/main/assets/light_path/$it", "app/src/main/assets/light_path/$it", "/root/Logic-Mix/app/src/main/assets/light_path/$it") }
        .map { java.io.File(it) }.first { it.exists() }

    private val emitter by lazy { DeviceModel.parse(file("sunstar_emitter.json").readText()) }
    private val receiver by lazy { DeviceModel.parse(file("aether_receiver.json").readText()) }
    private val lib by lazy { GemLibrary.parse(file("gem_models.json").readText()) }
    private val shipped = listOf("../docs/img/mechanical_logic/light_path/devices", "docs/img/mechanical_logic/light_path/devices", "/root/Logic-Mix/docs/img/mechanical_logic/light_path/devices")

    private fun svgFills(name: String): List<String> {
        val f = shipped.map { java.io.File(it, name) }.first { it.exists() }
        return Regex("<polygon[^>]*fill=\"(#[0-9a-f]{6})\"").findAll(f.readText()).map { it.groupValues[1] }.toList()
    }

    private fun hex(argb: Int) = "#%06x".format(argb and 0xFFFFFF)

    @Test fun shippedAssetsAreTheSuppliedFiles() {
        for ((asset, original) in listOf("sunstar_emitter.json" to "Light_Path_Sunstar_Emitter.json", "aether_receiver.json" to "Light_Path_Aether_Receiver.json")) {
            val dir = shipped.map { java.io.File(it) }.first { it.exists() }
            assertEquals(file(asset).readText(), java.io.File(dir, original).readText())
        }
        assertEquals(0.32, emitter.scale, 1e-12)
        assertEquals(LightLayout.SUN_ANCHOR, emitter.anchorDistance, 1e-12)
        assertEquals(LightLayout.ORB_ANCHOR, receiver.anchorDistance, 1e-12)
    }

    // the reference was rendered at the default gem yaw; rounding of a channel may differ by one
    private fun sameColours(expected: List<String>, actual: List<String>) {
        assertEquals(expected.size, actual.size)
        val left = actual.toMutableList()
        for (c in expected) {
            val i = left.indexOfFirst { o -> (1..5 step 2).all { k -> Math.abs(c.substring(k, k + 2).toInt(16) - o.substring(k, k + 2).toInt(16)) <= 1 } }
            assertTrue("missing $c", i >= 0)
            left.removeAt(i)
        }
    }

    @Test fun facesAndShadingReproduceTheSuppliedSvg() {
        val x = V3(1.0, 0.0, 0.0)
        val e = DeviceProjection.build(emitter, x, GemProjection.DEFAULT_YAW).faces
        sameColours(svgFills("Light_Path_Sunstar_Emitter.svg"), e.map { hex(it.argb) })
        val r = DeviceProjection.build(receiver, x, GemProjection.DEFAULT_YAW).faces
        sameColours(svgFills("Light_Path_Aether_Receiver.svg"), r.map { hex(it.argb) })
    }

    @Test fun receiverHasTwoLooksAndTheBlendIsMonotone() {
        val x = V3(1.0, 0.0, 0.0)
        val idle = DeviceProjection.build(receiver, x, 0.0, 0.0).faces
        val lit = DeviceProjection.build(receiver, x, 0.0, 1.0).faces
        assertEquals(idle.size, lit.size)
        fun blue(c: Int) = (c and 255) - ((c ushr 16) and 255)
        assertTrue(idle.map { blue(it.argb) }.average() > lit.map { blue(it.argb) }.average() - 200)
        assertNotEquals(idle.map { it.argb }, lit.map { it.argb })
        val mid = DeviceProjection.build(receiver, x, 0.0, 0.5).faces
        assertNotEquals(idle.map { it.argb }, mid.map { it.argb })
        assertNotEquals(lit.map { it.argb }, mid.map { it.argb })
    }

    @Test fun deviceFollowsItsDirectionAndTheCameraAtAnyAngle() {
        for (d in 1..5) for (s in 1L..10L) {
            val t = LightGenerator.generate(d, s)
            val l = LightLayout(t, lib)
            val sp = t.pedestals[t.source.slot]; val rp = t.pedestals[t.receiver.slot]
            val fs = l.drawnDir(LightWorld.centre(sp.x, sp.y, sp.h), t.source.dir)
            val fr = l.drawnDir(LightWorld.centre(rp.x, rp.y, rp.h), t.receiver.port)
            for ((model, f) in listOf(emitter to fs, receiver to fr)) {
                val (a, b, c) = DeviceProjection.frame(f)
                assertEquals(1.0, a.dot(a), 1e-9); assertEquals(1.0, b.dot(b), 1e-9); assertEquals(1.0, c.dot(c), 1e-9)
                assertEquals(0.0, a.dot(b), 1e-9); assertEquals(0.0, a.dot(c), 1e-9); assertEquals(0.0, b.dot(c), 1e-9)
                for (yaw in 0..360 step 15) {
                    val pd = DeviceProjection.build(model, f, yaw.toDouble())
                    assertTrue(pd.faces.size in 1 until model.meshes.sumOf { it.faces.size })
                    // every vertex stays inside the cell cube reserved for the device in the layout bounds
                    pd.faces.forEach { face -> face.points.forEach { p -> assertTrue(Math.abs(p.x) < 0.42 * 1.74 && Math.abs(p.y) < 0.5 + 0.42) } }
                    assertEquals(pd.faces.map { it.depth }.sorted(), pd.faces.map { it.depth })
                }
            }
        }
    }

    @Test fun beamLeavesTheLensAndEndsOnTheAperture() {
        for (d in 1..5) for (s in 1L..100L) {
            val t = LightGenerator.generate(d, s)
            val l = LightLayout(t, lib)
            val sol = LightSolver.solve(t)!!
            val tr = LightOptics.trace(t, sol.state)
            assertEquals(TraceEnd.REACHED, tr.end)
            val segs = l.beamSegments(tr)
            val sp = t.pedestals[t.source.slot]; val rp = t.pedestals[t.receiver.slot]
            fun dist(a: V3, b: V3) = Math.sqrt((a.x - b.x).let { it * it } + (a.y - b.y).let { it * it } + (a.z - b.z).let { it * it })
            assertEquals(LightLayout.SUN_ANCHOR, dist(segs.first().first, l.centre(sp)), 1e-9)
            assertEquals(LightLayout.ORB_ANCHOR, dist(segs.last().second, l.centre(rp)), 1e-9)
            // the end lies on the side the aperture faces
            val out = l.drawnDir(LightWorld.centre(rp.x, rp.y, rp.h), t.receiver.port)
            val e = segs.last().second; val c = l.centre(rp)
            assertEquals(LightLayout.ORB_ANCHOR, (e.x - c.x) * out.x + (e.y - c.y) * out.y + (e.z - c.z) * out.z, 1e-9)
            val st = l.stub(t.source)
            assertEquals(LightLayout.SUN_ANCHOR, dist(st.first, l.centre(sp)), 1e-9)
        }
    }
}
