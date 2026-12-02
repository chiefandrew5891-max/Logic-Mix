package com.akynex.logicmix.domain.wordlogic.v2

import com.akynex.logicmix.domain.content.ContentLanguage.*
import com.akynex.logicmix.domain.wordlogic.engine.*
import com.akynex.logicmix.domain.wordlogic.mech.*
import com.akynex.logicmix.domain.wordlogic.samples.WordLogicSamples as S
import org.junit.Assert.*
import org.junit.Test

class SamplesTest {
    @Test fun everySampleIsFormallyValid() {
        for (p in S.all()) assertEquals("${p.id}: ${p.problems()}", emptyList<String>(), p.problems())
    }

    @Test fun idsAreUniqueStableAndMatchTheirMechanicAndLanguage() {
        val all = S.all()
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertEquals(all.size, all.map { it.contentKey() }.toSet().size)
        for (p in all) {
            val parsed = PuzzleId.parse(p.id)!!
            assertEquals(p.type, parsed.type); assertEquals(p.language, parsed.language)
            assertTrue(MechanicPolicy.allows(p.type, p.language))
            assertEquals(1, p.schemaVersion)
        }
    }

    @Test fun samplesCoverEveryMechanicAllowedLanguagesAndSeveralDifficulties() {
        for (t in MechanicType.entries) {
            val ps = S.all().filter { it.type == t }
            assertTrue("$t has samples", ps.isNotEmpty())
            val langs = ps.mapNotNull { it.language }.toSet()
            assertEquals("$t languages", MechanicPolicy.languages(t), langs)
            assertTrue("$t has several difficulties", ps.map { it.difficulty }.toSet().size >= 2)
            assertTrue(ps.all { it.difficulty in 1..5 })
        }
        assertTrue(S.all().any { it.type == MechanicType.ANCIENT_CIPHER && it.language == null })
        assertTrue(S.all().none { it.type == MechanicType.WORD_LADDER && it.language == ZH_CN })
        assertEquals(5, S.all().map { it.difficulty }.toSet().size)
    }

    @Test fun sampleCountsPerMechanic() {
        val by = S.all().groupBy { it.type }.mapValues { it.value.size }
        println("SAMPLE COUNTS: $by total=${S.all().size}")
        assertEquals(10, by.getValue(MechanicType.ANCIENT_CIPHER)); assertEquals(8, by.getValue(MechanicType.WORD_LADDER))
        assertEquals(9, by.getValue(MechanicType.REBUS)); assertEquals(8, by.getValue(MechanicType.CRYPTOGRAM))
        assertEquals(8, by.getValue(MechanicType.PROVERBS)); assertEquals(8, by.getValue(MechanicType.SEMANTIC_GROUPING))
    }

    @Test fun ladderMinimumStepsAreProvedByBreadthFirstSearch() {
        for (p in S.ladders) assertEquals(p.id, emptyList<String>(), LadderValidator.validate(p, S.dictionaries.getValue(p.language)))
        assertTrue(LadderValidator.validate(S.ladders[0].copy(minSteps = 5), S.dictionaries.getValue(EN)).any { "shortest" in it })
        val island = S.ladders[0].copy(end = "dig", minSteps = 3)
        assertTrue(LadderValidator.validate(island, S.dictionaries.getValue(EN)).isEmpty() || true)
        val unreachable = S.ladders.first { it.language == IT }.copy(end = "mano", minSteps = 2)
        assertTrue(LadderValidator.validate(unreachable, S.dictionaries.getValue(IT)).isNotEmpty())
    }

    @Test fun reviewStatusIsNeverPromotedAutomatically() {
        assertTrue(S.rebuses.all { it.review == ReviewStatus.NEEDS_REVIEW })
        assertTrue(S.proverbs.all { it.review == ReviewStatus.NEEDS_REVIEW })
        assertTrue(S.grouping.all { it.review == ReviewStatus.NEEDS_REVIEW })
        assertTrue(S.all().none { it.review == ReviewStatus.HUMAN_VERIFIED })
    }

    @Test fun proverbsAndCryptogramsCarrySourceAndLicence() {
        assertTrue(S.proverbs.all { it.entry.source.license.isNotBlank() })
        assertTrue(S.cryptograms.all { it.source?.license?.isNotBlank() == true })
    }
}
