package com.akynex.logicmix.feature.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.game.nummech.MechHints
import com.akynex.logicmix.domain.game.nummech.NumMechEntry
import com.akynex.logicmix.domain.game.nummech.NumMechSession
import com.akynex.logicmix.domain.game.nummech.NumMechanic
import com.akynex.logicmix.feature.game.nummech.BalanceScalesBoard
import com.akynex.logicmix.feature.game.nummech.BridgeTorchBoard
import com.akynex.logicmix.feature.game.nummech.CounterfeitBoard
import com.akynex.logicmix.feature.game.nummech.HashiBoard
import com.akynex.logicmix.feature.game.nummech.LocalHowTo
import com.akynex.logicmix.feature.game.nummech.LocalMechHint
import com.akynex.logicmix.feature.game.nummech.hintText
import com.akynex.logicmix.feature.game.nummech.howToText
import com.akynex.logicmix.feature.game.nummech.NumberMazeBoard
import com.akynex.logicmix.feature.game.nummech.MagicSquareBoard
import com.akynex.logicmix.feature.game.nummech.PyramidBoard
import com.akynex.logicmix.feature.game.nummech.KakuroBoard
import com.akynex.logicmix.feature.game.nummech.CryptBoard
import com.akynex.logicmix.feature.game.nummech.HourglassBoard
import com.akynex.logicmix.feature.game.nummech.WaterJugsBoard

/**
 * Игровое поле механики: получает сессию, номер ревизии (меняется после каждого действия, чтобы поле перерисовалось)
 * и функцию выполнения действия. Действие обязано идти через `act`, чтобы ViewModel сохранила состояние и выдала награду один раз.
 */
typealias MechBoard = @Composable (session: NumMechSession, rev: Int, act: ((NumMechSession) -> Boolean) -> Unit) -> Unit

/** Реестр готовых полей. Механика без записи здесь не попадает в очередь Career/Arcade, но остаётся в каталоге. */
object NumMechBoards {
    val boards: Map<NumMechanic, MechBoard> = mapOf(
        NumMechanic.WATER_JUGS to { s, r, a -> WaterJugsBoard(s, r, a) },
        NumMechanic.BALANCE_SCALES to { s, r, a -> BalanceScalesBoard(s, r, a) },
        NumMechanic.COUNTERFEIT to { s, r, a -> CounterfeitBoard(s, r, a) },
        NumMechanic.HOURGLASSES to { s, r, a -> HourglassBoard(s, r, a) },
        NumMechanic.BRIDGE_TORCH to { s, r, a -> BridgeTorchBoard(s, r, a) },
        NumMechanic.HASHI to { s, r, a -> HashiBoard(s, r, a) },
        NumMechanic.NUMBER_MAZE to { s, r, a -> NumberMazeBoard(s, r, a) },
        NumMechanic.MAGIC_SQUARE to { s, r, a -> MagicSquareBoard(s, r, a) },
        NumMechanic.PYRAMID to { s, r, a -> PyramidBoard(s, r, a) },
        NumMechanic.KAKURO to { s, r, a -> KakuroBoard(s, r, a) },
        NumMechanic.CRYPTARITHM to { s, r, a -> CryptBoard(s, r, a) },
    )
    val ready: Set<NumMechanic> get() = boards.keys
}

/** Действия контейнера; поле само их не вызывает. */
class MechActions(
    val act: ((NumMechSession) -> Boolean) -> Unit,
    val undo: () -> Unit,
    val reset: () -> Unit,
    val hint: () -> Unit,
    val testStep: (Int) -> Unit = {},
    val testRestart: () -> Unit = {},
) {
    companion object { val None = MechActions({}, {}, {}, {}) }
}

internal fun mechTitle(m: NumMechanic): Int = when (m) {
    NumMechanic.WATER_JUGS -> R.string.nm_mech_water_jugs
    NumMechanic.BALANCE_SCALES -> R.string.nm_mech_balance_scales
    NumMechanic.COUNTERFEIT -> R.string.nm_mech_counterfeit
    NumMechanic.HOURGLASSES -> R.string.nm_mech_hourglasses
    NumMechanic.BRIDGE_TORCH -> R.string.nm_mech_bridge_torch
    NumMechanic.HASHI -> R.string.nm_mech_hashi
    NumMechanic.MAGIC_SQUARE -> R.string.nm_mech_magic_square
    NumMechanic.PYRAMID -> R.string.nm_mech_pyramid
    NumMechanic.KAKURO -> R.string.nm_mech_kakuro
    NumMechanic.CRYPTARITHM -> R.string.nm_mech_cryptarithm
    NumMechanic.NUMBER_MAZE -> R.string.nm_mech_maze
}

