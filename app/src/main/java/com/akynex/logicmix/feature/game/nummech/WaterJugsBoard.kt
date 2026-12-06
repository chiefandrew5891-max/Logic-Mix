package com.akynex.logicmix.feature.game.nummech

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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
import com.akynex.logicmix.domain.game.nummech.JugAction
import com.akynex.logicmix.domain.game.nummech.NumMechSession
import com.akynex.logicmix.domain.game.nummech.WaterJugsGame
import com.akynex.logicmix.domain.game.nummech.WaterJugsRules
import com.akynex.logicmix.feature.game.ActionButton
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.PI
import kotlin.math.sin

// The jug is drawn in units x 0..1, y 0..1.5 (jug width = 1). The straight wall section y 0.62..1.20 has a constant cross-section,
// so the liquid level is exactly proportional to the volume.
private const val FILL_BOTTOM_U = 1.20f
private const val FILL_TOP_U = 0.64f
private const val FILL_BOTTOM = FILL_BOTTOM_U / 1.5f
private const val FILL_TOP = FILL_TOP_U / 1.5f
private const val MOUTH_Y = 0.14f

/** Outer glass outline, built once: neck, shoulders, straight wall, rounded bottom. The liquid is clipped by the same path. */
private val jugOutline: Path = Path().apply {
    moveTo(0.32f, 0.21f); lineTo(0.68f, 0.21f); lineTo(0.68f, 0.40f)
    cubicTo(0.68f, 0.50f, 0.90f, 0.50f, 0.90f, 0.62f); lineTo(0.90f, 1.17f)
    cubicTo(0.90f, 1.22f, 0.87f, 1.25f, 0.82f, 1.25f); lineTo(0.18f, 1.25f)
    cubicTo(0.13f, 1.25f, 0.10f, 1.22f, 0.10f, 1.17f); lineTo(0.10f, 0.62f)
    cubicTo(0.10f, 0.50f, 0.32f, 0.50f, 0.32f, 0.40f); close()
}

private sealed interface JugFlow {
    data class Pour(val from: Int, val to: Int) : JugFlow
    data class Fill(val jug: Int) : JugFlow
}

private val WaterTop = Color(0xFF7BE0FF)
private val WaterBottom = Color(0xFF1F7FDB)
private val Gold = Color(0xFFF5C451)

/**
 * Water Jugs board. Levels shown on screen interpolate between the previous and the new domain state; the stream and the
 * ripple are decoration for the domain action that has already been applied. Taps are ignored while an animation runs.
 */
