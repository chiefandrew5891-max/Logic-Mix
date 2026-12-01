package com.akynex.logicmix.feature.game.nummech

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.audio.LocalUiFeedback
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.game.nummech.HEdge
import com.akynex.logicmix.domain.game.nummech.HashiGame
import com.akynex.logicmix.domain.game.nummech.HashiGeometry
import com.akynex.logicmix.domain.game.nummech.HashiLink
import com.akynex.logicmix.domain.game.nummech.HashiRules
import com.akynex.logicmix.domain.game.nummech.HashiTopology
import com.akynex.logicmix.domain.game.nummech.NumMechSession
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal enum class IslandMark { NORMAL, PARTIAL, COMPLETE, OVER }

private val SandHi = Color(0xFFF6E3A8)
private val SandLo = Color(0xFFDDB563)
private val GrassHi = Color(0xFFA6DB7A)
private val GrassLo = Color(0xFF5FAE49)
private val Outline = Color(0xFF7A5A2B)
private val GrassOutline = Color(0xFF3F8A34)
private val Wood = Color(0xFFC89B62)
private val WoodDark = Color(0xFF6B4528)
private val SelectGold = Color(0xFFFF9F1C)
private val HintViolet = Color(0xFF9B6BFF)
private val DoneGreen = Color(0xFF2E9E45)
private val OverRed = Color(0xFFD9382C)

