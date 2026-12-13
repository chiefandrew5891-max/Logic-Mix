package com.akynex.logicmix.feature.visual

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.GameTool
import com.akynex.logicmix.core.designsystem.GameToolRow
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.visual.seq.RuleDesc
import com.akynex.logicmix.domain.visual.seq.SeqDebug
import com.akynex.logicmix.domain.visual.seq.SeqGame
import com.akynex.logicmix.domain.visual.seq.SeqLayer
import com.akynex.logicmix.domain.visual.seq.SeqState
import com.akynex.logicmix.domain.visual.seq.seqRole
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card

@Composable
private fun roleName(layers: List<SeqLayer>, i: Int): String = stringResource(when (seqRole(layers, i)) { 0 -> R.string.seq_role_0; 1 -> R.string.seq_role_1; else -> R.string.seq_role_2 })

/** Text of one rule, always produced from the model's [RuleDesc]; nothing is written per task. */
@Composable
private fun ruleAction(d: RuleDesc, layers: List<SeqLayer>): String = when (d.kind) {
    "rot" -> stringResource(if (d.b >= 0) R.string.seq_r_rot_cw else R.string.seq_r_rot_ccw, d.a)
    "prog" -> stringResource(R.string.seq_r_prog, d.a, d.b)
    "altrot" -> stringResource(R.string.seq_r_altrot, d.a, d.b)
    "mirror" -> stringResource(R.string.seq_r_mirror)
    "cshift" -> stringResource(if (d.b >= 0) R.string.seq_r_cshift_cw else R.string.seq_r_cshift_ccw, d.a)
    "ccycle" -> stringResource(R.string.seq_r_ccycle, d.a)
    "cswap" -> stringResource(R.string.seq_r_cswap)
    "scale" -> stringResource(R.string.seq_r_scale)
    "morph" -> stringResource(R.string.seq_r_morph)
    "grow" -> stringResource(R.string.seq_r_grow, d.a)
    "shrink" -> stringResource(R.string.seq_r_shrink, d.a)
    "mshift" -> stringResource(if (d.b >= 0) R.string.seq_r_mshift_cw else R.string.seq_r_mshift_ccw, d.a)
    "mxor" -> stringResource(R.string.seq_r_mxor)
    "logic" -> stringResource(when (d.a) { 0 -> R.string.seq_r_logic_0; 1 -> R.string.seq_r_logic_1; else -> R.string.seq_r_logic_2 }, roleName(layers, d.b))
    "invert" -> stringResource(R.string.seq_r_invert)
    "spin" -> stringResource(if (d.b >= 0) R.string.seq_r_spin_cw else R.string.seq_r_spin_ccw, d.a)
    "every" -> stringResource(R.string.seq_w_every, d.a, ruleAction(d.inner[0], layers))
    "cond" -> {
        val pred = stringResource(when (d.b) { 0 -> R.string.seq_p_0; 1 -> R.string.seq_p_1; 2 -> R.string.seq_p_2; 3 -> R.string.seq_p_3; 4 -> R.string.seq_p_4; else -> R.string.seq_p_5 }, roleName(layers, d.a))
        stringResource(R.string.seq_w_cond, pred, ruleAction(d.inner[0], layers))
    }
    "alt" -> stringResource(R.string.seq_w_alt, ruleAction(d.inner[0], layers), ruleAction(d.inner[1], layers))
    else -> stringResource(R.string.seq_unknown)
}

@Composable
private fun categoryName(c: String): String = stringResource(when (c) { "spatial" -> R.string.seq_cat_spatial; "color" -> R.string.seq_cat_color; "shape" -> R.string.seq_cat_shape; else -> R.string.seq_cat_presence })

