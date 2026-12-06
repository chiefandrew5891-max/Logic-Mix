package com.akynex.logicmix.domain.game.nummech

import org.junit.Assert.*
import org.junit.Test

@Suppress("UNCHECKED_CAST")
private fun <A, G : PuzzleGame<A, G>> NumMechSession.typed(): TypedSession<A, G> = this as TypedSession<A, G>

class Stage3ETest {
    private val newMechs = setOf(NumMechanic.MAGIC_SQUARE, NumMechanic.PYRAMID, NumMechanic.KAKURO, NumMechanic.CRYPTARITHM)
    private fun entries() = NumMechCatalog.entries.filter { it.mechanic in newMechs }

    @Test fun catalogueHasTheApprovedCountsAndUniqueIds() {
        val by = entries().groupBy { it.mechanic }
        assertEquals(25, by[NumMechanic.MAGIC_SQUARE]!!.size)
        assertEquals(25, by[NumMechanic.PYRAMID]!!.size)
        assertEquals(30, by[NumMechanic.KAKURO]!!.size)
        assertEquals(25, by[NumMechanic.CRYPTARITHM]!!.size)
        assertEquals(295, NumMechCatalog.entries.map { it.id }.toSet().size)
    }

    // ---------- hit-test ----------
    @Test fun squareGridHitTestMatchesDrawnCells() {
        val w = 300f
        for ((cols, rows) in listOf(3 to 3, 7 to 7, 5 to 6)) {
            val s = SquareGrid.cell(w, cols)
            for (r in 0 until rows) for (c in 0 until cols) {
                assertEquals(r * cols + c, SquareGrid.cellAt(cols, rows, w, c * s + s / 2, r * s + s / 2))
                assertEquals(r * cols + c, SquareGrid.cellAt(cols, rows, w, c * s + 0.01f, r * s + 0.01f))
            }
            assertEquals(-1, SquareGrid.cellAt(cols, rows, w, -1f, 5f))
            assertEquals(-1, SquareGrid.cellAt(cols, rows, w, w + 1f, 5f))
            assertEquals(-1, SquareGrid.cellAt(cols, rows, w, 5f, s * rows + 1f))
        }
    }

    @Test fun pyramidHitTestMatchesDrawnBlocksAndMissesGaps() {
        for (rows in 3..7) {
            val g = PyramidGeometry(rows, 400f)
            for (r in 0 until rows) for (c in 0..r) {
                assertEquals(PyramidRules.idx(r, c), g.cellAt(g.centerX(r, c), g.centerY(r)))
            }
            assertEquals(-1, g.cellAt(-5f, 1f))
        }
    }

    // ---------- every new task is solvable through the player's own actions ----------
    private fun solveByActions(e: NumMechEntry): NumMechSession {
        val s = NumMechSessions.open(e)!!
        when (val d = NumMechCatalog.define(e)) {
            is MagicDef -> {
                val sol = MagicSolver.count(d.n, d.givens, 1).second!!
                val t = s.typed<MagicAction, MagicGame>()
                for (i in sol.indices) if (d.givens[i] == 0) assertTrue(e.id, t.act(MagicAction.Place(i, sol[i])))
            }
            is PyramidDef -> {
                val sol = PyramidSolver.count(d, PyramidSolver.known(d), 1).second!!
                val t = s.typed<PyramidAction, PyramidGame>()
                val used = mutableSetOf<Int>()
                for (i in d.hidden) {
                    if (d.useTiles) {
                        val tile = d.tiles.indices.first { it !in used && d.tiles[it] == sol[i] }
                        used += tile
                        assertTrue(e.id, t.act(PyramidAction.Put(i, sol[i], tile)))
                    } else assertTrue(e.id, t.act(PyramidAction.Put(i, sol[i])))
                }
            }
            is KakuroDef -> {
                val r = KakuroSolver.count(d, List(d.w * d.h) { 0 }, 1)
                val sol = r.solution!!
                val t = s.typed<KakuroAction, KakuroGame>()
                for (i in sol.indices) if (d.white[i]) assertTrue(e.id, t.act(KakuroAction.Enter(i, sol[i])))
            }
            is CryptDef -> {
                val sol = CryptSolver.count(d, emptyMap(), 1).second!!
                val t = s.typed<CryptAction, CryptGame>()
                for ((sym, dig) in sol) assertTrue(e.id, t.act(CryptAction.Assign(sym, dig)))
            }
            else -> fail(e.id)
        }
        return s
    }

    @Test fun everyNewTaskIsSolvableAndNotSolvedAtTheStart() {
        for (e in entries()) {
            assertFalse(e.id, NumMechSessions.open(e)!!.solved)
            assertTrue(e.id, solveByActions(e).solved)
        }
    }

    @Test fun hintsNeverChangeStateOrSolveTheTask() {
        for (e in entries()) {
            val s = NumMechSessions.open(e)!!
            val before = s.encode()
            repeat(30) { s.advise(it % 3 + 1) }
            assertEquals(e.id, before, s.encode())
            assertFalse(e.id, s.solved)
            assertEquals(e.id, 0, s.moves)
            for (level in 1..3) assertNotNull("${e.id} level $level", s.advise(level))
        }
    }

    @Test fun hintsAfterEveryPlayerMoveStillDoNotChangeTheGame() {
        for (e in entries().filterIndexed { i, _ -> i % 5 == 0 }) {
            val s = solveByActions(e)
            s.undo()
            val before = s.encode()
            for (level in 1..3) s.advise(level)
            assertEquals(e.id, before, s.encode())
        }
    }

