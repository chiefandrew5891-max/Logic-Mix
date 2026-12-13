package com.akynex.logicmix.domain.visual.silhouette

import com.akynex.logicmix.domain.hint.HintDenial
import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.visual.mosaic.MGeo
import com.akynex.logicmix.domain.visual.mosaic.MPt
import com.akynex.logicmix.domain.visual.x.SearchBudget
import com.akynex.logicmix.domain.visual.x.VxSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.PI

class SilhouetteTest {
    private fun puz(i: Int) = SilCatalog.techPuzzle(i)!!
    private fun importFails(svg: String) = try { SilSvg.parse(svg); false } catch (_: SilImportException) { true }
    private fun svg(body: String, vb: String = "0 0 100 100") = "<svg viewBox=\"$vb\">$body</svg>"
    private fun build(svgText: String, rot: Int = 90, mirror: Boolean = false) =
        SilBuilder.fromTemplate("t-1", "t", 1, SilSvg.parse(svgText), rot, mirror, 3)

    private fun solveAll(p: SilPuzzle): SilGame {
        var g = SilGame.start(p)
        for (a in SilRules.solution(p)) g = when (a) {
            is SilAct.Turn -> g.turn(a.i, a.dir)!!
            is SilAct.Flip -> g.flip(a.i)!!
            is SilAct.Place -> g.place(a.i, a.xm / 1000.0, a.ym / 1000.0)!!
            is SilAct.Pick -> g.pick(a.i)!!
        }
        return g
    }

    // ---------------------------------------------------------------- import

    @Test fun pathCommandsAreAllSupported() {
        val s = SilSvg.parsePath("M0 0 h10 v10 H0 V0 z m20 0 l5 0 5 5 q 0 5 -5 5 t -5 -5 c 0 0 0 0 0 0 s 1 1 2 2 a5 5 0 0 1 3 3 Z")
        assertEquals(2, s.size)
        assertTrue(s.all { it.first().p0 == it.last().p3 || it.first().p0.dist(it.last().p3) < 1e-6 })
    }

    @Test fun arcsBecomeQuarterCubicsOnTheCircle() {
        val s = SilSvg.parsePath("M0 40 A40 40 0 0 1 80 40 Z").single()
        assertEquals(3, s.size) // two quarter arcs + the closing line
        for (c in s.take(2)) for (t in listOf(0.0, 0.3, 0.5, 1.0)) assertEquals(40.0, c.at(t).dist(MPt(40.0, 40.0)), 0.05)
    }

    @Test fun compactArcFlagsAndExponentsParse() {
        val s = SilSvg.parsePath("M0 0 a5 5 0 013 3 L1e1 1e1 Z")
        assertEquals(1, s.size)
    }

    @Test fun transformsGroupsAndUnitsAreNormalised() {
        val t = SilSvg.parse(
            """<svg width="200mm" height="100mm"><g transform="translate(10 0)"><path id="silhouette" transform="scale(2)" d="M0 0 H10 V5 H0 Z"/>
               <path id="a" transform="scale(2)" d="M0 0 H5 V5 H0 Z"/><path id="b" transform="translate(10 0) scale(2)" d="M0 0 H5 V5 H0 Z"/></g></svg>""",
        )
        assertEquals(100.0, maxOf(t.width, t.height), 1e-9) // longer side = 100 board units
        assertEquals(2.0, t.width / t.height, 1e-9)
        val b = SilGeo.box(MGeo.flatten(t.outer))
        val mmToPx = 96 / 25.4
        val k = 100.0 / (200 * mmToPx)
        assertEquals(10 * k, b.x0, 1e-6)         // group translate(10 0)
        assertEquals(20 * k, b.x1 - b.x0, 1e-6)  // scale(2) of a 10 wide rectangle
    }

    @Test fun rotateAndMatrixTransformsWork() {
        val t = SilSvg.parse(svg("""<path id="silhouette" transform="rotate(90 50 50)" d="M40 40 H60 V60 H40 Z"/><path id="p" transform="matrix(1 0 0 1 0 0)" d="M40 40 H60 V60 H40 Z"/>"""))
        val b = SilGeo.box(MGeo.flatten(t.outer))
        assertEquals(40.0, b.x0, 1e-6); assertEquals(60.0, b.x1, 1e-6)
    }

