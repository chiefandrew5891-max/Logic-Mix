package com.akynex.logicmix.domain.visual.x

import com.akynex.logicmix.domain.hint.HintDenial
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Stage 5B.3: Ancient Rings, Untangle, Mosaic and the time-bounded Tangram hint search. */
@Suppress("UNCHECKED_CAST")
class CombinatorialMechanicsTest {
    private val ms = listOf(VxMechanic.RINGS, VxMechanic.UNTANGLE, VxMechanic.MOSAIC)
    private fun def(m: VxMechanic) = VisualExpansionCatalog.defOf(m) as VxMechanicDef<VxPuzzle, Any?, Any?>
    private fun <T : VxPuzzle> puz(m: VxMechanic, n: Int) = VisualExpansionCatalog.puzzles(m)[n - 1] as T

    // ---- Ancient Rings ----

    private fun ring(sym: List<Int>, fixed: Boolean = false) = RingSpec(sym.size, sym, fixed)

    private fun frame(n: Int = 12) = ring(List(n) { 0 }, true)

    private val twelve = listOf(1, 2, 3, 1, 2, 3, 1, 2, 3, 1, 2, 3)

    @Test fun independentRingsTurnAloneAndFixedRingsNever() {
        val p = RingsPuzzle("t", 1, 1, listOf(frame(), ring(listOf(1, 2, 3, 4, 5, 1, 2, 3, 4, 5, 1, 2).take(12)), ring(listOf(1, 2, 3, 1, 2, 3))), emptyList(), 6, listOf(0, 0, 0))
        assertEquals(listOf(0, 1, 0), RingsRules.turned(p, listOf(0, 0, 0), 1, 1))
        assertEquals(listOf(0, 11, 0), RingsRules.turned(p, listOf(0, 0, 0), 1, -1))
        assertEquals(listOf(0, 0, 5), RingsRules.turned(p, listOf(0, 0, 0), 2, -1))
        assertNull(RingsRules.turned(p, listOf(0, 0, 0), 0, 1))
        assertNull(RingsRules.turned(p, listOf(0, 0, 0), 1, 2))
    }

    @Test fun linkedRingsMoveTogetherWithRatioAndDirection() {
        val gear = RingLink(1, 2, 1, -1)
        val p = RingsPuzzle("t", 4, 1, listOf(frame(), ring(twelve), ring(listOf(1, 2, 3, 1, 2, 3))), listOf(gear), 6, listOf(0, 0, 0))
        assertEquals(listOf(0, 1, 5), RingsRules.turned(p, listOf(0, 0, 0), 1, 1))
        assertEquals(listOf(0, 11, 1), RingsRules.turned(p, listOf(0, 0, 0), 1, -1))
        // the follower does not drive the driver, links are not transitive
        assertEquals(listOf(0, 0, 1), RingsRules.turned(p, listOf(0, 0, 0), 2, 1))
        assertEquals(listOf(1, 2), p.movedBy(1))
        // one driver step = 30 degrees, one follower step = 60 degrees: ratio 2:1 in angle, opposite direction
        assertEquals(30.0, p.stepDegrees(1), 1e-9); assertEquals(60.0, p.stepDegrees(2), 1e-9)
        assertEquals(2 to 1, p.ratio(gear))
        assertEquals(90.0, p.degreesOf(1, 3), 1e-9)
    }

    @Test fun solutionIsReachableAndShortest() {
        val p = RingsPuzzle("t", 4, 1, listOf(frame(), ring(listOf(1, 2, 3, 4, 5, 1, 2, 3, 4, 5, 1, 2)), ring(listOf(1, 2, 3, 1, 2, 3))), listOf(RingLink(1, 2, 1, 1)), 6, listOf(2, 3, 0))
        val path = RingsRules.path(p, p.start)!!
        var s = RgState(p.start)
        for (a in path) s = RingsRules.apply(p, s, a)!!
        assertTrue(RingsRules.isSolved(p, s))
        // no shorter route: every state reachable with fewer moves is not solved
        var frontier = setOf(p.start)
        repeat(path.size - 1) {
            assertTrue(frontier.none { RingsRules.isSolved(p, RgState(it)) })
            frontier = frontier.flatMap { o -> p.rings.indices.filter { !p.rings[it].fixed }.flatMap { r -> listOf(1, -1).map { d -> RingsRules.turned(p, o, r, d)!! } } }.toSet()
        }
    }

