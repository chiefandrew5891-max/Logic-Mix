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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.abs
import kotlin.math.exp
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
private val SandHighlight = Color(0x77FFF0B0)
private val SandShade = Color(0x59402000)

// All geometry below is in the units of nl_hourglass_body.png / nl_hourglass_sand_mask.png (384x592, same canvas, same transform).
// Produced by assets_source/number_logic/hourglass_3c5/build.py.
private const val CW = 384f
private const val CH = 592f
private const val PIVOT_X = 192.3f // centre of the glass (the neck); the whole construction turns around it
private const val PIVOT_Y = 305.1f
private const val CAV_L = 76f
private const val CAV_R = 308f
private const val CAV_TOP = 98f
private const val CAV_BOT = 512f
/** Distance from the neck at which the cumulative cross-section area of one chamber reaches k/32 of its total: sand volume is not linear in height. */
private val LEVEL_FROM_NECK = floatArrayOf(
    0f, 28f, 41f, 51f, 59f, 67f, 73f, 80f, 85f, 91f, 97f, 102f, 107f, 112f, 117f, 122f, 126f, 131f, 136f, 141f, 145f,
    150f, 155f, 159f, 164f, 169f, 174f, 179f, 184f, 189f, 194f, 200f, 207f,
)

private fun levelFromNeck(fraction: Float): Float {
    val x = fraction.coerceIn(0f, 1f) * (LEVEL_FROM_NECK.size - 1)
    val i = x.toInt().coerceAtMost(LEVEL_FROM_NECK.size - 2)
    return LEVEL_FROM_NECK[i] + (LEVEL_FROM_NECK[i + 1] - LEVEL_FROM_NECK[i]) * (x - i)
}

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
    val body = NumArt.hourBody(); val mask = NumArt.hourMask(); val sand = NumArt.hourSand()
    val colors = LogicMixTokens.colors
    val feedback = LocalUiFeedback.current

    var shown by remember(def) { mutableStateOf(state) }
    var animatedFor by remember(def) { mutableStateOf<HourglassState?>(null) }
    var kind by remember(def) { mutableStateOf(HgAnim.NONE) }
    var flipped by remember(def) { mutableStateOf(-1) }
    var busy by remember(def) { mutableStateOf(false) }
    var seenMoves by remember(def) { mutableStateOf(game.moves) }
    val p = remember(def) { Animatable(1f) }

    LaunchedEffect(state, game.moves) {
        val moves = game.moves
        val last = game.log.lastOrNull()
        val from = shown
        var (k, flip) = classify(def, from, state)
        // turning a glass whose sand is split exactly in half leaves the domain state unchanged: animate the turn anyway
        if (k == HgAnim.NONE && state == from && moves == seenMoves + 1 && last != null && last.startsWith("f")) {
            val i = last.drop(1).toIntOrNull()
            if (i != null && i in state.started.indices && state.started[i]) { k = HgAnim.FLIP; flip = i }
        }
        seenMoves = moves
        kind = k
        flipped = if (k == HgAnim.FLIP) flip else -1
        if (k == HgAnim.NONE) { shown = state; return@LaunchedEffect }
        p.snapTo(0f)
        animatedFor = state
        busy = true
        try {
            // a turn takes ~550 ms; skipping time takes 600..1200 ms, one shared timeline for every glass
            val ms = if (k == HgAnim.FLIP) 550 else (500 + 150 * (state.time - from.time)).coerceIn(600, 1200)
            p.animateTo(1f, tween(ms, easing = if (k == HgAnim.FLIP) FastOutSlowInEasing else LinearEasing))
            shown = state
            kind = HgAnim.NONE
        } finally { busy = false }
    }

    val animating = busy || (state != shown && classify(def, shown, state).first != HgAnim.NONE)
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
                        body = body, mask = mask, sand = sand,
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
    body: ImageBitmap, mask: ImageBitmap, sand: ImageBitmap,
    onTap: () -> Unit,
) {
    val tap by rememberUpdatedState(onTap)
    val label = stringResource(R.string.nm_hg_cd, cap)
    val flow by rememberInfiniteTransition(label = "sand").animateFloat(
        0f, 1f, infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Restart), label = "flow",
    )
    val sandBrush = remember(sand) { ShaderBrush(ImageShader(sand, TileMode.Repeated, TileMode.Repeated)) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(CW / CH)
                .semantics { contentDescription = label }
                .pointerInput(Unit) { detectTapGestures { tap() } },
        ) {
            val k = size.width / CW
            // sand is described by two normalised fractions of the glass' content; their sum is always 1 (nothing is lost while pouring)
            val upper = if (anim == HgAnim.NONE) fromUpper else fromUpper + (toUpper - fromUpper) * t
            val upperFraction = (upper / cap).coerceIn(0f, 1f)
            val lowerFraction = 1f - upperFraction
            val turning = anim == HgAnim.FLIP && isFlipped
            val angle = if (turning) 180f * t else 0f
            // while turning, the construction shrinks a little so that it never sticks out of its cell sideways
            val zoom = if (turning) 1f - 0.3f * sin(Math.PI.toFloat() * t) else 1f
            val streaming = running && (anim == HgAnim.ADVANCE || anim == HgAnim.NONE) && upperFraction > 0.002f

            withTransform({ scale(k, k, Offset.Zero); scale(zoom, zoom, Offset(PIVOT_X, PIVOT_Y)) }) {
                val pivot = Offset(PIVOT_X, PIVOT_Y)
                // sand level is derived from the volume table, in screen (gravity) coordinates; the glass turns over it
                val upperLevel = PIVOT_Y - levelFromNeck(upperFraction)
                val lowerLevel = PIVOT_Y + levelFromNeck(1f - lowerFraction)
                val dip = if (streaming) 10f * (upperFraction * 8f).coerceAtMost(1f) else 0f
                val depth = (CAV_BOT - lowerLevel).coerceAtLeast(0f)
                val mound = minOf(46f * (1f - lowerFraction * lowerFraction), 2.2f * depth)
                fun upperY(x: Float) = minOf(upperLevel + dip * exp(-sq((x - PIVOT_X) / 38f)), PIVOT_Y + 6f)
                fun lowerY(x: Float): Float {
                    val g = (1f - abs(x - PIVOT_X) / 112f).coerceAtLeast(0f)
                    return (lowerLevel - mound * (g - 0.5f)).coerceIn(PIVOT_Y + 2f, CAV_BOT + 6f)
                }
                // clip for the sand = the cavity's bounding box turned together with the mask. DstIn only touches the area the mask sprite
                // covers, so nothing may be drawn outside the (turned) mask rectangle: this is what produced rectangular sand before.
                val rad = Math.toRadians(angle.toDouble()); val cs = cos(rad).toFloat(); val sn = sin(rad).toFloat()
                fun rot(x: Float, y: Float) = Offset(PIVOT_X + (x - PIVOT_X) * cs - (y - PIVOT_Y) * sn, PIVOT_Y + (x - PIVOT_X) * sn + (y - PIVOT_Y) * cs)
                val clip = Path().apply {
                    val m = 3f
                    val a = rot(CAV_L - m, CAV_TOP - m); moveTo(a.x, a.y)
                    val b = rot(CAV_R + m, CAV_TOP - m); lineTo(b.x, b.y)
                    val c = rot(CAV_R + m, CAV_BOT + m); lineTo(c.x, c.y)
                    val d = rot(CAV_L - m, CAV_BOT + m); lineTo(d.x, d.y)
                    close()
                }
                drawIntoCanvas { c ->
                    c.saveLayer(Rect(0f, 0f, CW, CH), Paint())
                    clipPath(clip) {
                        val x0 = CAV_L - 4f; val x1 = CAV_R + 4f; val steps = 28
                        fun fillPath(y: (Float) -> Float, end: Float) = Path().apply {
                            moveTo(x0, y(x0))
                            for (i in 1..steps) { val x = x0 + (x1 - x0) * i / steps; lineTo(x, y(x)) }
                            lineTo(x1, end); lineTo(x0, end); close()
                        }
                        fun edge(y: (Float) -> Float) = Path().apply {
                            moveTo(x0, y(x0))
                            for (i in 1..steps) { val x = x0 + (x1 - x0) * i / steps; lineTo(x, y(x)) }
                        }
                        if (upperFraction > 0.001f) {
                            drawPath(fillPath(::upperY, PIVOT_Y + 6f), sandBrush)
                            drawPath(edge(::upperY), SandHighlight, style = Stroke(2.4f), blendMode = BlendMode.SrcAtop)
                        }
                        if (lowerFraction > 0.001f) {
                            drawPath(fillPath(::lowerY, CAV_BOT + 6f), sandBrush)
                            drawPath(edge(::lowerY), SandHighlight, style = Stroke(2.4f), blendMode = BlendMode.SrcAtop)
                        }
                        // volume: the sand is darker towards the glass walls
                        drawRect(
                            Brush.horizontalGradient(0f to SandShade, 0.25f to Color.Transparent, 0.75f to Color.Transparent, 1f to SandShade, startX = CAV_L, endX = CAV_R),
                            Offset(CAV_L - 4f, CAV_TOP - 4f), Size(CAV_R - CAV_L + 8f, CAV_BOT - CAV_TOP + 8f), blendMode = BlendMode.SrcAtop,
                        )
                        if (streaming) {
                            // the stream starts in the neck and ends on top of the growing pile
                            val top = PIVOT_Y - 12f
                            val end = lowerY(PIVOT_X).coerceAtLeast(top + 4f)
                            val fade = (upperFraction * 25f).coerceAtMost(1f)
                            drawLine(sandBrush, Offset(PIVOT_X, top), Offset(PIVOT_X, end), strokeWidth = 3.6f, cap = StrokeCap.Round, alpha = fade)
                            for (g in 0 until 6) {
                                val ph = (flow + g / 6f) % 1f
                                drawCircle(Color(0xFFF6D77A).copy(alpha = fade), 1.7f, Offset(PIVOT_X + sin((g * 2.1f + ph * 6f)) * 2.2f, top + (end - top) * ph))
                            }
                        }
                    }
                    withTransform({ rotate(angle, pivot) }) { sprite(mask, 0f, 0f, CW, CH, blend = BlendMode.DstIn) }
                    c.restore()
                }
                // golden body with the empty glass goes on top: the glass reflections lie over the sand. Near the end of a turn the
                // turned art cross-fades into the upright one, so the (slightly asymmetric) body does not pop.
                val blend = if (turning) ((t - 0.85f) / 0.15f).coerceIn(0f, 1f) else 0f
                withTransform({ rotate(angle, pivot) }) { sprite(body, 0f, 0f, CW, CH, alpha = 1f - blend) }
                if (blend > 0f) sprite(body, 0f, 0f, CW, CH, alpha = blend)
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

private fun sq(x: Float) = x * x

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