/** Slightly irregular closed blob in a unit circle, built once per island (cached by the caller). */
internal fun islandShape(seed: Int, base: Float = 0.93f, jitter: Float = 0.1f): Path {
    val r = kotlin.random.Random(seed * 7919 + 13)
    val k = 14
    val pts = List(k) { i ->
        val a = (i.toDouble() / k * 2 * PI)
        val rad = base + r.nextFloat() * jitter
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

/** Decorative water ripple: position and size in cells, phase offset of its slow shimmer. Never interactive. */
private class Ripple(val x: Float, val y: Float, val len: Float, val phase: Float, val sparkle: Boolean)

private fun makeRipples(w: Int, h: Int, seed: Long): List<Ripple> {
    val r = kotlin.random.Random(seed * 31 + 7)
    val count = (w * h * 0.9f).toInt().coerceIn(8, 80)
    return List(count) {
        Ripple(0.3f + r.nextFloat() * (w - 0.9f), 0.2f + r.nextFloat() * (h - 0.4f), 0.35f + r.nextFloat() * 0.4f, r.nextFloat(), r.nextInt(4) == 0)
    }
}

/** Stylised water drawn with Canvas only: soft gradient, short wavy lines and a few glints that shimmer very slowly. [t] is a 0..1 loop. */
private fun DrawScope.drawWater(dark: Boolean, cell: Float, ripples: List<Ripple>, t: Float) {
    val sea = if (dark) listOf(Color(0xFF1F6AA3), Color(0xFF123F70)) else listOf(Color(0xFF74D3EE), Color(0xFF3D9AD8))
    drawRoundRect(Brush.verticalGradient(sea), Offset.Zero, size, CornerRadius(cell * 0.25f))
    val line = if (dark) Color(0xFFBFE6FF) else Color.White
    for (rp in ripples) {
        val k = 0.5f + 0.5f * sin((t + rp.phase) * 2f * PI.toFloat())
        val x = rp.x * cell; val y = rp.y * cell
        if (rp.sparkle) {
            drawCircle(line.copy(alpha = 0.15f + 0.3f * k), cell * 0.05f, Offset(x, y))
        } else {
            val l = rp.len * cell
            val path = Path().apply {
                moveTo(x, y)
                quadraticBezierTo(x + l * 0.25f, y - cell * 0.06f, x + l * 0.5f, y)
                quadraticBezierTo(x + l * 0.75f, y + cell * 0.06f, x + l, y)
            }
            drawPath(path, line.copy(alpha = 0.12f + 0.16f * k), style = Stroke(cell * 0.035f, cap = StrokeCap.Round))
        }
    }
}

/** One island with its number; c is the centre, r the visual radius in pixels (the same r the hit test is derived from). */
internal fun DrawScope.vectorIsland(
    sand: Path, grass: Path, c: Offset, r: Float, mark: IslandMark, selected: Boolean, hinted: Boolean,
    number: String, measurer: TextMeasurer, badge: String?,
) {
    drawCircle(Color(0x33FFFFFF), r * 1.17f, c, style = Stroke(r * 0.07f))
    val coast = when (mark) { IslandMark.COMPLETE -> DoneGreen; IslandMark.OVER -> OverRed; else -> Outline }
    val coastWidth = if (mark == IslandMark.COMPLETE || mark == IslandMark.OVER) 0.15f else 0.08f
    withTransform({ translate(c.x, c.y); scale(r, r, Offset.Zero) }) {
        withTransform({ translate(0.05f, 0.09f) }) { drawPath(sand, Color(0x33000000)) }
        drawPath(sand, Brush.radialGradient(listOf(SandHi, SandLo), Offset(-0.25f, -0.3f), 1.5f))
        drawPath(sand, coast, style = Stroke(coastWidth))
        withTransform({ translate(-0.02f, -0.03f); scale(0.7f, 0.7f, Offset.Zero) }) {
            drawPath(grass, Brush.radialGradient(listOf(GrassHi, GrassLo), Offset(-0.25f, -0.3f), 1.5f))
            drawPath(grass, GrassOutline, style = Stroke(0.07f))
        }
    }
    if (hinted) drawCircle(HintViolet, r * 1.27f, c, style = Stroke(r * 0.1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(r * 0.28f, r * 0.2f))))
    if (selected) {
        drawCircle(Color.White, r * 1.13f, c, style = Stroke(r * 0.2f))
        drawCircle(SelectGold, r * 1.13f, c, style = Stroke(r * 0.09f))
    }
    centredText(measurer, number, c.x, c.y + r * 0.03f, TextStyle(fontSize = (r * 1.0f).toSp(), fontWeight = FontWeight.Bold), Color.White, r * 1.5f)
    if (badge != null) {
        val bc = Offset(c.x + r * 0.78f, c.y + r * 1.02f)
        drawRoundRect(Color(0xCC14264F), Offset(bc.x - r * 0.42f, bc.y - r * 0.22f), Size(r * 0.84f, r * 0.44f), CornerRadius(r * 0.22f))
        centredText(measurer, badge, bc.x, bc.y, TextStyle(fontSize = (r * 0.36f).toSp(), fontWeight = FontWeight.Bold), if (mark == IslandMark.COMPLETE) Color(0xFF9BF0A8) else Color.White, r * 0.8f)
    }
}

/** Bridge between two island centres; [amount] animates 0..2: 0-1 grows a single plank bridge, 1-2 splits it into two thinner parallel ones. Ends stop at the island borders. */
internal fun DrawScope.vectorHashiBridge(a: Offset, b: Offset, rA: Float, rB: Float, amount: Float, width: Float, tint: Color = Wood) {
    if (amount <= 0.01f) return
    val len = hypot(b.x - a.x, b.y - a.y)
    val ux = (b.x - a.x) / len; val uy = (b.y - a.y) / len
    val s = Offset(a.x + ux * rA * 0.85f, a.y + uy * rA * 0.85f)
    val e = Offset(b.x - ux * rB * 0.85f, b.y - uy * rB * 0.85f)
    val nx = -uy; val ny = ux
    val grow = min(amount, 1f)
    val spread = (amount - 1f).coerceIn(0f, 1f)
    val w = width * (1f - 0.22f * spread)
    val off = width * 0.95f * spread
    val offsets = if (spread > 0f) listOf(-off, off) else listOf(0f)
    val tip = Offset(s.x + (e.x - s.x) * grow, s.y + (e.y - s.y) * grow)
    val planks = PathEffect.dashPathEffect(floatArrayOf(w * 0.5f, w * 0.32f))
    for (o in offsets) {
        val p0 = Offset(s.x + nx * o, s.y + ny * o); val p1 = Offset(tip.x + nx * o, tip.y + ny * o)
        drawLine(WoodDark, p0, p1, w * 1.22f, StrokeCap.Round)
        drawLine(tint, p0, p1, w, StrokeCap.Butt)
        drawLine(Color(0x55684418), p0, p1, w, StrokeCap.Butt, pathEffect = planks)
    }
}

@Composable
internal fun HashiBoard(session: NumMechSession, rev: Int, act: ((NumMechSession) -> Boolean) -> Unit) {
    val game = session.typed<Int, HashiGame>().game
    val def = game.def
    val topo = remember(def) { HashiTopology(def) }
    val sands = remember(def) { def.islands.indices.map { islandShape(it) } }
    val grasses = remember(def) { def.islands.indices.map { islandShape(it + 101, 0.78f, 0.22f) } }
    val ripples = remember(def) { makeRipples(def.w, def.h, def.seed) }
    val feedback = LocalUiFeedback.current
    val scope = rememberCoroutineScope()
    val dark = LogicMixTokens.colors.isDark
    val measurer = rememberTextMeasurer()
    val hint = LocalMechHint.current
    val shimmer = rememberInfiniteTransition(label = "water").animateFloat(0f, 1f, infiniteRepeatable(tween(16000, easing = LinearEasing)), label = "shimmer")

    val grow = remember(def) { List(topo.edges.size) { Animatable(game.values[it].toFloat()) } }
    var selected by remember(def) { mutableStateOf(-1) }
    var message by remember(def) { mutableStateOf<Int?>(null) }
    var flashEdge by remember { mutableStateOf(-1) }
    val flash = remember { Animatable(0f) }
    var lastMoves by remember { mutableStateOf(game.moves) }

    LaunchedEffect(game.values) {
        game.values.forEachIndexed { i, v -> if (grow[i].targetValue != v.toFloat()) launch { grow[i].animateTo(v.toFloat(), tween(220)) } }
        if (game.moves <= lastMoves) { selected = -1; message = null } // undo / reset / restore drop a pending selection
        lastMoves = game.moves
    }

    // The tap handler reads the live session on every tap, so it can never act on a stale composition.
    val tap = rememberUpdatedState<(Float, Float, Float) -> Unit> { px, py, cell ->
        val hit = HashiGeometry.hit(def, px, py, cell)
        if (hit < 0) { selected = -1; message = null; return@rememberUpdatedState }
        feedback.tap()
        val first = selected
        if (first < 0) { selected = hit; message = null; return@rememberUpdatedState }
        if (first == hit) { selected = -1; message = null; return@rememberUpdatedState }
        val live = session.typed<Int, HashiGame>().game
        selected = -1
        when (val link = HashiRules.link(live, first, hit)) {
            is HashiLink.Rejected -> {
                message = hashiRejectRes(link.reason)
                val e = topo.edges.indexOfFirst { (it.a == first && it.b == hit) || (it.a == hit && it.b == first) }
                if (e >= 0) { flashEdge = e; scope.launch { flash.snapTo(1f); flash.animateTo(0f, tween(500)) } }
                act { false }
            }
            is HashiLink.Edge -> { message = null; act { it.typed<Int, HashiGame>().act(link.index) } }
        }
    }
    val liveSelected = selected
    val msg = message
    val fl = flash.value; val fe = flashEdge
    val focus = hint?.focus.orEmpty()
    val done = def.islands.indices.count { game.degree(it) == def.islands[it].n }

    PlayField(game.moves) {
        val prompt = when {
            msg != null -> stringResource(msg)
            liveSelected >= 0 -> stringResource(R.string.nm_hw_pick_second)
            else -> stringResource(R.string.nm_hw_goal)
        }
        Text(
            prompt, style = LogicMixTokens.typography.bodyMedium,
            color = if (msg != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        Canvas(
            Modifier
                .widthIn(max = 520.dp).fillMaxWidth().aspectRatio(def.w.toFloat() / def.h)
                .pointerInput(def) { detectTapGestures { o -> tap.value(o.x, o.y, size.width.toFloat() / def.w) } },
        ) {
            val cell = size.width / def.w
            drawWater(dark, cell, ripples, shimmer.value)
            val r = cell * HashiGeometry.ISLAND_RADIUS
            fun centre(i: Int) = Offset(HashiGeometry.centreX(def, i, cell), HashiGeometry.centreY(def, i, cell))
            for ((i, ed) in topo.edges.withIndex()) {
                vectorHashiBridge(centre(ed.a), centre(ed.b), r, r, grow[i].value, cell * 0.12f)
                if (i == fe && fl > 0f) {
                    drawLine(Color(0xFFE5484D).copy(alpha = fl * 0.85f), centre(ed.a), centre(ed.b), cell * 0.1f, StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(cell * 0.15f, cell * 0.12f)))
                }
            }
            val badges = cell / density >= 44f
            for ((i, isl) in def.islands.withIndex()) {
                val d = game.degree(i)
                val mark = when { d == isl.n -> IslandMark.COMPLETE; d > isl.n -> IslandMark.OVER; d > 0 -> IslandMark.PARTIAL; else -> IslandMark.NORMAL }
                vectorIsland(sands[i], grasses[i], centre(i), r, mark, i == liveSelected, i in focus, isl.n.toString(), measurer, if (badges) "$d/${isl.n}" else null)
            }
        }
        val info = if (liveSelected >= 0) stringResource(R.string.nm_hw_island_info, game.degree(liveSelected), def.islands[liveSelected].n)
        else stringResource(R.string.nm_hw_islands_done, done, def.islands.size)
        Text(info, style = LogicMixTokens.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}