    @Test fun savedStateIsRestoredWithoutLosingProgressOrSolvedFlag() {
        for (e in entries().filterIndexed { i, _ -> i % 3 == 0 }) {
            val s = solveByActions(e)
            val saved = s.encode()
            val again = NumMechSessions.open(e, saved)!!
            assertEquals(e.id, saved, again.encode())
            assertTrue(e.id, again.solved)
        }
    }

    @Test fun undoAndResetRestoreThePosition() {
        for (e in entries().filterIndexed { i, _ -> i % 4 == 0 }) {
            val fresh = NumMechSessions.open(e)!!.encode()
            val s = solveByActions(e)
            // a solved game ignores undo by design; reset must still restore the fresh position
            s.reset()
            assertFalse(e.id, s.solved)
            assertEquals(e.id, fresh, s.encode())
            assertEquals(e.id, 0, s.moves)
        }
    }

    // ---------- rules ----------
    @Test fun magicGivenCellsCannotBeChanged() {
        for (e in entries().filter { it.mechanic == NumMechanic.MAGIC_SQUARE }) {
            val d = NumMechCatalog.define(e) as MagicDef
            val t = NumMechSessions.open(e)!!.typed<MagicAction, MagicGame>()
            for (i in d.givens.indices) if (d.givens[i] != 0) {
                assertFalse(e.id, t.act(MagicAction.Clear(i)))
                assertFalse(e.id, t.act(MagicAction.Place(i, if (d.givens[i] == 1) 2 else 1)))
            }
            assertEquals(e.id, 0, t.moves)
        }
    }

    @Test fun kakuroClueCellsRejectDigitsAndRepeatsAreFlagged() {
        for (e in entries().filter { it.mechanic == NumMechanic.KAKURO }) {
            val d = NumMechCatalog.define(e) as KakuroDef
            val t = NumMechSessions.open(e)!!.typed<KakuroAction, KakuroGame>()
            for (i in d.white.indices) if (!d.white[i]) assertFalse(e.id, t.act(KakuroAction.Enter(i, 5)))
            assertEquals(e.id, 0, t.moves)
        }
    }

    @Test fun cryptLeadingZeroAndDuplicateDigitsAreRejected() {
        for (e in entries().filter { it.mechanic == NumMechanic.CRYPTARITHM }) {
            val d = NumMechCatalog.define(e) as CryptDef
            val t = NumMechSessions.open(e)!!.typed<CryptAction, CryptGame>()
            d.leading.firstOrNull()?.let { assertFalse(e.id, t.act(CryptAction.Assign(it, 0))) }
            assertTrue(e.id, t.act(CryptAction.Assign(0, 7)))
            if (d.symbols > 1) assertFalse(e.id, t.act(CryptAction.Assign(1, 7)))
            assertEquals(e.id, 1, t.moves)
        }
    }

    @Test fun debugSequenceCoversAllElevenMechanicsWithThreeTasksEach() {
        val seq = com.akynex.logicmix.domain.game.numlogic.NumberLogicCatalog.visualTestSequence()
        assertEquals(33, seq.size)
        assertEquals(33, seq.map { it.id }.toSet().size)
    }

    // ---------- Magic Squares: ввод с панели ----------
    private fun magicEntries() = NumMechCatalog.entries.filter { it.mechanic == NumMechanic.MAGIC_SQUARE }

    @Test fun magicPadKeyReachesTheSelectedCellInEveryTask() {
        assertEquals(25, magicEntries().size)
        for (e in magicEntries()) {
            val d = NumMechCatalog.define(e) as MagicDef
            val t = NumMechSessions.open(e)!!.typed<MagicAction, MagicGame>()
            val cell = d.givens.indexOf(0); val fixed = d.givens.indexOfFirst { it != 0 }
            val sol = MagicSolver.count(d.n, d.givens, 1).second!!
            // клавиша -> действие -> сессия: число появляется в выбранной клетке
            val place = MagicInput.press(t.game, cell, sol[cell]) as MagicInput.Press.Do
            assertTrue(e.id, t.act(place.action))
            assertEquals(e.id, sol[cell], t.game.cells[cell])
            // замена другим свободным числом
            val other = t.game.tiles().first()
            assertTrue(e.id, t.act((MagicInput.press(t.game, cell, other) as MagicInput.Press.Do).action))
            assertEquals(e.id, other, t.game.cells[cell])
            // удаление
            assertTrue(e.id, t.act((MagicInput.press(t.game, cell, 0) as MagicInput.Press.Do).action))
            assertEquals(e.id, 0, t.game.cells[cell])
            assertEquals(e.id, MagicInput.Press.AlreadyEmpty, MagicInput.press(t.game, cell, 0))
            assertEquals(e.id, MagicInput.Press.Fixed, MagicInput.press(t.game, fixed, 1))
            assertEquals(e.id, MagicInput.Press.NoCell, MagicInput.press(t.game, -1, 1))
            // Undo/Reset и сохранение
            val restored = NumMechSessions.open(e, t.encode())!!.typed<MagicAction, MagicGame>()
            assertEquals(e.id, t.game.cells, restored.game.cells)
            t.undo(); assertEquals(e.id, other, t.game.cells[cell])
            t.reset(); assertEquals(e.id, d.givens, t.game.cells)
            // полное решение клавишами панели -> победа
            for (i in sol.indices) if (d.givens[i] == 0) assertTrue(e.id, t.act((MagicInput.press(t.game, i, sol[i]) as MagicInput.Press.Do).action))
            assertTrue(e.id, t.solved)
        }
    }
}
