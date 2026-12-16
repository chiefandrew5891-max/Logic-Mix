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
        assertEquals(358, e.size)
        assertEquals(358, e.map { it.id }.toSet().size)
        assertTrue(e.none { it.id.startsWith("vx-") })
    }

    @Test fun everyTaskBelongsToExactlyOneMechanicAndAllMechanicsHaveTasks() {
        val all = VisualDebugCatalog.mechanics.flatMap { VisualDebugCatalog.tasks(it) }
        assertEquals(358, all.size)
        assertEquals(358, all.map { it.id }.toSet().size)
        assertTrue(VisualDebugCatalog.mechanics.all { VisualDebugCatalog.tasks(it).isNotEmpty() })
        assertEquals(18, VisualDebugCatalog.mechanics.size)
    }

    @Test fun tasksOfAMechanicKeepCatalogOrderAndDifficultyFilterIsExact() {
        for (m in VisualDebugCatalog.mechanics) {
            val t = VisualDebugCatalog.tasks(m)
            assertEquals(t.map { it.index }.sorted(), t.map { it.index })
            for (d in 1..5) assertTrue(VisualDebugCatalog.tasks(m, d).all { it.difficulty == d && it.mech == m })
        }
    }

    @Test fun lookupByIdAndOpeningMatchesId() {
        assertNotNull(VisualDebugCatalog.byId(" VI-001 "))
        assertNull(VisualDebugCatalog.byId("nope"))
        for (e in VisualDebugCatalog.entries) assertEquals(e.id, VisualMix.levelAt(e.index)!!.id)
    }

    @Test fun mosaicV2ReplacesTheOldMosaicTileAndStaysDebugOnly() {
        val m = VisualDebugCatalog.testMechanics
        assertTrue(VisualTestMech.MosaicV2 in m)
        assertTrue(VisualTestMech.Hands(com.akynex.logicmix.domain.visual.place.InteractiveFamily.MOSAIC) !in m)
        assertEquals(VisualDebugCatalog.mechanics.size, m.size)
        assertEquals(15, VisualDebugCatalog.tasks(VisualTestMech.MosaicV2).size)
        for (d in 1..5) assertEquals(3, VisualDebugCatalog.tasks(VisualTestMech.MosaicV2, d).size)
        assertEquals(VisualTestMech.MosaicV2, VisualDebugCatalog.byId("MP-003")!!.mech)
        assertTrue(VisualDebugCatalog.entries.none { it.id.startsWith("mp-") })
    }

    @Test fun dissectV2ReplacesTheOldDissectionTileAndStaysDebugOnly() {
        val m = VisualDebugCatalog.testMechanics
        assertTrue(VisualTestMech.DissectV2 in m)
        assertTrue(VisualTestMech.Hands(com.akynex.logicmix.domain.visual.place.InteractiveFamily.DISSECTION) !in m)
        assertEquals(VisualDebugCatalog.mechanics.size, m.size)
        assertEquals(15, VisualDebugCatalog.tasks(VisualTestMech.DissectV2).size)
        for (d in 1..5) assertEquals(3, VisualDebugCatalog.tasks(VisualTestMech.DissectV2, d).size)
        assertEquals(VisualTestMech.DissectV2, VisualDebugCatalog.byId("VD-004")!!.mech)
        assertTrue(VisualDebugCatalog.entries.none { it.id.startsWith("vd-") })
    }

    @Test fun sequenceV2ReplacesTheOldSequenceTileAndStaysDebugOnly() {
        val m = VisualDebugCatalog.testMechanics
        assertTrue(VisualTestMech.SequenceV2 in m)
        assertTrue(VisualTestMech.Geo(com.akynex.logicmix.domain.visual.geo.GeoFamily.SEQUENCE) !in m)
        assertEquals(VisualDebugCatalog.mechanics.size, m.size)
        assertEquals(25, VisualDebugCatalog.tasks(VisualTestMech.SequenceV2).size)
        for (d in 1..5) assertEquals(5, VisualDebugCatalog.tasks(VisualTestMech.SequenceV2, d).size)
        assertEquals(VisualTestMech.SequenceV2, VisualDebugCatalog.byId("SQ-003")!!.mech)
        assertTrue(VisualDebugCatalog.entries.none { it.id.startsWith("sq-") })
    }

    @Test fun oddV2ReplacesTheOldOddTileAndStaysDebugOnly() {
        val m = VisualDebugCatalog.testMechanics
        assertTrue(VisualTestMech.OddV2 in m)
        assertTrue(VisualTestMech.Geo(com.akynex.logicmix.domain.visual.geo.GeoFamily.ODD_ONE) !in m)
        assertEquals(VisualDebugCatalog.mechanics.size, m.size)
        assertEquals(25, VisualDebugCatalog.tasks(VisualTestMech.OddV2).size)
        for (d in 1..5) assertEquals(5, VisualDebugCatalog.tasks(VisualTestMech.OddV2, d).size)
        assertEquals(VisualTestMech.OddV2, VisualDebugCatalog.byId("OD-003")!!.mech)
        assertTrue(VisualDebugCatalog.entries.none { it.id.startsWith("od-", ignoreCase = true) })
    }

    @Test fun compositionV2ReplacesTheOldComposeTileAndStaysDebugOnly() {
        val m = VisualDebugCatalog.testMechanics
        assertTrue(VisualTestMech.CompositionV2 in m)
        assertTrue(VisualTestMech.Geo(com.akynex.logicmix.domain.visual.geo.GeoFamily.COMPOSE) !in m)
        assertEquals(VisualDebugCatalog.mechanics.size, m.size)
        assertEquals(20, VisualDebugCatalog.tasks(VisualTestMech.CompositionV2).size)
        for (d in 1..5) assertEquals(4, VisualDebugCatalog.tasks(VisualTestMech.CompositionV2, d).size)
        assertEquals(VisualTestMech.CompositionV2, VisualDebugCatalog.byId("CP-007")!!.mech)
        assertTrue(VisualDebugCatalog.entries.none { it.id.startsWith("cp-", ignoreCase = true) })
    }

    @Test fun keyholeV3ReplacesTheKeyholeTileAndV2StaysReachableById() {
        val m = VisualDebugCatalog.testMechanics
        assertTrue(VisualTestMech.KeyholeV3 in m)
        assertTrue(VisualTestMech.KeyholeV2 !in m)
        assertTrue(VisualTestMech.Geo(com.akynex.logicmix.domain.visual.geo.GeoFamily.KEYHOLE) !in m)
        assertEquals(VisualDebugCatalog.mechanics.size, m.size)
        assertEquals(25, VisualDebugCatalog.tasks(VisualTestMech.KeyholeV3).size)
        for (d in 1..5) assertEquals(5, VisualDebugCatalog.tasks(VisualTestMech.KeyholeV3, d).size)
        assertEquals(VisualTestMech.KeyholeV3, VisualDebugCatalog.byId("K3-003")!!.mech)
        assertEquals(30, VisualDebugCatalog.tasks(VisualTestMech.KeyholeV2).size)
        assertEquals(VisualTestMech.KeyholeV2, VisualDebugCatalog.byId("KY-007")!!.mech)
        assertTrue(VisualDebugCatalog.entries.none { it.id.startsWith("ky-", ignoreCase = true) || it.id.startsWith("k3-", ignoreCase = true) })
        assertTrue(VisualDebugCatalog.entries.any { it.mech == VisualTestMech.Geo(com.akynex.logicmix.domain.visual.geo.GeoFamily.KEYHOLE) })
    }

    @Test fun matrixV2ReplacesTheMatrixTileAndStaysDebugOnly() {
        val m = VisualDebugCatalog.testMechanics
        assertTrue(VisualTestMech.MatrixV2 in m)
        assertTrue(VisualTestMech.Geo(com.akynex.logicmix.domain.visual.geo.GeoFamily.MATRIX) !in m)
        assertEquals(VisualDebugCatalog.mechanics.size, m.size)
        assertEquals(50, VisualDebugCatalog.tasks(VisualTestMech.MatrixV2).size)
        for (d in 1..5) assertEquals(10, VisualDebugCatalog.tasks(VisualTestMech.MatrixV2, d).size)
        assertEquals(VisualTestMech.MatrixV2, VisualDebugCatalog.byId("MX2-D3-04")!!.mech)
        assertTrue(VisualDebugCatalog.entries.none { it.id.startsWith("mx2-", ignoreCase = true) })
        assertTrue(VisualDebugCatalog.entries.any { it.mech == VisualTestMech.Geo(com.akynex.logicmix.domain.visual.geo.GeoFamily.MATRIX) })
    }
}
