package com.akynex.logicmix.feature.mechanical

import androidx.compose.runtime.Composable
import com.akynex.logicmix.domain.mechanical.clock.ClockMechanism
import com.akynex.logicmix.domain.mechanical.gear.GearMechanism
import com.akynex.logicmix.domain.mechanical.hydraulic.HydraulicMechanism
import com.akynex.logicmix.domain.mechanical.liquidmaze.LiquidMazeMechanism
import com.akynex.logicmix.domain.mechanical.lever.LeverMechanism
import com.akynex.logicmix.domain.mechanical.light.LightMechanism
import com.akynex.logicmix.feature.mechanical.clock.ClockMechanismRoute
import com.akynex.logicmix.feature.mechanical.gear.GearMechanismRoute
import com.akynex.logicmix.feature.mechanical.hydraulic.HydraulicMechanismRoute
import com.akynex.logicmix.feature.mechanical.liquidmaze.LiquidMazeRoute
import com.akynex.logicmix.feature.mechanical.lever.LeverMechanismRoute
import com.akynex.logicmix.feature.mechanical.light.LightMechanismRoute

/**
 * Registration point for the game UI of each mechanic, keyed by the stable id from `MechanicalRegistry`.
 * Holds Gear Mechanism (ML-01), Lever Logic (ML-02), Clockwork (ML-03) Light Path (ML-04) Hydraulic Mechanisms (ML-08) and Liquid Maze: a mechanic adds its entry together with its real screen, and only then can its status become testable.
 * Screens are created lazily, so nothing of an unopened mechanic is loaded at startup.
 */
object MechanicalUiRegistry {
    private val gear: @Composable (onBack: () -> Unit) -> Unit = { onBack -> GearMechanismRoute(onBack) }
    private val lever: @Composable (onBack: () -> Unit) -> Unit = { onBack -> LeverMechanismRoute(onBack) }
    private val clock: @Composable (onBack: () -> Unit) -> Unit = { onBack -> ClockMechanismRoute(onBack) }
    private val light: @Composable (onBack: () -> Unit) -> Unit = { onBack -> LightMechanismRoute(onBack) }
    private val hydraulic: @Composable (onBack: () -> Unit) -> Unit = { onBack -> HydraulicMechanismRoute(onBack) }
    private val liquidMaze: @Composable (onBack: () -> Unit) -> Unit = { onBack -> LiquidMazeRoute(onBack) }
    private val screens: Map<String, @Composable (onBack: () -> Unit) -> Unit> = mapOf(GearMechanism.ID to gear, LeverMechanism.ID to lever, ClockMechanism.ID to clock, LightMechanism.ID to light, HydraulicMechanism.ID to hydraulic, LiquidMazeMechanism.ID to liquidMaze)

    fun hasScreen(mechanicId: String): Boolean = mechanicId in screens
    fun screen(mechanicId: String): (@Composable (onBack: () -> Unit) -> Unit)? = screens[mechanicId]
}
