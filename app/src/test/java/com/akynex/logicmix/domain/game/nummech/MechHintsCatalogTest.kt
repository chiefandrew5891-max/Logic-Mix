package com.akynex.logicmix.domain.game.nummech

import com.akynex.logicmix.domain.game.numlogic.NumberLogicCatalog
import com.akynex.logicmix.domain.game.numlogic.NumberLogicItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hints of every Number Logic task: always available, never change the game, never finish it. */
class MechHintsCatalogTest {
    private val all = NumMechCatalog.entries

    @Test fun unifiedCatalogueHasEveryTask() {
        assertEquals(295, all.size)
        assertEquals(113, NumberLogicCatalog.items.count { it is NumberLogicItem.Classic })
        assertEquals(408, NumberLogicCatalog.items.size)
        println("NUMBER LOGIC PER MECHANIC: " + all.groupBy { it.mechanic.code }.mapValues { it.value.size }.toSortedMap())
    }

    @Test fun everyTaskGivesThreeRealHintsOnItsStartPosition() {
        for (e in all) {
            val s = NumMechSessions.open(e)!!
            for (level in 1..MechHints.MAX_LEVEL) {
                val a = s.advise(level)
                assertNotNull("${e.id} level $level", a)
                assertFalse("${e.id} level $level is a dead end on the start position", a!!.dead)
            }
        }
    }

    @Test fun hintsNeverChangeTheGameOrSolveIt() {
        for (e in all) {
            val s = NumMechSessions.open(e)!!
            val before = s.encode()
            for (level in 1..MechHints.MAX_LEVEL) s.advise(level)
            assertEquals("${e.id} state changed by a hint", before, s.encode())
            assertFalse("${e.id} solved by a hint", s.solved)
            assertEquals("${e.id} moves changed by a hint", 0, s.moves)
        }
    }

    @Test fun hintsSurviveSaveRestoreUndoAndReset() {
        for (e in all) {
            val s = NumMechSessions.open(e)!!
            val restored = NumMechSessions.open(e, s.encode())!!
            assertEquals(e.id, s.advise(3)?.key, restored.advise(3)?.key)
            s.undo(); s.reset()
            assertEquals(e.id, restored.advise(3)?.key, s.advise(3)?.key)
        }
    }
}
