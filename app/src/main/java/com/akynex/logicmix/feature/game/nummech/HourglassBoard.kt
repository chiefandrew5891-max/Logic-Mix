package com.akynex.logicmix.feature.game.nummech

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.abs
import kotlin.math.exp
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.game.nummech.HourAction
import com.akynex.logicmix.domain.game.nummech.HourglassDef
import com.akynex.logicmix.domain.game.nummech.HourglassGame
import com.akynex.logicmix.domain.game.nummech.HourglassRules
import com.akynex.logicmix.domain.game.nummech.HourglassState
import com.akynex.logicmix.domain.game.nummech.NumMechSession
import com.akynex.logicmix.feature.game.ActionButton

// Vector hourglass: one object in its own 100 x 160 unit system (see docs/VECTOR_GRAPHICS_ARCHITECTURE.md).
// The glass outline is point-symmetric about the neck (50, 80), so a 180 degree turn maps it onto itself and nothing pops at the end.
private const val OW = 100f
private const val OH = 160f
private const val PX = 50f
private const val PY = 80f
private const val CANVAS_ASPECT = 1.3f // canvas width / height: the object is about half as tall as the former raster one
private const val FLOOR_Y = 148f

private val GoldHi = Color(0xFFFFE08A)
private val GoldLo = Color(0xFF9A6A18)
private val GoldLine = Color(0xFF6E4A0E)
private val SandLight = Color(0xFFF6D77A)
private val SandMid = Color(0xFFE8B84A)
private val SandDark = Color(0xFFB98524)
private val GrainDark = Color(0x66704810)
private val GrainLight = Color(0x99FFF3B8)

private val FrameBrush = Brush.horizontalGradient(0f to GoldLo, 0.5f to GoldHi, 1f to GoldLo, startX = 8f, endX = 92f)
private val PostBrushL = Brush.horizontalGradient(0f to GoldLo, 0.45f to GoldHi, 1f to GoldLo, startX = 11f, endX = 19f)
private val PostBrushR = Brush.horizontalGradient(0f to GoldLo, 0.45f to GoldHi, 1f to GoldLo, startX = 81f, endX = 89f)
private val SandBrush = Brush.horizontalGradient(0f to SandDark, 0.4f to SandLight, 0.7f to SandMid, 1f to SandDark, startX = 22f, endX = 78f)

/** Glass outline of both chambers and the neck, built once. Cavity of the upper chamber is y < 80, of the lower one y > 80. */
private val Outline: Path = Path().apply {
    moveTo(28f, 12f); lineTo(72f, 12f)
    cubicTo(76f, 26f, 78f, 40f, 70f, 52f); cubicTo(62f, 64f, 53f, 70f, 52.5f, 80f)
    cubicTo(53f, 90f, 62f, 96f, 70f, 108f); cubicTo(78f, 120f, 76f, 134f, 72f, 148f)
    lineTo(28f, 148f)
    cubicTo(24f, 134f, 22f, 120f, 30f, 108f); cubicTo(38f, 96f, 47f, 90f, 47.5f, 80f)
    cubicTo(47f, 70f, 38f, 64f, 30f, 52f); cubicTo(22f, 40f, 24f, 26f, 28f, 12f)
    close()
}

/**
 * Distance from the neck at which the cross-section area of one chamber (integrated over the outline above) reaches k/32 of its total.
 * Sand volume is not linear in height because the chamber widens; computed offline from the same Bezier outline.
 */
private val LEVEL_FROM_NECK = floatArrayOf(
    0f, 10.1f, 15f, 18.4f, 21.2f, 23.6f, 25.8f, 27.8f, 29.7f, 31.5f, 33.2f, 34.9f, 36.5f, 38.1f, 39.7f, 41.2f, 42.7f,
    44.3f, 45.8f, 47.3f, 48.8f, 50.3f, 51.9f, 53.4f, 54.9f, 56.5f, 58.1f, 59.6f, 61.3f, 62.9f, 64.6f, 66.3f, 68f,
)

