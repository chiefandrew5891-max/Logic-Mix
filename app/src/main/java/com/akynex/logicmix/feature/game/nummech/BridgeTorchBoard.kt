package com.akynex.logicmix.feature.game.nummech

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.audio.LocalUiFeedback
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.game.nummech.BridgeGame
import com.akynex.logicmix.domain.game.nummech.BridgeRules
import com.akynex.logicmix.domain.game.nummech.Cross
import com.akynex.logicmix.domain.game.nummech.NumMechSession
import com.akynex.logicmix.feature.game.ActionButton
import kotlin.math.abs

// Scene unit system: 300 x 112, feet of a character at GROUND (+ a small depth offset), banks at both ends, bridge in between.
private const val SW = 300f
private const val SH = 112f
private const val GROUND = 76f
private const val BRIDGE_L = 60f
private const val BRIDGE_R = 240f

private val WaterBrush = Brush.verticalGradient(listOf(Color(0xFF55B9EA), Color(0xFF1F6FB2)), 82f, SH)
private val GrassBrush = Brush.verticalGradient(listOf(Color(0xFF86D062), Color(0xFF4E9A3C)), 74f, 86f)
private val EarthBrush = Brush.verticalGradient(listOf(Color(0xFFA2724A), Color(0xFF6B4528)), 84f, SH)
private val SkyDark = Brush.verticalGradient(listOf(Color(0xFF1B2F63), Color(0xFF2B4A86)), 0f, 82f)
private val SkyLight = Brush.verticalGradient(listOf(Color(0xFFCDE9FF), Color(0xFFEFF8FF)), 0f, 82f)
private val PlankLight = Color(0xFFC89B62)
private val PlankDark = Color(0xFFB08648)
private val WoodLine = Color(0xFF5E3F1E)

private val LeftBank: Path = Path().apply {
    moveTo(0f, GROUND); lineTo(BRIDGE_L + 2f, GROUND); cubicTo(BRIDGE_L + 9f, GROUND, BRIDGE_L + 9f, 86f, BRIDGE_L + 7f, 92f)
    cubicTo(BRIDGE_L + 5f, 100f, BRIDGE_L + 8f, 106f, BRIDGE_L + 4f, SH); lineTo(0f, SH); close()
}
private val RightBank: Path = Path().apply {
    moveTo(SW, GROUND); lineTo(SW - BRIDGE_L - 2f, GROUND); cubicTo(SW - BRIDGE_L - 9f, GROUND, SW - BRIDGE_L - 9f, 86f, SW - BRIDGE_L - 7f, 92f)
    cubicTo(SW - BRIDGE_L - 5f, 100f, SW - BRIDGE_L - 8f, 106f, SW - BRIDGE_L - 4f, SH); lineTo(SW, SH); close()
}

/** Where a person stands on a bank; people are spread over 52 units with a small depth stagger. */
private fun slotX(i: Int, n: Int, far: Boolean): Float {
    val step = if (n > 1) minOf(18f, 50f / (n - 1)) else 0f
    val x = 12f + i * step
    return if (far) SW - x else x
}
private fun slotY(i: Int) = GROUND + (i % 2) * 3f

private class Crossing(val mask: Int, val toFar: Boolean)

private fun DrawScope.river(dark: Boolean) {
    drawRect(if (dark) SkyDark else SkyLight, Offset.Zero, Size(SW, 84f))
    drawRect(WaterBrush, Offset(BRIDGE_L, 82f), Size(BRIDGE_R - BRIDGE_L, SH - 82f))
    for (k in 0 until 7) {
        val x = BRIDGE_L + 14f + k * 24f; val y = 94f + (k % 3) * 6f
        drawArc(Color(0x66FFFFFF), 200f, 140f, false, Offset(x, y), Size(12f, 4f), style = Stroke(0.9f, cap = StrokeCap.Round))
    }
}

/** Vector bridge: back rail, planks, longitudinal beam and supports (reusable by other scenes). */
internal fun DrawScope.vectorBridge(x0: Float, x1: Float, deckY: Float) {
    var x = x0 + 4f
    drawLine(WoodLine, Offset(x0, deckY - 12f), Offset(x1, deckY - 12f), 1.6f, StrokeCap.Round)
    while (x < x1 - 2f) { drawLine(WoodLine, Offset(x, deckY - 12f), Offset(x, deckY), 1.3f); x += 22f }
    drawRect(Color(0xFF7A5230), Offset(x0, deckY + 5f), Size(x1 - x0, 3.5f))
    var px = x0
    var odd = false
    while (px < x1 - 0.5f) {
        val w = minOf(8f, x1 - px)
        drawRect(if (odd) PlankDark else PlankLight, Offset(px, deckY), Size(w, 5.5f))
        drawRect(WoodLine, Offset(px, deckY), Size(w, 5.5f), style = Stroke(0.45f))
        px += 8f; odd = !odd
    }
    var sx = x0 + 22f
    while (sx < x1 - 10f) { drawRect(Color(0xFF6B4528), Offset(sx, deckY + 8.5f), Size(3.2f, 15f)); sx += 44f }
}

