package com.akynex.logicmix.domain.visual.x

import com.akynex.logicmix.domain.visual.place.Placement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@Suppress("UNCHECKED_CAST")
class GeometryMechanicsTest {
    private val sq = Geo.poly(0, 0, 2, 0, 2, 2, 0, 2)
    private val lShape = Geo.poly(0, 0, 3, 0, 3, 1, 1, 1, 1, 2, 0, 2)
    private val chiral = Geo.poly(0, 0, 1, 0, 1, 2, 2, 2, 2, 3, 0, 3)
    private fun puz(m: VxMechanic, n: Int) = VisualExpansionCatalog.puzzles(m)[n - 1]
    private fun <P : VxPuzzle> run(d: VxMechanicDef<P, Any?, Any?>, p: P) = d.newSession(p)

    // ---- shared geometry core ----

    @Test fun exactArithmeticOfSqrtTwo() {
        val r = Q2.of(0, 1)
        assertEquals(Q2.of(2), r * r)
        assertEquals(Q2.of(1), Q2.of(1, 1) * Q2.of(-1, 1))
        assertEquals(Q2.of(2), Q2.of(2, 2) * Q2.of(-1, 1) + Q2.of(0))
        assertEquals(1, Q2.of(1, 1).sign()); assertEquals(-1, Q2.of(1, -1).sign())
    }

    @Test fun areaRotationMirrorAndSymmetry() {
        assertEquals(Q2.of(4), sq.area)
        for (k in 0 until 8) assertEquals(Q2.of(4), Geo.rotate(sq, k).area)
        assertEquals(sq.area, Geo.rotate(Geo.rotate(sq, 4), 4).area)
        assertEquals(Geo.key(sq), Geo.key(Geo.rotate(sq, 8 % 8)))
        assertEquals(Q2.of(4), lShape.area)
        assertEquals(8, Geo.symmetries(sq))
        assertEquals(4, Geo.symmetries(Geo.poly(0, 0, 3, 0, 3, 1, 0, 1)))
        assertEquals(1, Geo.symmetries(chiral))
        assertEquals(Geo.key(chiral), Geo.key(Geo.translate(chiral, Pt.of(5, -3))))
    }

    @Test fun rotationDiffersFromMirror() {
        val turned = (0 until 4).all { !Geo.congruent(chiral, Geo.mirror(chiral), listOf(0, 2, 4, 6), false) }
        assertTrue(turned)
        assertTrue(Geo.congruent(chiral, Geo.mirror(chiral), listOf(0, 2, 4, 6), true))
        // a symmetric figure is its own mirror image
        assertTrue(Geo.congruent(sq, Geo.mirror(sq), listOf(0), false))
    }

    @Test fun touchingIsNotOverlap() {
        val a = Geo.poly(0, 0, 2, 0, 2, 2, 0, 2)
        val side = Geo.translate(a, Pt.of(2, 0))
        val corner = Geo.translate(a, Pt.of(2, 2))
        val over = Geo.translate(a, Pt.of(1, 1))
        assertFalse(Geo.overlaps(a, side)); assertTrue(Geo.sharesEdge(a, side))
        assertFalse(Geo.overlaps(a, corner)); assertFalse(Geo.sharesEdge(a, corner))
        assertTrue(Geo.overlaps(a, over)); assertEquals(Q2.of(1), Geo.overlapArea(a, over))
    }

    @Test fun regionCoverageAndOutline() {
        val r = Region(listOf(sq, Geo.translate(sq, Pt.of(2, 0))))
        assertEquals(Q2.of(8), r.area)
        assertEquals(1, r.loops.size)
        assertEquals(4, r.outline!!.size)
        assertTrue(r.covers(Geo.translate(sq, Pt.of(0, 0))))
        assertFalse(r.covers(Geo.translate(sq, Pt.of(3, 0))))
    }

    @Test fun splitConservesAreaAndRejectsDegenerateCuts() {
        val (l, r) = Geo.splitConvex(sq, Pt.of(0, 0), Pt.of(2, 2))!!
        assertEquals(sq.area, l.area + r.area)
        assertNull("line along an edge", Geo.splitConvex(sq, Pt.of(0, 0), Pt.of(2, 0)))
        assertNull("line outside the figure", Geo.splitConvex(sq, Pt.of(5, 5), Pt.of(6, 7)))
    }

