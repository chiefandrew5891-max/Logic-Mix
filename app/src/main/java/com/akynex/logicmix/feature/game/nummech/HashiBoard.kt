package com.akynex.logicmix.feature.game.nummech

import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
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
import com.akynex.logicmix.domain.game.nummech.HEdge
import com.akynex.logicmix.domain.game.nummech.HashiDef
import com.akynex.logicmix.domain.game.nummech.HashiGame
import com.akynex.logicmix.domain.game.nummech.HashiTopology
import com.akynex.logicmix.domain.game.nummech.NumMechSession
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

internal enum class IslandMark { NORMAL, PARTIAL, COMPLETE, OVER }

private val SandHi = Color(0xFFF6DE98)
private val SandLo = Color(0xFFD8A64E)
private val CompleteHi = Color(0xFFB7E8A4)
private val CompleteLo = Color(0xFF6DB85A)
private val OverHi = Color(0xFFF5B7A8)
private val OverLo = Color(0xFFD9694F)
private val Outline = Color(0xFF5E4220)
private val Ink = Color(0xFF2B2418)
private val Wood = Color(0xFFC89B62)
private val WoodDark = Color(0xFF6B4528)

/** Slightly irregular island outline in a unit circle, built once per island (cached by the caller). */
internal fun islandShape(seed: Int): Path {
    val r = kotlin.random.Random(seed * 7919 + 13)
    val k = 14
    val pts = List(k) { i ->
        val a = (i.toDouble() / k * 2 * Math.PI)
        val rad = 0.93f + r.nextFloat() * 0.1f
        Offset((cos(a) * rad).toFloat(), (sin(a) * rad).toFloat())
    }
    return Path().apply {
        val m0 = Offset((pts[k - 1].x + pts[0].x) / 2, (pts[k - 1].y + pts[0].y) / 2)
        moveTo(m0.x, m0.y)
        for (i in 0 until k) {
            val p = pts[i]; val q = pts[(i + 1) % k]
            quadraticBezierTo(p.x, p.y, (p.x + q.x) / 2, (p.y + q.y) / 2)
        }
        close()
    }
}

/** One island with its number; c is the centre, r the radius in pixels. */
internal fun DrawScope.vectorIsland(shape: Path, c: Offset, r: Float, mark: IslandMark, selected: Boolean, number: String, measurer: androidx.compose.ui.text.TextMeasurer) {
    val (hi, lo) = when (mark) {
        IslandMark.COMPLETE -> CompleteHi to CompleteLo
        IslandMark.OVER -> OverHi to OverLo
        else -> SandHi to SandLo
    }
    if (selected) drawCircle(Brush.radialGradient(listOf(Color(0xAAFFD54A), Color(0x00FFD54A)), c, r * 1.7f), r * 1.7f, c)
    withTransform({ translate(c.x, c.y); scale(r, r, Offset.Zero) }) {
        drawPath(shape, Color(0x33000000), style = androidx.compose.ui.graphics.drawscope.Fill)
        drawPath(shape, Brush.radialGradient(listOf(hi, lo), Offset(-0.25f, -0.3f), 1.5f))
        drawPath(shape, if (selected) Color(0xFFFFC83D) else when (mark) { IslandMark.COMPLETE -> Color(0xFF2E8B3A); IslandMark.OVER -> Color(0xFFB3261E); else -> Outline }, style = Stroke(if (selected || mark != IslandMark.NORMAL && mark != IslandMark.PARTIAL) 0.14f else 0.08f))
    }
    if (mark == IslandMark.COMPLETE) drawCircle(Color(0xFF2E8B3A), r * 0.78f, c, style = Stroke(r * 0.05f))
    centredText(measurer, number, c.x, c.y + r * 0.03f, TextStyle(fontSize = (r * 1.0f).toSp(), fontWeight = FontWeight.Bold), Ink, r * 1.5f)
}

/** Bridge between two island centres; [amount] animates 0..2: 0-1 grows a single plank bridge, 1-2 splits it into two. Ends stop at the island borders. */
internal fun DrawScope.vectorHashiBridge(a: Offset, b: Offset, rA: Float, rB: Float, amount: Float, width: Float, tint: Color = Wood) {
    if (amount <= 0.01f) return
    val len = hypot(b.x - a.x, b.y - a.y)
    val ux = (b.x - a.x) / len; val uy = (b.y - a.y) / len
    val s = Offset(a.x + ux * rA * 0.85f, a.y + uy * rA * 0.85f)
    val e = Offset(b.x - ux * rB * 0.85f, b.y - uy * rB * 0.85f)
    val nx = -uy; val ny = ux
    val grow = min(amount, 1f)
    val spread = (amount - 1f).coerceIn(0f, 1f)
    val off = width * 0.95f * spread
    val offsets = if (spread > 0f) listOf(-off, off) else listOf(0f)
    val tip = Offset(s.x + (e.x - s.x) * grow, s.y + (e.y - s.y) * grow)
    val planks = PathEffect.dashPathEffect(floatArrayOf(width * 0.5f, width * 0.32f))
    for (o in offsets) {
        val p0 = Offset(s.x + nx * o, s.y + ny * o); val p1 = Offset(tip.x + nx * o, tip.y + ny * o)
        drawLine(WoodDark, p0, p1, width * 1.22f, StrokeCap.Round)
        drawLine(tint, p0, p1, width, StrokeCap.Butt)
        drawLine(Color(0x55684418), p0, p1, width, StrokeCap.Butt, pathEffect = planks)
    }
}

