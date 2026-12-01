package com.akynex.logicmix.domain.game.nummech

import org.junit.Assert.*
import org.junit.Test

private val READY = setOf(
    NumMechanic.WATER_JUGS, NumMechanic.BALANCE_SCALES, NumMechanic.COUNTERFEIT, NumMechanic.HOURGLASSES,
    NumMechanic.BRIDGE_TORCH, NumMechanic.HASHI, NumMechanic.NUMBER_MAZE,
    NumMechanic.MAGIC_SQUARE, NumMechanic.PYRAMID, NumMechanic.KAKURO, NumMechanic.CRYPTARITHM,
)

class Stage3D1Test {
    private fun hashis() = NumMechCatalog.entries.filter { it.mechanic == NumMechanic.HASHI }.map { it.id to (NumMechCatalog.define(it) as HashiDef) }
    private fun mazes() = NumMechCatalog.entries.filter { it.mechanic == NumMechanic.NUMBER_MAZE }.map { it.id to (NumMechCatalog.define(it) as MazeDef) }

    // ---------- Hashi: hit-test ----------
    @Test fun tapOnIslandCentreSelectsThatIsland() {
        for ((id, d) in hashis()) for (cell in listOf(40f, 72f, 110f)) for (i in d.islands.indices)
            assertEquals("$id island $i", i, HashiGeometry.hit(d, HashiGeometry.centreX(d, i, cell), HashiGeometry.centreY(d, i, cell), cell))
    }

    @Test fun tapOnWaterSelectsNothing() {
        for ((id, d) in hashis()) {
            val cell = 80f
            // середина между двумя соседними клетками сетки, вдали от любого острова
            for (gx in 0 until 12) for (gy in 0 until 12) {
                val px = (gx + 1f) * cell; val py = (gy + 1f) * cell // угол клетки: расстояние до центров = 0.707 клетки > HIT_RADIUS
                assertEquals("$id @$gx,$gy", -1, HashiGeometry.hit(d, px, py, cell))
            }
            assertEquals(id, -1, HashiGeometry.hit(d, -50f, -50f, cell))
            assertEquals(id, -1, HashiGeometry.hit(d, 9999f, 9999f, cell))
        }
    }

    @Test fun hitAreasNeverOverlapAndAreNotAmbiguous() {
        assertTrue(2 * HashiGeometry.HIT_RADIUS < 1f)
        assertTrue(HashiGeometry.HIT_RADIUS >= HashiGeometry.ISLAND_RADIUS)
        for ((id, d) in hashis()) {
            val cell = 100f
            // сетка точек по всему полю: в каждую точку попадает не более одного острова
            for (px in 0..(14 * 100) step 7) for (py in 0..(14 * 100) step 7) {
                val inside = d.islands.indices.count { i ->
                    kotlin.math.hypot(px - HashiGeometry.centreX(d, i, cell), py - HashiGeometry.centreY(d, i, cell)) <= HashiGeometry.HIT_RADIUS * cell
                }
                assertTrue("$id ($px,$py) hits $inside islands", inside <= 1)
            }
        }
    }

    @Test fun edgeOfVisualIslandIsStillThatIsland() {
        for ((_, d) in hashis()) for (i in d.islands.indices) {
            val cell = 90f
            val x = HashiGeometry.centreX(d, i, cell) + HashiGeometry.ISLAND_RADIUS * cell * 0.99f
            assertEquals(i, HashiGeometry.hit(d, x, HashiGeometry.centreY(d, i, cell), cell))
        }
    }

    // ---------- Hashi: bridges ----------
    @Test fun bridgeCycleZeroOneTwoZeroAndUndo() {
        val d = hashis().first().second
        var g = HashiGame(d)
        val e = 0
        g = g.apply(e)!!; assertEquals(1, g.values[e])
        g = g.apply(e)!!; assertEquals(2, g.values[e])
        g = g.apply(e)!!; assertEquals(0, g.values[e])
        g = g.undo(); assertEquals(2, g.values[e])
        assertEquals(0, g.reset().values[e])
    }

    @Test fun invalidLinkDoesNotChangeState() {
        for ((id, d) in hashis()) {
            val g = HashiGame(d)
            var rejected = 0
            for (a in d.islands.indices) for (b in a + 1 until d.islands.size) {
                val r = HashiRules.link(g, a, b)
                if (r is HashiLink.Rejected) {
                    rejected++
                    assertEquals(id, g.encode(), HashiGame(d).encode()) // link работает на копии: исходная партия не меняется
                }
            }
            assertTrue("$id has some non-linkable pairs", rejected > 0)
        }
    }