    // ---- Tangram ----

    @Test fun classicTangramIsSevenPiecesOfAreaThirtyTwo() {
        val d = TanPieces.defs
        assertEquals(7, d.size)
        assertEquals(Q2.of(32), d.fold(Q2.ZERO) { t, x -> t + x.base.area })
        assertEquals(listOf(8, 8, 4, 2, 2, 4, 4).map { Q2.of(it) }, d.map { it.base.area })
        assertEquals(listOf(false, false, false, false, false, false, true), d.map { it.canFlip })
        // the seven pieces tile the 4*sqrt(2) square in the solver
        val sqrt2 = Q2.of(0, 4)
        val big = Geo.poly(0, 0, 1, 0, 1, 1, 0, 1).let { Poly(listOf(Pt(Q2.ZERO, Q2.ZERO), Pt(sqrt2, Q2.ZERO), Pt(sqrt2, sqrt2), Pt(Q2.ZERO, sqrt2))) }
        val out = Assembly(Region(listOf(big)), d).solve(emptyMap(), 200000)
        assertNotNull("seven pieces tile the square", out.solution)
    }

    @Test fun tangramAcceptsAnyCorrectAssemblyAndRejectsWrongOnes() {
        val d = TangramMechanic as VxMechanicDef<TangramPuzzle, Any?, Any?>
        for (n in 1..15) {
            val p = puz(VxMechanic.TANGRAM, n) as TangramPuzzle
            val ref = p.reference
            // swap interchangeable twins: still a valid solution
            var s = d.newSession(p) as VxSession<TangramPuzzle, TanState, TanAct>
            val swap = mapOf(0 to 1, 1 to 0, 3 to 4, 4 to 3)
            for (i in ref.indices) s = s.apply(TanAct.Place(i, ref[swap[i] ?: i])) ?: error("${p.id} piece $i")
            assertTrue(p.id, s.solved)
        }
        val p = puz(VxMechanic.TANGRAM, 1) as TangramPuzzle
        val s0 = d.newSession(p) as VxSession<TangramPuzzle, TanState, TanAct>
        val s1 = s0.apply(TanAct.Place(0, p.reference[0]))!!
        assertNull("overlap", s1.apply(TanAct.Place(1, p.reference[0])))
        assertNull("outside", s0.apply(TanAct.Place(0, Pl(0, false, Pt.of(40, 40)))))
        assertNull("only the parallelogram may flip", s0.apply(TanAct.Place(5, Pl(p.reference[5].rot, true, p.reference[5].t))))
        assertNull("odd piece index", s0.apply(TanAct.Place(9, p.reference[0])))
        assertNull("removing an empty slot", s0.apply(TanAct.Remove(0)))
        val back = s1.apply(TanAct.Remove(0))!!
        assertTrue(back.state.placed.isEmpty())
    }

    // ---- Shape Key ----

    @Test fun shapeKeyRotationIsNotMirror() {
        val mirrored = Geo.mirror(chiral)
        val p = ShapeKeyPuzzle("vx-skey-900", 4, 1, listOf(chiral, lShape), listOf(mirrored), false, emptyList())
        assertFalse("a mirrored hole is not matched by turning", (0 until 4).any { p.fits(0, 0, it, false) })
        assertTrue(p.matchesOnlyMirrored(0, 0))
        val q = ShapeKeyPuzzle("vx-skey-901", 4, 1, listOf(chiral), listOf(mirrored), true, emptyList())
        assertNotNull(q.orientationFor(0, 0))
        assertTrue((0 until 4).any { q.fits(0, 0, it, true) })
    }

    @Test fun shapeKeySymmetricFiguresAcceptAllEquivalentOrientations() {
        val p = ShapeKeyPuzzle("vx-skey-902", 2, 1, listOf(sq), listOf(sq), false, emptyList())
        assertTrue((0 until 4).all { p.fits(0, 0, it, false) })
        val bar = Geo.poly(0, 0, 3, 0, 3, 1, 0, 1)
        val b = ShapeKeyPuzzle("vx-skey-903", 2, 1, listOf(bar), listOf(Geo.rotate(bar, 2)), false, emptyList())
        assertTrue(b.fits(0, 0, 1, false) && b.fits(0, 0, 3, false))
        assertFalse(b.fits(0, 0, 0, false))
    }