private fun levelFromNeck(fraction: Float): Float {
    val x = fraction.coerceIn(0f, 1f) * (LEVEL_FROM_NECK.size - 1)
    val i = x.toInt().coerceAtMost(LEVEL_FROM_NECK.size - 2)
    return LEVEL_FROM_NECK[i] + (LEVEL_FROM_NECK[i + 1] - LEVEL_FROM_NECK[i]) * (x - i)
}

/** Fixed grain positions (unit coordinates) so the texture does not flicker between frames. */
private val Grains: List<Offset> = kotlin.random.Random(7).let { r -> List(90) { Offset(24f + r.nextFloat() * 52f, 14f + r.nextFloat() * 134f) } }

private fun sq(x: Float) = x * x

private fun DrawScope.hourglassFrame() {
    drawRoundRect(FrameBrush, Offset(8f, 2f), Size(84f, 9f), CornerRadius(3f))
    drawRoundRect(FrameBrush, Offset(8f, 149f), Size(84f, 9f), CornerRadius(3f))
    drawRoundRect(PostBrushL, Offset(11f, 10f), Size(8f, 140f), CornerRadius(3f))
    drawRoundRect(PostBrushR, Offset(81f, 10f), Size(8f, 140f), CornerRadius(3f))
    drawRoundRect(FrameBrush, Offset(9f, 76f), Size(12f, 8f), CornerRadius(3f))
    drawRoundRect(FrameBrush, Offset(79f, 76f), Size(12f, 8f), CornerRadius(3f))
    drawRoundRect(GoldLine, Offset(8f, 2f), Size(84f, 9f), CornerRadius(3f), style = Stroke(0.8f))
    drawRoundRect(GoldLine, Offset(8f, 149f), Size(84f, 9f), CornerRadius(3f), style = Stroke(0.8f))
}

private enum class HgAnim { NONE, FLIP, ADVANCE }

/**
 * Hourglasses board. The domain keeps virtual time: a flip is an instant event, Advance jumps to the next moment
 * a glass runs out. Animations only interpolate between two domain states and never read the system clock.
 */
@Composable
internal fun HourglassBoard(session: NumMechSession, rev: Int, act: ((NumMechSession) -> Boolean) -> Unit) {
    // The session is a mutable object whose reference never changes; `rev` is the only signal that it was mutated.
    // Reading it here keeps it a tracked parameter, so the board is recomposed (not skipped) after every domain action.
    val game = remember(session, rev) { session.typed<HourAction, HourglassGame>().game }
    val def = game.def
    val state = game.state
    val colors = LogicMixTokens.colors

    var shown by remember(def) { mutableStateOf(state) }
    var animatedFor by remember(def) { mutableStateOf<HourglassState?>(null) }
    var kind by remember(def) { mutableStateOf(HgAnim.NONE) }
    var flipped by remember(def) { mutableStateOf(-1) }
    var busy by remember(def) { mutableStateOf(false) }
    var seenMoves by remember(def) { mutableStateOf(game.moves) }
    val p = remember(def) { Animatable(1f) }
    val ran = remember(def) { mutableStateListOf<String>().also { l -> repeat(def.caps.size) { l.add("-") } } }
    val taps = remember(def) { mutableStateListOf<Int>().also { l -> repeat(def.caps.size) { l.add(0) } } }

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
        busy = true
        try {
            p.snapTo(0f)
            animatedFor = state
            // a turn takes ~550 ms; skipping time takes 600..1200 ms, one shared timeline for every glass
            val ms = if (k == HgAnim.FLIP) 550 else (500 + 150 * (state.time - from.time)).coerceIn(600, 1200)
            p.animateTo(1f, tween(ms, easing = if (k == HgAnim.FLIP) FastOutSlowInEasing else LinearEasing))
        } finally {
            // whatever happens (cancelled by a faster tap included) the board ends on the real domain state
            shown = state
            kind = HgAnim.NONE
            busy = false
        }
    }

    val animating = busy || (state != shown && classify(def, shown, state).first != HgAnim.NONE)
    // until the effect has restarted the animation, hold the previous frame instead of flashing the new state
    val t = if (animating) (if (animatedFor == state) p.value else 0f) else 1f
    val from = if (animating) shown else state
    val locked = game.solved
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
                        cap = def.caps[i], status = if (!state.started[i]) 0 else if (state.upper[i] > 0) 1 else 2,
                        fromUpper = HourglassRules.sandUp(from, i).toFloat(), toUpper = HourglassRules.sandUp(state, i).toFloat(),
                        t = t, anim = kind.takeIf { animating } ?: HgAnim.NONE, isFlipped = flipped == i,
                        running = state.started[i] && HourglassRules.sandUp(from, i) > 0,
                        debug = "tap ${taps[i]} · mv ${game.moves} · ${if (state.started[i]) "on" else "off"} · up ${state.upper[i]}/${def.caps[i]} · t ${state.time} · run ${ran[i]} · sol ${game.solved} · rev $rev",
                        onTap = {
                            taps[i] = taps[i] + 1
                            // the domain decides; the sound (accepted / rejected) is played by the action handler, never by the tap itself
                            if (!locked) act { sess ->
                                val ok = sess.typed<HourAction, HourglassGame>().act(HourAction.Flip(i))
                                ran[i] = (if (ok) "ok" else "rej") + (if (sess === session) "" else " OTHER")
                                ok
                            } else ran[i] = "locked"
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
            }, filled = true, enabled = canAdvance && !locked && !animating)
        }
    }
}