/** Sequence screen content (debug test mode only for now): four pictures, the unknown fifth, four options, hints, and the explanation after solving. */
@Composable
internal fun SequenceContent(game: SeqGame, debug: Boolean, vm: VisualViewModel) {
    val task = game.task
    val layers = task.model.initial.layers
    val ink = MaterialTheme.colorScheme.onBackground
    val dark = LogicMixTokens.colors.isDark
    val pal = remember(dark) { SeqPalette(dark) }
    val bg = MaterialTheme.colorScheme.surface
    val ring = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
    var zoom by remember(task.id) { mutableStateOf<SeqState?>(null) }
    val hint = game.lastHint
    val focus = hint?.layer
    val big = task.spec.difficulty >= 4

    Text(stringResource(R.string.vtm_sequence_v2), style = LogicMixTokens.typography.titleLarge, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text(stringResource(R.string.seq_q), style = LogicMixTokens.typography.titleMedium, color = ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    // Hard levels get bigger pictures: three plus two instead of five in a row.
    val items: List<SeqState?> = task.shown + listOf(if (game.solved) task.options[task.correct] else null)
    val rows = if (big) listOf(items.take(3), items.drop(3)) else listOf(items)
    val perRow = if (big) 3 else 5
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val pad = (perRow - row.size) / 2f
                if (pad > 0f) Spacer(Modifier.weight(pad))
                row.forEach { st ->
                    SeqCardArt(
                        st, pal, bg, ring, focus, unknownMark = ink.copy(alpha = 0.55f),
                        modifier = Modifier.weight(1f).aspectRatio(1f)
                            .pointerInput(st) { detectTapGestures(onTap = { if (st != null) zoom = st }) },
                    )
                }
                if (pad > 0f) Spacer(Modifier.weight(pad))
            }
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (r in 0..1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (c in 0..1) {
                val i = r * 2 + c
                val isWrong = i in game.wrong
                val isRight = game.solved && i == task.correct
                SeqCardArt(
                    task.options[i], pal, bg, if (isRight) LogicMixTokens.colors.success else ring, null,
                    modifier = Modifier.weight(1f).aspectRatio(1f).alpha(if (isWrong) 0.32f else 1f)
                        .then(if (isRight) Modifier.border(3.dp, LogicMixTokens.colors.success, CircleShape) else Modifier)
                        .pointerInput(i, game.solved, isWrong) { detectTapGestures(onTap = { if (!game.solved && !isWrong) vm.seqChoose(i) }, onLongPress = { zoom = task.options[i] }) },
                )
            }
        }
    }

    if (!game.solved) Text(stringResource(R.string.seq_how), style = LogicMixTokens.typography.bodySmall, color = ink.copy(alpha = 0.75f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    val msg: String? = when {
        game.solved -> null
        hint == null -> if (game.denial != null) stringResource(R.string.seq_h_none) else null
        hint.rule != null -> stringResource(R.string.seq_line, roleName(layers, hint.layer).replaceFirstChar { it.uppercase() }, ruleAction(hint.rule, layers))
        hint.category != null -> stringResource(R.string.seq_h2, roleName(layers, hint.layer), categoryName(hint.category))
        else -> stringResource(R.string.seq_h1, roleName(layers, hint.layer))
    }
    if (msg != null) Text(msg, style = LogicMixTokens.typography.bodyMedium, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    if (!game.solved && hint != null && game.denial != null) Text(stringResource(R.string.seq_h_none), style = LogicMixTokens.typography.bodySmall, color = ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    if (game.solved) {
        Card {
            Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.seq_pattern), style = LogicMixTokens.typography.titleMedium, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            game.explanation().forEach { d ->
                Text(
                    stringResource(R.string.seq_line, roleName(layers, d.layer).replaceFirstChar { it.uppercase() }, ruleAction(d, layers)),
                    color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                )
            }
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
            Text(SeqDebug.report(task), fontFamily = FontFamily.Monospace, fontSize = 9.sp, lineHeight = 11.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth())
        }
    }

    zoom?.let { z ->
        Dialog(onDismissRequest = { zoom = null }) {
            Box(Modifier.fillMaxWidth().clip(CircleShape).background(bg).pointerInput(Unit) { detectTapGestures(onTap = { zoom = null }) }) {
                SeqCardArt(z, pal, bg, ring, focus, Modifier.fillMaxWidth().aspectRatio(1f))
            }
        }
    }
}
