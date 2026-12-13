package com.akynex.logicmix.feature.visual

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.GameTool
import com.akynex.logicmix.core.designsystem.GameToolRow
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.visual.comp.CExpr
import com.akynex.logicmix.domain.visual.comp.CompDebug
import com.akynex.logicmix.domain.visual.comp.CompExpr
import com.akynex.logicmix.domain.visual.comp.CompGame
import com.akynex.logicmix.domain.visual.comp.CompOp
import com.akynex.logicmix.domain.visual.comp.CompTask
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card

@Composable
private fun opLine(op: CompOp): String = stringResource(
    when (op) { CompOp.UNION -> R.string.comp_op_union; CompOp.INTERSECT -> R.string.comp_op_inter; CompOp.DIFF -> R.string.comp_op_diff; CompOp.XOR -> R.string.comp_op_xor },
)

/** Operand shapes as they appear in a sub-expression, after their own transforms (for the hint and step cards). */
private fun leafLayers(e: CExpr, t: CompTask, pal: CompPalette): List<CompLayer> =
    CompExpr.leaves(e).map { CompLayer(CompExpr.leafRegion(it, t.operands.map { o -> o.region }), pal.operands[it.index], 0.55f) }

/** Composition screen (debug test mode only for now). Operands are drawn in the shared frame; the four results are numbered so they cannot be confused with the letters A-D. */
@Composable
internal fun CompositionContent(game: CompGame, debug: Boolean, vm: VisualViewModel) {
    val task = game.task
    val ink = MaterialTheme.colorScheme.onBackground
    val dark = LogicMixTokens.colors.isDark
    val pal = remember(dark) { CompPalette(dark) }
    var zoom by remember(task.id) { mutableStateOf(false) }
    var legend by remember(task.id) { mutableStateOf(task.level <= 2) }
    val hint = game.lastHint
    val ringColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)

    Text(stringResource(R.string.vtm_comp_v2), style = LogicMixTokens.typography.titleLarge, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text(stringResource(R.string.comp_q), style = LogicMixTokens.typography.titleMedium, color = ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text(
        CompExpr.text(task.expr), color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold,
        fontSize = if (task.level <= 2) 30.sp else 26.sp, modifier = Modifier.fillMaxWidth(),
    )

    val ops = task.operands
    val per = if (zoom) 2 else ops.size
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (rowStart in ops.indices step per) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (k in 0 until per) {
                val o = ops.getOrNull(rowStart + k)
                if (o == null) { Box(Modifier.weight(1f)); continue }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    CompField(listOf(CompLayer(o.region, pal.operands[rowStart + k])), pal, Modifier.fillMaxWidth().aspectRatio(1f))
                    Text(o.label.toString(), color = ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }

    if (legend) Card {
        for (op in CompOp.entries) Text(opLine(op), style = LogicMixTokens.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.comp_notes), style = LogicMixTokens.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f), modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in 0..1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (col in 0..1) {
                val i = row * 2 + col
                val isWrong = i in game.wrong
                val isRight = game.solved && i == task.answer
                Box(
                    Modifier.weight(1f).aspectRatio(1f).alpha(if (isWrong) 0.32f else 1f)
                        .then(if (isRight) Modifier.border(3.dp, LogicMixTokens.colors.success, RoundedCornerShape(8.dp)) else Modifier.border(1.dp, ringColor, RoundedCornerShape(8.dp)))
                        .pointerInput(i, game.solved, isWrong) { detectTapGestures(onTap = { if (!game.solved && !isWrong) vm.compChoose(i) }) },
                ) {
                    CompField(listOf(CompLayer(task.options[i].region, pal.result)), pal, Modifier.matchParentSize())
                    Text((i + 1).toString(), color = ink.copy(alpha = 0.8f), fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.align(Alignment.TopStart).padding(6.dp))
                }
            }
        }
    }

    if (!game.solved) Text(stringResource(R.string.comp_how), style = LogicMixTokens.typography.bodySmall, color = ink.copy(alpha = 0.75f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    if (!game.solved && hint != null) {
        val first = CompExpr.firstOp(task.expr)
        val opLines = hint.ops.map { opLine(it) }
        Text(
            when (hint.level) {
                1 -> stringResource(R.string.comp_h1, opLines.joinToString(" "))
                2 -> stringResource(R.string.comp_h2)
                else -> stringResource(R.string.comp_h3)
            },
            style = LogicMixTokens.typography.bodyMedium, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        if (hint.level == 2 && first != null) CenteredField(leafLayers(first, task, pal) + CompLayer(task.keyRegion, pal.key, 0.95f), pal)
        if (hint.level >= 3 && first != null) {
            val layers = if (task.steps.size > 1) listOf(CompLayer(task.steps.first().region, pal.operands[0])) else leafLayers(first, task, pal)
            CenteredField(layers, pal)
        }
    }
    if (!game.solved && game.denial != null) Text(stringResource(R.string.comp_h_none), style = LogicMixTokens.typography.bodySmall, color = ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    if (game.solved) {
        Card {
            Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.comp_steps), style = LogicMixTokens.typography.titleMedium, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            task.steps.forEachIndexed { n, s ->
                Text("${stringResource(R.string.comp_step, n + 1)}: ${CompExpr.text(s.expr)}", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth())
                CenteredField(leafLayers(s.expr, task, pal) + CompLayer(s.region, if (n == task.steps.lastIndex) pal.result else pal.key, 0.95f), pal)
            }
        }
        ActionButton(stringResource(R.string.game_next), vm::next, filled = true)
    } else {
        GameToolRow(listOf(
            GameTool(stringResource(R.string.cat_hint), vm::hint, enabled = game.hintsUsed < HintPolicy.DEFAULT_MAX),
            GameTool(stringResource(R.string.comp_legend), { legend = !legend }, selected = legend),
            GameTool(stringResource(R.string.comp_zoom), { zoom = !zoom }, selected = zoom),
            GameTool(stringResource(R.string.vi_reset), vm::restart),
        ))
    }

    if (debug) Card {
        Text(CompDebug.report(task), fontFamily = FontFamily.Monospace, fontSize = 9.sp, lineHeight = 11.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth())
    }
}


@Composable
private fun CenteredField(layers: List<CompLayer>, pal: CompPalette) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CompField(layers, pal, Modifier.fillMaxWidth(0.5f).aspectRatio(1f)) }
}