@Composable
internal fun WaterJugsBoard(session: NumMechSession, rev: Int, act: ((NumMechSession) -> Boolean) -> Unit) {
    val game = session.typed<JugAction, WaterJugsGame>().game
    val def = game.def
    val levels = game.state
    val n = def.caps.size
    val feedback = LocalUiFeedback.current

    var from by remember(def) { mutableStateOf(levels.map { it.toFloat() }) }
    var to by remember(def) { mutableStateOf(levels) }
    var flow by remember(def) { mutableStateOf<JugFlow?>(null) }
    var prevMoves by remember(def) { mutableStateOf(game.moves) }
    var selected by remember(def) { mutableStateOf<Int?>(null) }
    val progress = remember(def) { Animatable(1f) }
    val pulse = remember(def) { Animatable(0f) }
    var matched by remember(def) { mutableStateOf(matchedJugs(def.goal, levels)) }

    LaunchedEffect(levels, game.moves) {
        if (levels != to) {
            val p = progress.value
            val shown = List(n) { from[it] + (to[it] - from[it]) * p }
            val changed = (0 until n).filter { levels[it] != to[it] }
            val forward = game.moves > prevMoves
            flow = if (!forward) null else when {
                changed.size == 2 && changed.any { levels[it] < to[it] } && changed.any { levels[it] > to[it] } ->
                    JugFlow.Pour(changed.first { levels[it] < to[it] }, changed.first { levels[it] > to[it] })
                changed.size == 1 && levels[changed[0]] > to[changed[0]] -> JugFlow.Fill(changed[0])
                else -> null
            }
            val amount = changed.maxOfOrNull { abs(levels[it] - to[it]) } ?: 1
            val maxCap = def.caps.max().coerceAtLeast(1)
            val millis = (350 + 350f * amount / maxCap).toInt().coerceIn(350, 700)
            from = shown
            to = levels
            prevMoves = game.moves
            progress.snapTo(0f)
            progress.animateTo(1f, tween(millis, easing = LinearEasing))
            flow = null
        }
        prevMoves = game.moves
        val now = matchedJugs(def.goal, levels)
        if (now.isNotEmpty() && !matched.containsAll(now)) { pulse.snapTo(0f); pulse.animateTo(1f, tween(260)); pulse.animateTo(0f, tween(260)) }
        matched = now
    }
    val busy by rememberUpdatedState(progress.isRunning)
    val selNow by rememberUpdatedState(selected)
    val solvedNow by rememberUpdatedState(game.solved)

    val measurer = rememberTextMeasurer()
    val violet = MaterialTheme.colorScheme.primary
    val unit = stringResource(R.string.nm_unit_l)
    val colors = LogicMixTokens.colors
    val res = androidx.compose.ui.platform.LocalContext.current.resources
    val description = (0 until n).joinToString(". ") { res.getString(R.string.nm_cd_jug, it + 1, levels[it], def.caps[it]) }
    val density = LocalDensity.current
    // A hint marks the jugs to use: a dashed frame (not only colour) and, for a pour, an arrow from the source to the target.
    val hintFocus = LocalMechHint.current?.focus.orEmpty().filter { it in 0 until n }
    val hintPulse by androidx.compose.animation.core.rememberInfiniteTransition(label = "jugHint").animateFloat(
        0.5f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(700), androidx.compose.animation.core.RepeatMode.Reverse), label = "jugHintAlpha",
    )
    val goals = def.goal.withIndex().filter { it.value != null }
    val goalText = if (goals.size == 1) "${goals[0].value} $unit" else goals.joinToString(" · ") { "${it.index + 1}: ${it.value} $unit" }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS), horizontalAlignment = Alignment.CenterHorizontally) {
      PlayField(game.moves, def.maxMoves) {
        Text(
            stringResource(if (def.closed) R.string.nm_wj_rule_closed else R.string.nm_wj_rule_open),
            style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.nm_wj_goal, goalText),
            style = LogicMixTokens.typography.titleMedium, color = colors.gold, textAlign = TextAlign.Center,
        )
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val w = minOf(maxWidth, 520.dp)
            val slot = w / n
            val jugW = minOf(slot * 0.9f, 150.dp)
            // canvas = small top pad + the tallest jug's visible body + frame margin + gap + one text line
            val h = jugW * (TOP_PAD + BODY_H) + jugW * LABEL_FONT * 1.3f + LABEL_ZONE_DP.dp
            Canvas(
                Modifier
                    .widthIn(max = w).fillMaxWidth().height(h)
                    .semantics { contentDescription = description }
                    .pointerInput(n) {
                        detectTapGestures { p ->
                            if (busy || solvedNow) return@detectTapGestures
                            val i = (p.x / (size.width / n)).toInt().coerceIn(0, n - 1)
                            val cur = selNow
                            feedback.tap()
                            when {
                                cur == null -> selected = i
                                cur == i -> selected = null
                                else -> { selected = null; act { it.typed<JugAction, WaterJugsGame>().act(JugAction.Pour(cur, i)) } }
                            }
                        }
                    },
            ) {
                val maxCap = def.caps.max().coerceAtLeast(1)
                val slotPx = size.width / n
                val baseW = min(slotPx * 0.9f, with(density) { 150.dp.toPx() })
                val p = progress.value
                val ripple = sin(PI.toFloat() * p)
                val lift = ripple * baseW * 0.05f
                val frameM = 6.dp.toPx()
                val labelH = baseW * LABEL_FONT * 1.3f
                val bodyBottom = size.height - (LABEL_ZONE_DP.dp.toPx() + labelH) // lowest visible point of every jug body
                val geo = (0 until n).map { i ->
                    val jw = baseW * (0.62f + 0.38f * def.caps[i] / maxCap)
                    val jh = jw * 1.5f
                    val x = slotPx * i + (slotPx - jw) / 2
                    val y = bodyBottom - jh * BODY_BOTTOM
                    Rect(x, y, x + jw, y + jh)
                }
                fun levelAt(i: Int): Float = from[i] + (to[i] - from[i]) * p
                fun surfaceY(i: Int): Float {
                    val r = geo[i]; val frac = (levelAt(i) / def.caps[i]).coerceIn(0f, 1f)
                    return r.top + r.height * (FILL_BOTTOM - frac * (FILL_BOTTOM - FILL_TOP))
                }
                val fl = flow
                for (i in 0 until n) {
                    val r = geo[i]
                    val raised = if (fl is JugFlow.Pour && fl.from == i) lift else 0f
                    val grow = if (i in matched) 1f + 0.05f * pulse.value else 1f
                    withTransform({ translate(0f, -raised); scale(grow, grow, Offset(r.center.x, r.bottom)) }) {
                        val fx = r.left + r.width * BODY_X0; val fy = r.top + r.height * BODY_TOP
                        val fw = r.width * (BODY_X1 - BODY_X0); val fh = r.height * (BODY_BOTTOM - BODY_TOP)
                        if (selected == i) drawRoundRect(violet.copy(alpha = 0.25f), Offset(fx - frameM, fy - frameM), Size(fw + 2 * frameM, fh + 2 * frameM), CornerRadius(22f))
                        // vector jug in its own units (x 0..1, y 0..1.5): glass outline, clipped liquid, ticks
                        withTransform({ translate(r.left, r.top); scale(r.width, r.width, Offset.Zero) }) {
                            val topU = (surfaceY(i) - r.top) / r.width
                            drawPath(jugOutline, Color(0x1FBFE6FF))
                            if (levelAt(i) > 0.001f) clipPath(jugOutline) {
                                val amp = 0.012f * ripple
                                val surface = Path().apply {
                                    moveTo(0f, 1.3f); lineTo(0f, topU)
                                    val steps = 16
                                    for (s in 0..steps) lineTo(s / steps.toFloat(), topU + amp * sin(s * 0.9f + p * 6f * PI.toFloat()))
                                    lineTo(1f, 1.3f); close()
                                }
                                drawPath(surface, Brush.verticalGradient(listOf(WaterTop, WaterBottom), startY = topU, endY = FILL_BOTTOM_U))
                                drawLine(Color.White.copy(alpha = 0.55f), Offset(0.12f, topU + 0.004f), Offset(0.88f, topU + 0.004f), 0.014f)
                                drawRect(Color.White.copy(alpha = 0.14f), Offset(0.15f, topU), Size(0.06f, 1.3f - topU))
                            }
                            if (!def.closed) {
                                val cap = def.caps[i]
                                val every = if (cap <= 12) 1 else 5
                                for (v in every until cap step every) {
                                    val ty = FILL_BOTTOM_U - (FILL_BOTTOM_U - FILL_TOP_U) * v / cap
                                    drawLine(Color.White.copy(alpha = 0.75f), Offset(0.10f, ty), Offset(if (v % 5 == 0) 0.30f else 0.22f, ty), 0.012f)
                                }
                            }
                            drawPath(jugOutline, Color(0xFFD7F1FF), style = Stroke(0.03f))
                            drawLine(Color.White.copy(alpha = 0.5f), Offset(0.84f, 0.7f), Offset(0.84f, 1.1f), 0.02f, StrokeCap.Round)
                        }
                        if (def.goal[i] != null && def.goal[i] == levels[i] && p >= 1f) {
                            drawRoundRect(Gold, Offset(fx - frameM + 2f, fy - frameM + 2f), Size(fw + 2 * frameM - 4f, fh + 2 * frameM - 4f), CornerRadius(20f), style = Stroke(3f))
                        }
                    }
                    centredText(measurer, "${Math.round(levelAt(i))} / ${def.caps[i]} $unit", r.center.x, bodyBottom + frameM + 8.dp.toPx() + labelH / 2, TextStyle(fontSize = (baseW * LABEL_FONT).toSp(), fontWeight = FontWeight.SemiBold), if (selected == i) violet else Color(0xFFE6ECFF), slotPx)
                }
                if (hintFocus.isNotEmpty()) {
                    val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(16f, 10f))
                    hintFocus.forEach { i ->
                        val g = geo[i]
                        drawRoundRect(
                            Gold.copy(alpha = hintPulse), Offset(g.left + g.width * BODY_X0 - frameM, g.top + g.height * BODY_TOP - frameM),
                            Size(g.width * (BODY_X1 - BODY_X0) + 2 * frameM, g.height * (BODY_BOTTOM - BODY_TOP) + 2 * frameM), CornerRadius(22f),
                            style = Stroke(5f, pathEffect = dash),
                        )
                    }
                    if (hintFocus.size == 2) {
                        val a = geo[hintFocus[0]]; val b = geo[hintFocus[1]]
                        val y = minOf(a.top + a.height * BODY_TOP, b.top + b.height * BODY_TOP) - frameM - 4.dp.toPx()
                        val dir = if (b.center.x > a.center.x) 1f else -1f
                        val head = 8.dp.toPx()
                        drawLine(Gold, Offset(a.center.x, y), Offset(b.center.x, y), strokeWidth = 5f, cap = StrokeCap.Round)
                        drawLine(Gold, Offset(b.center.x, y), Offset(b.center.x - dir * head, y - head * 0.7f), strokeWidth = 5f, cap = StrokeCap.Round)
                        drawLine(Gold, Offset(b.center.x, y), Offset(b.center.x - dir * head, y + head * 0.7f), strokeWidth = 5f, cap = StrokeCap.Round)
                    }
                }
                // streams
                val strokeW = baseW * 0.05f
                val alpha = min(1f, min(p * 8f, (1f - p) * 8f)).coerceIn(0f, 1f)
                if (fl is JugFlow.Pour && p < 1f) {
                    val a = geo[fl.from]; val b = geo[fl.to]
                    val start = Offset(a.center.x, a.top + a.height * MOUTH_Y - lift)
                    val mouthB = Offset(b.center.x, b.top + b.height * MOUTH_Y)
                    val apex = min(start.y, mouthB.y) - a.height * 0.12f
                    val path = Path().apply {
                        moveTo(start.x, start.y)
                        quadraticTo((start.x + mouthB.x) / 2, apex, mouthB.x, mouthB.y)
                        lineTo(mouthB.x, surfaceY(fl.to))
                    }
                    drawPath(path, WaterTop.copy(alpha = 0.85f * alpha), style = Stroke(strokeW, cap = StrokeCap.Round))
                } else if (fl is JugFlow.Fill && p < 1f) {
                    val b = geo[fl.jug]
                    drawLine(WaterTop.copy(alpha = 0.85f * alpha), Offset(b.center.x, 0f), Offset(b.center.x, surfaceY(fl.jug)), strokeWidth = strokeW, cap = StrokeCap.Round)
                }
            }
        }
      }
        // control buttons sit below the playfield
        if (!def.closed) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS)) {
                val sel = selected
                Box(Modifier.weight(1f)) {
                    ActionButton(stringResource(R.string.nm_wj_fill), {
                        sel?.let { s -> selected = null; act { it.typed<JugAction, WaterJugsGame>().act(JugAction.Fill(s)) } }
                    }, filled = false, enabled = sel != null && !busy && !game.solved)
                }
                Box(Modifier.weight(1f)) {
                    ActionButton(stringResource(R.string.nm_wj_empty), {
                        sel?.let { s -> selected = null; act { it.typed<JugAction, WaterJugsGame>().act(JugAction.Empty(s)) } }
                    }, filled = false, enabled = sel != null && !busy && !game.solved)
                }
            }
        }
    }
}

// selection frame box around the vector jug, as fractions of the jug rectangle
private const val BODY_X0 = 0.04f
private const val BODY_X1 = 0.96f
private const val BODY_TOP = 0.135f
private const val BODY_BOTTOM = 0.833f
private const val TOP_PAD = 0.1f
private const val BODY_H = (BODY_BOTTOM - BODY_TOP) * 1.5f // visible body height of the biggest jug, in jug widths
private const val LABEL_FONT = 0.13f
private const val LABEL_ZONE_DP = 26 // frame margin 6 + gap 8 + 12 bottom pad

private fun matchedJugs(goal: List<Int?>, levels: List<Int>): Set<Int> =
    goal.indices.filter { goal[it] != null && goal[it] == levels[it] }.toSet()