private fun DrawScope.banks() {
    drawPath(LeftBank, EarthBrush)
    drawPath(RightBank, EarthBrush)
    drawRoundRect(GrassBrush, Offset(0f, GROUND - 1.5f), Size(BRIDGE_L + 6f, 9f), CornerRadius(3f))
    drawRoundRect(GrassBrush, Offset(SW - BRIDGE_L - 6f, GROUND - 1.5f), Size(BRIDGE_L + 6f, 9f), CornerRadius(3f))
    drawOval(Color(0xFF8A8F98), Offset(4f, 98f), Size(9f, 6f)); drawOval(Color(0xFF8A8F98), Offset(SW - 14f, 100f), Size(8f, 5f))
    drawOval(Color(0xFF9AA0AA), Offset(34f, 103f), Size(6f, 4f)); drawOval(Color(0xFF9AA0AA), Offset(SW - 42f, 97f), Size(6f, 4f))
}

/** Full scene: bank, bridge and river; characters and the lantern are drawn by the caller on top. */
internal fun DrawScope.vectorBridgeScene(dark: Boolean) {
    river(dark)
    vectorBridge(BRIDGE_L, BRIDGE_R, GROUND)
    banks()
}

@Composable
internal fun BridgeTorchBoard(session: NumMechSession, rev: Int, act: ((NumMechSession) -> Boolean) -> Unit) {
    // the session object is mutated in place: `rev` is the only signal that the domain changed
    val game = remember(session, rev) { session.typed<Cross, BridgeGame>().game }
    val def = game.def
    val n = def.times.size
    val feedback = LocalUiFeedback.current
    val dark = LogicMixTokens.colors.isDark
    val hintFocus = LocalMechHint.current?.focus.orEmpty()

    var shown by remember { mutableStateOf(game.state) }
    var shownElapsed by remember { mutableStateOf(game.elapsed) }
    var crossing by remember { mutableStateOf<Crossing?>(null) }
    var selected by remember { mutableStateOf(listOf<Int>()) }
    val progress = remember { Animatable(0f) }

    // The domain is the only source of truth: a single forward step is played as a walk, anything else (undo, reset, restore) is shown at once.
    LaunchedEffect(game.state, game.moves) {
        selected = emptyList()
        if (game.state == shown) { shownElapsed = game.elapsed; return@LaunchedEffect }
        val mask = game.state.far xor shown.far
        val single = game.history.lastOrNull()?.first == shown && game.state.torchFar != shown.torchFar && Integer.bitCount(mask) in 1..2
        if (single) {
            crossing = Crossing(mask, game.state.torchFar)
            progress.snapTo(0f)
            try {
                val ms = 700 + (1100f * BridgeRules.cost(def, mask) / def.times.last()).toInt()
                progress.animateTo(1f, tween(ms, easing = LinearEasing))
            } finally {
                crossing = null
            }
        }
        shown = game.state; shownElapsed = game.elapsed
    }

    val busy = crossing != null
    val tapHandler = rememberUpdatedState<(Float, Float) -> Unit> { x, y ->
        if (!busy && y in 0f..SH) {
            val onSide = (0 until n).filter { ((shown.far shr it) and 1 == 1) == shown.torchFar }
            val step = if (n > 1) minOf(18f, 50f / (n - 1)) else 18f
            val hit = onSide.minByOrNull { abs(slotX(it, n, shown.torchFar) - x) }
            if (hit != null && abs(slotX(hit, n, shown.torchFar) - x) <= maxOf(step * 0.65f, 11f)) {
                feedback.tap()
                selected = when {
                    hit in selected -> selected - hit
                    selected.size >= 2 -> listOf(selected.last(), hit)
                    else -> selected + hit
                }
            }
        }
    }
    val progressValue = progress.value
    val activeCrossing = crossing
    val measurer = rememberTextMeasurer()
    val over = shownElapsed > def.limit
    val cross = stringResource(R.string.nm_bt_cross)

    PlayField(game.moves) {
        Text(stringResource(R.string.nm_bt_goal, def.limit), style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(
            stringResource(R.string.nm_bt_time, shownElapsed, def.limit),
            style = LogicMixTokens.typography.bodyMedium, fontWeight = FontWeight.Bold,
            color = if (over) Color(0xFFE5484D) else MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        Canvas(
            Modifier
                .widthIn(max = 600.dp).fillMaxWidth().aspectRatio(SW / SH)
                .pointerInput(Unit) { detectTapGestures { o -> tapHandler.value(o.x / (size.width / SW), o.y / (size.width / SW)) } },
        ) {
            val s = size.width / SW
            withTransform({ scale(s, s, Offset.Zero) }) { vectorBridgeScene(dark) }
            val labelStyle = TextStyle(fontSize = (s * 7.2f).toSp(), fontWeight = FontWeight.Bold)
            val order = (0 until n).sortedBy { slotY(it) }
            var lantern: Offset? = null
            for (i in order) {
                val ap = CharacterPresets.forPerson(i)
                val onFar = (shown.far shr i) and 1 == 1
                val walking = activeCrossing != null && (activeCrossing.mask shr i) and 1 == 1
                val carrier = activeCrossing != null && walking && i == Integer.numberOfTrailingZeros(activeCrossing.mask)
                val from = slotX(i, n, onFar)
                val x: Float; val face: Float
                val pose: FamilyPose
                if (walking && activeCrossing != null) {
                    val to = slotX(i, n, activeCrossing.toFar)
                    x = from + (to - from) * progressValue
                    face = if (activeCrossing.toFar) 1f else -1f
                    val phase = abs(x - from) / FamilyRig.stride(ap) + 0.17f * i // a small phase shift keeps two walkers from moving in lockstep
                    pose = FamilyRig.pose(phase, FamilyRig.blend(progressValue), carrier)
                } else {
                    x = from
                    face = if (onFar) -1f else 1f
                    pose = FamilyRig.pose(0f, 0f, false)
                }
                val y = slotY(i)
                withTransform({ translate(s * x, s * y); scale(s * face, s, Offset.Zero) }) { drawCharacter(ap, pose, i in selected) }
                if (carrier) { val h = FamilyRig.handPoint(ap, pose); lantern = Offset(s * (x + face * h.x), s * (y + h.y)) }
                // the time label is drawn outside the mirrored transform, so digits are never flipped
                val lx = s * x; val ly = s * (y + 10.5f)
                val pill = if (i in selected) Color(0xFFFFC83D) else Color(0xCC14203F)
                drawRoundRect(pill, Offset(lx - s * 6f, ly - s * 4.6f), Size(s * 12f, s * 9.2f), CornerRadius(s * 3f))
                centredText(measurer, def.times[i].toString(), lx, ly, labelStyle, if (i in selected) Color(0xFF1A1A1A) else Color.White, s * 12f)
                if (i in hintFocus) {
                    // hint: a frame round the person's time label and an arrow in the direction of the crossing (torch side decides)
                    val gold = Color(0xFFF5C451)
                    drawRoundRect(gold, Offset(lx - s * 7.5f, ly - s * 6f), Size(s * 15f, s * 12f), CornerRadius(s * 3.5f), style = Stroke(s * 0.9f))
                    val dir = if (!shown.torchFar) 1f else -1f
                    val ax = lx + dir * s * 11f
                    drawLine(gold, Offset(lx + dir * s * 8f, ly), Offset(ax + dir * s * 3f, ly), s * 0.9f, StrokeCap.Round)
                    drawLine(gold, Offset(ax + dir * s * 3f, ly), Offset(ax, ly - s * 2.2f), s * 0.9f, StrokeCap.Round)
                    drawLine(gold, Offset(ax + dir * s * 3f, ly), Offset(ax, ly + s * 2.2f), s * 0.9f, StrokeCap.Round)
                }
            }
            val torchPos = lantern ?: Offset(s * (if (shown.torchFar) SW - 56f else 56f), s * (GROUND - 11f))
            withTransform({ translate(torchPos.x, torchPos.y) }) { drawLantern(s * 0.85f, 1f) }
        }
    }
    if (over && !busy) {
        Text(stringResource(R.string.nm_bt_over), style = LogicMixTokens.typography.bodyMedium, color = Color(0xFFE5484D), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    ActionButton(cross, {
        val mask = selected.fold(0) { m, i -> m or (1 shl i) }
        if (mask != 0 && !busy) act { it.typed<Cross, BridgeGame>().act(Cross(mask)) }
    }, filled = true, enabled = selected.isNotEmpty() && !busy)
}
