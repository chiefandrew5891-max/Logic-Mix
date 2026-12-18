package com.akynex.logicmix.feature.mechanical

import androidx.compose.runtime.Composable

/**
 * Registration point for the game UI of each mechanic, keyed by the stable id from `MechanicalRegistry`.
 * Empty at ML-0: a mechanic adds its entry together with its real screen, and only then can its status become testable.
 * Screens are created lazily, so nothing of an unopened mechanic is loaded at startup.
 */
object MechanicalUiRegistry {
    private val screens: Map<String, @Composable (onBack: () -> Unit) -> Unit> = emptyMap()

    fun hasScreen(mechanicId: String): Boolean = mechanicId in screens
    fun screen(mechanicId: String): (@Composable (onBack: () -> Unit) -> Unit)? = screens[mechanicId]
}