    @Test fun symmetricPatternsHaveAlternativeSolutions() {
        val anchor = RingSpec(12, listOf(0, 1, 2, 3, 4, 5, 0, 1, 2, 3, 4, 5), true)
        val p = RingsPuzzle("t", 1, 1, listOf(anchor, ring(twelve)), emptyList(), 6, listOf(0, 1))
        val solved = RingsRules.solvedStates(p).count { it }
        assertEquals(4, solved) // turning by 3 segments gives the same picture
        for (off in listOf(0, 3, 6, 9)) assertTrue(RingsRules.isSolved(p, RgState(listOf(0, off))))
        assertFalse(RingsRules.isSolved(p, RgState(listOf(0, 1))))
        assertEquals(1, RingsRules.path(p, p.start)!!.size)
    }

    @Test fun ringsStateRoundTripRejectsBadData() {
        val p = puz<RingsPuzzle>(VxMechanic.RINGS, 14)
        val s = RingsRules.initial(p)
        assertEquals(s, RingsRules.decode(p, RingsRules.encode(p, s)))
        assertNull(RingsRules.decode(p, "1,2"))
        assertNull(RingsRules.decode(p, "x," + p.rings.drop(1).joinToString(",") { "0" }))
        assertNull(RingsRules.decode(p, (listOf(1) + p.rings.drop(1).map { 0 }).joinToString(",")))
        assertNull(RingsRules.decode(p, (listOf(0) + p.rings.drop(1).map { 99 }).joinToString(",")))
    }

    @Test fun ringsDifficultyIsStructural() {
        val ps = VisualExpansionCatalog.puzzles(VxMechanic.RINGS) as List<RingsPuzzle>
        assertTrue(ps.filter { it.difficulty <= 3 }.all { it.links.isEmpty() })
        assertTrue(ps.filter { it.difficulty >= 4 }.all { it.links.isNotEmpty() })
        assertTrue(ps.filter { it.difficulty == 5 }.all { p -> p.links.size >= 3 && p.links.any { it.sign < 0 } })
        for (p in ps) assertTrue(p.id, RingsRules.path(p, p.start)!!.size >= 3)
    }

    // ---- Untangle ----

    private fun graph(edges: List<Pair<Int, Int>>, pts: List<Pair<Int, Int>>, fixed: Set<Int> = emptySet(), ref: List<Pair<Int, Int>> = pts) =
        UntanglePuzzle("t", 1, 1, edges.map { it.first }, edges.map { it.second }, fixed, pts.map { it.first }, pts.map { it.second }, ref.map { it.first }, ref.map { it.second })

    private fun conflict(p: UntanglePuzzle, e: Int, f: Int) = UntangleRules.pairConflict(p, p.startX, p.startY, e, f)

    @Test fun crossingEdgesAreDetectedAndSharedEndpointsAreNot() {
        val x = graph(listOf(0 to 1, 2 to 3), listOf(100 to 100, 500 to 500, 100 to 500, 500 to 100))
        assertTrue(conflict(x, 0, 1))
        val v = graph(listOf(0 to 1, 0 to 2), listOf(100 to 100, 500 to 100, 100 to 500))
        assertFalse(conflict(v, 0, 1)) // common endpoint only
        val apart = graph(listOf(0 to 1, 2 to 3), listOf(100 to 100, 300 to 100, 100 to 300, 300 to 300))
        assertFalse(conflict(apart, 0, 1))
        val touch = graph(listOf(0 to 1, 2 to 3), listOf(100 to 100, 500 to 100, 300 to 100, 300 to 400)) // T junction on an inner point
        assertTrue(conflict(touch, 0, 1))
    }

