package com.akynex.logicmix.feature.visual

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.GameTool
import com.akynex.logicmix.core.designsystem.GameToolRow
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.visual.key.KeyGame
import com.akynex.logicmix.domain.visual.key.KeyView

/** Keyhole screen (debug test mode only for now): the lock on top, the rule for the keys, then four numbered key sections. */
@Composable
internal fun KeyholeContent(game: KeyGame, vm: VisualViewModel) {
    val task = game.task
    val ink = MaterialTheme.colorScheme.onBackground
    val dark = LogicMixTokens.colors.isDark
    val pal = remember(dark) { KeyPalette(dark) }
    val hint = game.lastHint
    val ringColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
    val back = task.spec.view == KeyView.BACK

    Text(stringResource(R.string.vtm_key_v2), style = LogicMixTokens.typography.titleLarge, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text(stringResource(R.string.key_q), style = LogicMixTokens.typography.titleMedium, color = ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        KeyLockView(task.hole, pal, Modifier.fillMaxWidth(0.62f).aspectRatio(1f), marker = if (!game.solved) hint?.marker else null)
    }
    Text(stringResource(R.string.key_lock), color = ink.copy(alpha = 0.7f), fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    Text(
        stringResource(if (back) R.string.key_view_back else R.string.key_view_front),
        style = LogicMixTokens.typography.bodyMedium, color = LogicMixTokens.colors.gold, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
    )
    Text(stringResource(R.string.key_how), style = LogicMixTokens.typography.bodySmall, color = ink.copy(alpha = 0.75f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in 0..1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (col in 0..1) {
                val i = row * 2 + col
                val isWrong = i in game.wrong
                val isRight = game.solved && i == task.answer
                Box(
                    Modifier.weight(1f).aspectRatio(1f).alpha(if (isWrong) 0.32f else 1f)
                        .then(if (isRight) Modifier.border(3.dp, LogicMixTokens.colors.success, RoundedCornerShape(8.dp)) else Modifier.border(1.dp, ringColor, RoundedCornerShape(8.dp)))
                        .pointerInput(i, game.solved, isWrong) { detectTapGestures(onTap = { if (!game.solved && !isWrong) vm.keyChoose(i) }) },
                ) {
                    KeySectionView(task.options[i].shown, pal, Modifier.matchParentSize())
                    Text((i + 1).toString(), color = ink.copy(alpha = 0.8f), fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.align(Alignment.TopStart).padding(6.dp))
                }
            }
        }
    }

    if (!game.solved && hint != null) {
        Text(
            when (hint.level) {
                1 -> stringResource(if (back) R.string.key_h1_back else R.string.key_h1_front)
                2 -> stringResource(R.string.key_h2)
                else -> stringResource(R.string.key_h3)
            },
            style = LogicMixTokens.typography.bodyMedium, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        hint.ghost?.let { g -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { KeySectionView(g, pal, Modifier.fillMaxWidth(0.4f).aspectRatio(1f), ghost = true) } }
    }
    if (!game.solved && game.denial != null) Text(stringResource(R.string.key_h_none), style = LogicMixTokens.typography.bodySmall, color = ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    if (game.solved) {
        com.akynex.logicmix.feature.game.Card {
            Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            KeySolveCard(game, pal)
        }
        com.akynex.logicmix.feature.game.ActionButton(stringResource(R.string.game_next), vm::next, filled = true)
    } else {
        GameToolRow(listOf(
            GameTool(stringResource(R.string.cat_hint), vm::hint, enabled = game.hintsUsed < HintPolicy.DEFAULT_MAX),
            GameTool(stringResource(R.string.vi_reset), vm::restart),
        ))
    }
}

@Composable
private fun KeySolveCard(game: KeyGame, pal: KeyPalette) {
    val task = game.task
    val plan = remember(task.id) { KeySolvePlan(task.spec.view == KeyView.BACK, task.spec.angle) }
    val clock = remember(task.id) { Animatable(0f) }
    LaunchedEffect(task.id) { clock.animateTo(plan.total, tween(plan.total.toInt(), easing = LinearEasing)) }
    val stage by remember(plan) { derivedStateOf { plan.stage(clock.value) } }
    val caption = stringResource(when (stage) { 0 -> R.string.key_s_sel; 1 -> R.string.key_s_flip; 2 -> R.string.key_s_turn; else -> R.string.key_s_fit })
    Text(caption, style = LogicMixTokens.typography.bodyMedium, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        KeySolveView(task.hole, task.options[task.answer].shown, plan, pal, { clock.value }, Modifier.fillMaxWidth(0.7f).aspectRatio(1f))
    }
}
