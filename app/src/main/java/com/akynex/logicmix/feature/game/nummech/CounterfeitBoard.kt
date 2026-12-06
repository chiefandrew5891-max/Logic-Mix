package com.akynex.logicmix.feature.game.nummech

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.audio.LocalUiFeedback
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.game.nummech.CoinAction
import com.akynex.logicmix.domain.game.nummech.CoinMode
import com.akynex.logicmix.domain.game.nummech.CounterfeitGame
import com.akynex.logicmix.domain.game.nummech.coinPlacement
import com.akynex.logicmix.domain.game.nummech.NumMechSession
import com.akynex.logicmix.feature.game.ActionButton

/**
 * Counterfeit Coin board on top of the shared [ScalesView]. Coins are identical until the puzzle is solved.
 * Pan placement is local UI state (not part of the saved game); only Weigh / Mark / Accuse go through the domain.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CounterfeitBoard(session: NumMechSession, rev: Int, act: ((NumMechSession) -> Boolean) -> Unit) {
    val game = session.typed<CoinAction, CounterfeitGame>().game
    val def = game.def
    val colors = LogicMixTokens.colors
    val feedback = LocalUiFeedback.current
    // the placement lives in the game state (saved with the session); it is not a move and not a weighing
    val onLeft = game.draft.first
    val onRight = game.draft.second
    var selected by remember(def) { mutableStateOf<Int?>(null) }
    // the scale shows the domain result only while the placement equals the newest weighing
    val shown = game.weighings.lastOrNull()?.takeIf { it.first == onLeft && it.second == onRight }?.third
    val locked = game.solved || game.failed
    val sel = selected
    val focus = LocalMechHint.current?.focus.orEmpty()

    fun item(c: Int, side: Int) = PanItem(c, (c + 1).toString(), ItemKind.COIN, selected = c == sel,
        glow = (game.solved && c == def.hiddenCoin) || c in focus)

    val selNow by rememberUpdatedState(sel)
    fun put(c: Int, pan: Int) = act { s ->
        // the placement is read from the live session, never from a possibly stale composition
        val d = s.typed<CoinAction, CounterfeitGame>().game.draft
        val (l, r) = coinPlacement(d.first, d.second, c, pan)
        s.typed<CoinAction, CounterfeitGame>().act(CoinAction.Arrange(l, r))
    }

    val lean = when (shown) { 1 -> -0.6f; -1 -> 0.6f; else -> 0f }
    val resultRes = when (shown) { 1 -> R.string.nm_bs_left_heavier; -1 -> R.string.nm_bs_right_heavier; 0 -> R.string.nm_bs_balanced; else -> R.string.nm_cc_place }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS), horizontalAlignment = Alignment.CenterHorizontally) {
      PlayField(null) {
        Text(
            pluralStringResource(when (def.mode) { CoinMode.LIGHT -> R.plurals.nmp_cc_rule_light; CoinMode.HEAVY -> R.plurals.nmp_cc_rule_heavy; CoinMode.UNKNOWN -> R.plurals.nmp_cc_rule_unknown }, def.n, def.n),
            style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        Text(stringResource(R.string.nm_cc_left, game.weighings.size, def.maxWeighings), style = LogicMixTokens.typography.titleMedium, color = colors.gold)
        ScalesView(
            lean = lean,
            left = onLeft.sorted().map { item(it, 1) }, right = onRight.sorted().map { item(it, 2) },
            highlightPans = sel != null && !locked,
            onPan = { side -> selNow?.let { c -> if (!locked) { put(c, side); selected = null } } },
            onItem = { c, side ->
                if (!locked) {
                    feedback.tap()
                    val s = selNow
                    // a selected coin goes to the tapped pan even if the tap lands on a coin already lying there
                    if (s != null && s != c) { if (s !in (if (side == 1) onLeft else onRight)) { put(s, side); selected = null } else selected = c }
                    else if (s == null && (c in onLeft || c in onRight)) put(c, 0)
                }
            },
            modifier = Modifier.widthIn(max = 520.dp), description = stringResource(resultRes), layout = ScaleLayout.COINS,
        )
        Text(stringResource(resultRes), style = LogicMixTokens.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)

        FlowRow(
            Modifier.fillMaxWidth().widthIn(max = 520.dp).heightIn(min = 56.dp),
            horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingXs, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingXs),
        ) {
            (0 until def.n).filter { it !in onLeft && it !in onRight }.forEach { c ->
                ItemChip(ItemKind.COIN, (c + 1).toString(), selected = c == sel, dim = c in game.excluded, size = 52.dp, glow = c in focus, onClick = { if (!locked) selected = if (selected == c) null else c })
            }
        }

        if (game.weighings.isNotEmpty()) {
            Text(stringResource(R.string.nm_cc_history), style = LogicMixTokens.typography.bodyMedium, color = colors.gold)
            game.weighings.forEachIndexed { i, (l, r, res) ->
                val sign = when (res) { 1 -> ">"; -1 -> "<"; else -> "=" }
                Text("${i + 1}.  ${l.sorted().map { it + 1 }.joinToString(" ")}  $sign  ${r.sorted().map { it + 1 }.joinToString(" ")}", style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        if (game.failed) Text(stringResource(R.string.nm_cc_failed), style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)

      }
        // control buttons live below the playfield
        if (!game.solved) {
            Box(Modifier.fillMaxWidth()) {
                ActionButton(stringResource(R.string.nm_cc_weigh), onClick = {
                    val l = onLeft; val r = onRight
                    act { it.typed<CoinAction, CounterfeitGame>().act(CoinAction.Weigh(l, r)) }
                }, filled = true, enabled = !locked && onLeft.isNotEmpty() && onLeft.size == onRight.size)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS), modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.weight(1f)) {
                    ActionButton(stringResource(R.string.nm_cc_mark), onClick = {
                        val c = sel ?: return@ActionButton
                        selected = null
                        act { it.typed<CoinAction, CounterfeitGame>().act(CoinAction.Mark(c)) }
                    }, filled = false, enabled = sel != null && !locked && sel !in game.excluded)
                }
                if (def.mode == CoinMode.UNKNOWN) {
                    Box(Modifier.weight(1f)) { ActionButton(stringResource(R.string.nm_cc_accuse_light), onClick = { sel?.let { c -> act { it.typed<CoinAction, CounterfeitGame>().act(CoinAction.Accuse(c, false)) } } }, filled = false, enabled = sel != null && !locked) }
                    Box(Modifier.weight(1f)) { ActionButton(stringResource(R.string.nm_cc_accuse_heavy), onClick = { sel?.let { c -> act { it.typed<CoinAction, CounterfeitGame>().act(CoinAction.Accuse(c, true)) } } }, filled = false, enabled = sel != null && !locked) }
                } else {
                    Box(Modifier.weight(1f)) { ActionButton(stringResource(R.string.nm_cc_accuse), onClick = { sel?.let { c -> act { it.typed<CoinAction, CounterfeitGame>().act(CoinAction.Accuse(c, null)) } } }, filled = false, enabled = sel != null && !locked) }
                }
            }
        }
    }
}