    @Test fun windingIsNormalisedSoNeighboursRunOppositeWays() {
        val p = puz(0)
        assertTrue(MGeo.signedArea(p.outerPoly) > 0)
        p.pieces.forEach { assertTrue(MGeo.signedArea(it.poly) > 0) }
        // pieces 1 and 2 (the two quarter discs of the dome) share the vertical edge x = 50: one runs up, the other down
        fun edgeOnX(i: Int): Double {
            val sol = p.solutionPoly(i)
            return sol.indices.sumOf { k -> val a = sol[k]; val b = sol[(k + 1) % sol.size]; if (abs(a.x - 50.0) < 1e-3 && abs(b.x - 50.0) < 1e-3) b.y - a.y else 0.0 }
        }
        assertTrue(edgeOnX(0) * edgeOnX(1) < 0)
    }

    @Test fun invalidTemplatesAreRejected() {
        assertTrue(importFails(svg("""<path id="silhouette" d="M0 0 L10 0 L10 10"/>""")))                      // open
        assertTrue(importFails(svg("""<path id="silhouette" d="M0 0 X10 0 Z"/>""")))                          // bad command
        assertTrue(importFails(svg("""<path id="a" d="M0 0 L10 0 L10 10 Z"/>""")))                            // no silhouette
        assertTrue(importFails(svg("""<path id="silhouette" d="M0 0 L9 0 L9 9 Z"/><text>cat</text>""")))     // text
        assertTrue(importFails(svg("""<image href="x.png"/><path id="silhouette" d="M0 0 L9 0 L9 9 Z"/>""")))
        assertTrue(importFails(svg("""<path id="silhouette" d="M0 0 L9 0 L9 9 Z"/><path id="a" d="M0 0 L9 0 L9 9 Z"/><path id="a" d="M0 0 L9 0 L9 9 Z"/>""")))
        assertTrue(importFails(svg("""<path id="silhouette" d="M0 0 L9 0 L9 9 Z M20 20 L30 20 L30 30 Z"/>""")))  // two contours
        assertTrue(importFails("""<svg viewBox="0 0 0 10"><path id="silhouette" d="M0 0 L9 0 L9 9 Z"/></svg>"""))
        assertTrue(importFails("""<svg viewBox="0 0 10 10"><path id="silhouette" d="M0 0 L9 NaN L9 9 Z"/></svg>"""))
        assertTrue(importFails("""<svg viewBox="0 0 10 10"><path id="silhouette" transform="skew(3)" d="M0 0 L9 0 L9 9 Z"/></svg>"""))
        assertTrue(importFails("""<svg><path id="silhouette" d="M0 0 L9 0 L9 9 Z"/></svg>"""))              // no viewBox, no size
        assertTrue(importFails("<svg viewBox=\"0 0 10 10\"/>"))
    }

    // ---------------------------------------------------------------- the temporary catalog

    @Test fun technicalCatalogIsValidAndMatchesTheDifficultyScheme() {
        assertEquals(listOf(1, 2, 3, 4, 5), SilCatalog.techSpecs.map { it.difficulty })
        assertEquals(5, SilCatalog.techSpecs.map { it.id }.toSet().size)
        val ranges = mapOf(1 to 3..4, 2 to 5..6, 3 to 6..8, 4 to 8..10, 5 to 10..14)
        for ((i, s) in SilCatalog.techSpecs.withIndex()) {
            val (p, problems) = SilCatalog.build(s)
            assertTrue("${s.id}: $problems", problems.isEmpty())
            assertTrue("${s.id} pieces ${p!!.pieces.size}", p.pieces.size in ranges.getValue(s.difficulty))
            assertEquals(emptyList<String>(), SilGen.check(puz(i)))
        }
    }

    @Test fun catalogHasCurvedAndConcavePieces() {
        val bridge = puz(1)
        assertTrue(bridge.pieces.any { p -> p.local.any { s -> s.c1.dist(s.p0 + (s.p3 - s.p0) * (1.0 / 3)) > 1.0 } })
        val l1 = bridge.pieces[1].poly // outer-left piece of the bridge has a concave arc side
        val hull = l1.indices.count { k ->
            val a = l1[k]; val b = l1[(k + 1) % l1.size]; val c = l1[(k + 2) % l1.size]
            (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x) < -1e-9
        }
        assertTrue(hull > 0)
    }

