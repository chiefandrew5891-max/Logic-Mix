package com.akynex.logicmix.core.designsystem

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppBackgroundTest {
    @Test fun everyProgrammaticBackgroundHasDistinctDarkAndLightPalettes() {
        AppBackground.entries.filter { it != AppBackground.CLASSIC }.forEach { bg ->
            val dark = palette(bg, true)
            val light = palette(bg, false)
            assertTrue(bg.name, light.base0.luminance() > 0.5f)
            assertTrue(bg.name, dark.base0.luminance() < 0.15f)
            assertNotEquals(bg.name, dark.base0, light.base0)
        }
    }

    @Test fun sapphireAuroraIsStoredAndRestoredByName() {
        assertEquals(AppBackground.SAPPHIRE_AURORA, AppBackground.fromStored("sapphire_aurora"))
        assertEquals(AppBackground.CLASSIC, AppBackground.fromStored("unknown"))
    }
}
