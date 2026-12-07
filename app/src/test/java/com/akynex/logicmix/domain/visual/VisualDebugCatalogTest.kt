package com.akynex.logicmix.domain.visual

import com.akynex.logicmix.domain.visual.place.VisualMix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VisualDebugCatalogTest {
    @Test fun coversAllActiveTasksOnceAndExcludesInactiveVx() {
        val e = VisualDebugCatalog.entries
        assertEquals(438, e.size)
        assertEquals(438, e.map { it.id }.toSet().size)
        assertTrue(e.none { it.id.startsWith("vx-") })
        assertEquals((0 until 438).toList(), e.map { it.index })
    }

    @Test fun filtersAndLookupWorkWithoutGeneratingPuzzles() {
        val inter = VisualDebugCatalog.filter("interactive", 0)
        assertEquals(VisualMix.interactiveCount, inter.size)
        assertEquals(VisualDebugCatalog.entries.size, VisualDebugCatalog.filter(VisualDebugCatalog.KIND_ALL, 0).size)
        val d3 = VisualDebugCatalog.filter("all", 3)
        assertTrue(d3.isNotEmpty() && d3.all { it.difficulty == 3 })
        assertNotNull(VisualDebugCatalog.byId(" VI-001 "))
        assertNull(VisualDebugCatalog.byId("nope"))
    }

    @Test fun everyEntryOpensTheTaskWithItsId() {
        for (e in VisualDebugCatalog.entries) assertEquals(e.id, VisualMix.levelAt(e.index)!!.id)
    }
}