    @Test fun curvedAreaMatchesTheCircleWithinTheFlatteningTolerance() {
        val p = puz(0)
        val s = 100.0 / 80 // viewBox 80 -> 100 board units
        val exact = (PI * 40 * 40 / 2 + 80 * 40) * s * s
        assertEquals(exact, p.outerArea, 0.005 * exact)
        assertEquals(p.outerArea, p.pieces.sumOf { it.area }, SilGeo.AREA_REL * p.outerArea)
    }

    @Test fun sharedBordersCoincideBetweenNeighbours() {
        for (i in 0 until 5) {
            val p = puz(i)
            val sol = p.pieces.indices.map { p.solutionPoly(it) }
            for (k in sol.indices) for (a in sol[k].indices) {
                val m = (sol[k][a] + sol[k][(a + 1) % sol[k].size]) * 0.5
                val onOuter = SilGeo.distToBoundary(p.outerPoly, m) <= SilGeo.TOL
                val onOther = sol.indices.any { it != k && SilGeo.distToBoundary(sol[it], m) <= SilGeo.TOL }
                assertTrue("sil-00${i + 1} piece $k edge $a", onOuter || onOther)
            }
        }
    }

    // ---------------------------------------------------------------- validator

    private val square = """<path id="silhouette" d="M0 0 H100 V100 H0 Z"/>"""

    @Test fun validatorAcceptsAGoodTemplate() {
        val p = build(svg(square + """<path id="a" d="M0 0 H50 V100 H0 Z"/><path id="b" d="M50 0 H100 V100 H50 Z"/>"""))
        assertEquals(emptyList<String>(), SilValidator.check(p))
    }

    @Test fun validatorFindsGaps() {
        val p = build(svg(square + """<path id="a" d="M0 0 H50 V100 H0 Z"/><path id="b" d="M60 0 H100 V100 H60 Z"/>"""))
        assertTrue(SilValidator.check(p).isNotEmpty())
        val q = build(svg(square + """<path id="a" d="M0 0 H50 V100 H0 Z"/>"""))
        assertTrue(SilValidator.check(q).any { it.contains("piece count") })
    }

    @Test fun validatorFindsOverlapsAndEscapes() {
        val overlap = build(svg(square + """<path id="a" d="M0 0 H60 V100 H0 Z"/><path id="b" d="M40 0 H100 V100 H40 Z"/>"""))
        assertTrue(SilValidator.check(overlap).any { it.contains("overlap") })
        val escape = build(svg(square + """<path id="a" d="M0 0 H50 V100 H0 Z"/><path id="b" d="M50 0 H120 V100 H50 Z"/>"""))
        assertTrue(SilValidator.check(escape).isNotEmpty())
    }

    @Test fun validatorFindsSelfIntersectionAndDegenerateOutlines() {
        val bow = build(svg(square + """<path id="a" d="M0 0 L50 100 L50 0 L0 100 Z"/><path id="b" d="M50 0 H100 V100 H50 Z"/>"""))
        assertTrue(SilValidator.check(bow).any { it.contains("intersects itself") })
        val tiny = build(svg(square + """<path id="a" d="M0 0 H0.5 V0.5 Z"/><path id="b" d="M0 0 H100 V100 H0 Z"/>"""))
        assertTrue(SilValidator.check(tiny).any { it.contains("degenerate") })
    }

    @Test fun validatorRejectsBadParameters() {
        val ok = build(svg(square + """<path id="a" d="M0 0 H50 V100 H0 Z"/><path id="b" d="M50 0 H100 V100 H50 Z"/>"""))
        fun with(rot: Int = ok.rotStep, diff: Int = ok.difficulty, guide: Int = ok.guide) =
            SilPuzzle(ok.id, ok.formatVersion, diff, ok.templateId, ok.width, ok.height, ok.outer, ok.pieces, ok.solution, rot, ok.mirror, guide, ok.palette)
        assertTrue(SilValidator.check(with(rot = 7)).isNotEmpty())
        assertTrue(SilValidator.check(with(diff = 9)).isNotEmpty())
        assertTrue(SilValidator.check(with(guide = 5)).isNotEmpty())
        val moved = SilPuzzle(ok.id, ok.formatVersion, 1, "t", ok.width, ok.height, ok.outer, ok.pieces, listOf(ok.solution[0], SilPose(ok.solution[0].xm, ok.solution[0].ym)), 90, false, 3, ok.palette)
        assertTrue(SilValidator.check(moved).isNotEmpty()) // wrong target transform
    }

