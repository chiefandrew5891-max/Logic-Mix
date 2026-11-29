package com.akynex.logicmix.feature.game.nummech

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.audio.LocalUiFeedback
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.game.nummech.HourAction
import com.akynex.logicmix.domain.game.nummech.HourglassGame
import com.akynex.logicmix.domain.game.nummech.HourglassRules
import com.akynex.logicmix.domain.game.nummech.HourglassState
import com.akynex.logicmix.domain.game.nummech.NumMechSession
import com.akynex.logicmix.feature.game.ActionButton

private val SandColor = Color(0xFFE8B84A)
private val SandDark = Color(0xFFB98524)

// bulb geometry inside nl_hourglass_sand_mask (256x448): upper bulb 40..220, neck ~220, lower bulb 220..413
private const val BULB_TOP = 40f / 448f
private const val NECK = 220f / 448f
private const val BULB_BOTTOM = 413f / 448f

private enum class HgAnim { NONE, FLIP, ADVANCE }

/**
 * Hourglasses board. The domain keeps virtual time: a flip is an instant event, Advance jumps to the next moment
 * a glass runs out. Animations only interpolate between two domain states and never read the system clock.
 */
@Composable
internal fun HourglassBoard(session: NumMechSession, rev: Int, act: ((NumMechSession) -> Boolean) -> Unit) {
    val game = session.typed<HourAction, HourglassGame>().game
    val def = game.def
    val state = game.state
    val frame = NumArt.hourFrame(); val glass = NumArt.hourGlass(); val mask = NumArt.hourMask()
    val colors = LogicMixTokens.colors
    val feedback = LocalUiFeedback.current

    var shown by remember(def) { mutableStateOf(state) }
    var animatedFor by remember(def) { mutableStateOf<HourglassState?>(null) }
    var kind by remember(def) { mutableStateOf(HgAnim.NONE) }
    var flipped by remember(def) { mutableStateOf(-1) }
    val p = remember(def) { Animatable(1f) }

    LaunchedEffect(state) {
        if (state == shown) return@LaunchedEffect
        val from = shown
        val flip = state.upper.indices.singleOrNull { state.upper[it] != from.upper[it] }
        kind = when {
            state.time > from.time -> HgAnim.ADVANCE
            flip != null && state.time == from.time && state.started == from.started && state.upper[flip] == def.caps[flip] - from.upper[flip] -> HgAnim.FLIP
            else -> HgAnim.NONE
        }
        flipped = if (kind == HgAnim.FLIP) flip!! else -1
        if (kind == HgAnim.NONE) { shown = state; return@LaunchedEffect }
        p.snapTo(0f)
        animatedFor = state
        val ms = if (kind == HgAnim.FLIP) 600 else (350 + 60 * (state.time - from.time)).coerceAtMost(900)
        p.animateTo(1f, tween(ms, easing = if (kind == HgAnim.FLIP) FastOutSlowInEasing else LinearEasing))
        shown = state
        kind = HgAnim.NONE
    }

    val animating = state != shown
    // until the effect has restarted the animation, hold the previous frame instead of flashing the new state
    val t = if (animating) (if (animatedFor == state) p.value else 0f) else 1f
    val from = shown
    val locked = game.solved || animating
    val timeNow = if (animating && kind == HgAnim.ADVANCE) from.time + ((state.time - from.time) * t).toInt() else if (animating) from.time else state.time
    val canAdvance = HourglassRules.running(state).isNotEmpty()

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.nm_hg_rule), style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Text(stringResource(R.string.nm_hg_goal, def.target), style = LogicMixTokens.typography.titleMedium, color = colors.gold)
        Text(stringResource(R.string.nm_hg_time, timeNow, def.target), style = LogicMixTokens.typography.titleMedium, color = if (game.solved) colors.success else MaterialTheme.colorScheme.onSurface)
        Row(Modifier.fillMaxWidth().widthIn(max = 560.dp), horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS)) {
            def.caps.indices.forEach { i ->
                Box(Modifier.weight(1f)) {
                    GlassView(
                        cap = def.caps[i], started = state.started[i],
                        fromUpper = from.upper[i].toFloat(), toUpper = state.upper[i].toFloat(),
                        t = t, anim = kind.takeIf { animating } ?: HgAnim.NONE, isFlipped = flipped == i,
                        running = state.started[i] && from.upper[i] > 0,
                        frame = frame, glass = glass, mask = mask,
                        onTap = {
                            if (!locked) { feedback.tap(); act { it.typed<HourAction, HourglassGame>().act(HourAction.Flip(i)) } }
                        },
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().widthIn(max = 560.dp)) {
            ActionButton(stringResource(R.string.nm_hg_advance), onClick = {
                act { it.typed<HourAction, HourglassGame>().act(HourAction.Advance) }
            }, filled = true, enabled = canAdvance && !locked)
        }
    }
}

@Composable
private fun GlassView(
    cap: Int, started: Boolean, fromUpper: Float, toUpper: Float, t: Float, anim: HgAnim, isFlipped: Boolean, running: Boolean,
    frame: androidx.compose.ui.graphics.ImageBitmap, glass: androidx.compose.ui.graphics.ImageBitmap, mask: androidx.compose.ui.graphics.ImageBitmap,
    onTap: () -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val tap by rememberUpdatedState(onTap)
    val label = stringResource(R.string.nm_hg_cd, cap)
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(256f / 448f)
            .semantics { contentDescription = label }
            .pointerInput(Unit) { detectTapGestures { tap() } },
    ) {
        val w = size.width; val h = size.height
        val upper = if (anim == HgAnim.ADVANCE) fromUpper + (toUpper - fromUpper) * t else fromUpper
        val angle = if (anim == HgAnim.FLIP && isFlipped) 180f * t else 0f
        val topY = h * BULB_TOP; val neckY = h * NECK; val botY = h * BULB_BOTTOM
        withTransform({ rotate(angle, Offset(w / 2, h / 2)) }) {
            drawIntoCanvas { c ->
                c.saveLayer(Rect(0f, 0f, w, h), Paint())
                // upper sand rests on the neck and falls as the glass drains; lower sand grows from the bottom
                val upFrac = (upper / cap).coerceIn(0f, 1f)
                val lowFrac = 1f - upFrac
                if (upFrac > 0f) drawRect(SandColor, Offset(0f, neckY - (neckY - topY) * upFrac), androidx.compose.ui.geometry.Size(w, (neckY - topY) * upFrac + 2f))
                if (lowFrac > 0f) drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(SandColor, SandDark), startY = botY - (botY - neckY) * lowFrac, endY = botY), Offset(0f, botY - (botY - neckY) * lowFrac), androidx.compose.ui.geometry.Size(w, (botY - neckY) * lowFrac + 2f))
                sprite(mask, 0f, 0f, w, h, blend = BlendMode.DstIn)
                c.restore()
            }
            sprite(glass, 0f, 0f, w, h, alpha = 0.55f)
            sprite(frame, 0f, 0f, w, h)
            if (anim == HgAnim.ADVANCE && running && upper > 0.01f) {
                val lowTop = botY - (botY - neckY) * (1f - (upper / cap).coerceIn(0f, 1f))
                drawLine(SandColor, Offset(w / 2, neckY - h * 0.02f), Offset(w / 2, lowTop), strokeWidth = (w * 0.012f).coerceAtLeast(2f), cap = StrokeCap.Round)
            }
        }
        val txt = TextStyle(fontSize = (w * 0.13f).toSp(), fontWeight = FontWeight.Bold)
        centredText(measurer, cap.toString(), w / 2, h * 0.94f, txt, Color.White)
    }
}
