package com.akynex.logicmix.feature.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.game.nummech.NumMechEntry
import com.akynex.logicmix.domain.game.nummech.NumMechSession
import com.akynex.logicmix.domain.game.nummech.NumMechanic
import com.akynex.logicmix.feature.game.nummech.BalanceScalesBoard
import com.akynex.logicmix.feature.game.nummech.CounterfeitBoard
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
        Card {
            Text("TEST ${t.index + 1}/${t.total} · ${t.id}", style = LogicMixTokens.typography.titleMedium, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS)) {
                Box(Modifier.weight(1f)) { ActionButton("◀", { actions.testStep(-1) }, filled = false, enabled = t.index > 0) }
                Box(Modifier.weight(1f)) { ActionButton("↻", actions.testRestart, filled = false) }
                Box(Modifier.weight(1f)) { ActionButton("▶", { actions.testStep(1) }, filled = true, enabled = t.index < t.total - 1) }
            }
        }
    }
    Card {
        Text(stringResource(R.string.nm_moves, mech.session.moves), style = LogicMixTokens.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Поле неизвестной механики не показывается: такие задания в очередь не попадают.
        board?.invoke(mech.session, mech.rev, actions.act)
    }
    mech.notice?.let {
        Text(stringResource(it), style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    FeedbackText(state)
    if (solved) {
        ActionButton(stringResource(R.string.game_next), onNext, filled = true)
    } else {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS), horizontalAlignment = Alignment.CenterHorizontally) {
            ActionButton(stringResource(R.string.nm_hint, state.hintsUsed), actions.hint, filled = false, icon = R.drawable.ic_info)
            ActionButton(stringResource(R.string.nm_undo), actions.undo, filled = false, enabled = mech.session.canUndo)
            ActionButton(stringResource(R.string.nm_reset), actions.reset, filled = false, enabled = mech.session.moves > 0 || mech.session.canUndo)
        }
    }
}
