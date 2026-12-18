package com.akynex.logicmix.feature.visual

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import com.akynex.logicmix.domain.visual.matrix2.MxCell
import com.akynex.logicmix.domain.visual.matrix2.MxFamily
import com.akynex.logicmix.domain.visual.matrix2.MxGame
import com.akynex.logicmix.domain.visual.matrix2.MxText
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Gold = Color(0xFFE8B84A)
private val GoldDark = Color(0xFF9C6B16)
private val GoldLight = Color(0xFFFFE9A6)
private val Turquoise = Color(0xFF2FD6C8)
private val Violet = Color(0xFF9B4DFF)
private val NavyTop = Color(0xFF14284F)
private val NavyBottom = Color(0xFF081226)

/** Matrix V2 screen (debug test mode only): question, hearts, the matrix, lettered options, hints. Everything is sized from the width the parent gives. */
@Composable
internal fun MatrixV2Content(game: MxGame, vm: VisualViewModel) {
    val task = game.task
    val ink = MaterialTheme.colorScheme.onBackground
    val lang = com.akynex.logicmix.core.help.currentAppLanguageTag().takeIf { it in MxText.LANGUAGES } ?: "en"
    val text = remember(task.id, lang) { MxText.represent(task, lang) }
    val hint = game.lastHint

    Text(stringResource(R.string.vtm_matrix_v2) + " · " + task.id.uppercase() + " · " + text.title, style = LogicMixTokens.typography.labelMedium, color = LogicMixTokens.colors.gold, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text(text.prompt, style = MaterialTheme.typography.titleMedium, color = ink, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until MxGame.MAX_ATTEMPTS) Text("\u2665", fontSize = 20.sp, color = if (i < game.attemptsLeft) MaterialTheme.colorScheme.error else ink.copy(alpha = 0.25f), modifier = Modifier.padding(horizontal = 2.dp))
        Text(stringResource(R.string.k3_tries), style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.75f), modifier = Modifier.padding(start = 6.dp))
    }
    if (game.lost) Text(stringResource(R.string.k3_lost), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 8.dp
        val matrixW = (maxWidth * if (task.n == 2) 0.55f else 0.78f).coerceAtMost(300.dp)
        val cols = if (task.options.size <= 6) 3 else 4
        val optW = ((maxWidth - gap * (cols - 1)) / cols).coerceAtMost(104.dp)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.width(matrixW), verticalArrangement = Arrangement.spacedBy(gap)) {
                for (r in 0 until task.n) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (c in 0 until task.n) {
                        val cell = task.visible(r, c) ?: if (game.solved) task.missing else null
                        MxCellView(cell, task.family, Modifier.weight(1f).aspectRatio(1f), highlight = cell != null && r == task.n - 1 && c == task.n - 1)
                    }
                }
            }
            for (row in task.options.indices.chunked(cols)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally)) {
                    for (i in row) {
                        val isWrong = i in game.wrong
                        val isRight = game.solved && i == task.answer
                        Column(Modifier.width(optW).alpha(if (isWrong) 0.32f else 1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                Modifier.fillMaxWidth().aspectRatio(1f)
                                    .then(if (isRight) Modifier.border(3.dp, LogicMixTokens.colors.success, RoundedCornerShape(12.dp)) else if (isWrong) Modifier.border(2.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(12.dp)) else Modifier)
                                    .pointerInput(i, game.solved, isWrong) { detectTapGestures(onTap = { if (!game.solved && !game.lost && !isWrong) vm.mxChoose(i) }) },
                            ) { MxCellView(task.options[i], task.family, Modifier.matchParentSize()) }
                            Box(Modifier.size(22.dp).border(1.5.dp, LogicMixTokens.colors.gold.copy(alpha = 0.8f), CircleShape), contentAlignment = Alignment.Center) {
                                Text(('A' + i).toString(), color = ink, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (!game.solved && !game.lost && hint != null) {
        Text(text.hints[(hint.level - 1).coerceIn(0, 2)], style = LogicMixTokens.typography.bodyMedium, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    if (!game.solved && game.denial != null) Text(stringResource(R.string.key_h_none), style = MaterialTheme.typography.bodySmall, color = ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

    if (game.solved) {
        com.akynex.logicmix.feature.game.Card {
            Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(text.hints[1], style = LogicMixTokens.typography.bodyMedium, color = ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        com.akynex.logicmix.feature.game.ActionButton(stringResource(R.string.game_next), vm::next, filled = true)
    } else if (!game.lost) {
        GameToolRow(listOf(GameTool(stringResource(R.string.cat_hint), vm::hint, enabled = game.hintsUsed < HintPolicy.DEFAULT_MAX)))
    }
}

/** One navy tile with a gold frame; [cell] null draws the "?" of the missing piece. */
@Composable
internal fun MxCellView(cell: MxCell?, family: MxFamily, modifier: Modifier, highlight: Boolean = false) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.background(Brush.verticalGradient(listOf(NavyTop, NavyBottom)), shape)
            .border(if (highlight) 2.5.dp else 1.5.dp, Brush.verticalGradient(listOf(GoldLight, GoldDark)), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (cell == null) Text("?", fontSize = 30.sp, color = Gold, fontWeight = FontWeight.Bold)
        else Canvas(Modifier.matchParentSize().padding(4.dp)) { drawMxCell(cell, family) }
    }
}

private fun gem(fill: Int): Brush = when (fill) {
    1 -> Brush.linearGradient(listOf(Color(0xFFB8FFF6), Turquoise, Color(0xFF0B7F78)))
    2 -> Brush.linearGradient(listOf(Color(0xFFE4C8FF), Violet, Color(0xFF4B1A99)))
    else -> Brush.linearGradient(listOf(GoldLight, Gold, GoldDark))
}

private fun polygon(cx: Float, cy: Float, r: Float, sides: Int, startDeg: Float = -90f): Path = Path().apply {
    for (i in 0 until sides) {
        val a = (startDeg + 360f * i / sides) * PI.toFloat() / 180f
        val x = cx + r * cos(a); val y = cy + r * sin(a)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private fun star(cx: Float, cy: Float, r: Float, points: Int): Path = Path().apply {
    for (i in 0 until points * 2) {
        val rr = if (i % 2 == 0) r else r * 0.38f
        val a = (-90f + 180f * i / points) * PI.toFloat() / 180f
        val x = cx + rr * cos(a); val y = cy + rr * sin(a)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Glyph centres for 1-4 elements inside a unit square, and the scale each one gets. */
private fun layout(count: Int): Pair<List<Offset>, Float> = when (count) {
    1 -> listOf(Offset(.5f, .5f)) to 1f
    2 -> listOf(Offset(.3f, .5f), Offset(.7f, .5f)) to .56f
    3 -> listOf(Offset(.5f, .3f), Offset(.3f, .7f), Offset(.7f, .7f)) to .5f
    else -> listOf(Offset(.3f, .3f), Offset(.7f, .3f), Offset(.3f, .7f), Offset(.7f, .7f)) to .46f
}

internal fun DrawScope.drawMxCell(cell: MxCell, family: MxFamily) {
    val w = size.minDimension
    val base = w * 0.40f * listOf(0.62f, 0.8f, 1f)[cell.size.coerceIn(0, 2)]
    val (centres, k) = layout(cell.count)
    val ox = (size.width - w) / 2; val oy = (size.height - w) / 2
    for (c in centres) {
        val cx = ox + c.x * w; val cy = oy + c.y * w
        rotate(cell.rotation * 45f, Offset(cx, cy)) { drawGlyph(family, cell.shape, cell.fill, cx, cy, base * k) }
    }
    if (cell.mask != 0) drawMask(cell.mask, ox + w / 2, oy + w / 2, w * 0.47f)
}

private fun DrawScope.drawGlyph(family: MxFamily, shape: Int, fill: Int, cx: Float, cy: Float, r: Float) {
    val brush = gem(fill)
    val edge = Stroke(width = (r * 0.1f).coerceAtLeast(1.2f))
    when (family) {
        MxFamily.M1_FORMS -> {
            val p = when (shape) { 0 -> polygon(cx, cy, r, 3); 1 -> polygon(cx, cy, r * 0.9f, 4, -45f); else -> polygon(cx, cy, r, 4) }
            drawPath(p, brush); drawPath(p, GoldLight.copy(alpha = 0.8f), style = edge)
        }
        MxFamily.M2_RINGS -> {
            val ring = Stroke(width = r * 0.22f)
            when (shape) {
                0 -> drawCircle(brush, r * 0.85f, Offset(cx, cy), style = ring)
                1 -> { val s = r * 1.5f; drawRoundRect(brush, Offset(cx - s / 2, cy - s / 2), Size(s, s), CornerRadius(r * 0.15f), style = ring) }
                else -> { drawCircle(brush, r * 0.9f, Offset(cx, cy), style = ring); drawCircle(brush, r * 0.5f, Offset(cx, cy), style = ring) }
            }
            if (fill != 0) drawCircle(gem(fill), r * 0.3f, Offset(cx, cy))
        }
        MxFamily.M3_SECTORS -> {
            val quarters = shape + 1
            drawCircle(Gold.copy(alpha = 0.25f), r, Offset(cx, cy))
            drawArc(brush, -90f, 90f * quarters, true, Offset(cx - r, cy - r), Size(2 * r, 2 * r))
            drawCircle(GoldLight.copy(alpha = 0.8f), r, Offset(cx, cy), style = edge)
        }
        MxFamily.M4_STARS -> {
            val p = when (shape) { 0 -> star(cx, cy, r, 4); 1 -> polygon(cx, cy, r, 6); else -> star(cx, cy, r, 6) }
            drawPath(p, brush); drawPath(p, GoldLight.copy(alpha = 0.8f), style = edge)
        }
        MxFamily.M5_GRAPHS -> {
            val sides = shape + 3
            val pts = (0 until sides).map { i -> val a = (-90f + 360f * i / sides) * PI.toFloat() / 180f; Offset(cx + r * 0.85f * cos(a), cy + r * 0.85f * sin(a)) }
            for (i in pts.indices) for (j in i + 1 until pts.size) drawLine(Gold.copy(alpha = 0.85f), pts[i], pts[j], r * 0.07f)
            for (p in pts) drawCircle(brush, r * 0.2f, p)
        }
        MxFamily.M6_LAYERS -> {
            for (layer in 0 until 3) {
                val rr = r * (1f - 0.28f * layer)
                val p = when (shape) { 0 -> polygon(cx, cy, rr * 0.9f, 4, -45f); 1 -> Path().apply { addOval(androidx.compose.ui.geometry.Rect(cx - rr, cy - rr, cx + rr, cy + rr)) }; else -> polygon(cx, cy, rr, 4) }
                drawPath(p, if (layer == 2) brush else Brush.linearGradient(listOf(GoldLight, GoldDark)), style = Stroke(r * 0.12f))
            }
            drawCircle(brush, r * 0.16f, Offset(cx, cy))
        }
    }
    // A small gem on the top edge keeps the rotation of symmetric shapes readable.
    drawCircle(GoldLight, r * 0.11f, Offset(cx, cy - r * 1.0f))
}

/** The 8-sector overlay: translucent turquoise wedges on a ring around the glyphs; sector 0 starts at the top. */
private fun DrawScope.drawMask(mask: Int, cx: Float, cy: Float, r: Float) {
    val ringW = r * 0.18f
    for (i in 0 until 8) {
        val on = (mask shr i) and 1 == 1
        drawArc(
            if (on) Turquoise.copy(alpha = 0.85f) else Gold.copy(alpha = 0.12f), -90f + 45f * i + 3f, 39f, false,
            Offset(cx - r + ringW / 2, cy - r + ringW / 2), Size(2 * r - ringW, 2 * r - ringW), style = Stroke(ringW),
        )
    }
}