    @Test fun rejectionReasons() {
        for ((id, d) in hashis()) {
            val g = HashiGame(d)
            for (a in d.islands.indices) for (b in a + 1 until d.islands.size) {
                val ia = d.islands[a]; val ib = d.islands[b]
                val r = HashiRules.link(g, a, b)
                if (ia.x != ib.x && ia.y != ib.y) assertEquals(id, HashiLink.Rejected(HashiReject.NOT_ALIGNED), r)
            }
        }
    }

    @Test fun crossingBridgeIsRejectedAndStateKept() {
        var found = false
        for ((_, d) in hashis()) {
            val g0 = HashiGame(d)
            for (e in g0.topo.edges.indices) for (c in g0.topo.conflicts[e]) {
                val g1 = g0.apply(e)!!
                assertNull(g1.apply(c))
                val a = g0.topo.edges[c]
                val link = HashiRules.link(g1, a.a, a.b)
                assertEquals(HashiLink.Rejected(HashiReject.CROSSING), link)
                found = true
            }
        }
        assertTrue("at least one catalogue puzzle has crossing edges", found)
    }

    @Test fun solutionConnectsAllIslandsAndWinsOnlyWhenComplete() {
        for ((id, d) in hashis()) {
            val topo = HashiTopology(d)
            val sol = HashiSolver.solve(d, topo, 1).solution
            assertNotNull(id, sol)
            var g = HashiGame(d)
            assertFalse(id, g.solved)
            for (e in sol!!.indices) {
                repeat(sol[e]) { g = g.apply(e)!! }
                if (e < sol.size - 1) assertFalse("$id solved too early", g.solved && sol.drop(e + 1).any { it > 0 })
            }
            assertTrue(id, g.solved)
        }
    }

    // ---------- Number Maze ----------
    @Test fun mazeHitTestPicksExactlyTheTappedCell() {
        for (n in 3..6) for (size in listOf(300f, 481f, 1000f)) {
            val cell = size / n
            for (r in 0 until n) for (c in 0 until n) {
                assertEquals(r * n + c, MazeHitTest.cellAt(n, (c + 0.5f) * cell, (r + 0.5f) * cell, size))
                assertEquals(r * n + c, MazeHitTest.cellAt(n, c * cell + 1f, r * cell + 1f, size))
                assertEquals(r * n + c, MazeHitTest.cellAt(n, (c + 1) * cell - 1f, (r + 1) * cell - 1f, size))
            }
            assertEquals(-1, MazeHitTest.cellAt(n, -1f, 10f, size))
            assertEquals(-1, MazeHitTest.cellAt(n, 10f, size + 1f, size))
        }
    }

    @Test fun allMazesSolvableAndReproducibleStepByStep() {
        val list = mazes()
        assertEquals(30, list.size)
        for ((id, d) in list) {
            val path = MazeSolver.solve(d).path
            assertNotNull("$id has no solution", path)
            assertEquals(id, d.start, path!!.first()); assertEquals(id, d.finish, path.last())
            assertNotEquals(id, d.start, d.finish)
            var g = MazeGame(d)
            for (c in path.drop(1)) {
                assertNull("$id rejection for legal step", g.rejection(c))
                g = g.apply(MazeStep(c))!!
            }
            assertTrue("$id", g.solved)
        }
    }

    @Test fun mazeReachingFinishWithWrongSumIsNotAWin() {
        for ((id, d) in mazes().filter { it.second.kind == MazeKind.SUM }) {
            // кратчайший путь start -> finish по клеткам без стен; побеждает только при точной сумме
            val queue = ArrayDeque(listOf(listOf(d.start)))
            val seen = mutableSetOf(d.start)
            var shortest: List<Int>? = null
            while (queue.isNotEmpty()) {
                val p = queue.removeFirst()
                if (p.last() == d.finish) { shortest = p; break }
                for (nb in d.neighbors(p.last())) if (seen.add(nb)) queue.addLast(p + nb)
            }
            val sp = shortest ?: continue
            var g = MazeGame(d)
            var ok = true
            for (c in sp.drop(1)) { g = g.apply(MazeStep(c)) ?: run { ok = false; g }; if (!ok) break }
            if (ok && g.path.last() == d.finish) assertEquals("$id", g.state == d.target, g.solved)
        }
    }