    @Test fun collinearOverlapsAndDegenerateConfigurations() {
        val shared = graph(listOf(0 to 1, 0 to 2), listOf(100 to 100, 300 to 100, 500 to 100)) // same ray from the shared node
        assertTrue(conflict(shared, 0, 1))
        val opposite = graph(listOf(0 to 1, 0 to 2), listOf(300 to 100, 100 to 100, 500 to 100))
        assertFalse(conflict(opposite, 0, 1))
        val overlap = graph(listOf(0 to 1, 2 to 3), listOf(100 to 100, 300 to 100, 200 to 100, 400 to 100))
        assertTrue(conflict(overlap, 0, 1))
        val gap = graph(listOf(0 to 1, 2 to 3), listOf(100 to 100, 200 to 100, 300 to 100, 400 to 100))
        assertFalse(conflict(gap, 0, 1))
        // a node lying on a foreign edge (or within its radius) is a conflict, a clear node is not
        val on = graph(listOf(0 to 1), listOf(100 to 300, 500 to 300, 300 to 310))
        assertTrue(UntangleRules.nodeHits(on, on.startX, on.startY, 2, 0))
        val clear = graph(listOf(0 to 1), listOf(100 to 300, 500 to 300, 300 to 340))
        assertFalse(UntangleRules.nodeHits(clear, clear.startX, clear.startY, 2, 0))
        val beyond = graph(listOf(0 to 1), listOf(100 to 300, 500 to 300, 600 to 300))
        assertFalse(UntangleRules.nodeHits(beyond, beyond.startX, beyond.startY, 2, 0))
        assertEquals(1, UntangleRules.fullCount(on, on.startX, on.startY))
    }

    @Test fun movesRespectBoundsFixedNodesAndNodeOverlap() {
        val p = graph(listOf(0 to 1, 2 to 3), listOf(100 to 100, 500 to 500, 100 to 500, 500 to 100), fixed = setOf(0))
        val s = UntangleRules.initial(p)
        assertEquals(1, s.conflicts)
        assertNull(UntangleRules.apply(p, s, UgAct.Move(0, 300, 300))) // fixed
        assertNull(UntangleRules.apply(p, s, UgAct.Move(1, -5, 300))) // outside the board
        assertNull(UntangleRules.apply(p, s, UgAct.Move(1, 1000, 1000)))
        assertNull(UntangleRules.apply(p, s, UgAct.Move(1, 110, 110))) // on top of node 0
        assertNull(UntangleRules.apply(p, s, UgAct.Move(1, 500, 500))) // no change
        assertNotNull(UntangleRules.apply(p, s, UgAct.Move(1, 160, 100))) // exactly 2r away is allowed? 60 >= 56
        assertNull(UntangleRules.apply(p, s, UgAct.Move(1, 140, 100)))
    }

    @Test fun incrementalConflictCountMatchesFullRecount() {
        val rnd = Random(7)
        for (n in listOf(3, 6, 9, 12, 15)) {
            val p = puz<UntanglePuzzle>(VxMechanic.UNTANGLE, n)
            var s = UntangleRules.initial(p)
            repeat(80) {
                val v = rnd.nextInt(p.nodeCount)
                val next = UntangleRules.apply(p, s, UgAct.Move(v, 28 + rnd.nextInt(945), 28 + rnd.nextInt(945))) ?: return@repeat
                s = next
                assertEquals(UntangleRules.fullCount(p, s.xs, s.ys), s.conflicts)
            }
        }
    }

    @Test fun anyConflictFreeLayoutWinsNotOnlyTheReference() {
        val p = graph(listOf(0 to 1, 2 to 3), listOf(100 to 100, 500 to 500, 100 to 500, 500 to 100), ref = listOf(100 to 100, 500 to 500, 100 to 500, 100 to 900))
        assertEquals(0, UntangleRules.fullCount(p, p.refX, p.refY))
        val s = UntangleRules.apply(p, UntangleRules.initial(p), UgAct.Move(3, 900, 900))!!
        assertTrue(UntangleRules.isSolved(p, s))
        assertTrue(s.xs[3] != p.refX[3])
        assertEquals(listOf(0 to 1), UntangleRules.crossings(p, UntangleRules.initial(p)).let { listOf(it.single()) })
    }

