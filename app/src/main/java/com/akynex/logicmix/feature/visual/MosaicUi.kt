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
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.ImageBitmap
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.GameTool
import com.akynex.logicmix.core.designsystem.GameToolRow
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.visual.mosaic.MosaicGame
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card

/** Mosaic (stained-glass) screen content, debug test mode only: how-to, the picture with holes, the tray and the tools. */
@Composable
internal fun MosaicContent(game: MosaicGame, vm: VisualViewModel) {
    val puzzle = game.puzzle
    val texture: ImageBitmap = ImageBitmap.imageResource(R.drawable.mosaic_glass)
    var selected by remember(puzzle.id) { mutableStateOf<Int?>(null) }
    val pick = selected?.takeIf { it in game.free }
    Text(stringResource(R.string.vtm_mosaic_v2), style = LogicMixTokens.typography.titleLarge, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text(
        stringResource(if (puzzle.rotStep > 0) R.string.mos_how_rotate else R.string.mos_how),
        style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
    )
    MosaicBoard(game, texture, pick, { selected = it }, vm::mosaicPlace)
    if (!game.solved) {
        GameToolRow(listOf(
            GameTool(stringResource(R.string.mos_rotate_back), { pick?.let { vm.mosaicRotate(it, -1) } }, enabled = pick != null && puzzle.rotStep > 0),
            GameTool(stringResource(R.string.vi_rotate), { pick?.let { vm.mosaicRotate(it, 1) } }, enabled = pick != null && puzzle.rotStep > 0),
            GameTool(stringResource(R.string.vi_undo), vm::mosaicUndo, enabled = game.history.isNotEmpty()),
            GameTool(stringResource(R.string.vi_reset), vm::mosaicReset, enabled = game.placed.isNotEmpty()),
            GameTool(stringResource(R.string.cat_hint), vm::hint, enabled = game.hintsUsed < com.akynex.logicmix.domain.hint.HintPolicy.DEFAULT_MAX),
        ))
    } else {
        Card {
            Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center)
            Text(stringResource(R.string.mos_done), color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        }
        ActionButton(stringResource(R.string.game_next), vm::next, filled = true)
    }
}
