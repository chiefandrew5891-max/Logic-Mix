package com.akynex.logicmix.domain.mechanical

import com.akynex.logicmix.domain.mechanical.gear.GearGenerator
import com.akynex.logicmix.domain.mechanical.gear.GearMechanism
import com.akynex.logicmix.domain.mechanical.clock.ClockGenerator
import com.akynex.logicmix.domain.mechanical.clock.ClockMechanism
import com.akynex.logicmix.domain.mechanical.clock.ClockVerifier
import com.akynex.logicmix.domain.mechanical.light.LightGenerator
import com.akynex.logicmix.domain.mechanical.light.LightMechanism
import com.akynex.logicmix.domain.mechanical.light.LightVerifier
import com.akynex.logicmix.domain.mechanical.lever.LeverGenerator
import com.akynex.logicmix.domain.mechanical.lever.LeverMechanism
import com.akynex.logicmix.domain.mechanical.lever.LeverVerifier
import com.akynex.logicmix.domain.mechanical.hydraulic.HydraulicGenerator
import com.akynex.logicmix.domain.mechanical.hydraulic.HydraulicMechanism
import com.akynex.logicmix.domain.mechanical.hydraulic.HydraulicVerifier
import com.akynex.logicmix.domain.mechanical.liquidmaze.LiquidMazeGenerator
import com.akynex.logicmix.domain.mechanical.liquidmaze.LiquidMazeMechanism
import com.akynex.logicmix.domain.mechanical.liquidmaze.LiquidMazeVerifier

/**
 * What a mechanic has registered so far. A mechanic gains a module when its generator and validator exist; the UI part
 * lives in the feature layer (`MechanicalUiRegistry`) so that this package stays free of Compose.
 */
class MechanicalModule(
    val mechanicId: String,
    val difficulties: Set<Int>,
    val generator: MechanicalGenerator<*>? = null,
    val verifier: MechanicalTaskVerifier<*>? = null,
    val helpTopicId: String? = null,
    val hasTestMode: Boolean = false,
)

/** Single registry of the Mechanical Logic mechanics. Gear Mechanism (ML-01), Lever Logic (ML-02) and Clockwork (ML-03), Light Path (ML-04) and Hydraulic Mechanisms (ML-08) are registered; the rest are PLANNED. */
object MechanicalRegistry {
    val mechanics: List<MechanicalMechanic> get() = MechanicalCatalog.all
    private val byId: Map<String, MechanicalMechanic> by lazy { mechanics.associateBy { it.id } }

    /** Modules registered by implemented mechanics; each future mechanic adds one entry here. */
    val modules: Map<String, MechanicalModule> = mapOf(
        GearMechanism.ID to MechanicalModule(
            GearMechanism.ID, MechanicalDifficulty.LEVELS.toSet(), GearGenerator, GearGenerator,
            helpTopicId = GearMechanism.ID, hasTestMode = true,
        ),
        LeverMechanism.ID to MechanicalModule(
            LeverMechanism.ID, MechanicalDifficulty.LEVELS.toSet(), LeverGenerator, LeverVerifier,
            helpTopicId = LeverMechanism.ID, hasTestMode = true,
        ),
        ClockMechanism.ID to MechanicalModule(
            ClockMechanism.ID, MechanicalDifficulty.LEVELS.toSet(), ClockGenerator, ClockVerifier,
            helpTopicId = ClockMechanism.ID, hasTestMode = true,
        ),
        LightMechanism.ID to MechanicalModule(
            LightMechanism.ID, MechanicalDifficulty.LEVELS.toSet(), LightGenerator, LightVerifier,
            helpTopicId = LightMechanism.ID, hasTestMode = true,
        ),
        LiquidMazeMechanism.ID to MechanicalModule(
            LiquidMazeMechanism.ID, MechanicalDifficulty.LEVELS.toSet(), LiquidMazeGenerator, LiquidMazeVerifier,
            helpTopicId = LiquidMazeMechanism.ID, hasTestMode = true,
        ),
        HydraulicMechanism.ID to MechanicalModule(
            HydraulicMechanism.ID, MechanicalDifficulty.LEVELS.toSet(), HydraulicGenerator, HydraulicVerifier,
            helpTopicId = HydraulicMechanism.ID, hasTestMode = true,
        ),
    )

    fun get(id: String): MechanicalMechanic? = byId[id]
    fun module(id: String): MechanicalModule? = modules[id]
    fun byGroup(): Map<MechanicalGroup, List<MechanicalMechanic>> = mechanics.groupBy { it.group }

    /** Mechanics regular game modes (Career, Endless, Arcade) may use: AVAILABLE only, and none yet. */
    fun forGameModes(): List<MechanicalMechanic> = mechanics.filter { it.status.isInGameModes }

    /** Mechanics the debug Test Mode may open: testable status and a real module with generator and validator. */
    fun forTestMode(): List<MechanicalMechanic> = mechanics.filter { canOpenInTestMode(it) }

    fun canOpenInTestMode(m: MechanicalMechanic): Boolean {
        val module = modules[m.id] ?: return false
        return m.status.isTestable && module.hasTestMode && module.generator != null && module.verifier != null && module.difficulties.isNotEmpty()
    }

    /** Consistency problems of the registry itself; empty when every status is backed by what it promises. */
    fun problems(): List<String> = buildList {
        if (mechanics.map { it.id }.toSet().size != mechanics.size) add("duplicate ids")
        if (mechanics.map { it.catalogNo }.toSet().size != mechanics.size) add("duplicate catalog numbers")
        for (m in mechanics) {
            val module = modules[m.id]
            if (m.status.isTestable && !canOpenInTestMode(m)) add("${m.id}: ${m.status} without a complete module")
            if (m.status.isInGameModes && (module?.helpTopicId == null)) add("${m.id}: AVAILABLE without a help topic")
            if (module != null && !module.difficulties.all { it in MechanicalDifficulty.LEVELS }) add("${m.id}: difficulty outside D1..D5")
        }
        for (id in modules.keys) if (id !in byId) add("$id: module without a mechanic")
    }
}

/** Where the Mechanical Logic foundation may be seen. */
object MechanicalAccess {
    /** The foundation screen and its Test Mode exist only in debug builds; release keeps the Coming Soon screen. */
    fun foundationVisible(debugBuild: Boolean): Boolean = debugBuild
}

/** Choice made in the Test Mode catalog; the test run never touches real progress. */
data class MechanicalTestSelection(val mechanicId: String, val difficulty: Int = 1, val taskIndex: Int = 0) {
    /** The selection is valid only for a mechanic that can really be opened and a level it supports. */
    fun isValid(): Boolean {
        val m = MechanicalRegistry.get(mechanicId) ?: return false
        val module = MechanicalRegistry.module(mechanicId) ?: return false
        return MechanicalRegistry.canOpenInTestMode(m) && difficulty in module.difficulties && taskIndex >= 0
    }
}