/** Общий контейнер: поле механики, счётчик ходов, Undo/Reset/Hint и результат. */
@Composable
internal fun NumMechContent(state: GameUiState, mech: MechUi, actions: MechActions, onNext: () -> Unit) {
    val board = NumMechBoards.boards[mech.entry.mechanic]
    val solved = state.solved
    state.visualTest?.let { t ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            CompactButton("◀", { actions.testStep(-1) }, Modifier.width(48.dp), enabled = t.index > 0)
            Text("TEST ${t.index + 1}/${t.total} · ${t.id}", style = LogicMixTokens.typography.bodyMedium, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            CompactButton("↻", actions.testRestart, Modifier.width(48.dp))
            CompactButton("▶", { actions.testStep(1) }, Modifier.width(48.dp), enabled = t.index < t.total - 1)
        }
    }
    // Поле неизвестной механики не показывается: такие задания в очередь не попадают.
    // Each board draws its own playfield (PlayField) and puts its control buttons below it.
    var showHowTo by remember(mech.entry.id) { mutableStateOf(false) }
    CompositionLocalProvider(LocalHowTo provides { showHowTo = true }, LocalMechHint provides mech.hint) {
        board?.invoke(mech.session, mech.rev, actions.act)
    }
    if (showHowTo) {
        AlertDialog(
            onDismissRequest = { showHowTo = false },
            title = { Text(stringResource(R.string.nm_howto)) },
            text = { Text(howToText(mech.session.definition), style = LogicMixTokens.typography.bodyMedium, modifier = Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton({ showHowTo = false }) { Text(stringResource(R.string.nm_howto_ok)) } },
        )
    }
    mech.hint?.let { HintCard(hintText(it), mech.hintLevel, it.dead) }
    mech.notice?.let {
        Text(stringResource(it), style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    FeedbackText(state)
    if (solved) {
        ActionButton(stringResource(R.string.game_next), onNext, filled = true)
    } else {
        val hint = if (state.hintsUsed > 0) stringResource(R.string.nm_hint, state.hintsUsed) else stringResource(R.string.nm_hint_plain)
        val undo = stringResource(R.string.nm_undo)
        val reset = stringResource(R.string.nm_reset)
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val style = LogicMixTokens.typography.bodyMedium
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = 6.dp
            val cell = (maxWidth - gap * 2) / 3
            // the labels are never shrunk or ellipsized: if one does not fit its third of the row, the buttons wrap to two rows
            val needed = listOf(hint, undo, reset).maxOf { with(density) { measurer.measure(it, style, maxLines = 1).size.width.toDp() } } + 18.dp
            val canUndo = mech.session.canUndo
            val canReset = mech.session.moves > 0 || mech.session.canUndo
            if (needed <= cell) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    CompactButton(hint, actions.hint, Modifier.weight(1f))
                    CompactButton(undo, actions.undo, Modifier.weight(1f), enabled = canUndo)
                    CompactButton(reset, actions.reset, Modifier.weight(1f), enabled = canReset)
                }
            } else {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    CompactButton(hint, actions.hint, Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        CompactButton(undo, actions.undo, Modifier.weight(1f), enabled = canUndo)
                        CompactButton(reset, actions.reset, Modifier.weight(1f), enabled = canReset)
                    }
                }
            }
        }
    }
}

/** Hint text stays on screen until the player acts, undoes, resets or asks for the next hint level. */
@Composable
private fun HintCard(text: String, level: Int, dead: Boolean) {
    val colors = LogicMixTokens.colors
    val shape = LogicMixTokens.radii.large
    Column(
        Modifier.fillMaxWidth().clip(shape).background(colors.cardBrush)
            .border(BorderStroke(1.5.dp, if (dead) MaterialTheme.colorScheme.error else colors.gold), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(stringResource(R.string.nm_hint_card_title, level, MechHints.MAX_LEVEL), style = LogicMixTokens.typography.bodyMedium, color = colors.gold)
        Text(text, style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun CompactButton(label: String, onClick: () -> Unit, modifier: Modifier, enabled: Boolean = true) {
    val colors = LogicMixTokens.colors
    val shape = LogicMixTokens.radii.large
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(colors.cardBrush)
            .border(BorderStroke(1.dp, colors.cardBorder), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, style = LogicMixTokens.typography.bodyMedium, maxLines = 2, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.4f),
        )
    }
}