    @Test fun validatorHonoursACancelledBudget() {
        val b = SearchBudget(1_000_000, 60_000)
        b.cancel()
        assertTrue(SilValidator.check(puz(4), b).any { it.contains("budget") })
    }

    // ---------------------------------------------------------------- rules: snap, rotation, win

    @Test fun rotationCyclesAndFlipNeedsPermission() {
        val p = puz(0)
        var g = SilGame.start(p)
        val o0 = g.state.orient[0]
        repeat(p.turns) { g = g.turn(0, 1)!! }
        assertEquals(o0, g.state.orient[0])
        assertNull(g.flip(0)) // dome: mirroring is not allowed
        val q = puz(3)
        assertNotNull(SilGame.start(q).flip(0))
    }

    @Test fun dropNearTheRightSlotSnapsOnlyInTheRightOrientation() {
        val p = puz(0)
        var g = SilGame.start(p)
        while (g.state.orient[2] / 2 != 0) g = g.turn(2, 1)!!
        val s = p.solution[2]
        g = g.place(2, s.x + 2.0, s.y - 2.0)!!
        assertEquals(s.xm, g.state.pos[2]!!.xm); assertEquals(s.ym, g.state.pos[2]!!.ym)
        assertTrue(g.locked(2))
        val far = SilGame.start(p).let { var h = it; while (h.state.orient[2] / 2 != 0) h = h.turn(2, 1)!!; h.place(2, s.x + 25, s.y)!! }
        assertFalse(far.locked(2))
        var wrong = SilGame.start(p)
        while (wrong.state.orient[2] / 2 == 0) wrong = wrong.turn(2, 1)!!
        wrong = wrong.place(2, s.x, s.y)!!
        assertFalse(wrong.locked(2)) // right place, wrong orientation: no snap
    }

    @Test fun everyCatalogTaskIsSolvedByItsReferenceSolution() {
        for (i in 0 until 5) assertTrue("task $i", solveAll(puz(i)).solved)
    }

    @Test fun movingAPlacedPieceAndPickingItUpWork() {
        val p = puz(2)
        var g = solveAll(p)
        assertTrue(g.solved)
        g = SilGame.start(p).place(0, 10.0, 10.0)!!
        g = g.place(0, 40.0, 50.0)!!
        assertEquals(40000, g.state.pos[0]!!.xm)
        g = g.pick(0)!!
        assertNull(g.state.pos[0])
        assertNull(g.pick(0))
    }

    @Test fun placedPiecesOutsideTheBoardAreClamped() {
        val p = puz(0)
        val g = SilGame.start(p).place(0, 1e6, -1e6)!!
        assertTrue(g.state.pos[0]!!.x <= p.width + SilRules.MARGIN + 1e-9)
        assertTrue(g.state.pos[0]!!.y >= -SilRules.MARGIN - 1e-9)
    }

    @Test fun congruentPiecesMayBeSwapped() {
        val p = puz(2) // pieces 3, 4, 5 (indices 2, 3, 4) are congruent big triangles
        assertTrue(p.fits[2].any { it.slot == 3 })
        var g = SilGame.start(p)
        // build the answer with the triangles 2 and 3 on each other's slots
        val plan = mapOf(2 to 3, 3 to 2)
        for (i in p.pieces.indices) {
            val slot = plan[i] ?: i
            val f = p.fits[i].first { it.slot == slot }
            while (g.state.orient[i] != f.orient) { g = if (g.state.orient[i] % 2 != f.orient % 2) g.flip(i)!! else g.turn(i, 1)!! }
            g = g.place(i, p.solution[slot].x, p.solution[slot].y)!!
        }
        assertTrue(g.solved)
        assertTrue(abs(g.state.pos[2]!!.xm - p.solution[2].xm) > 100) // really not the original assignment
    }

