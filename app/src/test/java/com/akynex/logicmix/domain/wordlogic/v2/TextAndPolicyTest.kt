package com.akynex.logicmix.domain.wordlogic.v2

import com.akynex.logicmix.domain.content.ContentLanguage.*
import com.akynex.logicmix.domain.wordlogic.engine.*
import com.akynex.logicmix.domain.wordlogic.text.TextMode
import com.akynex.logicmix.domain.wordlogic.text.TextRules
import org.junit.Assert.*
import org.junit.Test

class TextAndPolicyTest {
    @Test fun normalizationKeepsDiacriticsAndGermanEszett() {
        assertEquals("ñandú", TextRules.normalize("ÑANDÚ", ES))
        assertEquals("straße", TextRules.normalize("STRAßE", DE))
        assertEquals("ґанок", TextRules.normalize("Ґанок", UK))
        assertNotEquals(TextRules.normalize("кіт", UK), TextRules.normalize("кит", UK))
        assertNotEquals("é", "e"); assertNotEquals(TextRules.normalize("é", FR), TextRules.normalize("e", FR))
    }

    @Test fun unicodeEquivalentFormsAreNormalizedToTheSameText() {
        assertEquals(TextRules.normalize("caf\u00e9", FR), TextRules.normalize("cafe\u0301", FR))
        assertEquals(1, TextRules.length("e\u0301", FR))
        assertEquals("l'eau", TextRules.normalize("l\u2019eau", FR))
    }

    @Test fun yoEquivalenceOnlyWhenTheModeAllowsIt() {
        assertFalse(TextRules.same("ёж", "еж", RU))
        assertTrue(TextRules.same("ёж", "еж", RU, TextMode.LENIENT_YO))
        assertFalse(TextRules.same("ёж", "еж", UK, TextMode.LENIENT_YO)) // only Russian has е/ё
    }

    @Test fun chineseUsesHanCharactersAsUnits() {
        assertEquals(listOf("三", "人", "行"), TextRules.units("三人行", ZH_CN))
        assertEquals(4, TextRules.tokens("千里之行", ZH_CN).size)
        assertTrue(TextRules.isLetter("人", ZH_CN)); assertFalse(TextRules.isLetter("a", ZH_CN))
    }

    @Test fun plainWordRejectsDigitsSpacesAndOtherScripts() {
        assertTrue(TextRules.isPlainWord("hund", DE)); assertFalse(TextRules.isPlainWord("hu nd", DE))
        assertFalse(TextRules.isPlainWord("k1t", EN)); assertFalse(TextRules.isPlainWord("кіт", EN))
    }

    @Test fun languageConstraintsFollowTheApprovedDecisions() {
        assertFalse(MechanicPolicy.allows(MechanicType.WORD_LADDER, ZH_CN))
        assertFalse(MechanicPolicy.allows(MechanicType.WORD_LADDER, null))
        assertTrue(MechanicPolicy.allows(MechanicType.ANCIENT_CIPHER, null))
        assertFalse(MechanicPolicy.allows(MechanicType.ANCIENT_CIPHER, ZH_CN))
        for (t in listOf(MechanicType.REBUS, MechanicType.CRYPTOGRAM, MechanicType.PROVERBS, MechanicType.SEMANTIC_GROUPING)) {
            assertEquals(8, MechanicPolicy.languages(t).size); assertFalse(MechanicPolicy.allowsUniversal(t))
        }
    }

    @Test fun approvedCatalogTargetsAddUpTo2180() {
        val per = MechanicType.entries.associateWith { MechanicPolicy.targetTotal(it) }
        assertEquals(310, per.getValue(MechanicType.ANCIENT_CIPHER))
        assertEquals(350, per.getValue(MechanicType.WORD_LADDER))
        assertEquals(320, per.getValue(MechanicType.REBUS))
        assertEquals(400, per.getValue(MechanicType.CRYPTOGRAM))
        assertEquals(400, per.getValue(MechanicType.PROVERBS))
        assertEquals(400, per.getValue(MechanicType.SEMANTIC_GROUPING))
        assertEquals(2180, per.values.sum())
    }

    @Test fun puzzleIdsAreStableParsableAndRoundTrip() {
        assertEquals("reb-ru-0001", PuzzleId.format(MechanicType.REBUS, RU, 1))
        assertEquals("ac-uni-0100", PuzzleId.format(MechanicType.ANCIENT_CIPHER, null, 100))
        assertEquals("cry-zh-CN-0050", PuzzleId.format(MechanicType.CRYPTOGRAM, ZH_CN, 50))
        for (t in MechanicType.entries) for (l in listOf(null) + com.akynex.logicmix.domain.content.ContentLanguage.entries) {
            val id = PuzzleId.format(t, l, 7)
            assertEquals(PuzzleId.Parsed(t, l, 7), PuzzleId.parse(id))
        }
        assertNull(PuzzleId.parse("wl-ru-01")); assertNull(PuzzleId.parse("xx-en-0001")); assertNull(PuzzleId.parse("reb-xx-0001"))
        assertEquals(6, MechanicType.entries.map { it.code }.toSet().size)
    }

    @Test fun newMechanicsAreActiveInCareerAndArcadeSinceStage4C1() {
        assertTrue(MechanicType.entries.all { WordLogicRollout.isActive(it) })
        assertFalse(WordLogicRollout.DEBUG_CATALOG_ENABLED)
        assertTrue(com.akynex.logicmix.domain.wordlogic.samples.WordLogicDebugCatalog.puzzles().isEmpty())
        // the classic catalog index still contains only the legacy puzzles; the new ones are added by WordContent
        val legacy = com.akynex.logicmix.domain.wordlogic.WordLogicPacks.all()
        assertEquals(20, legacy.size)
        assertTrue(legacy.all { it.id.startsWith("wl-") })
    }
}
