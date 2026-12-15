package com.akynex.logicmix.feature.visual

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.CategoryScaffold
import com.akynex.logicmix.core.designsystem.ChoiceCard
import com.akynex.logicmix.core.designsystem.ChoiceState
import com.akynex.logicmix.core.designsystem.GameHeader
import com.akynex.logicmix.core.designsystem.GameTool
import com.akynex.logicmix.core.designsystem.GameToolRow
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.core.designsystem.XpLine
import com.akynex.logicmix.domain.visual.geo.Figure
import com.akynex.logicmix.domain.visual.geo.GeoFamily
import com.akynex.logicmix.domain.visual.geo.GeoGame
import com.akynex.logicmix.domain.visual.Tile
import com.akynex.logicmix.domain.visual.VisualRule
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card

private val Palette = listOf(Color(0xFF9B7BFF), Color(0xFF3EE6D6), Color(0xFFFFB300), Color(0xFFFF6B7D))

private fun VisualRule.hint(): Int = when (this) {
    VisualRule.SHAPE -> R.string.vl_hint_shape
    VisualRule.COUNT -> R.string.vl_hint_count
    VisualRule.ROTATION -> R.string.vl_hint_rotation
    VisualRule.COLOR -> R.string.vl_hint_color
    VisualRule.POSITION -> R.string.vl_hint_position
    VisualRule.COMBINED -> R.string.vl_hint_combined
    VisualRule.MATRIX -> R.string.vl_hint_matrix
}

@Composable
fun VisualRoute(onBack: () -> Unit, onOpenTest: (() -> Unit)? = null, viewModel: VisualViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    val game = state.game
    val geoState = state.geo
    val testUi by viewModel.test.collectAsState()
    CategoryScaffold {
        GameHeader(
            title = stringResource(R.string.category_visual_logic),
            onBack = onBack,
            subtitle = when {
                viewModel.isTest -> if (testUi.current != null) stringResource(R.string.cat_level, testUi.pos + 1, testUi.tasks.size) else null
                game != null || state.geo != null || state.family != null -> stringResource(R.string.cat_level, state.index + 1, state.total)
                else -> null
            },
        )
        if (viewModel.isTest) VisualTestPanel(testUi, viewModel)
        else if (onOpenTest != null) ActionButton(stringResource(R.string.nlt_open), onOpenTest, filled = false)
        if (state.allDone) {
            Card {
                Text(stringResource(R.string.game_all_done), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center)
                Text(stringResource(R.string.game_all_done_body), color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
            }
            ActionButton(stringResource(R.string.cat_play_again), viewModel::playAgain, filled = true)
        }
        if (state.family != null) HandsContent(state, viewModel)
        state.paradox?.let { ParadoxContent(it, viewModel) }
        state.mosaic?.let { MosaicContent(it, viewModel) }
        state.dissect?.let { DissectContent(it, viewModel) }
        state.silhouette?.let { SilhouetteContent(it, viewModel) }
        state.seq?.let { SequenceContent(it, viewModel.isTest, viewModel) }
        state.odd?.let { OddContent(it, viewModel.isTest, viewModel) }
        state.comp?.let { CompositionContent(it, viewModel.isTest, viewModel) }
        state.key?.let { if (com.akynex.logicmix.domain.visual.key.KeyV3Catalog.isV3(it.task)) KeyholeV3Content(it, viewModel) else KeyholeContent(it, viewModel) }
        state.geo?.let { GeoContent(it, state.xpAwarded, viewModel::choose, viewModel::hint, viewModel::next) }
        if (game != null) {
            val puzzle = game.puzzle
            val skin = remember(puzzle.id) { tileSkin(puzzle.id) }
            Text(stringResource(R.string.vl_prompt), style = LogicMixTokens.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Card {
                Column(Modifier.widthIn(max = 64.dp * puzzle.columns).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingXs)) {
                    puzzle.tiles.indices.chunked(puzzle.columns).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingXs)) {
                            row.forEach { i ->
                                val shown = if (i == puzzle.gapIndex) puzzle.answer.takeIf { game.solved } else puzzle.tiles[i]
                                Box(
                                    Modifier.weight(1f).aspectRatio(1f).clip(LogicMixTokens.radii.small)
                                        .border(BorderStroke(1.dp, LogicMixTokens.colors.cardBorder), LogicMixTokens.radii.small)
                                        .background(MaterialTheme.colorScheme.surface),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (shown != null) TileCanvas(shown, skin, Modifier.fillMaxWidth().aspectRatio(1f).padding(2.dp))
                                    else Text("?", style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.gold)
                                }
                            }
                        }
                    }
                }
            }
            puzzle.options.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingM)) {
                    pair.forEach { option ->
                        val choice = when {
                            game.solved && option.id == puzzle.correctId -> ChoiceState.CORRECT
                            option.id in game.wrong -> ChoiceState.WRONG
                            option.id in game.eliminated || game.solved -> ChoiceState.DISABLED
                            else -> ChoiceState.IDLE
                        }
                        ChoiceCard(choice, { viewModel.choose(option.id) }, Modifier.weight(1f)) {
                            TileCanvas(option.tile, skin, Modifier.widthIn(max = 96.dp).fillMaxWidth().aspectRatio(1f))
                        }
                    }
                }
            }
            if (game.hintShown && !game.solved) {
                Text(stringResource(R.string.cat_hint_line, stringResource(puzzle.rule.hint())), color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            if (game.solved) {
                Card {
                    Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center)
                    XpLine(state.xpAwarded)
                }
                ActionButton(stringResource(R.string.game_next), viewModel::next, filled = true)
            } else {
                GameToolRow(listOf(GameTool(stringResource(R.string.cat_hint), viewModel::hint)))
            }
        }
    }
}

