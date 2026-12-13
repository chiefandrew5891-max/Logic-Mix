package com.akynex.logicmix.feature.visual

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
import com.akynex.logicmix.domain.visual.paradox.ParadoxGame
import com.akynex.logicmix.domain.visual.paradox.ParadoxKind
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card

/** Area Paradox v2 screen content (debug test mode): how-to, sample + sheet + tray, tools and, once solved, the explanation. */
@Composable
internal fun ParadoxContent(game: ParadoxGame, vm: VisualViewModel) {
    val puzzle = game.puzzle
    val orient = remember(puzzle.id) { newOrientMap() }
    var selected by remember(puzzle.id) { mutableStateOf<Int?>(null) }
    val solved = game.solved
    Text(stringResource(R.string.vi_fam_paradox), style = LogicMixTokens.typography.titleLarge, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text(stringResource(if (puzzle.gapAppears) R.string.par_how_gap else R.string.par_how_fill), style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    ParadoxBoard(game, orient, selected, { selected = it }, vm::paradoxPlace, vm::paradoxLift, stringResource(R.string.par_sample), stringResource(R.string.par_yours))
    if (game.copiedSample) {
        Text(stringResource(R.string.par_copied), color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    if (!solved) {
        val id = selected
        fun turn(change: (Pair<Int, Boolean>) -> Pair<Int, Boolean>) {
            val piece = id ?: return
            val cur = orient[piece] ?: game.placed[piece]?.let { it.rot to it.flip } ?: (0 to false)
            if (piece in game.placed) vm.paradoxLift(piece)
            orient[piece] = change(cur)
        }
        GameToolRow(listOf(
            GameTool(stringResource(R.string.vi_rotate), { turn { (it.first + 1) % 4 to it.second } }, enabled = id != null),
            GameTool(stringResource(R.string.vi_flip), { turn { it.first to !it.second } }, enabled = id != null),
            GameTool(stringResource(R.string.vi_undo), vm::paradoxUndo, enabled = game.history.isNotEmpty()),
            GameTool(stringResource(R.string.vi_reset), vm::paradoxReset, enabled = game.placed.isNotEmpty()),
            GameTool(stringResource(R.string.cat_hint), vm::hint),
        ))
    } else {
        Card {
            Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center)
            Text(stringResource(R.string.vi_paradox_title), style = LogicMixTokens.typography.titleMedium, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center)
            ParadoxExplain(puzzle)
            Text(
                stringResource(if (puzzle.kind == ParadoxKind.MISSING_SQUARE) R.string.par_explain_missing else R.string.par_explain_fib),
                color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center,
            )
            Text(stringResource(R.string.par_explain_legend), style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        }
        ActionButton(stringResource(R.string.game_next), vm::next, filled = true)
    }
}
