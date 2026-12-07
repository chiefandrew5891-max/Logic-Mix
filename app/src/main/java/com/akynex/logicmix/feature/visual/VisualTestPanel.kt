package com.akynex.logicmix.feature.visual

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.visual.VisualDebugCatalog
import com.akynex.logicmix.feature.game.CompactButton

/** Debug-only browser for the old Visual Logic tasks: previous / next / restart / open by id. */
@Composable
internal fun VisualTestPanel(index: Int, onOpen: (Int) -> Unit, onRestart: () -> Unit) {
    val entries = VisualDebugCatalog.entries
    val current = entries.getOrNull(index)
    var typed by rememberSaveable { mutableStateOf("") }
    var notFound by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.nlt_banner), color = LogicMixTokens.colors.gold, style = LogicMixTokens.typography.labelMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(
            stringResource(R.string.nlt_task_of, index + 1, entries.size, current?.id ?: "-"),
            color = LogicMixTokens.colors.gold, style = LogicMixTokens.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        Row6 {
            CompactButton(stringResource(R.string.nlt_prev), { onOpen(index - 1) }, Modifier.widthIn(min = 88.dp), enabled = index > 0)
            CompactButton(stringResource(R.string.nlt_restart), onRestart, Modifier.widthIn(min = 88.dp))
            CompactButton(stringResource(R.string.nlt_next), { onOpen(index + 1) }, Modifier.widthIn(min = 88.dp), enabled = index < entries.size - 1)
        }
        OutlinedTextField(
            value = typed, onValueChange = { typed = it; notFound = false }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.nlt_id_label)) },
            isError = notFound, supportingText = if (notFound) ({ Text(stringResource(R.string.nlt_not_found)) }) else null,
        )
        CompactButton(stringResource(R.string.nlt_go), {
            val hit = VisualDebugCatalog.byId(typed)
            if (hit == null) notFound = true else onOpen(hit.index)
        }, Modifier.fillMaxWidth(), enabled = typed.isNotBlank())
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun Row6(content: @Composable androidx.compose.foundation.layout.FlowRowScope.() -> Unit) =
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, androidx.compose.ui.Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