    @Test fun untangleGeneratedGraphsArePlanarConnectedAndFixedNodesStay() {
        for (p in VisualExpansionCatalog.puzzles(VxMechanic.UNTANGLE) as List<UntanglePuzzle>) {
            assertEquals(p.id, 0, UntangleRules.fullCount(p, p.refX, p.refY))
            assertTrue(UntangleRules.initial(p).conflicts > 0)
            assertTrue(p.fixed.all { p.startX[it] == p.refX[it] && p.startY[it] == p.refY[it] })
            assertEquals(if (p.difficulty >= 4) 3 else 0, p.fixed.size)
            assertEquals((0 until p.edgeCount).toSet(), (0 until p.nodeCount).flatMap { p.edgesOfNode(it) }.toSet())
        }
    }

    @Test fun untangleHintsFollowTheCurrentPosition() {
        val p = puz<UntanglePuzzle>(VxMechanic.UNTANGLE, 7)
        val s0 = UntangleRules.initial(p)
        val h1 = UntangleRules.hint(p, s0, 1)!!
        assertTrue(h1.key == "untg.hint.crossing" || h1.key == "untg.hint.overlap")
        val h2 = UntangleRules.hint(p, s0, 2)
        if (h2 != null) assertTrue(h2.items.single() !in p.fixed)
        var s = s0
        for (a in UntangleRules.solution(p)) s = UntangleRules.apply(p, s, a)!!
        assertNull(UntangleRules.hint(p, s, 1))
    }

    // ---- Mosaic ----

    private fun e(sym: Int, col: Int = 0, pol: Int = 0) = MosEdge.code(sym, col, pol)

    @Test fun borderCompatibilityHonoursTheMask() {
        assertTrue(MosEdge.compat(e(1, 2), e(1, 2), MosEdge.SYMBOL or MosEdge.COLOR))
        assertFalse(MosEdge.compat(e(1, 2), e(1, 3), MosEdge.SYMBOL or MosEdge.COLOR))
        assertTrue(MosEdge.compat(e(1, 2), e(1, 3), MosEdge.SYMBOL)) // colour is decoration here
        assertFalse(MosEdge.compat(e(1), e(2), MosEdge.SYMBOL))
        val dir = MosEdge.SYMBOL or MosEdge.DIRECTION
        assertTrue(MosEdge.compat(e(1, 0, 1), e(1, 0, 2), dir))
        assertFalse(MosEdge.compat(e(1, 0, 1), e(1, 0, 1), dir))
        assertFalse(MosEdge.compat(e(1, 0, 0), e(1, 0, 0), dir))
    }

    private val domino = { tiles: List<List<Int>>, rot: Boolean, mir: Boolean, mask: Int ->
        MosaicPuzzle("t", 2, 1, MosKind.SQUARE, 1, 2, mask, rot, mir, tiles, emptySet(), emptySet(), listOf(0, 0))
    }

    @Test fun rotationAndMirrorTransformTheBorders() {
        val t = listOf(e(1), e(2, 0, 1), e(3), e(4, 0, 2))
        val p = domino(listOf(t, t), true, true, MosEdge.SYMBOL)
        assertEquals(t, p.edges(0, 0, 0).toList())
        assertEquals(listOf(t[3], t[0], t[1], t[2]), p.edges(0, 1, 0).toList())
        assertEquals(listOf(t[2], t[3], t[0], t[1]), p.edges(0, 2, 0).toList())
        // mirror: order reversed and polarities swapped
        assertEquals(listOf(MosEdge.negate(t[3]), MosEdge.negate(t[2]), MosEdge.negate(t[1]), MosEdge.negate(t[0])), p.edges(0, 0, 1).toList())
        for (r in 0 until 4) for (f in 0..1) assertEquals(t.map { MosEdge.polarity(it) }.sorted().let { l -> if (f == 1) l.map { if (it == 1) 2 else if (it == 2) 1 else 0 }.sorted() else l }, p.edges(0, r, f).map { MosEdge.polarity(it) }.sorted())
    }

