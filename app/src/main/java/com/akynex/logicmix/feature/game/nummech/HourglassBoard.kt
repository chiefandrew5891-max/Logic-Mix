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
import androidx.compose.ui.graphics.Path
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
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import kotlin.math.cos
import kotlin.math.sin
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
import com.akynex.logicmix.domain.game.nummech.HourglassDef
import com.akynex.logicmix.domain.game.nummech.HourglassGame
import com.akynex.logicmix.domain.game.nummech.HourglassRules
import com.akynex.logicmix.domain.game.nummech.HourglassState
import com.akynex.logicmix.domain.game.nummech.NumMechSession
import com.akynex.logicmix.feature.game.ActionButton

private val SandColor = Color(0xFFE8B84A)
private val SandDark = Color(0xFFB98524)

// bulb geometry inside nl_hourglass_sand_mask (256x448): upper bulb 40..220, neck ~220, lower bulb 220..413
// the glass and the mask are scaled to fit between the frame's posts (clear width ~150 px) and plates (y 70..362); all in 256x448 units
private const val BULB_TOP_SRC = 40f
private const val NECK_SRC = 220f
private const val BULB_BOTTOM_SRC = 413f
// opaque box of nl_hourglass_sand_mask.png (fractions of the sprite), a hair inset; the sand is clipped to it
private const val MASK_X0 = 0.08f
private const val MASK_X1 = 0.912f
private const val MASK_Y0 = 0.095f
private const val MASK_Y1 = 0.918f
private const val GLASS_SX = 0.68f // was 1.0: the glass stuck out past the posts
private const val GLASS_SY = 0.78f
private const val GLASS_CX = 127.5f
private const val GLASS_CY = 219f // also the rotation centre: the frame bbox is y 14..424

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
        val (k, flip) = classify(def, from, state)
        kind = k
        flipped = if (k == HgAnim.FLIP) flip else -1
        if (kind == HgAnim.NONE) { shown = state; return@LaunchedEffect }
        p.snapTo(0f)
        animatedFor = state
        val ms = if (kind == HgAnim.FLIP) 600 else (700 + 450 * (state.time - from.time)).coerceAtMost(3000)
        p.animateTo(1f, tween(ms, easing = if (kind == HgAnim.FLIP) FastOutSlowInEasing else LinearEasing))
        shown = state
        kind = HgAnim.NONE
    }

    // only real animations (pour / flip) hold the board; a plain "start this glass" tap is applied at once, with no effect round-trip
    val animating = state != shown && classify(def, shown, state).first != HgAnim.NONE
    // until the effect has restarted the animation, hold the previous frame instead of flashing the new state
    val t = if (animating) (if (animatedFor == state) p.value else 0f) else 1f
    val from = if (animating) shown else state
    val locked = game.solved || animating
    val timeNow = if (animating && kind == HgAnim.ADVANCE) from.time + ((state.time - from.time) * t).toInt() else if (animating) from.time else state.time
    val canAdvance = HourglassRules.running(state).isNotEmpty()

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS), horizontalAlignment = Alignment.CenterHorizontally) {
      PlayField(session.moves) {
        Text(stringResource(R.string.nm_hg_rule), style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Text(stringResource(R.string.nm_hg_goal, def.target), style = LogicMixTokens.typography.titleMedium, color = colors.gold)
        Text(stringResource(R.string.nm_hg_time, timeNow, def.target), style = LogicMixTokens.typography.titleMedium, color = if (game.solved) colors.success else MaterialTheme.colorScheme.onSurface)
        Row(Modifier.fillMaxWidth().widthIn(max = 560.dp), horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS)) {
            def.caps.indices.forEach { i ->
                Box(Modifier.weight(1f)) {
                    GlassView(
                        cap = def.caps[i], started = state.started[i], status = if (!state.started[i]) 0 else if (state.upper[i] > 0) 1 else 2,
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
      }
        // the control button sits below the playfield
        Box(Modifier.fillMaxWidth().widthIn(max = 560.dp)) {
            ActionButton(stringResource(R.string.nm_hg_advance), onClick = {
                act { it.typed<HourAction, HourglassGame>().act(HourAction.Advance) }
            }, filled = true, enabled = canAdvance && !locked)
        }
    }
}

@Composable
private fun GlassView(
    cap: Int, started: Boolean, status: Int, fromUpper: Float, toUpper: Float, t: Float, anim: HgAnim, isFlipped: Boolean, running: Boolean,
    frame: androidx.compose.ui.graphics.ImageBitmap, glass: androidx.compose.ui.graphics.ImageBitmap, mask: androidx.compose.ui.graphics.ImageBitmap,
    onTap: () -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val tap by rememberUpdatedState(onTap)
    val label = stringResource(R.string.nm_hg_cd, cap)
    val flow by rememberInfiniteTransition(label = "sand").animateFloat(0f, 1f, infiniteRepeatable(androidx.compose.animation.core.tween(600, easing = androidx.compose.animation.core.LinearEasing), RepeatMode.Restart), label = "flow")
    val grains = remember(cap) {
        val r = kotlin.random.Random(cap * 7919L)
        List(70) { Triple(r.nextFloat(), r.nextFloat(), r.nextFloat()) }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(256f / 448f)
                .semantics { contentDescription = label }
                .pointerInput(Unit) { detectTapGestures { tap() } },
        ) {
            val w = size.width; val h = size.height
            // the glass and the sand mask share one transform (they come from the same canvas), fitted into the frame's clear space
            val gl = w * (GLASS_CX - 128f * GLASS_SX) / 256f
            val gt = h * (GLASS_CY - 224f * GLASS_SY) / 448f
            val gw = w * GLASS_SX; val gh = h * GLASS_SY
            fun yOf(src: Float) = (GLASS_CY + GLASS_SY * (src - 224f)) / 448f * h
            val topY = yOf(BULB_TOP_SRC); val neckY = yOf(NECK_SRC); val botY = yOf(BULB_BOTTOM_SRC)
            // sand is drawn in gravity-aligned coordinates and only clipped by the (rotating) mask, so there is no jump when the flip ends
            val upper = if (anim == HgAnim.NONE) fromUpper else fromUpper + (toUpper - fromUpper) * t
            val angle = if (anim == HgAnim.FLIP && isFlipped) 180f * t else 0f
            val upFrac = (upper / cap).coerceIn(0f, 1f)
            val lowFrac = 1f - upFrac
            // a started glass keeps trickling (looping stream) until the next event, so it is visible that it is running
            val streaming = (anim == HgAnim.ADVANCE || anim == HgAnim.NONE) && running && upper > 0.01f
            drawIntoCanvas { c ->
                c.saveLayer(Rect(0f, 0f, w, h), Paint())
                // The mask only erases inside its own rectangle (DstIn leaves everything outside it untouched), so the sand
                // must never be drawn beyond that rectangle: clip to the mask's content box, rotated like the mask itself.
                val pivot = Offset(w * GLASS_CX / 256f, h * GLASS_CY / 448f)
                val rad = Math.toRadians(angle.toDouble()); val cs = cos(rad).toFloat(); val sn = sin(rad).toFloat()
                fun rot(x: Float, y: Float) = Offset(pivot.x + (x - pivot.x) * cs - (y - pivot.y) * sn, pivot.y + (x - pivot.x) * sn + (y - pivot.y) * cs)
                val cl = gl + gw * MASK_X0; val cr = gl + gw * MASK_X1; val ct = gt + gh * MASK_Y0; val cb = gt + gh * MASK_Y1
                val sandClip = Path().apply {
                    val a = rot(cl, ct); moveTo(a.x, a.y)
                    val b = rot(cr, ct); lineTo(b.x, b.y)
                    val d = rot(cr, cb); lineTo(d.x, d.y)
                    val e = rot(cl, cb); lineTo(e.x, e.y)
                    close()
                }
                clipPath(sandClip) {
                val upTop = neckY - (neckY - topY) * upFrac
                if (upFrac > 0.001f) {
                    val dip = h * 0.012f
                    val path = Path().apply {
                        moveTo(0f, neckY + 4f); lineTo(0f, upTop); quadraticTo(w / 2, upTop + dip * 2f, w, upTop); lineTo(w, neckY + 4f); close()
                    }
                    drawPath(path, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(SandColor, SandDark), startY = upTop, endY = neckY))
                }
                val lowTop = botY - (botY - neckY) * lowFrac
                if (lowFrac > 0.001f) {
                    val mound = h * (if (streaming) 0.035f else 0.018f) * lowFrac.coerceAtMost(0.5f) * 2f
                    val path = Path().apply {
                        moveTo(0f, botY + 4f); lineTo(0f, lowTop + mound); lineTo(w / 2, lowTop); lineTo(w, lowTop + mound); lineTo(w, botY + 4f); close()
                    }
                    drawPath(path, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(SandColor, SandDark), startY = lowTop, endY = botY))
                }
                // grains: fixed pseudo-random speckles over both sand bodies
                grains.forEach { (gx, gy, gv) ->
                    val x = gx * w
                    val inUp = upFrac > 0.001f && gy < 0.5f
                    val y = if (inUp) upTop + (neckY - upTop) * (gy * 2f) else lowTop + (botY - lowTop) * ((gy - 0.5f) * 2f)
                    if ((inUp && upFrac > 0.001f) || (!inUp && lowFrac > 0.001f)) drawCircle(if (gv > 0.5f) Color(0x55FFF3C4) else Color(0x558A5A12), w * 0.006f + gv * w * 0.004f, Offset(x, y))
                }
                if (streaming) {
                    val sw = (w * 0.016f).coerceAtLeast(2.5f)
                    drawLine(SandColor, Offset(w / 2, neckY - h * 0.03f), Offset(w / 2, lowTop), strokeWidth = sw, cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(h * 0.03f, h * 0.02f), -flow * h * 0.05f))
                }
                withTransform({ rotate(angle, Offset(w * GLASS_CX / 256f, h * GLASS_CY / 448f)) }) { sprite(mask, gl, gt, gw, gh, blend = BlendMode.DstIn) }
                }
                c.restore()
            }
            withTransform({ rotate(angle, Offset(w * GLASS_CX / 256f, h * GLASS_CY / 448f)) }) {
                sprite(glass, gl, gt, gw, gh, alpha = 0.6f)
                sprite(frame, 0f, 0f, w, h)
            }
        }
        Text(
            "${upperLabel(fromUpper, toUpper, t, anim)} / " + stringResource(R.string.nm_hg_cap, cap), style = LogicMixTokens.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center, maxLines = 1,
        )
        Text(
            stringResource(when (status) { 0 -> R.string.nm_hg_st_idle; 1 -> R.string.nm_hg_st_run; else -> R.string.nm_hg_st_done }),
            style = LogicMixTokens.typography.bodyMedium, textAlign = TextAlign.Center,
            color = if (status == 1) LogicMixTokens.colors.gold else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Sand still in the upper bulb (virtual minutes), following the animation so the number counts down with the sand. */
private fun upperLabel(from: Float, to: Float, t: Float, anim: HgAnim): Int =
    Math.round(if (anim == HgAnim.NONE) from else from + (to - from) * t)

private fun classify(def: HourglassDef, from: HourglassState, to: HourglassState): Pair<HgAnim, Int> {
    val flip = to.upper.indices.singleOrNull { to.upper[it] != from.upper[it] }
    return when {
        to.time > from.time -> HgAnim.ADVANCE to -1
        flip != null && to.time == from.time && to.started == from.started && to.upper[flip] == def.caps[flip] - from.upper[flip] -> HgAnim.FLIP to flip
        else -> HgAnim.NONE to -1
    }
}