    @Test fun wrongOrOverlappingAssembliesAreRejected() {
        val p = puz(2)
        assertTrue(solveAll(p).solved)
        var ref = SilGame.start(p)
        for (a in SilRules.solution(p)) if (!(a is SilAct.Place && a.i == 1)) ref = when (a) {
            is SilAct.Turn -> ref.turn(a.i, a.dir)!!
            is SilAct.Flip -> ref.flip(a.i)!!
            is SilAct.Place -> ref.place(a.i, a.xm / 1000.0, a.ym / 1000.0)!!
            is SilAct.Pick -> ref.pick(a.i)!!
        }
        // beyond the snap radius the piece stays free: no win
        assertFalse(ref.place(1, p.solution[1].x + 12.0, p.solution[1].y + 12.0)!!.solved)
        // stack it on another piece
        assertFalse(ref.place(1, p.solution[0].x, p.solution[0].y)!!.solved)
        // control: the right place wins
        assertTrue(ref.place(1, p.solution[1].x, p.solution[1].y)!!.solved)
        // all placed in one pile
        var pile = SilGame.start(p)
        for (i in p.pieces.indices) pile = pile.place(i, 50.0, 30.0)!!
        assertFalse(pile.solved)
        // not everything placed
        assertFalse(SilGame.start(p).solved)
    }

    @Test fun colourDoesNotDecideCorrectness() {
        val p = puz(3)
        assertEquals(p.pieces.size, p.palette.size.coerceAtLeast(p.pieces.size))
        val recolored = SilPuzzle(p.id, p.formatVersion, p.difficulty, p.templateId, p.width, p.height, p.outer, p.pieces.map { SilPiece(it.id, 0x123456, it.local) }, p.solution, p.rotStep, p.mirror, p.guide, listOf(0x123456))
        assertTrue(solveAll(recolored).solved)
    }

    // ---------------------------------------------------------------- hints

    @Test fun hintsAreCappedAndNeverReturnedByUndoResetOrRestore() {
        val p = puz(3)
        var g = SilGame.start(p)
        g = g.hint(); assertEquals(1, g.hintsUsed); assertEquals("piece", g.shown!!.key)
        g = g.hint(); assertEquals("area", g.shown!!.key)
        g = g.hint(); assertEquals("turn", g.shown!!.key)
        assertEquals(3, g.hintsUsed)
        val over = g.hint()
        assertEquals(3, over.hintsUsed)
        val placed = g.place(0, 20.0, 20.0)!!
        assertEquals(3, placed.undo()!!.hintsUsed)
        assertEquals(3, placed.reset()!!.hintsUsed)
        val restored = SilGame.restore(p, placed.session.encode())!!
        assertEquals(3, restored.hintsUsed)
        assertEquals(placed.state, restored.state)
    }

    @Test fun hintDoesNotChangeTheBoardAndPointsAtASlotOfThePiece() {
        val p = puz(2)
        val g = SilGame.start(p)
        val before = SilRules.encode(p, g.state)
        val h2 = g.hint().hint()
        assertEquals(before, SilRules.encode(p, h2.state))
        val piece = h2.shown!!.items[0]; val slot = h2.shown!!.params[0]
        assertTrue(p.fits[piece].any { it.slot == slot })
    }

    @Test fun deniedHintIsNotChargedAndASolvedTaskGetsNone() {
        val p = puz(2)
        val denied = SilGame.start(p).session.requestHint(HintPermit { false })
        assertFalse(denied.charged); assertEquals(HintDenial.NOT_PERMITTED, denied.denial)
        assertEquals(0, (denied.session as VxSession<*, *, *>).issued.size)
        val solved = solveAll(p)
        assertFalse(solved.session.requestHint().charged)
    }

    @Test fun hintSkipsPiecesThatAlreadySitInASlot() {
        val p = puz(2)
        var g = SilGame.start(p)
        val first = g.hint().shown!!.items[0]
        val f = p.fits[first].first { it.slot == first }
        while (g.state.orient[first] != f.orient) g = g.turn(first, 1)!!
        g = g.place(first, p.solution[first].x, p.solution[first].y)!!
        assertTrue(g.locked(first))
        assertTrue(g.hint().shown!!.items[0] != first)
    }

    // ---------------------------------------------------------------- undo, reset, save, format

