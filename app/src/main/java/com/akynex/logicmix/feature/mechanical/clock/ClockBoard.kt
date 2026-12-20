package com.akynex.logicmix.feature.mechanical.clock

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akynex.logicmix.core.designsystem.GameTool
import com.akynex.logicmix.core.designsystem.GameToolRow
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.mechanical.clock.ClockGoal
import com.akynex.logicmix.domain.mechanical.clock.ClockLayout
import com.akynex.logicmix.domain.mechanical.clock.ClockMath
import com.akynex.logicmix.domain.mechanical.clock.ClockMode
import com.akynex.logicmix.domain.mechanical.clock.ClockOption
import com.akynex.logicmix.domain.mechanical.clock.ClockSolver
import com.akynex.logicmix.domain.mechanical.clock.ClockState
import com.akynex.logicmix.domain.mechanical.clock.ClockTask
import com.akynex.logicmix.domain.mechanical.clock.Rate
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Object palette: pastel silver and steel bezel, brass rim and hub, copper minute hand, cream face. */
internal object ClockLooks {
    val bezelLight = Color(0xFFD5DEE7)
    val bezelDark = Color(0xFF8E9FB1)
    val brass = Color(0xFFD9B35E)
    val brassDark = Color(0xFF7A5F1E)
    val face = Color(0xFFF6EFDD)
    val tick = Color(0xFF34465A)
    val hourHand = Color(0xFF34465A)
    val minuteHand = Color(0xFFB5543C)
    val ink = Color(0xFF14110E)
}

/** Texts the board needs; they live in the screen, which owns the localisation. */
internal class ClockBoardTexts(val dialWord: String, val minWord: String, val numberUnit: String, val boardDescription: String)

internal fun rateLabel(rate: Rate): String {
    val n = abs(rate.num)
    val body = if (rate.den == 1) "$n" else "$n/${rate.den}"
    return if (rate.num < 0) "\u00D7$body \u21BA" else "\u00D7$body"
}

private fun rad(deg: Double) = Math.toRadians(deg)

private fun around(center: Offset, deg: Double, radius: Float) =
    Offset(center.x + radius * sin(rad(deg)).toFloat(), center.y - radius * cos(rad(deg)).toFloat())

private fun angleOf(p: Offset, side: Float): Double {
    val a = Math.toDegrees(atan2((p.x - side / 2f).toDouble(), -(p.y - side / 2f).toDouble()))
    return (a + 360.0) % 360.0
}

/**
 * One analog dial drawn with Canvas primitives. Everything stays inside the circle of [ClockLayout.FACE], so nothing leaves [size].
 * With [interactive] the minute hand follows a finger; the hour hand is always derived from the same minute, so the hands stay linked.
 */