    @Test fun wrongConnectionsAreCountedAndRightOnesWin() {
        val left = listOf(e(0), e(1), e(2), e(3))
        val right = listOf(e(4), e(5), e(0), e(6)) // west side (index 2) fits the east side of "left"
        val p = domino(listOf(left, right), true, false, MosEdge.SYMBOL)
        var s = MosaicRules.initial(p)
        s = MosaicRules.apply(p, s, MsAct.Place(0, 0, 0, 0))!!
        val bad = MosaicRules.apply(p, s, MsAct.Place(1, 1, 1, 0))!!
        assertEquals(1, bad.conflicts); assertFalse(MosaicRules.isSolved(p, bad))
        val good = MosaicRules.apply(p, s, MsAct.Place(1, 1, 0, 0))!!
        assertEquals(0, good.conflicts); assertTrue(MosaicRules.isSolved(p, good))
        assertEquals("mos.hint.mismatch", MosaicRules.hint(p, bad, 1)!!.key)
        assertEquals(listOf(0, 1), MosaicRules.hint(p, bad, 1)!!.items)
        assertNull(MosaicRules.apply(p, s, MsAct.Place(0, 1, 0, 0))) // tile already used
        assertNull(MosaicRules.apply(p, s, MsAct.Place(1, 0, 0, 0))) // cell occupied
        assertNull(MosaicRules.apply(p, s, MsAct.Place(1, 1, 0, 1))) // mirror not allowed
        assertNull(MosaicRules.apply(p, s, MsAct.Remove(1)))
        assertEquals(MosaicRules.initial(p), MosaicRules.apply(p, s, MsAct.Remove(0)))
    }

    @Test fun interchangeablePiecesGiveAlternativeSolutions() {
        val same = List(4) { e(1) }
        val p = domino(listOf(same, same), true, false, MosEdge.SYMBOL)
        var a = MosaicRules.initial(p); var b = a
        a = MosaicRules.apply(p, MosaicRules.apply(p, a, MsAct.Place(0, 0, 0, 0))!!, MsAct.Place(1, 1, 3, 0))!!
        b = MosaicRules.apply(p, MosaicRules.apply(p, b, MsAct.Place(1, 0, 2, 0))!!, MsAct.Place(0, 1, 1, 0))!!
        assertTrue(MosaicRules.isSolved(p, a)); assertTrue(MosaicRules.isSolved(p, b)); assertTrue(a != b)
    }

    @Test fun tilingsAreSymmetricAndHaveTheRightShapes() {
        val grids = listOf(MosGrids.build(MosKind.SQUARE, 3, 4) to 12, MosGrids.build(MosKind.TRIANGLE, 3, 4) to 12, MosGrids.build(MosKind.HEX, 1, 0) to 7, MosGrids.build(MosKind.HEX, 2, 0) to 19)
        for ((g, n) in grids) {
            assertEquals(n, g.size)
            for (c in 0 until g.size) for (s in 0 until g.sides) {
                val nb = g.adjCell[c][s]
                if (nb >= 0) { assertEquals(c, g.adjCell[nb][g.adjSide[c][s]]); assertEquals(s, g.adjSide[nb][g.adjSide[c][s]]) }
            }
        }
        // a hex in the middle of radius 1 touches all six, a corner hex only three
        assertEquals(6, MosGrids.build(MosKind.HEX, 1, 0).adjCell.maxOf { row -> row.count { it >= 0 } })
        assertEquals(3, MosGrids.build(MosKind.HEX, 1, 0).adjCell.minOf { row -> row.count { it >= 0 } })
        val kinds = (VisualExpansionCatalog.puzzles(VxMechanic.MOSAIC) as List<MosaicPuzzle>).map { it.kind }.toSet()
        assertEquals(MosKind.entries.toSet(), kinds)
    }