    @Test fun undoAndResetRestoreTheBoard() {
        val p = puz(1)
        var g = SilGame.start(p)
        val start = SilRules.encode(p, g.state)
        g = g.place(0, 30.0, 30.0)!!.turn(1, 1)!!
        assertTrue(g.canUndo)
        g = g.undo()!!.undo()!!
        assertEquals(start, SilRules.encode(p, g.state))
        g = g.place(0, 30.0, 30.0)!!.reset()!!
        assertEquals(start, SilRules.encode(p, g.state))
        assertNull(SilGame.start(p).undo())
    }

    @Test fun saveAndRestoreRoundTrip() {
        for (i in 0 until 5) {
            val p = puz(i)
            val g = SilGame.start(p).place(0, 33.3, 44.4)!!.turn(1, 1)!!.hint()
            val r = SilGame.restore(p, g.session.encode())!!
            assertEquals(g.session.encode(), r.session.encode())
            assertEquals(g.state, r.state)
        }
    }

    @Test fun damagedOrForeignSavesAreRejected() {
        val p = puz(0); val q = puz(1)
        val raw = SilGame.start(p).place(0, 30.0, 30.0)!!.session.encode()
        assertNull(SilGame.restore(q, raw))                       // another task
        assertNull(SilGame.restore(p, raw.replace("vx1", "vx9"))) // other kernel format
        assertNull(SilGame.restore(p, null))
        assertNull(SilGame.restore(p, raw.take(raw.length / 2)))
        assertNull(SilGame.restore(p, "garbage"))
        val bad = raw.split('|').toMutableList().also { it[5] = "99,1,1,1/_,_,_,_" }.joinToString("|") // illegal orientations
        assertNull(SilGame.restore(p, bad))
        val far = raw.split('|').toMutableList().also { it[5] = "0,0,0,0/9999999:0,_,_,_" }.joinToString("|")
        assertNull(SilGame.restore(p, far))
        val oldVersion = raw.split('|').toMutableList().also { it[2] = (p.genVersion + 1).toString() }.joinToString("|")
        assertNull(SilGame.restore(p, oldVersion)) // incompatible format version starts fresh
    }

    @Test fun compactFormatRoundTripsAndRejectsDamage() {
        for (i in 0 until 5) {
            val p = puz(i)
            val text = SilCodec.encode(p)
            val q = SilCodec.decode(text)!!
            assertEquals(text, SilCodec.encode(q))
            assertEquals(emptyList<String>(), SilValidator.check(q))
            assertTrue(solveAll(q).solved)
            assertTrue(text.length < 6000)
        }
        assertNull(SilCodec.decode("SILC1\ntask=x"))
        assertNull(SilCodec.decode("SILC2\n"))
        assertNull(SilCodec.decode(""))
    }

    // ---------------------------------------------------------------- performance

    @Test fun buildingValidatingAndWinningStayFast() {
        val t0 = System.nanoTime()
        for (i in 0 until 5) { val p = puz(i); assertTrue(SilValidator.check(p).isEmpty()); p.fits }
        val buildMs = (System.nanoTime() - t0) / 1_000_000
        val p = puz(4)
        val g = solveAll(p)
        val t1 = System.nanoTime()
        repeat(20) { SilRules.encode(p, g.state); SilState(g.state.orient, g.state.pos).let { s -> SilRules.isSolved(p, s) } }
        val winMs = (System.nanoTime() - t1) / 20_000_000
        assertTrue("build $buildMs ms", buildMs < 5000)
        assertTrue("win check $winMs ms", winMs < 150)
    }

    @Test fun catalogCacheIsBounded() {
        repeat(3) { for (i in 0 until 5) SilCatalog.techPuzzle(i) }
        assertNull(SilCatalog.techPuzzle(99))
    }

    @Test fun authoredCatalogHasTwentyValidTemplatesFourPerLevel() {
        assertEquals(20, SilCatalog.specs.size)
        assertEquals(20, SilCatalog.specs.map { it.id }.toSet().size)
        for (d in 1..5) assertEquals(4, SilCatalog.specs.count { it.difficulty == d })
        val range = mapOf(1 to 3..4, 2 to 5..6, 3 to 6..8, 4 to 8..10, 5 to 10..14)
        for (s in SilCatalog.specs) {
            val (p, problems) = SilCatalog.build(s)
            assertTrue("${s.id} ${s.templateId}: $problems", problems.isEmpty())
            assertTrue("${s.templateId} has ${p!!.pieces.size} pieces", p.pieces.size in range.getValue(s.difficulty))
        }
    }
}
