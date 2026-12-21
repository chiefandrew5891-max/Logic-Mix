package com.akynex.logicmix.domain.help

import com.akynex.logicmix.domain.game.NumFamily
import com.akynex.logicmix.domain.game.nummech.NumMechanic
import com.akynex.logicmix.domain.matchstick.ShapeKind as MatchShapeKind
import com.akynex.logicmix.domain.visual.geo.GeoFamily
import com.akynex.logicmix.domain.visual.matrix2.MxKind
import com.akynex.logicmix.domain.visual.matrix2.MxLogic
import com.akynex.logicmix.domain.visual.place.InteractiveFamily
import com.akynex.logicmix.domain.wordlogic.WordLogicType
import com.akynex.logicmix.domain.wordlogic.engine.MechanicType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class MapKv : HelpKv {
    val map = HashMap<String, String>()
    override fun get(key: String) = map[key]
    override fun put(key: String, value: String) { map[key] = value }
}

class HelpSystemTest {
    private fun allMechanicIds(): List<String> =
        NumFamily.values().map(HelpTopics::numFamily) +
            NumMechanic.values().map(HelpTopics::numMech) +
            WordLogicType.values().map(HelpTopics::wordLegacy) +
            MechanicType.values().map(HelpTopics::wordMech) +
            MatchShapeKind.values().map(HelpTopics::matchShape) +
            listOf(HelpTopics.matchEquations(), HelpTopics.matchFigures(), "ml.gear_mechanism", "ml.lever_logic", "ml.clockwork", "ml.mirror_beam", "ml.water_control", "ml.liquid_maze") +
            GeoFamily.values().map(HelpTopics::geo) +
            InteractiveFamily.values().map(HelpTopics::interactive) +
            listOf(
                HelpTopics.CROSSWORD, HelpTopics.WORDSEARCH, HelpTopics.SUDOKU, HelpTopics.ORB, HelpTopics.TWO_DOTS,
                HelpTopics.VISUAL_CLASSIC, HelpTopics.KEYHOLE_V3, HelpTopics.MATRIX_V2,
                HelpTopics.MECHANICAL_CATEGORY,
            )

    @Test fun everyMechanicHasAnInstruction() {
        for (id in allMechanicIds()) assertNotNull("no instruction for $id", HelpRegistry.get(id))
    }

