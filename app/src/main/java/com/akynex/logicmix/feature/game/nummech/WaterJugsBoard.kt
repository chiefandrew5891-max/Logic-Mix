package com.akynex.logicmix.feature.game.nummech

import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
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

// Inner volume of the glass inside the 256x384 jug layers (matches nl_jug_liquid_mask.png).
private const val FILL_BOTTOM = 283f / 384f
private const val FILL_TOP = 80f / 384f
private const val MOUTH_Y = 0.15f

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

    val body = NumArt.jugBody(); val mask = NumArt.jugMask(); val ticks = NumArt.jugTicks()
    val measurer = rememberTextMeasurer()
    val violet = MaterialTheme.colorScheme.primary
    val unit = stringResource(R.string.nm_unit_l)
    val colors = LogicMixTokens.colors
    val res = androidx.compose.ui.platform.LocalContext.current.resources
    val description = (0 until n).joinToString(". ") { res.getString(R.string.nm_cd_jug, it + 1, levels[it], def.caps[it]) }
    val density = LocalDensity.current
    val goals = def.goal.withIndex().filter { it.value != null }
    val goalText = if (goals.size == 1) "${goals[0].value} $unit" else goals.joinToString(" · ") { "${it.index + 1}: ${it.value} $unit" }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS), horizontalAlignment = Alignment.CenterHorizontally) {
      PlayField(game.moves) {
        Text(
            stringResource(if (def.closed) R.string.nm_wj_rule_closed else R.string.nm_wj_rule_open),
            style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.nm_wj_goal, goalText),
            style = LogicMixTokens.typography.titleMedium, color = colors.gold, textAlign = TextAlign.Center,
        )
        def.maxMoves?.let {
            Text(stringResource(R.string.nm_wj_limit, game.moves, it), style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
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
                        // liquid is drawn into its own layer and clipped by the mask layer
                        drawIntoCanvas { c ->
                            c.saveLayer(Rect(r.left - 2, r.top - 2, r.right + 2, r.bottom + 2), Paint())
                            val top = surfaceY(i)
                            val bottom = r.top + r.height * FILL_BOTTOM
                            if (levelAt(i) > 0.001f) {
                                val amp = r.width * 0.012f * ripple
                                val path = Path().apply {
                                    // the water never reaches the mask's rectangle edge: DstIn keeps antialiased edge pixels, which showed as blue stripes
                                    val wl = r.left + r.width * WATER_X0; val wr = r.left + r.width * WATER_X1
                                    moveTo(wl, bottom + 4f)
                                    lineTo(wl, top)
                                    val steps = 16
                                    for (s in 0..steps) {
                                        val x = wl + (wr - wl) * s / steps
                                        lineTo(x, top + amp * sin(s * 0.9f + p * 6f * PI.toFloat()))
                                    }
                                    lineTo(wr, bottom + 4f)
                                    close()
                                }
                                drawPath(path, Brush.verticalGradient(listOf(WaterTop, WaterBottom), startY = top, endY = bottom))
                            }
                            sprite(mask, r.left, r.top, r.width, r.height, blend = BlendMode.DstIn)
                            c.restore()
                        }
                        sprite(body, r.left, r.top, r.width, r.height)
                        if (!def.closed) sprite(ticks, r.left, r.top, r.width, r.height, alpha = 0.8f)
                        if (def.goal[i] != null && def.goal[i] == levels[i] && p >= 1f) {
                            drawRoundRect(Gold, Offset(fx - frameM + 2f, fy - frameM + 2f), Size(fw + 2 * frameM - 4f, fh + 2 * frameM - 4f), CornerRadius(20f), style = Stroke(3f))
                        }
                    }
                    centredText(measurer, "${Math.round(levelAt(i))} / ${def.caps[i]} $unit", r.center.x, bodyBottom + frameM + 8.dp.toPx() + labelH / 2, TextStyle(fontSize = (baseW * LABEL_FONT).toSp(), fontWeight = FontWeight.SemiBold), if (selected == i) violet else Color(0xFFE6ECFF), slotPx)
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

// nl_jug_body.png content box and nl_jug_liquid_mask.png opaque box, as fractions of the sprite
private const val BODY_X0 = 0.031f
private const val BODY_X1 = 0.980f
private const val BODY_TOP = 0.135f
private const val BODY_BOTTOM = 0.833f
private const val WATER_X0 = 0.10f
private const val WATER_X1 = 0.78f
private const val TOP_PAD = 0.1f
private const val BODY_H = (BODY_BOTTOM - BODY_TOP) * 1.5f // visible body height of the biggest jug, in jug widths
private const val LABEL_FONT = 0.13f
private const val LABEL_ZONE_DP = 26 // frame margin 6 + gap 8 + 12 bottom pad

private fun matchedJugs(goal: List<Int?>, levels: List<Int>): Set<Int> =
    goal.indices.filter { goal[it] != null && goal[it] == levels[it] }.toSet()