@Composable
internal fun ClockFaceView(
    minute: Int,
    size: Dp,
    description: String,
    modifier: Modifier = Modifier,
    showAngle: Boolean = false,
    geared: Boolean = false,
    interactive: Boolean = false,
    onMinute: (Int) -> Unit = {},
) {
    val colors = LogicMixTokens.colors
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val sizePx = with(density) { size.toPx() }
    val r = sizePx / 2f * ClockLayout.FACE.toFloat()
    val fontSp = with(density) { (r * 0.24f).toSp() }
    val numerals = remember(r) { (1..12).map { measurer.measure(it.toString(), TextStyle(fontSize = fontSp, fontWeight = FontWeight.Bold)) } }
    val minuteNow by rememberUpdatedState(minute)
    val onMinuteNow by rememberUpdatedState(onMinute)

    Canvas(
        modifier
            .size(size)
            .semantics { contentDescription = "$description ${ClockMath.format(minute)}" }
            .pointerInput(interactive) {
                if (interactive) detectTapGestures { p -> onMinuteNow(ClockLayout.dragTo(minuteNow, angleOf(p, this.size.width.toFloat()))) }
            }
            .pointerInput(interactive) {
                if (interactive) detectDragGestures(
                    onDragStart = { p -> onMinuteNow(ClockLayout.dragTo(minuteNow, angleOf(p, this.size.width.toFloat()))) },
                    onDrag = { change, _ ->
                        change.consume()
                        onMinuteNow(ClockLayout.dragTo(minuteNow, angleOf(change.position, this.size.width.toFloat())))
                    },
                )
            },
    ) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)

        // Bezel: silver gradient with a thin brass rim line.
        drawCircle(Brush.linearGradient(listOf(ClockLooks.bezelLight, ClockLooks.bezelDark), Offset(c.x - r, c.y - r), Offset(c.x + r, c.y + r)), r, c)
        drawCircle(ClockLooks.brass, r * 0.955f, c, style = Stroke(r * 0.03f))
        drawCircle(ClockLooks.face, r * ClockLayout.BEZEL.toFloat(), c)
        drawCircle(ClockLooks.bezelDark, r * ClockLayout.BEZEL.toFloat(), c, style = Stroke(1.2f))

        for (i in 0 until 60) {
            val major = i % 5 == 0
            val outer = r * ClockLayout.TICK_OUTER.toFloat()
            val inner = outer - r * (if (major) 0.10f else 0.05f)
            drawLine(ClockLooks.tick, around(c, i * 6.0, inner), around(c, i * 6.0, outer), if (major) r * 0.035f else r * 0.015f, StrokeCap.Round)
        }
        for (h in 1..12) {
            val layout = numerals[h - 1]
            val p = around(c, h * 30.0, r * ClockLayout.NUMERALS.toFloat())
            drawText(layout, color = ClockLooks.ink, topLeft = Offset(p.x - layout.size.width / 2f, p.y - layout.size.height / 2f))
        }

        if (geared) {
            val g = Offset(c.x, c.y + r * 0.34f)
            val gr = r * 0.11f
            for (i in 0 until 8) drawLine(ClockLooks.brassDark, around(g, i * 45.0, gr), around(g, i * 45.0, gr * 1.55f), r * 0.045f, StrokeCap.Butt)
            drawCircle(ClockLooks.brass, gr * 1.15f, g)
            drawCircle(ClockLooks.brassDark, gr * 1.15f, g, style = Stroke(1.5f))
            drawCircle(ClockLooks.face, gr * 0.45f, g)
        }

        if (showAngle) {
            val (start, sweep) = ClockLayout.sector(minute)
            val ra = r * ClockLayout.ARC.toFloat()
            val tl = Offset(c.x - ra, c.y - ra)
            drawArc(colors.gold.copy(alpha = 0.35f), (start - 90.0).toFloat(), sweep.toFloat(), true, tl, Size(ra * 2, ra * 2))
            drawArc(colors.gold, (start - 90.0).toFloat(), sweep.toFloat(), false, tl, Size(ra * 2, ra * 2), style = Stroke(r * 0.025f))
        }

        val hourDeg = ClockLayout.hourDeg(minute)
        val minDeg = ClockLayout.minuteDeg(minute)
        val hLen = r * ClockLayout.HOUR_HAND.toFloat()
        val mLen = r * ClockLayout.MINUTE_HAND.toFloat()
        val tail = r * ClockLayout.TAIL.toFloat()
        drawLine(ClockLooks.ink.copy(alpha = 0.55f), around(c, hourDeg + 180.0, tail), around(c, hourDeg, hLen), r * 0.115f, StrokeCap.Round)
        drawLine(ClockLooks.hourHand, around(c, hourDeg + 180.0, tail), around(c, hourDeg, hLen), r * 0.085f, StrokeCap.Round)
        drawLine(ClockLooks.ink.copy(alpha = 0.55f), around(c, minDeg + 180.0, tail), around(c, minDeg, mLen), r * 0.08f, StrokeCap.Round)
        drawLine(ClockLooks.minuteHand, around(c, minDeg + 180.0, tail), around(c, minDeg, mLen), r * 0.055f, StrokeCap.Round)
        if (interactive) drawCircle(colors.gold, r * 0.07f, around(c, minDeg, mLen))
        drawCircle(ClockLooks.brass, r * ClockLayout.HUB.toFloat() * 1.3f, c)
        drawCircle(ClockLooks.brassDark, r * ClockLayout.HUB.toFloat() * 1.3f, c, style = Stroke(1.5f))
        drawCircle(ClockLooks.ink, r * ClockLayout.HUB.toFloat() * 0.45f, c)
    }
}