    @Test fun shapeKeyReferenceWinsAndDecoysAreRefused() {
        val d = ShapeKeyMechanic as VxMechanicDef<ShapeKeyPuzzle, Any?, Any?>
        for (n in 1..15) {
            val p = puz(VxMechanic.SHAPE_KEY, n) as ShapeKeyPuzzle
            var s = d.newSession(p) as VxSession<ShapeKeyPuzzle, SkState, SkAct>
            val used = p.reference.map { it.key }.toSet()
            for (k in p.keys.indices - used) for (h in p.holes.indices) for (r in 0 until 4)
                assertNull("${p.id} decoy $k", s.apply(SkAct.Insert(k, h, r, false)))
            if (p.reference.size > 1) assertNull("second key into a taken hole", s.apply(SkAct.Insert(p.reference[1].key, p.reference[0].hole, p.reference[0].rot, p.reference[0].flip)))
            for (i in p.reference) s = s.apply(SkAct.Insert(i.key, i.hole, i.rot, i.flip)) ?: error(p.id)
            assertTrue(p.id, s.solved)
        }
    }

    // ---- Perfect Fit ----

    @Test fun perfectFitExtraPiecesAreNotRequired() {
        val d = PerfectFitMechanic as VxMechanicDef<PerfectFitPuzzle, Any?, Any?>
        var extras = 0
        for (n in 1..15) {
            val p = puz(VxMechanic.PERFECT_FIT, n) as PerfectFitPuzzle
            if (p.pieces.size > p.reference.size) extras++
            var s = d.newSession(p) as VxSession<PerfectFitPuzzle, PfState, PfAct>
            for ((i, pl) in p.reference) s = s.apply(PfAct.Place(i, pl)) ?: error("${p.id} piece $i")
            assertTrue(p.id, s.solved)
            val unused = p.pieces.indices.filter { it !in p.reference }
            assertTrue(unused.all { s.state.placed[it] == null })
        }
        assertEquals("D4 and D5 tasks carry extra pieces", 6, extras)
    }

    @Test fun perfectFitRespectsLimitsAndSupportsAlternatives() {
        val d = PerfectFitMechanic as VxMechanicDef<PerfectFitPuzzle, Any?, Any?>
        val p = puz(VxMechanic.PERFECT_FIT, 13) as PerfectFitPuzzle
        var s = d.newSession(p) as VxSession<PerfectFitPuzzle, PfState, PfAct>
        val first = p.reference.entries.first()
        s = s.apply(PfAct.Place(first.key, first.value))!!
        assertNull("same piece twice at the same place", s.apply(PfAct.Place(first.key, first.value)))
        assertNull("bad index", s.apply(PfAct.Place(99, first.value)))
        assertNull("far outside", s.apply(PfAct.Place(p.reference.keys.last(), Placement(0, false, 99, 99))))
        val d2 = puz(VxMechanic.PERFECT_FIT, 4) as PerfectFitPuzzle
        val alt = PerfectFitRules.search(d2, emptyMap(), 2, 200000)
        assertTrue("D2 has more than one correct arrangement", alt.solutions.size >= 2)
        for (sol in alt.solutions) {
            var t = d.newSession(d2) as VxSession<PerfectFitPuzzle, PfState, PfAct>
            for ((i, pl) in sol) t = t.apply(PfAct.Place(i, pl)) ?: error("alt")
            assertTrue(t.solved)
        }
    }

    // ---- Dissection ----

