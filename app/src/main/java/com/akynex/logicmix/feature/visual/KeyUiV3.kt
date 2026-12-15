package com.akynex.logicmix.feature.visual

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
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

/**
 * Keyhole V3 screen (debug test mode only): the question, one key card, the side we look at the locks from, and a compact grid of identical lock
 * plates. Sizes come from the width the parent really gives (and the screen height for the key card), never from the reference picture.
 */
@Composable
internal fun KeyholeV3Content(game: KeyGame, vm: VisualViewModel) {
    val task = game.task
    val ink = MaterialTheme.colorScheme.onBackground
    val gold = LogicMixTokens.colors.gold
    val dark = LogicMixTokens.colors.isDark
    val pal = remember(dark) { KeyPalette(dark) }
    val hint = game.lastHint
    val back = task.spec.view == KeyView.BACK
    val n = task.options.size

    Text(
        stringResource(R.string.vtm_key_v3) + " · " + task.id.uppercase() + " · D" + task.level,
        style = LogicMixTokens.typography.labelMedium, color = gold, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
    )
    Text(stringResource(R.string.k3_q), style = MaterialTheme.typography.titleMedium, color = ink, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until KeyGame.MAX_ATTEMPTS) Text("\u2665", fontSize = 20.sp, color = if (i < game.attemptsLeft) MaterialTheme.colorScheme.error else ink.copy(alpha = 0.25f), modifier = Modifier.padding(horizontal = 2.dp))
        Text(stringResource(R.string.k3_tries), style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.75f), modifier = Modifier.padding(start = 6.dp))
    }
    if (game.lost) Text(stringResource(R.string.k3_lost), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val screenH = LocalConfiguration.current.screenHeightDp.dp
        val cardH = minOf(maxWidth / 1.7f, screenH * 0.27f)
        val gap = 8.dp
        val cols = if (n <= 6) 3 else 4
        val plateW = ((maxWidth - gap * (cols - 1)) / cols).coerceAtMost(132.dp)
        val plateH = plateW * (PLATE_H / PLATE_W)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            KeyV3Card(task, pal, Modifier.fillMaxWidth().height(cardH), marker = if (!game.solved && (hint?.level ?: 0) >= 2) hint?.marker else null)
            ViewPill(back, ink)
            for (row in (0 until n).chunked(cols)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally)) {
                    for (i in row) {
                        val isWrong = i in game.wrong
                        val isRight = game.solved && i == task.answer
                        Column(Modifier.width(plateW).alpha(if (isWrong) 0.32f else 1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                Modifier.fillMaxWidth().height(plateH)
                                    .then(if (isRight) Modifier.border(3.dp, LogicMixTokens.colors.success, RoundedCornerShape(10.dp)) else if (isWrong) Modifier.border(2.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(10.dp)) else Modifier)
                                    .pointerInput(i, game.solved, isWrong) { detectTapGestures(onTap = { if (!game.solved && !game.lost && !isWrong) vm.keyChoose(i) }) },
                            ) { KeyLockPlateView(task.options[i].shown, pal, Modifier.matchParentSize()) }
                            Box(Modifier.size(22.dp).border(1.5.dp, gold.copy(alpha = 0.8f), CircleShape), contentAlignment = Alignment.Center) {
                                Text(('A' + i).toString(), color = ink, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (!game.solved && hint != null) {
        Text(
            when (hint.level) {
                1 -> stringResource(if (back) R.string.k3_h1_back else R.string.k3_h1_front)
                2 -> stringResource(R.string.k3_h2)
                else -> stringResource(R.string.k3_h3)
            },
            style = LogicMixTokens.typography.bodyMedium, color = gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        hint.ghost?.let { g -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { KeySectionView(g, pal, Modifier.fillMaxWidth(0.34f).aspectRatio(1f), ghost = true) } }
    }
    if (!game.solved && game.denial != null) Text(stringResource(R.string.key_h_none), style = MaterialTheme.typography.bodySmall, color = ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    if (game.solved) {
        com.akynex.logicmix.feature.game.Card {
            Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            KeySolveV3Card(game, pal)
        }
        com.akynex.logicmix.feature.game.ActionButton(stringResource(R.string.game_next), vm::next, filled = true)
    } else if (!game.lost) {
        GameToolRow(listOf(
            GameTool(stringResource(R.string.cat_hint), vm::hint, enabled = game.hintsUsed < HintPolicy.DEFAULT_MAX),
            GameTool(stringResource(R.string.vi_reset), vm::restart),
        ))
    }
}

/** The side the locks are shown from, as a compact eye icon with a short label; the detailed rule lives in the hints. */
@Composable
private fun ViewPill(back: Boolean, ink: androidx.compose.ui.graphics.Color) {
    val gold = LogicMixTokens.colors.gold
    Row(
        Modifier.fillMaxWidth().border(1.dp, gold.copy(alpha = 0.55f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(22.dp, 14.dp)) {
            val w = size.width; val h = size.height
            drawOval(gold, Offset(0f, 0f), Size(w, h), style = Stroke(1.6f))
            drawCircle(gold, h * 0.26f, Offset(w / 2, h / 2))
        }
        Text(
            stringResource(if (back) R.string.k3_view_back else R.string.k3_view_front),
            style = MaterialTheme.typography.bodySmall, color = ink, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun KeySolveV3Card(game: KeyGame, pal: KeyPalette) {
    val task = game.task
    val plan = remember(task.id) { KeySolveV3Plan(task.spec.view == KeyView.BACK, task.spec.angle) }
    val clock = remember(task.id) { Animatable(0f) }
    LaunchedEffect(task.id) { clock.animateTo(plan.total, tween(plan.total.toInt(), easing = LinearEasing)) }
    val stage by remember(plan) { derivedStateOf { plan.stage(clock.value) } }
    val caption = stringResource(when (stage) { 0 -> R.string.k3_s_sel; 1 -> R.string.k3_s_spin; 2 -> R.string.k3_s_turn; 3 -> R.string.k3_s_in; else -> R.string.k3_s_fit })
    Text(caption, style = LogicMixTokens.typography.bodyMedium, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        KeySolveV3View(task, task.options[task.answer].shown, plan, pal, { clock.value }, Modifier.fillMaxWidth(0.62f).aspectRatio(PLATE_W / PLATE_H))
    }
}