@Composable
internal fun HashiBoard(session: NumMechSession, rev: Int, act: ((NumMechSession) -> Boolean) -> Unit) {
    val game = session.typed<Int, HashiGame>().game
    val def = game.def
    val topo = remember(def) { HashiTopology(def) }
    val shapes = remember(def) { def.islands.indices.map { islandShape(it) } }
    val feedback = LocalUiFeedback.current
    val scope = rememberCoroutineScope()
    val dark = LogicMixTokens.colors.isDark
    val measurer = rememberTextMeasurer()

    val grow = remember(def) { List(topo.edges.size) { Animatable(game.values[it].toFloat()) } }
    var selected by remember { mutableStateOf(-1) }
    var flashEdge by remember { mutableStateOf(-1) }
    val flash = remember { Animatable(0f) }
    var lastMoves by remember { mutableStateOf(game.moves) }

    LaunchedEffect(game.values) {
        game.values.forEachIndexed { i, v -> if (grow[i].targetValue != v.toFloat()) launch { grow[i].animateTo(v.toFloat(), tween(220)) } }
        if (game.moves <= lastMoves) selected = -1 // undo / reset / restore drop a pending selection
        lastMoves = game.moves
    }

    val tap = rememberUpdatedState<(Float, Float, Float) -> Unit> { px, py, cell ->
        val hit = def.islands.indices.minByOrNull { hypot(px - (def.islands[it].x + 0.5f) * cell, py - (def.islands[it].y + 0.5f) * cell) }
        if (hit == null || hypot(px - (def.islands[hit].x + 0.5f) * cell, py - (def.islands[hit].y + 0.5f) * cell) > cell * 0.62f) { selected = -1; return@rememberUpdatedState }
        feedback.tap()
        val first = selected
        if (first < 0 || first == hit) { selected = if (first == hit) -1 else hit; return@rememberUpdatedState }
        val e = topo.edges.indexOf(HEdge(min(first, hit), maxOf(first, hit)))
        if (e < 0) { selected = hit; return@rememberUpdatedState }
        selected = -1
        if (game.apply(e) == null) {
            flashEdge = e
            scope.launch { flash.snapTo(1f); flash.animateTo(0f, tween(500)) }
        }
        act { it.typed<Int, HashiGame>().act(e) }
    }
    val liveSelected = selected
    val fl = flash.value; val fe = flashEdge

    PlayField(game.moves) {
        Text(stringResource(R.string.nm_hw_goal), style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Canvas(
            Modifier
                .widthIn(max = 520.dp).fillMaxWidth().aspectRatio(def.w.toFloat() / def.h)
                .pointerInput(Unit) { detectTapGestures { o -> tap.value(o.x, o.y, size.width.toFloat() / def.w) } },
        ) {
            val cell = size.width / def.w
            val sea = if (dark) listOf(Color(0xFF1B4F86), Color(0xFF123B68)) else listOf(Color(0xFF5CB8EA), Color(0xFF3F97D6))
            drawRoundRect(Brush.verticalGradient(sea), Offset.Zero, size, CornerRadius(cell * 0.25f))
            fun centre(i: Int) = Offset((def.islands[i].x + 0.5f) * cell, (def.islands[i].y + 0.5f) * cell)
            val r = cell * 0.36f
            for ((i, ed) in topo.edges.withIndex()) {
                val v = grow[i].value
                vectorHashiBridge(centre(ed.a), centre(ed.b), r, r, v, cell * 0.12f)
                if (i == fe && fl > 0f) {
                    val a = centre(ed.a); val b = centre(ed.b)
                    drawLine(Color(0xFFE5484D).copy(alpha = fl * 0.85f), a, b, cell * 0.1f, StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(cell * 0.15f, cell * 0.12f)))
                }
            }
            for ((i, isl) in def.islands.withIndex()) {
                val d = game.degree(i)
                val mark = when { d == isl.n -> IslandMark.COMPLETE; d > isl.n -> IslandMark.OVER; d > 0 -> IslandMark.PARTIAL; else -> IslandMark.NORMAL }
                vectorIsland(shapes[i], centre(i), r, mark, i == liveSelected, isl.n.toString(), measurer)
            }
        }
    }
}
