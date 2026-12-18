package com.akynex.logicmix.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.akynex.logicmix.R
import com.akynex.logicmix.core.audio.withTap
import com.akynex.logicmix.core.help.LocalHelpExampleRenderer
import com.akynex.logicmix.core.help.LocalHelpIntroStore
import com.akynex.logicmix.core.help.currentAppLanguageTag
import com.akynex.logicmix.domain.help.HelpIntroState
import com.akynex.logicmix.domain.help.HelpRegistry
import com.akynex.logicmix.domain.help.HelpSection
import com.akynex.logicmix.domain.help.HelpTopic
import com.akynex.logicmix.domain.help.HelpUiText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Connects a game screen to its instruction. [topicId] is the stable mechanic id from the help registry. Pass
 * [persist] = false in debug / test mode so real first-run data is untouched. [onVisibleChange] lets a screen pause a
 * real-time timer while the dialog is open.
 */
data class HelpSpec(
    val topicId: String,
    val persist: Boolean = true,
    val onVisibleChange: ((Boolean) -> Unit)? = null,
    /** False while the screen still shows a placeholder topic (loading); the first-run dialog waits for the real one. */
    val settled: Boolean = true,
)

/** The "?" button of the standard top bar plus its modal dialog. Opening it never touches hints, attempts, XP or progress. */
@Composable
fun HelpButton(spec: HelpSpec) {
    val topic = remember(spec.topicId) { HelpRegistry.get(spec.topicId) } ?: return
    val store = LocalHelpIntroStore.current
    val lang = currentAppLanguageTag()
    var open by rememberSaveable(spec.topicId) { mutableStateOf(false) }
    var highlight by remember(spec.topicId) { mutableStateOf(false) }

    LaunchedEffect(spec.topicId, spec.persist, spec.settled) {
        if (!spec.settled) return@LaunchedEffect
        val ledger = store?.ledger ?: return@LaunchedEffect
        val (auto, soft) = withContext(Dispatchers.IO) {
            ledger.shouldAutoShow(topic, spec.persist) to ledger.shouldHighlight(topic, spec.persist)
        }
        if (auto) open = true else highlight = soft
    }
    LaunchedEffect(open) { spec.onVisibleChange?.invoke(open) }
    DisposableEffect(Unit) { onDispose { spec.onVisibleChange?.invoke(false) } }

    HeaderIconButton(R.drawable.ic_help, HelpUiText.BUTTON[lang], { open = true }, highlight = highlight)
    if (open) {
        val firstRun = remember(topic.id) { spec.persist && store?.ledger?.state(topic, spec.persist) == null }
        fun finish(state: HelpIntroState) {
            if (firstRun) store?.ledger?.mark(topic, state, spec.persist)
            highlight = false
            open = false
        }
        HelpDialog(topic, lang, firstRun, onGotIt = { finish(HelpIntroState.SEEN) }, onSkip = { finish(HelpIntroState.SKIPPED) })
    }
}

@Composable
fun HelpDialog(topic: HelpTopic, lang: String, firstRun: Boolean, onGotIt: () -> Unit, onSkip: () -> Unit) {
    val colors = LogicMixTokens.colors
    val shape = LogicMixTokens.radii.large
    Dialog(onDismissRequest = onSkip, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .fillMaxWidth(0.9f)
                    .heightIn(max = maxHeight * 0.8f)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surface)
                    .background(colors.cardBrush)
                    .border(BorderStroke(1.dp, colors.cardBorder), shape),
            ) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                        Text(
                            HelpUiText.HEADING[lang], style = LogicMixTokens.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() },
                        )
                        Text(topic.title[lang], style = LogicMixTokens.typography.labelLarge, color = colors.gold, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        Modifier.size(LogicMixTokens.minTouchTarget).clip(LogicMixTokens.radii.medium)
                            .clickable(role = Role.Button, onClick = withTap(onSkip))
                            .semantics { contentDescription = HelpUiText.CLOSE[lang] },
                        contentAlignment = Alignment.Center,
                    ) { LogicMixIcon(R.drawable.ic_close, MaterialTheme.colorScheme.onSurface) }
                }
                LazyColumn(
                    Modifier.weight(1f, fill = false).fillMaxWidth(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(topic.sections) { HelpSectionView(it, lang) }
                    item {
                        Text(
                            HelpUiText.FREE_NOTE[lang], style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        )
                    }
                }
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (firstRun) DialogButton(HelpUiText.SKIP[lang], onSkip, filled = false, modifier = Modifier.weight(1f))
                    DialogButton(HelpUiText.GOT_IT[lang], onGotIt, filled = true, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HelpSectionView(section: HelpSection, lang: String) {
    val renderer = LocalHelpExampleRenderer.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(section.title[lang], style = MaterialTheme.typography.titleMedium, color = LogicMixTokens.colors.gold, fontWeight = FontWeight.Bold)
        Text(section.body[lang], style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        if (renderer != null) section.examples.forEach { renderer(it, Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun DialogButton(label: String, onClick: () -> Unit, filled: Boolean, modifier: Modifier) {
    val colors = LogicMixTokens.colors
    val shape = LogicMixTokens.radii.medium
    Box(
        modifier
            .heightIn(min = LogicMixTokens.minTouchTarget)
            .clip(shape)
            .then(if (filled) Modifier.background(colors.primaryActionBrush) else Modifier.background(colors.cardBrush))
            .border(BorderStroke(1.dp, colors.cardBorder), shape)
            .clickable(role = Role.Button, onClick = withTap(onClick))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, style = LogicMixTokens.typography.labelLarge, textAlign = TextAlign.Center,
            color = if (filled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