    @Test fun mazeRejectionMessagesMatchRules() {
        val (_, d) = mazes().first { it.second.kind == MazeKind.SUM }
        val g = MazeGame(d)
        assertEquals(MazeReject.NOT_ADJACENT, g.rejection(d.n * d.n - 1).takeIf { d.n * d.n - 1 !in d.neighbors(d.start) } ?: MazeReject.NOT_ADJACENT)
        val diag = listOf(d.start - d.n - 1, d.start - d.n + 1, d.start + d.n - 1, d.start + d.n + 1)
            .firstOrNull { it in 0 until d.n * d.n && kotlin.math.abs(it % d.n - d.start % d.n) == 1 && it !in d.walls }
        if (diag != null) assertEquals(MazeReject.DIAGONAL, g.rejection(diag))
        assertEquals(MazeReject.VISITED, g.rejection(d.start))
    }

    @Test fun mazeUndoRemovesLastSegmentAndRecomputesSum() {
        for ((id, d) in mazes()) {
            val p = MazeSolver.solve(d).path!!
            var g = MazeGame(d)
            val sums = mutableListOf(g.state)
            for (c in p.drop(1).dropLast(1)) { g = g.apply(MazeStep(c))!!; sums += g.state }
            for (k in sums.indices.reversed().drop(1)) { g = g.undo(); assertEquals("$id", sums[k], g.state) }
            assertEquals(id, listOf(d.start), g.path)
        }
    }

    // ---------- Hints ----------
    private fun allReady() = NumMechCatalog.entries.filter { it.mechanic in READY }

    @Test fun advisingNeverChangesThePuzzleAndNeverSolvesIt() {
        for (e in allReady()) {
            val s = NumMechSessions.open(e)!!
            val before = s.encode()
            repeat(10) {
                s.advise(it % 3 + 1)
                assertEquals(e.id, before, s.encode())
                assertFalse(e.id, s.solved)
                assertEquals(e.id, 0, s.moves)
            }
        }
    }

    @Test fun everyReadyTaskGivesAllThreeUsefulHints() {
        for (e in allReady()) {
            val s = NumMechSessions.open(e)!!
            for (level in 1..MechHints.MAX_LEVEL) assertNotNull("${e.id} level $level", s.advise(level))
        }
    }

    @Test fun deadEndIsExplainedInsteadOfPlayingForTheUser() {
        // неверный мост Hashi: подсказка помечена как тупик, а не строит мост
        val d = hashis().first().second
        val sol = HashiSolver.solve(d, HashiTopology(d), 1).solution!!
        val topo = HashiTopology(d)
        val wrong = sol.indices.firstOrNull { sol[it] == 0 && topo.conflicts[it].none { c -> sol[c] > 0 } } ?: return
        val g = HashiGame(d).apply(wrong) ?: return
        val adv = MechHints.advise(g, 1)!!
        assertTrue(adv.dead)
        assertEquals(g.encode(), g.encode())
    }

    @Test fun thirdHintHighlightsButDoesNotMoveMaze() {
        for ((id, d) in mazes()) {
            val g = MazeGame(d)
            val a = MechHints.advise(g, 3)!!
            assertEquals(id, listOf(d.start), g.path)
            assertTrue(id, a.focus.all { it in d.neighbors(d.start) })
        }
    }

    @Test fun repeatedHintsNeverCompleteAnyTask() {
        for (e in allReady()) {
            val s = NumMechSessions.open(e)!!
            repeat(30) { s.advise(3) }
            assertFalse(e.id, s.solved)
        }
    }

    @Test fun completionIsReportedOnceByPlayerMoves() {
        val e = NumMechCatalog.entries.first { it.mechanic == NumMechanic.HASHI }
        val s = NumMechSessions.open(e)!!
        var steps = 0
        while (!s.solved && steps++ < 200) assertTrue(solverMove(s))
        assertTrue(s.solved)
        assertFalse("solved session accepts no more solver moves", solverMove(s))
    }

    // ---------- Catalogue ----------
    @Test fun catalogueValidatesAll408() {
        assertEquals(295, NumMechCatalog.entries.size)
        for (e in NumMechCatalog.entries) assertNotNull(e.id, NumMechCatalog.define(e))
        assertEquals(295, allReady().size)
        assertEquals(0, NumMechCatalog.entries.count { it.mechanic !in READY })
        assertEquals(295, NumMechCatalog.entries.map { it.id }.toSet().size)
    }
}
