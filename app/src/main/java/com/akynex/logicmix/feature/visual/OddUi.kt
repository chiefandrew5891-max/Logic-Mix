package com.akynex.logicmix.feature.visual

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.GameTool
import com.akynex.logicmix.core.designsystem.GameToolRow
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.visual.odd.OddGame
import com.akynex.logicmix.domain.visual.odd.OddRule
import com.akynex.logicmix.domain.visual.odd.OddDebug
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card

private val catNames = listOf(R.string.odd_cat_0, R.string.odd_cat_1, R.string.odd_cat_2, R.string.odd_cat_3, R.string.odd_cat_4, R.string.odd_cat_5)
private val groupHints = listOf(R.string.odd_g_0, R.string.odd_g_1, R.string.odd_g_2, R.string.odd_g_3, R.string.odd_g_4, R.string.odd_g_5, R.string.odd_g_6)

/** Explanation text for a rule; built only from the model's [OddRule] (tag plus the shared and the odd value). */
@Composable
private fun explanationText(r: OddRule): String = stringResource(
    when (r.kind) {
        "curve_corners" -> R.string.odd_x_curve_corners
        "curve_smooth" -> R.string.odd_x_curve_smooth
        "convex" -> R.string.odd_x_convex
        "holes" -> R.string.odd_x_holes
        "parallel" -> R.string.odd_x_parallel
        "sides_parity" -> R.string.odd_x_sides_parity
        "sides_prime" -> R.string.odd_x_sides_prime
        "sides_mult3" -> R.string.odd_x_sides_mult3
        "petals_parity" -> R.string.odd_x_petals_parity
        "petals_inner" -> R.string.odd_x_petals_inner
        "nest" -> R.string.odd_x_nest
        "congruent" -> R.string.odd_x_congruent
        "mirror" -> R.string.odd_x_mirror
        "sym_axes" -> R.string.odd_x_sym_axes
        "sym_chiral" -> R.string.odd_x_sym_chiral
        "sym_defect" -> R.string.odd_x_sym_defect
        "sym_central" -> R.string.odd_x_sym_central
        "ring_reverse" -> R.string.odd_x_ring_reverse
        "ring_swap" -> R.string.odd_x_ring_swap
        "ring_opposite" -> R.string.odd_x_ring_opposite
        "ring_pattern" -> R.string.odd_x_ring_pattern
        "ring_arrow" -> R.string.odd_x_ring_arrow
        "graph_loop" -> R.string.odd_x_graph_loop
        "graph_regions" -> R.string.odd_x_graph_regions
        "graph_components" -> R.string.odd_x_graph_components
        else -> R.string.odd_x_graph_crossings
    },
    r.a, r.b,
)

/** Odd One Out screen (debug test mode only for now): four equal cards in a 2 x 2 grid, hints, the explanation after solving, and the debug report. */
@Composable
internal fun OddContent(game: OddGame, debug: Boolean, vm: VisualViewModel) {
    val task = game.task
    val ink = MaterialTheme.colorScheme.onBackground
    val dark = LogicMixTokens.colors.isDark
    val pal = remember(dark) { OddPalette(dark) }
    val bg = MaterialTheme.colorScheme.surface
    val ring = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
    val hint = game.lastHint

    Text(stringResource(R.string.vtm_odd_v2), style = LogicMixTokens.typography.titleLarge, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text(stringResource(R.string.odd_q), style = LogicMixTokens.typography.titleMedium, color = ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in 0..1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (col in 0..1) {
                val i = row * 2 + col
                val isWrong = i in game.wrong
                val isRight = game.solved && i == task.answer
                OddCardArt(
                    task.figs[i], pal, bg, if (isRight) LogicMixTokens.colors.success else ring, hint?.focus,
                    modifier = Modifier.weight(1f).aspectRatio(1f).alpha(if (isWrong) 0.32f else 1f)
                        .then(if (isRight) Modifier.border(3.dp, LogicMixTokens.colors.success, RoundedCornerShape(14.dp)) else Modifier)
                        .pointerInput(i, game.solved, isWrong) { detectTapGestures(onTap = { if (!game.solved && !isWrong) vm.oddChoose(i) }) },
                )
            }
        }
    }

    if (!game.solved) Text(stringResource(R.string.odd_how), style = LogicMixTokens.typography.bodySmall, color = ink.copy(alpha = 0.75f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    if (!game.solved && hint != null) {
        val msg = when {
            hint.group != null && hint.focus == null -> stringResource(groupHints[hint.group])
            hint.focus != null -> stringResource(R.string.odd_h3)
            else -> stringResource(R.string.odd_h1, stringResource(catNames[hint.cat]))
        }
        Text(msg, style = LogicMixTokens.typography.bodyMedium, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    if (!game.solved && game.denial != null) Text(stringResource(R.string.odd_h_none), style = LogicMixTokens.typography.bodySmall, color = ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    if (game.solved) {
        Card {
            Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.odd_pattern), style = LogicMixTokens.typography.titleMedium, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(explanationText(game.explanation()), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth())
        }
        ActionButton(stringResource(R.string.game_next), vm::next, filled = true)
    } else {
        GameToolRow(listOf(
            GameTool(stringResource(R.string.cat_hint), vm::hint, enabled = game.hintsUsed < HintPolicy.DEFAULT_MAX),
            GameTool(stringResource(R.string.vi_reset), vm::restart),
        ))
    }

    if (debug) {
        Card {
            Text(OddDebug.report(task), fontFamily = FontFamily.Monospace, fontSize = 9.sp, lineHeight = 11.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth())
        }
    }
}
