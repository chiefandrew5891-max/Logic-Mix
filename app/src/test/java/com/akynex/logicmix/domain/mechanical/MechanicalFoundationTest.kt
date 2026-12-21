package com.akynex.logicmix.domain.mechanical

import com.akynex.logicmix.domain.content.GameCategory
import com.akynex.logicmix.domain.help.HelpLanguages
import com.akynex.logicmix.domain.help.HelpRegistry
import com.akynex.logicmix.domain.help.HelpTopics
import com.akynex.logicmix.domain.help.Loc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MechanicalFoundationTest {
    private val all get() = MechanicalRegistry.mechanics

    private fun sevenLanguages(where: String, l: Loc) {
        assertEquals(7, l.values.size)
        HelpLanguages.ALL.forEach { assertTrue("$where [$it] blank", l[it].isNotBlank()) }
    }

    @Test fun registryHoldsAll16() = assertEquals(16, all.size)

    @Test fun idsAndCatalogNumbersAreUnique() {
        assertEquals(16, all.map { it.id }.toSet().size)
        assertEquals(16, all.map { it.catalogNo }.toSet().size)
        assertTrue(all.all { it.id.startsWith("ml.") })
    }

    @Test fun catalogNumbersMatchTheOwnerCatalog() {
        val expected = setOf(14, 18, 20, 7, 11, 3, 43, 30, 31, 33, 42, 44, 45, 46, 19, 47)
        assertEquals(expected, all.map { it.catalogNo }.toSet())
    }

    @Test fun groupsHaveTheExpectedSizes() {
        val sizes = MechanicalRegistry.byGroup().mapValues { it.value.size }
        assertEquals(
            mapOf(
                MechanicalGroup.DEVICES to 3, MechanicalGroup.OPTICS to 2, MechanicalGroup.FLUIDS to 3,
                MechanicalGroup.ELECTRICITY to 3, MechanicalGroup.PHYSICS to 3, MechanicalGroup.SPATIAL to 2,
            ),
            sizes,
        )
    }

    @Test fun onlyDisassemblyIsATransferProposal() {
        assertEquals(listOf("ml.mechanical_disassembly"), all.filter { it.transferProposed }.map { it.id })
    }

    @Test fun everyTextExistsInSevenLanguages() {
        all.forEach { sevenLanguages(it.id + "/title", it.title); sevenLanguages(it.id + "/summary", it.summary) }
        MechanicalGroup.values().forEach { sevenLanguages(it.name, it.title) }
        MechanicalStatus.values().forEach { sevenLanguages(it.name, it.title) }
    }

    @Test fun onlyGearLeverAndClockworkAreDebugReadyAndNothingIsInGameModes() {
        val ready = setOf("ml.gear_mechanism", "ml.lever_logic", "ml.clockwork", "ml.mirror_beam", "ml.water_control", "ml.liquid_maze")
        assertTrue(all.filter { it.id in ready }.all { it.status == MechanicalStatus.DEBUG_READY })
        assertTrue(all.filter { it.id !in ready }.all { it.status == MechanicalStatus.PLANNED })
        assertTrue(MechanicalRegistry.forGameModes().isEmpty())
        assertEquals(ready, MechanicalRegistry.forTestMode().map { it.id }.toSet())
        assertEquals(ready, MechanicalRegistry.modules.keys)
        assertTrue(MechanicalRegistry.problems().isEmpty())
    }

    @Test fun statusSemantics() {
        assertFalse(MechanicalStatus.IN_DEVELOPMENT.isTestable)
        assertTrue(MechanicalStatus.DEBUG_READY.isTestable)
        assertFalse(MechanicalStatus.VERIFIED.isInGameModes)
        assertTrue(MechanicalStatus.AVAILABLE.isInGameModes)
    }

    @Test fun registryIsConsistent() = assertEquals(emptyList<String>(), MechanicalRegistry.problems())

    @Test fun categoryStaysOutOfRegularModes() {
        assertFalse(GameCategory.MECHANIC_LOGIC.isPlayable)
        assertFalse(GameCategory.MECHANIC_LOGIC in GameCategory.arcade)
    }

    @Test fun foundationIsDebugOnly() {
        assertTrue(MechanicalAccess.foundationVisible(true))
        assertFalse(MechanicalAccess.foundationVisible(false))
    }

    @Test fun plannedMechanicCannotBeSelectedForTesting() {
        assertTrue(MechanicalTestSelection("ml.clockwork", 1, 0).isValid())
        assertTrue(MechanicalTestSelection("ml.mirror_beam", 1, 0).isValid())
        assertFalse(MechanicalTestSelection("ml.sun_dial", 1, 0).isValid())
        assertTrue(MechanicalTestSelection("ml.lever_logic", 1, 0).isValid())
        assertTrue(MechanicalTestSelection("ml.gear_mechanism", 1, 0).isValid())
        assertFalse(MechanicalTestSelection("unknown", 1, 0).isValid())
    }

    @Test fun categoryHelpTopicExists() {
        assertNotNull(HelpRegistry.get(HelpTopics.MECHANICAL_CATEGORY))
        assertNotNull(HelpRegistry.get("ml.gear_mechanism"))
        assertNotNull(HelpRegistry.get("ml.lever_logic"))
        assertNotNull(HelpRegistry.get("ml.clockwork"))
    }
}
