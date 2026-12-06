package com.akynex.logicmix.feature.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.game.nummech.NumMechanic

/** Test-mode controls handed to the Number Logic screen; the real game boards below the panel are untouched. */
class NumberTestActions(
    val select: (kind: String, difficulty: Int) -> Unit,
    val open: (String) -> Unit,
    val step: (Int) -> Unit,
    val restart: () -> Unit,
)

/**
 * Debug panel of the Number Logic test mode: mechanic, difficulty 1..5, open by id, previous/next, restart (which also
 * restores the full hint allowance). The selected option carries a "●" mark so the selection never relies on colour only.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NumberTestPanel(t: VisualTestUi, a: NumberTestActions) {
    val gap = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.nlt_banner), color = LogicMixTokens.colors.gold, style = LogicMixTokens.typography.labelMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = gap, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            fun mark(on: Boolean, s: String) = if (on) "● $s" else s
            CompactButton(mark(t.kind == "all", stringResource(R.string.nlt_all)), { a.select("all", t.difficulty) }, Modifier.widthIn(min = 64.dp))
            CompactButton(mark(t.kind == "classic", stringResource(R.string.nlt_classic)), { a.select("classic", t.difficulty) }, Modifier.widthIn(min = 64.dp))
            NumMechanic.entries.forEach { m ->
                CompactButton(mark(t.kind == m.code, stringResource(mechTitle(m))), { a.select(m.code, t.difficulty) }, Modifier.widthIn(min = 64.dp))
            }
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = gap, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.nlt_diff), color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.align(Alignment.CenterVertically))
            (0..5).forEach { d ->
                CompactButton(if (t.difficulty == d) "● ${diffLabel(d)}" else diffLabel(d), { a.select(t.kind, d) }, Modifier.widthIn(min = 48.dp))
            }
        }
        if (t.total == 0) {
            Text(stringResource(R.string.nlt_empty), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        } else {
            Text(
                stringResource(R.string.nlt_task_of, t.index + 1, t.total, t.id),
                color = LogicMixTokens.colors.gold, style = LogicMixTokens.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = gap, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CompactButton(stringResource(R.string.nlt_prev), { a.step(-1) }, Modifier.widthIn(min = 88.dp), enabled = t.index > 0)
            CompactButton(stringResource(R.string.nlt_restart), a.restart, Modifier.widthIn(min = 88.dp), enabled = t.total > 0)
            CompactButton(stringResource(R.string.nlt_next), { a.step(1) }, Modifier.widthIn(min = 88.dp), enabled = t.index < t.total - 1)
        }
        var typed by rememberSaveable { mutableStateOf("") }
        OutlinedTextField(
            value = typed, onValueChange = { typed = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.nlt_id_label)) },
            isError = t.notFound, supportingText = if (t.notFound) ({ Text(stringResource(R.string.nlt_not_found)) }) else null,
        )
        CompactButton(stringResource(R.string.nlt_go), { a.open(typed) }, Modifier.fillMaxWidth(), enabled = typed.isNotBlank())
    }
}

@Composable
private fun diffLabel(d: Int) = if (d == 0) stringResource(R.string.nlt_all) else d.toString()