@Composable
private fun TileCanvas(tile: Tile, skin: Int, modifier: Modifier = Modifier) {
    val outline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
    Canvas(modifier) { drawTileArt(tile, Palette[tile.color.coerceIn(0, Palette.lastIndex)], outline, skin) }
}

private fun GeoFamily.prompt(): Int = when (this) {
    GeoFamily.MATRIX -> R.string.vlg_matrix
    GeoFamily.ROTATION -> R.string.vlg_rotation
    GeoFamily.MIRROR -> R.string.vlg_mirror
    GeoFamily.SILHOUETTE -> R.string.vlg_silhouette
    GeoFamily.ABSTRACT -> R.string.vlg_abstract
    GeoFamily.KEYHOLE -> R.string.vlg_keyhole
    GeoFamily.FRAGMENT -> R.string.vlg_fragment
    GeoFamily.SPATIAL -> R.string.vlg_spatial
    GeoFamily.PAPER_FOLD -> R.string.vlg_fold
    GeoFamily.CUBE_NET -> R.string.vlg_net
    GeoFamily.COMPOSE -> R.string.vlg_compose
    GeoFamily.ODD_ONE -> R.string.vlg_odd
    GeoFamily.SEQUENCE -> R.string.vlg_sequence
}

@Composable
private fun GeoContent(game: GeoGame, xp: Int, onChoose: (String) -> Unit, onHint: () -> Unit, onNext: () -> Unit) {
    val puzzle = game.puzzle
    Text(stringResource(puzzle.family.prompt()), style = LogicMixTokens.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    if (puzzle.stimulus.isNotEmpty()) {
        Card {
            if (puzzle.badge.isNotEmpty()) {
                Text(puzzle.badge, style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            val wide = puzzle.family == GeoFamily.SEQUENCE
            Column(Modifier.widthIn(max = if (wide) 360.dp else 72.dp * puzzle.columns.coerceAtLeast(2)).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingXs)) {
                puzzle.stimulus.indices.chunked(puzzle.columns).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingXs)) {
                        row.forEach { i ->
                            val shown = if (i == puzzle.gapIndex) puzzle.stimulus[i].takeIf { game.solved } else puzzle.stimulus[i]
                            GeoPanel(shown, puzzle.family, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
    puzzle.options.chunked(2).forEachIndexed { r, pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingM)) {
            pair.forEachIndexed { c, option ->
                val id = puzzle.optionIds[r * 2 + c]
                val choice = when {
                    game.solved && id == puzzle.correctId -> ChoiceState.CORRECT
                    id in game.wrong -> ChoiceState.WRONG
                    id in game.eliminated || game.solved -> ChoiceState.DISABLED
                    else -> ChoiceState.IDLE
                }
                ChoiceCard(choice, { onChoose(id) }, Modifier.weight(1f)) {
                    FigureArt(option, puzzle.family.artStyle(), Modifier.widthIn(max = 120.dp).fillMaxWidth().aspectRatio(1f))
                }
            }
        }
    }
    if (game.solved) {
        Card {
            Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center)
            XpLine(xp)
        }
        ActionButton(stringResource(R.string.game_next), onNext, filled = true)
    } else {
        GameToolRow(listOf(GameTool(stringResource(R.string.cat_hint), onHint)))
    }
}

@Composable
private fun GeoPanel(figure: Figure?, family: GeoFamily, modifier: Modifier) {
    Box(
        modifier.aspectRatio(1f).clip(LogicMixTokens.radii.small)
            .border(BorderStroke(1.dp, LogicMixTokens.colors.cardBorder), LogicMixTokens.radii.small)
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center,
    ) {
        if (figure != null) FigureArt(figure, family.artStyle(), Modifier.fillMaxWidth().aspectRatio(1f).padding(4.dp))
        else Text("?", style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.gold)
    }
}