    @Test fun dissectionKeepsAreaAndHasTwoPhases() {
        val d = DissectionMechanic as VxMechanicDef<DissectionPuzzle, Any?, Any?>
        for (n in 1..15) {
            val p = puz(VxMechanic.DISSECTION, n) as DissectionPuzzle
            var s = d.newSession(p) as VxSession<DissectionPuzzle, DsState, DsAct>
            assertNull("no placing before the cut phase is finished", s.apply(DsAct.Place(0, p.refPlacement[0])))
            assertNull("cannot finish without a cut", s.apply(DsAct.Finish))
            for (c in p.refCuts) {
                s = s.apply(DsAct.Cut(c.piece, c.line)) ?: error("${p.id} cut")
                assertEquals(p.sourceArea, s.state.pieces.fold(Q2.ZERO) { t, q -> t + q.area })
            }
            assertEquals(p.refCuts.size + 1, s.state.pieces.size)
            if (p.refCuts.size == p.maxCuts) for (li in p.lines.indices) assertNull("cut limit", s.apply(DsAct.Cut(0, li)))
            s = s.apply(DsAct.Finish)!!
            assertNull("no more cuts in the assembly phase", s.apply(DsAct.Cut(0, p.refCuts[0].line)))
            for ((i, pl) in p.refPlacement.withIndex()) s = s.apply(DsAct.Place(i, pl)) ?: error("${p.id} place $i")
            assertTrue(p.id, s.solved)
        }
    }

    @Test fun dissectionRejectsDegenerateCutsAndAcceptsAlternativeCuts() {
        val d = DissectionMechanic as VxMechanicDef<DissectionPuzzle, Any?, Any?>
        val p = puz(VxMechanic.DISSECTION, 10) as DissectionPuzzle // D4: several working cuts
        val s = d.newSession(p) as VxSession<DissectionPuzzle, DsState, DsAct>
        assertNull(s.apply(DsAct.Cut(0, p.lines.size)))
        assertNull(s.apply(DsAct.Cut(3, 0)))
        val working = DissectionMechanic.workingSingleCuts(p)
        assertTrue(working.size >= 2)
        for (line in working) {
            var t = s.apply(DsAct.Cut(0, line))!!.apply(DsAct.Finish)!!
            val asm = DissectionRules.assemblyOf(p, t.state.pieces).solve(emptyMap(), 6000).solution!!
            for ((i, pl) in asm) t = t.apply(DsAct.Place(i, pl)) ?: error("alt cut $line")
            assertTrue(t.solved)
        }
    }

    // ---- hints, undo/reset and persistence for the four mechanics ----

    private val fresh = listOf(VxMechanic.TANGRAM, VxMechanic.SHAPE_KEY, VxMechanic.PERFECT_FIT, VxMechanic.DISSECTION)

    @Test fun hintLimitSurvivesUndoResetAndRestore() {
        for (m in fresh) for (n in listOf(2, 8, 14)) {
            val p = puz(m, n)
            val d = VisualExpansionCatalog.defOf(m) as VxMechanicDef<VxPuzzle, Any?, Any?>
            var s = d.newSession(p)
            var charged = 0
            repeat(5) { val a = s.requestHint(); if (a.charged) { charged++; s = a.session as VxSession<VxPuzzle, Any?, Any?> } }
            assertTrue("${p.id} hints=$charged", charged in 1..3)
            assertEquals(charged, s.hintsUsed)
            val first = d.rules.solution(p).first()
            val moved = s.apply(first)!!
            if (moved.solved) assertNull("a win is final", moved.undo())
            else {
                assertEquals(s.hintsUsed, moved.undo()!!.hintsUsed)
                assertEquals(s.hintsUsed, moved.reset()!!.hintsUsed)
            }
            val back = d.restore(p, moved.encode())!!
            assertEquals(s.hintsUsed, back.hintsUsed)
            assertEquals(moved.encode(), back.encode())
            // a hint never changes the board, never wins
            assertFalse(s.solved)
            assertEquals(d.rules.encode(p, d.rules.initial(p)), d.rules.encode(p, s.state))
        }
    }

    @Test fun newCatalogsAreUniqueDeterministicAndSolvable() {
        val sigs = HashSet<String>()
        for (m in fresh) {
            val d = VisualExpansionCatalog.defOf(m) as VxMechanicDef<VxPuzzle, Any?, Any?>
            for (p in VisualExpansionCatalog.puzzles(m)) {
                assertTrue(p.id, sigs.add(p.signature))
                assertEquals(emptyList<String>(), d.checkAny(p))
                var s = d.newSession(p)
                for (a in d.rules.solution(p)) s = s.apply(a) ?: error("${p.id} illegal solution")
                assertTrue(p.id, s.solved)
            }
        }
        assertEquals(60, sigs.size)
    }
}