    @Test fun mosaicDifficultyAndDecoys() {
        val ps = VisualExpansionCatalog.puzzles(VxMechanic.MOSAIC) as List<MosaicPuzzle>
        for (p in ps) {
            assertTrue(p.id, p.extra.none { t -> p.ref.any { p.tileOf(it) == t } })
            assertEquals(p.cellCount + p.extra.size, p.tileCount)
            assertTrue(p.id, MosaicRules.conflictPairs(p, p.ref).isEmpty())
            assertEquals(p.mirror, p.ref.any { p.flipOf(it) == 1 })
        }
        assertTrue(ps.filter { it.difficulty == 1 }.none { it.rotatable })
        assertTrue(ps.filter { it.difficulty >= 4 }.all { it.extra.size >= 2 })
        assertTrue(ps.filter { it.difficulty >= 3 }.all { it.fixed.size >= 2 })
        assertEquals(setOf(15), ps.filter { it.mirror }.map { VxMechanic.parseId(it.id)!!.second }.toSet())
        assertTrue(ps.filter { it.difficulty >= 4 }.all { it.mask and MosEdge.DIRECTION != 0 })
    }

    @Test fun mosaicHintsGuideFromTheCurrentBoardAndDetectDeadEnds() {
        val p = puz<MosaicPuzzle>(VxMechanic.MOSAIC, 8)
        val s0 = MosaicRules.initial(p)
        val c = MosaicRules.hint(p, s0, 1)!!; val t = MosaicRules.hint(p, s0, 2)!!; val r = MosaicRules.hint(p, s0, 3)!!
        assertEquals("mos.hint.cell", c.key); assertEquals("mos.hint.tile", t.key); assertEquals("mos.hint.turn", r.key)
        val g = p.ref[c.items[0]]
        assertEquals(p.tileOf(g), t.items[1]); assertEquals(listOf(p.rotOf(g), p.flipOf(g)), r.params)
        // after a wrong placement the hint turns to the mismatch, never auto-plays
        val tile = (0 until p.tileCount).first { it !in MosaicRules.usedTiles(p, s0.cells) }
        var bad: MsState? = null
        loop@ for (cell in 0 until p.cellCount) if (s0.cells[cell] < 0) for (rot in 0 until p.sides) {
            val n = MosaicRules.apply(p, s0, MsAct.Place(tile, cell, rot, 0)); if (n != null && n.conflicts > 0) { bad = n; break@loop }
        }
        if (bad != null) assertEquals("mos.hint.mismatch", MosaicRules.hint(p, bad, 1)!!.key)
    }

    // ---- all three ----

    @Test fun newMechanicsAreInTheCatalogButNotInTheGamePool() {
        for (m in ms) {
            val ps = VisualExpansionCatalog.puzzles(m)
            assertEquals(15, ps.size)
            assertEquals(ps.size, ps.map { it.signature }.toSet().size)
            assertTrue(ps.all { def(m).checkAny(it).isEmpty() })
            assertEquals(mapOf(1 to 3, 2 to 3, 3 to 3, 4 to 3, 5 to 3), ps.groupingBy { it.difficulty }.eachCount())
        }
        assertEquals(165, VisualExpansionCatalog.all.size)
        assertEquals(11, VisualExpansionCatalog.implemented.size)
    }

    @Test fun hintLimitsUndoResetAndRestoreNeverReturnHints() {
        for (m in ms) for (n in listOf(2, 5, 8, 11, 14)) {
            val p = VisualExpansionCatalog.puzzles(m)[n - 1]
            val d = def(m)
            var s: VxSession<VxPuzzle, Any?, Any?> = d.newSession(p)
            repeat(5) { val a = s.requestHint(); if (a.charged) s = a.session as VxSession<VxPuzzle, Any?, Any?> }
            assertTrue(p.id, s.hintsUsed in 1..3)
            val used = s.hintsUsed
            val sol = d.rules.solution(p)
            s = s.apply(sol.first())!!
            assertEquals(used, (s.undo() ?: s).hintsUsed)
            assertEquals(used, (s.reset() ?: s).hintsUsed)
            val back = d.restore(p, s.encode())!!
            assertEquals(used, back.hintsUsed)
            assertEquals(s.encode(), back.encode())
            assertNull(d.restore(p, s.encode().dropLast(3) + "zz"))
        }
    }