@Composable
private fun OptionCard(
    letter: String,
    selected: Boolean,
    eliminated: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    description: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = LogicMixTokens.colors
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .alpha(if (eliminated) 0.35f else 1f)
            .clip(shape)
            .background(colors.cardBrush)
            .border(if (selected) 2.5.dp else 1.dp, if (selected) colors.gold else colors.cardBorder, shape)
            .clickable(enabled = enabled && !eliminated, onClick = onClick)
            .semantics { contentDescription = "$letter: $description" }
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The letter has its own band above the picture, so they never overlap.
        Text(letter, color = colors.gold, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.heightIn(min = 22.dp))
        Box(Modifier.fillMaxWidth().heightIn(min = 52.dp), contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun BigText(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onBackground, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
}

/** The game field of Clockwork: dials, then the control that matches the task (hands, a number or lettered cards). */
@Composable
internal fun ClockBoard(
    task: ClockTask,
    state: ClockState,
    eliminated: Set<Int>,
    locked: Boolean,
    texts: ClockBoardTexts,
    onTime: (Int) -> Unit,
    onNumber: (Int) -> Unit,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LogicMixTokens.colors
    val ink = MaterialTheme.colorScheme.onBackground
    BoxWithConstraints(modifier.fillMaxWidth().semantics { contentDescription = texts.boardDescription }) {
        val boardWidth = maxWidth
        val gap = 8.dp
        val fieldClocks = remember(task) { ClockLayout.fieldClocks(task) }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (fieldClocks.isNotEmpty()) {
                val shape = RoundedCornerShape(16.dp)
                val inner = boardWidth - 20.dp
                val size = ClockLayout.dialSize(fieldClocks.size, inner.value.toDouble(), gap.value.toDouble()).dp
                Row(
                    Modifier.fillMaxWidth().clip(shape).background(colors.cardBrush).border(1.dp, colors.cardBorder, shape).padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Top,
                ) {
                    fieldClocks.forEachIndexed { i, spec ->
                        val answerDial = task.mode == ClockMode.SET_TIME && i == task.answerClock
                        val shown = if (answerDial) state.time else spec.start
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ClockFaceView(
                                minute = shown,
                                size = size,
                                description = "${texts.dialWord} ${i + 1}",
                                showAngle = task.goal is ClockGoal.AngleAt || (answerDial && task.goal is ClockGoal.SetAngleInRange),
                                geared = spec.geared,
                                interactive = answerDial && !locked,
                                onMinute = onTime,
                            )
                            val caption = buildString {
                                if (fieldClocks.size > 1) append("${i + 1}")
                                if (spec.rate != Rate(1, 1)) { if (isNotEmpty()) append(" \u00B7 "); append(rateLabel(spec.rate)) }
                            }
                            if (caption.isNotEmpty()) Text(caption, color = ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            when (task.mode) {
                ClockMode.SET_TIME -> {
                    BigText(ClockMath.format(state.time))
                    val step = { d: Int -> { onTime(ClockMath.norm(state.time + d)) } }
                    GameToolRow(listOf(GameTool("\u22121:00", step(-60), !locked), GameTool("\u22120:05", step(-5), !locked), GameTool("\u22120:01", step(-1), !locked)))
                    GameToolRow(listOf(GameTool("+0:01", step(1), !locked), GameTool("+0:05", step(5), !locked), GameTool("+1:00", step(60), !locked)))
                }
                ClockMode.NUMBER -> {
                    BigText("${state.number} ${texts.numberUnit}")
                    val step = { d: Int -> { onNumber((state.number + d).coerceIn(0, ClockSolver.MAX_NUMBER)) } }
                    GameToolRow(listOf(GameTool("\u221210", step(-10), !locked), GameTool("\u22125", step(-5), !locked), GameTool("\u22121", step(-1), !locked)))
                    GameToolRow(listOf(GameTool("+1", step(1), !locked), GameTool("+5", step(5), !locked), GameTool("+10", step(10), !locked)))
                }
                ClockMode.CHOICE -> {
                    val cols = if (task.options.any { it is ClockOption.Dial }) 3 else 2
                    val cardW = (boardWidth - gap * (cols - 1)) / cols
                    task.options.withIndex().toList().chunked(cols).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                            for ((i, option) in row) {
                                val letter = ('A' + i).toString()
                                OptionCard(
                                    letter = letter,
                                    selected = state.choice == i,
                                    eliminated = i in eliminated,
                                    enabled = !locked,
                                    modifier = Modifier.width(cardW),
                                    description = when (option) {
                                        is ClockOption.Time -> ClockMath.format(option.minute)
                                        is ClockOption.Face -> ClockMath.format(option.minute)
                                        is ClockOption.Degrees -> "${option.degrees}\u00B0"
                                        is ClockOption.Minutes -> "${option.minutes} ${texts.minWord}"
                                        is ClockOption.Dial -> "${texts.dialWord} ${option.clock + 1}"
                                    },
                                    onClick = { onChoose(i) },
                                ) {
                                    when (option) {
                                        is ClockOption.Time -> BigText(ClockMath.format(option.minute))
                                        is ClockOption.Degrees -> BigText("${option.degrees}\u00B0")
                                        is ClockOption.Minutes -> BigText("${option.minutes} ${texts.minWord}")
                                        is ClockOption.Face -> ClockFaceView(option.minute, cardW - 24.dp, "${texts.dialWord} $letter")
                                        is ClockOption.Dial -> {
                                            val spec = task.clocks[option.clock]
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                ClockFaceView(spec.start, cardW - 16.dp, "${texts.dialWord} $letter")
                                                Text(rateLabel(spec.rate), color = ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
