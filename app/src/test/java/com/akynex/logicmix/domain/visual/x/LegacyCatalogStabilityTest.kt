package com.akynex.logicmix.domain.visual.x

import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.hint.HintRequest
import com.akynex.logicmix.domain.visual.place.VisualMix
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyCatalogStabilityTest {
    private fun fingerprint(s: String) =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }.take(16)

    /** Stand-alone Rotation, Mirror, Silhouette and Abstract were retired: their ids vanish, every other id keeps its content. */
    @Test fun survivingLegacyIdsKeepTheirContent() {
        val golden = javaClass.classLoader!!.getResourceAsStream("visual_legacy_438.txt")!!.bufferedReader().readLines().filter { it.isNotBlank() }
        assertEquals(438, golden.size)
        var kept = 0
        for (line in golden) {
            val id = line.substringBefore(' ')
            val i = VisualMix.indexOfId(id) ?: continue
            val l = VisualMix.levelAt(i)!!
            assertEquals(line, "${l.id} ${fingerprint(l.toString())}")
            kept++
        }
        assertEquals(VisualMix.total, kept)
        assertEquals(358, kept)
    }

    @Test fun newIdsNeverCollideWithLegacy() {
        assertNull(VxMechanic.parseId("vi-001"))
        assertEquals(VxMechanic.TANGRAM to 7, VxMechanic.parseId("vx-tan-007"))
        assertTrue(VxMechanic.entries.all { it.idOf(1).startsWith("vx-") })
    }

    @Test fun sharedHintPermitKeepsWordLogicAliasCompatible() {
        val viaAlias: com.akynex.logicmix.domain.wordlogic.engine.HintPermit = com.akynex.logicmix.domain.wordlogic.engine.HintPermit.Local
        assertTrue(viaAlias.allow(HintRequest("x", 1)))
        assertTrue(!HintPermit { false }.allow(HintRequest("x", 1)))
    }
}