    @Test fun topicIdsAreUnique() {
        val ids = HelpRegistry.topics.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test fun everyTopicIsRegisteredForAMechanic() {
        val known = allMechanicIds().toSet()
        for (t in HelpRegistry.topics) assertTrue("orphan topic ${t.id}", t.id in known)
    }

    @Test fun everyTextExistsInSevenLanguages() {
        fun check(where: String, l: Loc) {
            assertEquals(7, l.values.size)
            HelpLanguages.ALL.forEach { assertTrue("$where [$it] is blank", l[it].isNotBlank()) }
        }
        for (t in HelpRegistry.topics) {
            check(t.id, t.title)
            assertTrue(t.sections.isNotEmpty())
            t.sections.forEach { check("${t.id}/section", it.title); check("${t.id}/body", it.body) }
            assertTrue(t.version >= 1)
        }
        listOf(HelpUiText.HEADING, HelpUiText.CLOSE, HelpUiText.GOT_IT, HelpUiText.SKIP, HelpUiText.BUTTON, HelpUiText.FREE_NOTE)
            .forEach { check("ui", it) }
    }

    @Test fun translationsDifferFromEnglishForLongBodies() {
        for (t in HelpRegistry.topics) for (s in t.sections) {
            if (s.body["en"].length < 80) continue
            for (lang in HelpLanguages.ALL.drop(1)) assertTrue("${t.id} $lang equals English", s.body[lang] != s.body["en"])
        }
    }

    @Test fun languageSelectionIgnoresUnsupportedTags() {
        val l = loc("a", "b", "c", "d", "e", "f", "g")
        assertEquals("b", l["uk"])
        assertEquals("a", l["zh"])
        assertEquals("a", l[""])
        assertEquals("g", l["fr"])
        assertEquals("en", HelpLanguages.normalize(null))
    }

    @Test fun matrixHelpDoesNotNeedChineseOrExtraLanguages() {
        assertEquals(listOf("en", "uk", "ru", "it", "es", "de", "fr"), HelpLanguages.ALL)
    }

    @Test fun matrixTopicShowsEveryExample() {
        val shown = HelpRegistry.get(HelpTopics.MATRIX_V2)!!.sections.flatMap { it.examples }.toSet()
        assertEquals(HelpExample.values().filter { it.name.startsWith("MX_") }.toSet(), shown)
    }

    @Test fun gearTopicShowsEveryGearExample() {
        val shown = HelpRegistry.get("ml.gear_mechanism")!!.sections.flatMap { it.examples }.toSet()
        assertEquals(HelpExample.values().filter { it.name.startsWith("GEAR_") }.toSet(), shown)
    }

    @Test fun leverTopicShowsEveryLeverExample() {
        val shown = HelpRegistry.get("ml.lever_logic")!!.sections.flatMap { it.examples }.toSet()
        assertEquals(HelpExample.values().filter { it.name.startsWith("LEVER_") }.toSet(), shown)
    }

    @Test fun hydraulicTopicShowsEveryHydraulicExample() {
        val shown = HelpRegistry.get("ml.water_control")!!.sections.flatMap { it.examples }.toSet()
        assertEquals(HelpExample.values().filter { it.name.startsWith("HYD_") }.toSet(), shown)
    }

    @Test fun liquidMazeTopicShowsEveryExample() {
        val shown = HelpRegistry.get("ml.liquid_maze")!!.sections.flatMap { it.examples }.toSet()
        assertEquals(HelpExample.values().filter { it.name.startsWith("LM_") }.toSet(), shown)
    }

    @Test fun clockTopicShowsEveryClockExample() {
        val shown = HelpRegistry.get("ml.clockwork")!!.sections.flatMap { it.examples }.toSet()
        assertEquals(HelpExample.values().filter { it.name.startsWith("CLOCK_") }.toSet(), shown)
    }

    @Test fun lightTopicShowsEveryLightExample() {
        val shown = HelpRegistry.get("ml.mirror_beam")!!.sections.flatMap { it.examples }.toSet()
        assertEquals(HelpExample.values().filter { it.name.startsWith("LIGHT_") }.toSet(), shown)
    }

    @Test fun matrixSectorExamplesAreMathematicallyCorrect() {
        fun result(e: HelpExample) = MatrixHelpExamples.rows(e).single().items.map { it!!.mask }
        assertEquals(listOf(0b00000111, 0b00011100, 0b00011111), result(HelpExample.MX_UNION))
        assertEquals(listOf(0b00000111, 0b00011100, 0b00000100), result(HelpExample.MX_INTERSECTION))
        assertEquals(listOf(0b00000111, 0b00011100, 0b00000011), result(HelpExample.MX_DIFFERENCE))
        assertEquals(listOf(0b00000111, 0b00011100, 0b00011011), result(HelpExample.MX_XOR))
        val turn = result(HelpExample.MX_MASK_ROTATE)
        assertEquals(listOf(0b00001011, 0b00010110, 0b00101100), turn)
        assertEquals(MxLogic.apply(MxKind.XOR, MatrixHelpExamples.A, MatrixHelpExamples.B), result(HelpExample.MX_XOR)[2])
    }

    @Test fun matrixExamplesStayInsideTheModelRanges() {
        for (e in HelpExample.values()) for (row in MatrixHelpExamples.rows(e)) for (c in row.items.filterNotNull()) {
            assertTrue(c.shape in 0..2 && c.count in 1..4 && c.rotation in 0..7 && c.size in 0..2 && c.fill in 0..2 && c.mask in 0..255)
        }
    }

    @Test fun introIsShownOnceAndCanBeReopenedByHand() {
        val ledger = HelpIntroLedger(MapKv())
        val t = HelpRegistry.get(HelpTopics.SUDOKU)!!
        assertTrue(ledger.shouldAutoShow(t, true))
        ledger.mark(t, HelpIntroState.SEEN, true)
        assertFalse(ledger.shouldAutoShow(t, true))
        assertFalse(ledger.shouldHighlight(t, true))
    }

    @Test fun skippedIntroOnlyHighlightsTheButton() {
        val ledger = HelpIntroLedger(MapKv())
        val t = HelpRegistry.get(HelpTopics.CROSSWORD)!!
        ledger.mark(t, HelpIntroState.SKIPPED, true)
        assertFalse(ledger.shouldAutoShow(t, true))
        assertTrue(ledger.shouldHighlight(t, true))
    }

    @Test fun stateIsKeptPerMechanicNotPerCategory() {
        val ledger = HelpIntroLedger(MapKv())
        val a = HelpRegistry.get("visual.keyhole_v3")!!
        val b = HelpRegistry.get("visual.matrix_v2")!!
        ledger.mark(a, HelpIntroState.SEEN, true)
        assertTrue(ledger.shouldAutoShow(b, true))
    }

    @Test fun newInstructionVersionShowsAgain() {
        val kv = MapKv()
        val ledger = HelpIntroLedger(kv)
        val v1 = HelpTopic("x.y", 1, loc("a", "a", "a", "a", "a", "a", "a"), emptyList())
        val v2 = HelpTopic("x.y", 2, v1.title, emptyList())
        ledger.mark(v1, HelpIntroState.SEEN, true)
        assertFalse(ledger.shouldAutoShow(v1, true))
        assertTrue(ledger.shouldAutoShow(v2, true))
    }

    @Test fun debugModeNeverWritesRealData() {
        val kv = MapKv()
        val ledger = HelpIntroLedger(kv)
        val t = HelpRegistry.get(HelpTopics.ORB)!!
        ledger.mark(t, HelpIntroState.SEEN, false)
        assertTrue(kv.map.isEmpty())
        assertFalse(ledger.shouldAutoShow(t, false))
        assertTrue(ledger.shouldAutoShow(t, true))
        val real = HelpIntroLedger(kv)
        real.mark(t, HelpIntroState.SKIPPED, true)
        ledger.mark(t, HelpIntroState.SEEN, false)
        assertEquals(1, kv.map.size)
        assertTrue(kv.map.values.single().endsWith("skipped"))
    }

    @Test fun matchesVariantsShareOneIntro() {
        val ledger = HelpIntroLedger(MapKv())
        val eq = HelpRegistry.get(HelpTopics.matchEquations())!!
        val fig = HelpRegistry.get(HelpTopics.matchFigures())!!
        val shape = HelpRegistry.get(HelpTopics.matchShape(MatchShapeKind.ROMAN))!!
        assertTrue(ledger.shouldAutoShow(eq, true))
        ledger.mark(eq, HelpIntroState.SEEN, true)
        assertFalse(ledger.shouldAutoShow(fig, true))
        assertFalse(ledger.shouldAutoShow(shape, true))
    }

    @Test fun testModeNeverAutoOpensNorHighlights() {
        val ledger = HelpIntroLedger(MapKv())
        HelpRegistry.topics.forEach {
            assertFalse(it.id, ledger.shouldAutoShow(it, false))
            assertFalse(it.id, ledger.shouldHighlight(it, false))
        }
    }

    @Test fun seenInRealModeSurvivesRestartAndTestModeUse() {
        val kv = MapKv()
        val t = HelpRegistry.get(HelpTopics.matchEquations())!!
        HelpIntroLedger(kv).mark(t, HelpIntroState.SEEN, true)
        val restarted = HelpIntroLedger(kv)
        restarted.mark(t, HelpIntroState.SKIPPED, false)
        assertFalse(restarted.shouldAutoShow(t, true))
        assertEquals(HelpIntroState.SEEN, restarted.state(t, true))
    }
}
