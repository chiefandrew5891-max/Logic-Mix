package com.akynex.logicmix.feature.mechanical

import androidx.compose.runtime.Composable
import com.akynex.logicmix.domain.mechanical.gear.GearMechanism
import com.akynex.logicmix.feature.mechanical.gear.GearMechanismRoute

/**
 * Registration point for the game UI of each mechanic, keyed by the stable id from `MechanicalRegistry`.
 * Holds Gear Mechanism since ML-01: a mechanic adds its entry together with its real screen, and only then can its status become testable.
 * Screens are created lazily, so nothing of an unopened mechanic is loaded at startup.
 */
object MechanicalUiRegistry {
    private val gear: @Composable (onBack: () -> Unit) -> Unit = { onBack -> GearMechanismRoute(onBack) }
    private val screens: Map<String, @Composable (onBack: () -> Unit) -> Unit> = mapOf(GearMechanism.ID to gear)

    fun hasScreen(mechanicId: String): Boolean = mechanicId in screens
    fun screen(mechanicId: String): (@Composable (onBack: () -> Unit) -> Unit)? = screens[mechanicId]
}