    @Test fun sweepOf150SeedsPerNewMechanic() {
        for (m in ms) {
            val st = VxGenStats()
            assertEquals(emptyList<String>(), VisualExpansionCatalog.sweep(m, 150, st))
            println("SWEEP5B3 $m seeds=${st.seeds} accepted=${st.accepted} failed=${st.failed} rejectedAttempts=${st.rejectedTotal} ${st.rejected}")
            assertEquals(150, st.accepted); assertEquals(0, st.failed)
        }
    }

    // ---- Tangram: bounded fallback search ----

    @Test fun searchBudgetStopsByNodesTimeAndCancellation() {
        assertFalse(SearchBudget(3, 10_000).also { repeat(3) { _ -> assertTrue(it.tick()) } }.tick())
        var now = 0L
        val timed = SearchBudget(Int.MAX_VALUE, 50) { now }
        assertTrue(timed.tick())
        now = 49_000_000; assertTrue(timed.tick())
        now = 50_000_000; assertFalse(timed.tick()); assertTrue(timed.stopped)
        assertFalse(timed.tick()) // stays stopped
        val c = SearchBudget(Int.MAX_VALUE, 10_000); c.cancel()
        assertFalse(c.tick()); assertTrue(c.stopped)
    }

    @Test fun tangramSolverGivesUpOnAnExhaustedBudgetInsteadOfRunningOn() {
        val p = VisualExpansionCatalog.puzzles(VxMechanic.TANGRAM).last() as TangramPuzzle
        val out = p.assembly.solve(emptyMap(), 4000, SearchBudget(5, 10_000))
        assertTrue(out.gaveUp); assertNull(out.solution)
        val b = SearchBudget(Int.MAX_VALUE, 10_000); b.cancel()
        assertTrue(p.assembly.solve(emptyMap(), 4000, b).gaveUp)
    }

    @Test fun tangramSearchCanBeCancelledFromAnotherThread() {
        val p = VisualExpansionCatalog.puzzles(VxMechanic.TANGRAM).last() as TangramPuzzle
        val b = SearchBudget(Int.MAX_VALUE, 60_000)
        var out: SolveOut? = null
        val th = Thread { out = p.assembly.solve(emptyMap(), Int.MAX_VALUE, b) }
        th.start(); Thread.sleep(30); b.cancel(); th.join(5000)
        assertFalse(th.isAlive)
        assertTrue(out!!.solution != null || out!!.gaveUp)
    }

    @Test fun cancelledOrExhaustedHintSearchChargesNothing() {
        val d = def(VxMechanic.TANGRAM)
        for (p in VisualExpansionCatalog.puzzles(VxMechanic.TANGRAM)) {
            val s = d.newSession(p)
            val b = SearchBudget(Int.MAX_VALUE, 10_000); b.cancel()
            val a = s.requestHint(budget = b)
            assertFalse(a.charged); assertEquals(HintDenial.NOTHING_USEFUL, a.denial); assertEquals(0, a.session.hintsUsed)
        }
    }

    @Test fun tangramHintsStayFastForEveryPuzzle() {
        val d = def(VxMechanic.TANGRAM)
        for (p in VisualExpansionCatalog.puzzles(VxMechanic.TANGRAM)) {
            val t0 = System.nanoTime()
            var s: VxSession<VxPuzzle, Any?, Any?> = d.newSession(p)
            repeat(3) { val a = s.requestHint(budget = AssemblyHints.defaultBudget()); if (a.charged) s = a.session as VxSession<VxPuzzle, Any?, Any?> }
            val ms = (System.nanoTime() - t0) / 1_000_000
            assertTrue("${p.id} took ${ms}ms", ms < 2000)
            assertTrue(p.id, s.hintsUsed >= 1)
        }
    }
}
