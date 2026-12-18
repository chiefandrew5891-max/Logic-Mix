package com.akynex.logicmix.core.help

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import com.akynex.logicmix.domain.help.HelpExample
import com.akynex.logicmix.domain.help.HelpLanguages

/** The language chosen inside LogicMix (not the phone's); provided by MainActivity. Null only outside the app (previews). */
val LocalAppLanguageTag = staticCompositionLocalOf<String?> { null }

val LocalHelpIntroStore = staticCompositionLocalOf<HelpIntroStore?> { null }

/** Draws a teaching picture; core must not depend on feature code, so the app provides the renderer. */
typealias HelpExampleRenderer = @Composable (HelpExample, Modifier) -> Unit

val LocalHelpExampleRenderer = staticCompositionLocalOf<HelpExampleRenderer?> { null }

/** One of the seven supported tags: the LogicMix language first, the configuration language only as a fallback. */
@Composable
fun currentAppLanguageTag(): String =
    HelpLanguages.normalize(LocalAppLanguageTag.current ?: LocalConfiguration.current.locales[0].language)