@Composable
private fun GlassView(
    cap: Int, status: Int, fromUpper: Float, toUpper: Float, t: Float, anim: HgAnim, isFlipped: Boolean, running: Boolean,
    debug: String, onTap: () -> Unit,
) {
    val tap by rememberUpdatedState(onTap)
    val label = stringResource(R.string.nm_hg_cd, cap)
    // the endless grain animation exists only while this glass is actually pouring
    val flow = if (running) rememberInfiniteTransition(label = "sand").animateFloat(
        0f, 1f, infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Restart), label = "flow",
    ).value else 0f
    // the whole glass column (canvas and captions) is the tap target
    Column(
        Modifier.fillMaxWidth().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { tap() },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(CANVAS_ASPECT).semantics { contentDescription = label }) {
            val k = size.height / OH
            // sand is two normalised fractions of the glass content; they always sum to 1, so nothing is lost while pouring
            val upper = if (anim == HgAnim.NONE) fromUpper else fromUpper + (toUpper - fromUpper) * t
            val upperFraction = (upper / cap).coerceIn(0f, 1f)
            val lowerFraction = 1f - upperFraction
            val turning = anim == HgAnim.FLIP && isFlipped
            val angle = if (turning) 180f * t else 0f
            val streaming = running && (anim == HgAnim.ADVANCE || anim == HgAnim.NONE) && upperFraction > 0.002f
            val pivot = Offset(PX, PY)

            withTransform({ translate((size.width - OW * k) / 2f, 0f); scale(k, k, Offset.Zero) }) {
                withTransform({ rotate(angle, pivot) }) { hourglassFrame(); drawPath(Outline, Color(0x26BFE6FF)) }

                // levels follow gravity (screen coordinates); the glass turns around them
                val upperLevel = PY - levelFromNeck(upperFraction)
                val lowerLevel = PY + levelFromNeck(upperFraction)
                val dip = if (streaming) 2.5f * (upperFraction * 8f).coerceAtMost(1f) else 0f
                val mound = minOf(9f * (1f - lowerFraction * lowerFraction), 2.2f * (FLOOR_Y - lowerLevel)).coerceAtLeast(0f)
                fun upperY(x: Float) = minOf(upperLevel + dip * exp(-sq((x - PX) / 9f)), PY)
                fun lowerY(x: Float): Float {
                    val g = (1f - abs(x - PX) / 24f).coerceAtLeast(0f)
                    return (lowerLevel - mound * (g - 0.5f)).coerceIn(PY + 1f, FLOOR_Y + 2f)
                }
                val steps = 24
                fun pile(y: (Float) -> Float, end: Float) = Path().apply {
                    moveTo(18f, y(18f))
                    for (i in 1..steps) { val x = 18f + 64f * i / steps; lineTo(x, y(x)) }
                    lineTo(82f, end); lineTo(18f, end); close()
                }
                val topPile = if (upperFraction > 0.001f) pile(::upperY, PY) else null
                val bottomPile = if (lowerFraction > 0.001f) pile(::lowerY, FLOOR_Y + 2f) else null

                // the sand exists only inside the (turning) glass outline: the clip uses the very same path as the glass
                withTransform({ rotate(angle, pivot) }) {
                    clipPath(Outline) {
                        withTransform({ rotate(-angle, pivot) }) {
                            for (pile in listOfNotNull(topPile, bottomPile)) {
                                drawPath(pile, SandBrush)
                                clipPath(pile) {
                                    Grains.forEachIndexed { i, g -> drawCircle(if (i % 3 == 0) GrainLight else GrainDark, 0.55f, g) }
                                }
                            }
                            topPile?.let { drawPath(edgeLine(::upperY), SandLight, style = Stroke(0.9f)) }
                            bottomPile?.let { drawPath(edgeLine(::lowerY), SandLight, style = Stroke(0.9f)) }
                            if (streaming) {
                                // the stream starts in the neck and ends on the top of the growing pile
                                val end = lowerY(PX).coerceAtLeast(PY + 4f)
                                val fade = (upperFraction * 25f).coerceAtMost(1f)
                                drawLine(SandMid.copy(alpha = fade), Offset(PX, PY - 3f), Offset(PX, end), 1.3f, StrokeCap.Round)
                                for (g in 0 until 5) {
                                    val ph = (flow + g / 5f) % 1f
                                    drawCircle(SandLight.copy(alpha = fade), 0.8f, Offset(PX + sin(g * 2.1f + ph * 6f) * 0.9f, PY - 3f + (end - PY + 3f) * ph))
                                }
                            }
                        }
                    }
                    drawPath(Outline, Color(0xCCE6F6FF), style = Stroke(1.3f))
                    drawPath(Path().apply { moveTo(30f, 22f); cubicTo(27f, 32f, 28f, 40f, 34f, 48f) }, Color.White.copy(alpha = 0.55f), style = Stroke(1.2f, cap = StrokeCap.Round))
                }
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
        // temporary diagnostics (Stage 3C.7): proves whether a tap reached the domain
        Text(debug, fontSize = 6.sp, lineHeight = 8.sp, color = Color.White, textAlign = TextAlign.Center, maxLines = 3)
    }
}

private fun edgeLine(y: (Float) -> Float) = Path().apply {
    moveTo(18f, y(18f))
    for (i in 1..24) { val x = 18f + 64f * i / 24; lineTo(x, y(x)) }
}

/** Sand still in the upper bulb (virtual minutes), following the animation so the number counts down with the sand. */
private fun upperLabel(from: Float, to: Float, t: Float, anim: HgAnim): Int =
    Math.round(if (anim == HgAnim.NONE) from else from + (to - from) * t)

private fun classify(def: HourglassDef, from: HourglassState, to: HourglassState): Pair<HgAnim, Int> {
    // compared by the sand actually in the upper bulb, so the very first turn of a glass (bottom -> top) is a real flip
    fun up(s: HourglassState, i: Int) = HourglassRules.sandUp(s, i)
    val flip = to.upper.indices.singleOrNull { up(to, it) != up(from, it) }
    return when {
        to.time > from.time -> HgAnim.ADVANCE to -1
        flip != null && to.time == from.time && up(to, flip) == def.caps[flip] - up(from, flip) &&
            to.started.indices.all { it == flip || to.started[it] == from.started[it] } -> HgAnim.FLIP to flip
        else -> HgAnim.NONE to -1
    }
}
