package com.akynex.logicmix.feature.visual

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.GameTool
import com.akynex.logicmix.core.designsystem.GameToolRow
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.visual.silhouette.SilGame
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card

/** Silhouette Assembly screen content (debug test mode only): how-to, silhouette with tray, hint line and tools. */
@Composable
internal fun SilhouetteContent(game: SilGame, vm: VisualViewModel) {
    val puzzle = game.puzzle
    val ink = MaterialTheme.colorScheme.onBackground
    var selected by remember(puzzle.id) { mutableStateOf<Int?>(null) }
    val sel = selected

    Text(stringResource(R.string.vtm_silhouette_v2), style = LogicMixTokens.typography.titleLarge, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    if (!game.solved) {
        Text(stringResource(R.string.sil_how), style = LogicMixTokens.typography.bodyMedium, color = ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.sil_placed, game.placedCount, puzzle.pieces.size), style = LogicMixTokens.typography.bodySmall, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }

    SilhouetteBoard(
        game = game, ink = ink, selected = sel,
        onSelect = { selected = it },
        onPlace = { i, x, y -> vm.silPlace(i, x, y) },
        onPick = vm::silPick,
        onRotate = { vm.silTurn(it, 1) },
    )

    val h = game.shown
    val msg: String? = when {
        h != null -> when (h.key) {
            "piece" -> stringResource(R.string.sil_h_piece)
            "area" -> stringResource(R.string.sil_h_area)
            "turn" -> {
                val o = h.params.getOrNull(0) ?: 0
                val deg = (o / 2) * puzzle.rotStep
                if (o % 2 == 1) stringResource(R.string.sil_h_flip, deg) else stringResource(R.string.sil_h_turn, deg)
            }
            else -> null
        }
        game.lastHintFailed -> stringResource(R.string.sil_h_none)
        else -> null
    }
    if (msg != null) Text(msg, style = LogicMixTokens.typography.bodyMedium, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    if (game.solved) {
        Card {
            Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.sil_done), color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        ActionButton(stringResource(R.string.game_next), vm::next, filled = true)
    } else {
        val tools = mutableListOf(
            GameTool(stringResource(R.string.sil_turn_left), { sel?.let { vm.silTurn(it, -1) } }, enabled = sel != null),
            GameTool(stringResource(R.string.sil_turn_right), { sel?.let { vm.silTurn(it, 1) } }, enabled = sel != null),
        )
        if (puzzle.mirror) tools += GameTool(stringResource(R.string.sil_flip), { sel?.let { vm.silFlip(it) } }, enabled = sel != null)
        GameToolRow(tools)
        GameToolRow(listOf(
            GameTool(stringResource(R.string.vi_undo), vm::silUndo, enabled = game.canUndo),
            GameTool(stringResource(R.string.cat_hint), vm::hint, enabled = game.hintsUsed < HintPolicy.DEFAULT_MAX),
            GameTool(stringResource(R.string.vi_reset), vm::silReset, enabled = game.canUndo),
        ))
    }
}
