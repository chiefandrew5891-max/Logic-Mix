package com.akynex.logicmix.domain.visual.dissect

import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.visual.x.Fit
import com.akynex.logicmix.domain.visual.x.Geo
import com.akynex.logicmix.domain.visual.x.Pl
import com.akynex.logicmix.domain.visual.x.Pt
import com.akynex.logicmix.domain.visual.x.Q2
import com.akynex.logicmix.domain.visual.x.SearchBudget
import com.akynex.logicmix.domain.visual.x.VxSession
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DissectTest {
    private val R = DissectRules
    private fun puzzle(i: Int) = DissectCatalog.puzzle(i)!!
    private fun run(p: DissectPuzzle, vararg acts: DAct): DState {
        var s = R.initial(p)
        for (a in acts) s = R.apply(p, s, a) ?: error("illegal $a")
        return s
    }

    @Test fun catalogHasFifteenVerifiedTasks() {
        assertEquals(15, DissectCatalog.specs.size)
        assertEquals(DissectCatalog.specs.size, DissectCatalog.specs.map { it.id }.toSet().size)
        for (d in 1..5) assertEquals(3, DissectCatalog.specs.count { it.difficulty == d })
        for (i in DissectCatalog.specs.indices) {
            val p = puzzle(i)
            assertEquals(p.id, emptyList<String>(), DissectGen.check(p))
            assertEquals(p.source.area, p.target.area)
        }
    }

    @Test fun cutConservesAreaAndKeepsConvexPieces() {
        for (i in DissectCatalog.specs.indices) {
            val p = puzzle(i)
            var s = R.initial(p)
            for (c in p.refCuts) {
                s = R.apply(p, s, DAct.Cut(c.piece, c.a, c.b))!!
                assertEquals(p.source.area, s.pieces.fold(Q2.ZERO) { t, q -> t + q.area })
            }
            for (a in s.pieces) {
                assertTrue(a.area.sign() > 0)
                for (b in s.pieces) if (a !== b) assertFalse(Geo.overlaps(a, b))
            }
        }
    }

    @Test fun invalidCutsAreRejected() {
        val p = puzzle(0) // parallelogram (0,0) (3,0) (4,3) (1,3), grid 1
        val s = R.initial(p)
        assertEquals(CutCheck.OK, R.checkCut(p, s, 0, Pt.of(1, 0), Pt.of(1, 3)))
        assertEquals(CutCheck.BAD_POINT, R.checkCut(p, s, 0, Pt.of(1, 0), Pt.of(1, 1))) // not a boundary point
        assertEquals(CutCheck.BAD_POINT, R.checkCut(p, s, 0, Pt.of(1, 0), Pt.of(1, 0)))
        assertEquals(CutCheck.SAME_EDGE, R.checkCut(p, s, 0, Pt.of(0, 0), Pt.of(3, 0))) // along one edge
        assertEquals(CutCheck.BAD_POINT, R.checkCut(p, s, 3, Pt.of(1, 0), Pt.of(1, 3)))
        val cut = run(p, DAct.Cut(0, Pt.of(1, 0), Pt.of(1, 3)))
        assertEquals(CutCheck.LIMIT, R.checkCut(p, cut, 0, Pt.of(0, 0), Pt.of(1, 3)))
        assertNull(R.apply(p, cut, DAct.Cut(0, Pt.of(0, 0), Pt.of(1, 3))))
        assertEquals(CutCheck.WRONG_PHASE, R.checkCut(p, run(p, DAct.Cut(0, Pt.of(1, 0), Pt.of(1, 3)), DAct.Finish), 0, Pt.of(0, 0), Pt.of(1, 3)))
    }

    @Test fun tinySlicesAreRejected() {
        val p = DissectCatalog.specs[8].let { DissectGen.build(it)!! } // house, grid 1
        // a sliver below 2 % of the sheet is refused even if it lies on the grid
        val big = DissectPuzzle("t", 3, 1, "t", Geo.poly(0, 0, 100, 0, 100, 100, 0, 100), p.target, 100, 3, listOf(0), false, emptyList(), emptyList())
        assertEquals(CutCheck.TOO_SMALL, R.checkChord(big, listOf(big.source), 0, Pt.of(1, 0), Pt.of(0, 1)))
    }

    @Test fun referenceSolutionWinsAndAlternativeCutsAreAccepted() {
        for (i in DissectCatalog.specs.indices) {
            val p = puzzle(i)
            var s = R.initial(p)
            for (a in R.solution(p)) s = R.apply(p, s, a)!!
            assertTrue(p.id, R.isSolved(p, s))
        }
        // an unrecorded cut (x = 3 instead of x = 1) also solves vd-001
        val q = puzzle(0)
        val alt = run(q, DAct.Cut(0, Pt.of(3, 0), Pt.of(3, 3)), DAct.Finish)
        assertEquals(Verdict.FOUND, R.assemblable(q, alt.pieces, SearchBudget(100000, 2000)))
        val done = R.apply(q, R.apply(q, alt, DAct.Place(0, Pl(0, false, Pt.of(1, 0))))!!, DAct.Place(1, Pl(0, false, Pt.of(-2, 0))))!!
        assertTrue(R.isSolved(q, done))
    }

    @Test fun wrongOrOverlappingPlacementsAreRejected() {
        val p = puzzle(0)
        val s = run(p, DAct.Cut(0, Pt.of(1, 0), Pt.of(1, 3)), DAct.Finish)
        val ref = p.refPlacement
        val ok = R.apply(p, s, DAct.Place(0, ref[0]))!!
        assertNull(R.apply(p, ok, DAct.Place(1, ref[0]))) // same spot: overlap
        assertTrue(R.diagnose(p, ok, 1, ref[0]) != Fit.OK)
        assertEquals(Fit.OUTSIDE, R.diagnose(p, s, 1, Pl(0, false, Pt.of(50, 50))))
        assertNull(R.apply(p, s, DAct.Place(0, Pl(2, false, ref[0].t)))) // rotation not allowed at D1
        assertNull(R.apply(p, s, DAct.Place(0, Pl(0, true, ref[0].t)))) // no mirror in this task
        assertFalse(R.isSolved(p, ok))
    }

    @Test fun rotationIsExactAndRespectsTheRules() {
        val p = puzzle(4) // triangle -> rectangle, 180 degree turn needed
        val s = run(p, DAct.Cut(0, Pt.of(0, 3), Pt.of(4, 3)), DAct.Finish)
        assertNull(R.apply(p, s, DAct.Turn(0, 2, false)))
        val t = R.apply(p, s, DAct.Turn(0, 4, false))!!
        assertEquals(4, t.rotOf(0))
        assertNull(R.apply(p, t, DAct.Turn(0, 4, false)))
        val big = Geo.rotate(Geo.rotate(s.pieces[0], 4), 4)
        assertEquals(Geo.key(s.pieces[0]), Geo.key(big))
        assertEquals(s.pieces[0].area, Geo.rotate(s.pieces[0], 1).area)
    }

    @Test fun backReturnsToCuttingAndHintsAreNeverRefunded() {
        val p = puzzle(0)
        val session = DissectGen.newSession(p)
        val s1 = session.apply(DAct.Cut(0, Pt.of(1, 0), Pt.of(1, 3)))!!.apply(DAct.Finish)!!
        assertTrue(s1.state.assembling)
        val h = s1.requestHint(HintPermit.Local, SearchBudget(100000, 2000))
        assertNotNull(h.hint)
        @Suppress("UNCHECKED_CAST")
        val s2 = h.session as VxSession<DissectPuzzle, DState, DAct>
        val back = s2.apply(DAct.Back)!!
        assertFalse(back.state.assembling)
        assertEquals(1, back.issued.size)
        val reset = back.reset()!!
        assertEquals(1, reset.issued.size)
        val undone = back.undo()!!
        assertEquals(1, undone.issued.size)
    }

    @Test fun hintLimitIsThree() {
        val p = puzzle(8)
        var s: VxSession<*, *, *> = DissectGen.newSession(p)
        var got = 0
        repeat(6) {
            val r = s.requestHint(HintPermit.Local, SearchBudget(100000, 2000))
            s = r.session
            if (r.charged) got++
        }
        assertEquals(3, got)
    }

    @Test fun saveRestoreRoundTripAndGarbage() {
        val p = puzzle(7)
        var s = DissectGen.newSession(p)
        for (a in R.solution(p)) s = s.apply(a)!!
        val raw = s.encode()
        val back = DissectGen.restore(p, raw)!!
        assertEquals(raw, back.encode())
        assertTrue(back.solved)
        assertNull(DissectGen.restore(p, "garbage"))
        assertNull(DissectGen.restore(p, raw.replace("1,2", "9,9")))
        assertNull(R.decode(p, "0:1,1:2,2//"))
        assertNull(R.decode(p, "///"))
    }

    @Test fun generatorIsDeterministic() {
        for (d in 3..5) {
            val a = DissectGen.generateOnce(d, Random(7), "t", 1)
            val b = DissectGen.generateOnce(d, Random(7), "t", 1)
            assertEquals(a.puzzle?.signature, b.puzzle?.signature)
        }
        assertEquals(DissectGen.build(DissectCatalog.specs[12])!!.signature, DissectGen.build(DissectCatalog.specs[12])!!.signature)
    }

    @Test fun searchIsBoundedAndCancellable() {
        val p = puzzle(14)
        var s = R.initial(p)
        for (c in p.refCuts) s = R.apply(p, s, DAct.Cut(c.piece, c.a, c.b))!!
        val b = SearchBudget(10, 10_000)
        val t0 = System.nanoTime()
        val v = R.assemblable(p, s.pieces, b)
        assertTrue(v != Verdict.NOT_FOUND || !b.stopped)
        val c = SearchBudget(1_000_000, 10_000).also { it.cancel() }
        assertEquals(Verdict.UNKNOWN, R.assemblable(p, s.pieces, c))
        assertTrue((System.nanoTime() - t0) < 5_000_000_000L)
    }

    @Test fun snapFindsOnlyLegalPlacements() {
        val p = puzzle(0)
        val s = run(p, DAct.Cut(0, Pt.of(1, 0), Pt.of(1, 3)), DAct.Finish)
        val want = p.refPlacement[0].t
        val pl = R.snap(p, s, 0, 0, false, want.x.toDouble() + 0.2, want.y.toDouble() - 0.1, 0.6)
        assertNotNull(pl)
        assertEquals(Fit.OK, R.diagnose(p, s, 0, pl!!))
        assertNull(R.snap(p, s, 0, 0, false, 40.0, 40.0, 0.6))
    }

    @Test fun cutPointsStayOnTheLattice() {
        val p = puzzle(2)
        val pts = R.gridPoints(p.source, 1)
        assertEquals(14, pts.size) // rectangle 4 x 3: 4 + 3 + 4 + 3 boundary points
        assertEquals(pts.size, pts.toSet().size)
    }
}
