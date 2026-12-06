package com.akynex.logicmix.feature.wordlogic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.core.designsystem.hintFrame
import com.akynex.logicmix.domain.wordlogic.mech.RebusAction
import com.akynex.logicmix.domain.wordlogic.mech.RebusPuzzle
import com.akynex.logicmix.domain.wordlogic.mech.RebusState
import com.akynex.logicmix.domain.wordlogic.play.WordGame
import com.akynex.logicmix.domain.wordlogic.text.TextRules
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.wordlogic.rebus.RebusBadge
import com.akynex.logicmix.feature.wordlogic.rebus.RebusCell
import com.akynex.logicmix.feature.wordlogic.rebus.RebusPicture
import com.akynex.logicmix.feature.wordlogic.rebus.RebusRenderModel

/** Pale "sticker" card behind every picture, so the same drawings read on both themes. */
private val PictureCard = Color(0xFFF3EEFB)

/**
 * Rebus (№57): vector pictures and letters arranged as the author specified, operation badges, and a text answer typed
 * with the system keyboard (the only input that covers every alphabet, accents and Chinese). The text field is an IME
 * buffer; the domain state ([RebusState.input]) stays the source of truth and the buffer follows it (undo, reset, restore).
 */
@Composable
fun RebusBoard(game: WordGame, ui: WordMechanicUi, io: BoardIo) {
    val p = game.puzzle as RebusPuzzle
    val s = game.state as RebusState
    val rows = remember(p.id) { RebusRenderModel.rows(p) }
    val legend = remember(p.id) { RebusRenderModel.legend(p) }
    val solved = game.solved

    var field by rememberSaveable(p.id, stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(s.input, TextRange(s.input.length))) }
    // Typing never reads the game back (the flow can lag a frame); only undo, reset, restore and opening bump the epoch.
    LaunchedEffect(ui.epoch) {
        if (field.text != s.input) field = TextFieldValue(s.input, TextRange(s.input.length))
    }

    Column(verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingM), horizontalAlignment = Alignment.CenterHorizontally) {
        rows.forEach { row -> RebusRow(row, solved, game.focus) }
        if (legend.isNotEmpty()) RebusLegend(legend)
        if (!solved) {
            OutlinedTextField(
                value = field,
                onValueChange = { v ->
                    field = v
                    io.act(RebusAction.SetInput(v.text))
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.wlm_rebus_answer)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { io.act(RebusAction.Submit) }),
            )
            ActionButton(stringResource(R.string.game_submit), { io.act(RebusAction.Submit) }, filled = true, enabled = s.input.isNotBlank())
            if (s.attempts > 0) Text(stringResource(R.string.wlm_rebus_attempts, s.attempts), style = LogicMixTokens.typography.labelMedium, color = LogicMixTokens.colors.gold)
        }
    }
}

@Composable
private fun RebusRow(row: List<RebusCell>, solved: Boolean, focus: Set<String>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val n = row.size.coerceAtLeast(1)
        val gap = LogicMixTokens.spacingS
        val cell = ((maxWidth - gap * (n - 1)) / n).coerceIn(48.dp, 96.dp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally), verticalAlignment = Alignment.Top) {
            row.forEach { RebusCellView(it, cell, solved, "term:${it.term}" in focus) }
        }
    }
}

@Composable
private fun RebusCellView(cell: RebusCell, size: androidx.compose.ui.unit.Dp, solved: Boolean, marked: Boolean) {
    Column(Modifier.hintFrame(marked), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingXs)) {
        val shape = LogicMixTokens.radii.medium
        val border = if (solved) LogicMixTokens.colors.success else LogicMixTokens.colors.cardBorder
        when {
            cell.concept != null -> androidx.compose.foundation.layout.Box(
                Modifier.size(size).clip(shape).background(PictureCard).border(1.5.dp, border, shape).padding(size * 0.08f),
            ) { RebusPicture(cell.concept, Modifier.size(size * 0.84f)) }
            cell.literal != null -> TileBox(TileState.NORMAL, Modifier.size(size)) { color ->
                Text(
                    TextRules.display(cell.literal), color = color, textAlign = TextAlign.Center, maxLines = 1,
                    style = LogicMixTokens.typography.headlineMedium,
                )
            }
            else -> TileBox(TileState.LOCKED, Modifier.size(size)) { color -> Text("?", color = color, style = LogicMixTokens.typography.headlineMedium) }
        }
        if (cell.badges.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingXs)) { cell.badges.forEach { Badge(it) } }
        }
    }
}

private fun RebusBadge.label(): String = when (this) {
    is RebusBadge.Pick -> "#$index"
    is RebusBadge.Drop -> "\u2212$index"
    RebusBadge.Reverse -> "\u2194"
    is RebusBadge.Add -> if (atEnd) "+${TextRules.display(text)}" else "${TextRules.display(text)}+"
    is RebusBadge.Replace -> "${TextRules.display(from)}\u2192${TextRules.display(to)}"
    is RebusBadge.Swap -> "$i\u2194$j"
}

@Composable
private fun Badge(b: RebusBadge) {
    val shape = LogicMixTokens.radii.small
    Text(
        b.label(), style = LogicMixTokens.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1,
        modifier = Modifier.clip(shape).background(LogicMixTokens.colors.gold.copy(alpha = 0.18f)).border(1.dp, LogicMixTokens.colors.gold, shape).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun RebusLegend(kinds: Set<String>) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val lines = listOf(
            "Pick" to R.string.wlm_leg_pick, "Drop" to R.string.wlm_leg_drop, "Reverse" to R.string.wlm_leg_reverse,
            "Add" to R.string.wlm_leg_add, "Replace" to R.string.wlm_leg_replace, "Swap" to R.string.wlm_leg_swap,
        )
        lines.filter { it.first in kinds }.forEach {
            Text(stringResource(it.second), style = LogicMixTokens.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}
