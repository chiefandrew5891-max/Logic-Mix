package com.akynex.logicmix.domain.game.nummech

import org.junit.Assert.*
import org.junit.Test

/** Ход решателя, выполненный от имени «игрока» напрямую через сессию; кнопка «Подсказка» так больше не делает. */
@Suppress("UNCHECKED_CAST")
internal fun solverMove(s: NumMechSession): Boolean {
    val t = s as TypedSession<Any, *>
    val a = (t.game as PuzzleGame<Any, *>).hint() ?: return false
    return t.act(a)
}

class NumMechSessionTest {
    @Test fun everyEntryPlaysToWinViaHintsAndRestores() {
        for (e in NumMechCatalog.entries) {
            val s = NumMechSessions.open(e)!!
            assertFalse(e.id, s.solved)
            val fresh = s.encode()
            var n = 0
            while (!s.solved && n++ < 400) assertTrue(e.id, solverMove(s))
            assertTrue("${e.id} not solved by hints", s.solved)
            val back = NumMechSessions.open(e, s.encode())!!
            assertTrue(e.id, back.solved)
            assertEquals(s.encode(), back.encode())
            assertEquals(s.moves, back.moves)
            if (e.mechanic != NumMechanic.COUNTERFEIT) {
                s.undo() // решённую партию нельзя откатить
                assertTrue(s.solved)
            }
            s.reset()
            assertEquals(e.id, fresh, s.encode()); assertFalse(s.solved)
        }
    }

    @Test fun corruptedSaveStartsFresh() {
        for (e in NumMechCatalog.entries.take(60)) {
            val fresh = NumMechSessions.open(e)!!.encode()
            for (bad in listOf("zzz", "99|99|99", "-1", ",,,")) assertEquals(e.id, fresh, NumMechSessions.open(e, bad)!!.encode())
        }
    }

    @Test fun midGameStateSurvivesRestore() {
        for (e in NumMechCatalog.entries) {
            val s = NumMechSessions.open(e)!!
            repeat(2) { if (!s.solved) solverMove(s) }
            val back = NumMechSessions.open(e, s.encode())!!
            assertEquals(e.id, s.encode(), back.encode())
            assertEquals(e.id, s.solved, back.solved)
        }
    }
}
