package com.akynex.logicmix.feature.game.nummech

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.audio.LocalUiFeedback
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.game.nummech.BalanceScalesDef
import com.akynex.logicmix.domain.game.nummech.BalanceScalesGame
import com.akynex.logicmix.domain.game.nummech.NumMechSession
import com.akynex.logicmix.domain.game.nummech.ScaleAction
import com.akynex.logicmix.domain.game.nummech.ScaleKind
import com.akynex.logicmix.domain.game.nummech.ScaleRules

internal fun clueText(a: Int, b: Int, c: Int): String {
    fun coef(k: Int, s: String) = if (k == 1) s else "$k$s"
    return if (b > 0) "${coef(a, "H")} + ${coef(b, "K")} = $c" else "${coef(a, "H")} = $c + ${coef(-b, "K")}"
}

/**
 * Balance Scales board: tap a weight (tray or pan), then tap a pan to put it there, or the tray to take it back.
 * The beam leans to the domain tilt; for the hidden-mass kind only the direction is shown, never the size of the difference.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BalanceScalesBoard(session: NumMechSession, rev: Int, act: ((NumMechSession) -> Boolean) -> Unit) {
    val game = session.typed<ScaleAction, BalanceScalesGame>().game
    val def = game.def
    val assign = game.assign
    var selected by remember(def) { mutableStateOf<Int?>(null) }
    val sel = selected?.takeIf { it in assign.indices }
    val maxW = def.weights.max()
    val sprites = listOf(NumArt.weight(0), NumArt.weight(1), NumArt.weight(2))
    val colors = LogicMixTokens.colors
    val violet = MaterialTheme.colorScheme.primary
    val feedback = LocalUiFeedback.current
    val locked = game.solved

    fun place(w: Int, pan: Int) {
        if (locked) return
        selected = null
        if (assign[w] == pan) return
        act { it.typed<ScaleAction, BalanceScalesGame>().act(ScaleAction.Place(w, pan)) }
    }

    val objectLabel = if (def.massVisible) def.itemMass.toString() else "?"
    val left = listOf(PanItem(-1, objectLabel, sprites[2])) + def.weights.indices.filter { assign[it] == 1 }.map { PanItem(it, def.weights[it].toString(), sprites[weightTier(def.weights[it], maxW)], selected = it == sel) }
    val right = def.weights.indices.filter { assign[it] == 2 }.map { PanItem(it, def.weights[it].toString(), sprites[weightTier(def.weights[it], maxW)], selected = it == sel) }
    val lean = if (def.massVisible) leanOf(ScaleRules.left(def, assign), ScaleRules.right(def, assign)) else game.tilt * 0.6f
    val statusRes = when (game.tilt) { 0 -> R.string.nm_bs_balanced; -1 -> R.string.nm_bs_left_heavier; else -> R.string.nm_bs_right_heavier }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(rule(def), style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (def.kind == ScaleKind.HIDDEN) {
            Text(stringResource(R.string.nm_bs_clues), style = LogicMixTokens.typography.titleMedium, color = colors.gold, textAlign = TextAlign.Center)
            def.clues.forEach { Text(clueText(it.a, it.b, it.c), style = LogicMixTokens.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface) }
        }
        ScalesView(
            lean = lean, left = left, right = right, highlightPans = sel != null && !locked,
            onPan = { side -> sel?.let { place(it, side) } },
            onItem = { key, side ->
                if (!locked) {
                    feedback.tap()
                    // with a weight selected, a tap on a pan puts it there even if it lands on another object
                    if (sel != null && sel != key && assign[sel] != side) place(sel, side)
                    else if (key >= 0) selected = if (selected == key) null else key
                }
            },
            modifier = Modifier.widthIn(max = 520.dp),
            description = stringResource(statusRes),
        )
        Text(stringResource(statusRes), style = LogicMixTokens.typography.titleMedium, color = if (game.tilt == 0) colors.success else MaterialTheme.colorScheme.onSurface)
        if (def.massVisible) {
            Text(stringResource(R.string.nm_bs_masses, ScaleRules.left(def, assign), ScaleRules.right(def, assign)), style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        def.maxWeights?.let {
            Text(stringResource(R.string.nm_bs_used, ScaleRules.placed(assign), it), style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val canReturn = sel != null && assign[sel] != 0 && !locked
        Column(
            Modifier
                .fillMaxWidth().widthIn(max = 520.dp)
                .border(BorderStroke(if (canReturn) 2.dp else 1.dp, if (canReturn) violet else colors.cardBorder), LogicMixTokens.radii.medium)
                .clickable(enabled = canReturn) { feedback.tap(); place(sel!!, 0) }
                .padding(LogicMixTokens.spacingS),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(if (canReturn) R.string.nm_bs_return else R.string.nm_bs_tray), style = LogicMixTokens.typography.bodyMedium, color = if (canReturn) violet else MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(
                Modifier.fillMaxWidth().heightIn(min = 56.dp),
                horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingXs, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingXs),
            ) {
                def.weights.indices.filter { assign[it] == 0 }.forEach { i ->
                    ItemChip(sprites[weightTier(def.weights[i], maxW)], def.weights[i].toString(), selected = i == sel, onClick = {
                        if (!locked) selected = if (selected == i) null else i
                    })
                }
            }
        }
    }
}

@Composable
private fun rule(def: BalanceScalesDef): String = when (def.kind) {
    ScaleKind.EQUALIZE -> stringResource(R.string.nm_bs_rule_equalize, def.itemMass)
    ScaleKind.SUBSET -> stringResource(R.string.nm_bs_rule_subset, def.itemMass)
    ScaleKind.HIDDEN -> stringResource(R.string.nm_bs_rule_hidden)
    ScaleKind.USE_ALL -> stringResource(R.string.nm_bs_rule_use_all, def.itemMass)
    ScaleKind.MINIMAL -> stringResource(R.string.nm_bs_rule_minimal, def.itemMass, def.maxWeights ?: 0)
}
