package com.akynex.logicmix.domain.arcade

import com.akynex.logicmix.domain.content.GameCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArcadeCasualTest {
    @Test
    fun casualAndPuzzlesPartitionAllCategories() {
        assertEquals(listOf(GameCategory.ORB_LINES, GameCategory.TWO_DOTS), GameCategory.casual)
        assertEquals(GameCategory.entries.size, GameCategory.puzzles.size + GameCategory.casual.size)
        assertTrue(GameCategory.puzzles.none { it.isCasual })
    }

    @Test
    fun oldRunLosesCasualCategories() {
        val run = ArcadeEngine.start(GameCategory.entries, 7L)!!
        val cleaned = ArcadeEngine.restrictTo(run, GameCategory.puzzles.toSet())!!
        assertTrue(cleaned.categories.none { it.isCasual })
        assertTrue(cleaned.queue.none { it.isCasual })
        assertTrue(cleaned.queue.isNotEmpty())
    }

    @Test
    fun casualOnlyRunIsDropped() {
        val run = ArcadeEngine.start(GameCategory.casual, 3L)!!
        assertNull(ArcadeEngine.restrictTo(run, GameCategory.puzzles.toSet()))
    }
}
