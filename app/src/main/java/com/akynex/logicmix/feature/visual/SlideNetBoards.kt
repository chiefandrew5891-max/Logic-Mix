package com.akynex.logicmix.feature.visual

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.visual.place.Cell
import com.akynex.logicmix.domain.visual.place.NetGame
import com.akynex.logicmix.domain.visual.place.SlideGame
import com.akynex.logicmix.domain.visual.place.SlideKind
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min

@Composable
internal fun SlideBoard(game: SlideGame, palette: FamilyPalette, onMove: (Int, Int, Int) -> Boolean, modifier: Modifier = Modifier) {
    val p = game.puzzle
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val colors = LogicMixTokens.colors
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface
    val current by rememberUpdatedState(game)
    val move by rememberUpdatedState(onMove)
    var blocked by remember(p.id) { mutableStateOf<Int?>(null) }
    LaunchedEffect(blocked) { if (blocked != null) { kotlinx.coroutines.delay(380); blocked = null } }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wPx = with(density) { maxWidth.toPx() }
        val pad = with(density) { 14.dp.toPx() }
        val s = min((wPx - pad * 2 - (if (p.kind == SlideKind.RUSH_HOUR) pad else 0f)) / p.w, wPx * 0.95f / p.h)
        val boardW = s * p.w + pad * 2
        val left = (wPx - boardW) / 2f
        val totalH = s * p.h + pad * 2
        Canvas(
            Modifier.fillMaxWidth().height(with(density) { totalH.toDp() }).pointerInput(p.id, wPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val g = current
                    if (g.solved) return@awaitEachGesture
                    val cx = floor((down.position.x - left - pad) / s).toInt()
                    val cy = floor((down.position.y - pad) / s).toInt()
                    val id = p.blocks.indices.firstOrNull { i ->
                        val b = p.blocks[i]; val o = g.pos[i]
                        cx in o.x until o.x + b.w && cy in o.y until o.y + b.h
                    } ?: return@awaitEachGesture
                    val slop = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
                    var accX = slop.position.x - down.position.x
                    var accY = slop.position.y - down.position.y
                    var last = slop.position
                    fun step() {
                        while (true) {
                            val horizontal = abs(accX) >= abs(accY)
                            val dx = if (horizontal && abs(accX) >= s * 0.55f) (if (accX > 0) 1 else -1) else 0
                            val dy = if (!horizontal && abs(accY) >= s * 0.55f) (if (accY > 0) 1 else -1) else 0
                            if (dx == 0 && dy == 0) return
                            if (move(id, dx, dy)) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); accX -= dx * s; accY -= dy * s } else { accX = 0f; accY = 0f; return }
                        }
                    }
                    step()
                    drag(slop.id) { change ->
                        change.consume()
                        accX += change.position.x - last.x; accY += change.position.y - last.y; last = change.position
                        step()
                    }
                }
            },
        ) {
            val corner = CornerRadius(18f)
            drawRoundRect(Brush.verticalGradient(listOf(palette.surfaceTop(surface), palette.surfaceBottom(surface))), Offset(left, 0f), Size(boardW, totalH), corner)
            drawRoundRect(colors.cardBorder, Offset(left, 0f), Size(boardW, totalH), corner, style = Stroke(1.5f))
            val fieldTl = Offset(left + pad, pad)
            if (p.kind == SlideKind.RUSH_HOUR) {
                drawParkingLot(fieldTl, Size(s * p.w, s * p.h), p.w, p.h, p.goal.y, s)
                for ((i, b) in p.blocks.withIndex()) {
                    val o = game.pos[i]
                    val body = if (i == 0) Color(0xFFE0343F) else palette.piece(i)
                    drawCar(Offset(left + pad + o.x * s + 4f, pad + o.y * s + 4f), Size(b.w * s - 8f, b.h * s - 8f), body, i == 0, maxOf(b.w, b.h))
                    if (blocked == i) drawRoundRect(Color(0xFFFF4D6A).copy(alpha = 0.55f), Offset(left + pad + o.x * s + 3f, pad + o.y * s + 3f), Size(b.w * s - 6f, b.h * s - 6f), CornerRadius(s * 0.3f), style = Stroke(5f))
                }
            } else {
                for (y in 0 until p.h) for (x in 0 until p.w) {
                    drawRoundRect(onSurface.copy(alpha = 0.07f), Offset(left + pad + x * s + 2f, pad + y * s + 2f), Size(s - 4f, s - 4f), CornerRadius(s * 0.12f))
                }
                val tl = Offset(left + pad + p.goal.x * s, pad + p.goal.y * s)
                drawRoundRect(colors.gold, tl + Offset(3f, 3f), Size(s * p.blocks[0].w - 6f, s * p.blocks[0].h - 6f), CornerRadius(s * 0.16f), style = Stroke(3f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 10f))))
                for ((i, b) in p.blocks.withIndex()) {
                    val o = game.pos[i]
                    val base = if (i == 0) palette.accent else palette.piece(i)
                    val btl = Offset(left + pad + o.x * s + 3f, pad + o.y * s + 3f)
                    val size = Size(b.w * s - 6f, b.h * s - 6f)
                    val r = CornerRadius(s * 0.2f)
                    drawRoundRect(Color.Black.copy(alpha = 0.25f), btl + Offset(0f, s * 0.05f), size, r)
                    drawRoundRect(Brush.verticalGradient(listOf(lerp(base, Color.White, 0.35f), base, lerp(base, Color.Black, 0.3f)), btl.y, btl.y + size.height), btl, size, r)
                    drawRoundRect(Color.White.copy(alpha = 0.22f), btl + Offset(size.width * 0.08f, size.height * 0.06f), Size(size.width * 0.84f, size.height * 0.3f), CornerRadius(s * 0.14f))
                    drawRoundRect(lerp(base, Color.Black, 0.4f), btl, size, r, style = Stroke(2f))
                    if (i == 0) drawCircle(Color.White.copy(alpha = 0.85f), min(size.width, size.height) * 0.14f, btl + Offset(size.width / 2, size.height / 2))
                    if (blocked == i) { drawRoundRect(Color(0xFFFF4D6A).copy(alpha = 0.35f), btl, size, r); drawRoundRect(Color(0xFFFF4D6A), btl, size, r, style = Stroke(4f)) }
                }
            }
            if (game.solved) drawRoundRect(colors.success, Offset(left, 0f), Size(boardW, totalH), corner, style = Stroke(4f))
        }
    }
}

@Composable
internal fun NetBoard(game: NetGame, palette: FamilyPalette, onTap: (Cell) -> Unit, modifier: Modifier = Modifier) {
    val p = game.puzzle
    val density = LocalDensity.current
    val colors = LogicMixTokens.colors
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface
    var wrong by remember(p.id) { mutableStateOf<Cell?>(null) }
    LaunchedEffect(wrong) { if (wrong != null) { kotlinx.coroutines.delay(450); wrong = null } }
    val tap by rememberUpdatedState(onTap)
    val solved = game.solved
    val fold = remember(p.id) { Animatable(0f) }
    LaunchedEffect(solved) { if (solved) fold.animateTo(1f, tween(1100)) else fold.snapTo(0f) }
    val plan = remember(p, game.chosen) { game.chosen?.let { foldPlan(p.given + it) } }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wPx = with(density) { maxWidth.toPx() }
        val s = min(wPx / p.w, with(density) { 64.dp.toPx() })
        val boardW = s * p.w
        val left = (wPx - boardW) / 2f
        val totalH = s * p.h
        val cubeAreaH = 0f
        Canvas(
            Modifier.fillMaxWidth().height(with(density) { (totalH + cubeAreaH).toDp() }).pointerInput(p.id, wPx) {
                detectTapGestures { pos ->
                    val c = Cell(floor((pos.x - left) / s).toInt(), floor(pos.y / s).toInt())
                    if (c.x in 0 until p.w && c.y in 0 until p.h && c !in p.given) {
                        wrong = c
                        tap(c)
                    }
                }
            },
        ) {
            drawRoundRect(Brush.verticalGradient(listOf(palette.surfaceTop(surface), palette.surfaceBottom(surface))), Offset(left, 0f), Size(boardW, totalH + cubeAreaH), CornerRadius(18f))
            drawRoundRect(colors.cardBorder, Offset(left, 0f), Size(boardW, totalH + cubeAreaH), CornerRadius(18f), style = Stroke(1.5f))
            if (plan != null && solved) {
                val edge = min(boardW / 1.9f, totalH / 2.1f)
                drawFoldedNet(plan, fold.value, Offset(left, 0f), s, Offset(left + boardW / 2, totalH / 2), edge, palette)
            } else {
                val faceCells = ArrayList<Cell>()
                for (y in 0 until p.h) for (x in 0 until p.w) { val c = Cell(x, y); if (c in p.given || game.chosen == c) faceCells += c }
                val face = faceCells.toHashSet()
                var n = 0
                for (y in 0 until p.h) for (x in 0 until p.w) {
                    val c = Cell(x, y)
                    val tl = Offset(left + x * s, y * s)
                    if (c in face) {
                        val chosen = game.chosen == c
                        val base = if (chosen) colors.success else palette.piece(n)
                        drawRect(Brush.linearGradient(listOf(Color(0xFFFFFFFF), lerp(Color(0xFFF3EEDD), base, 0.22f)), tl, tl + Offset(s, s)), tl - Offset(0.5f, 0.5f), Size(s + 1f, s + 1f))
                        drawFaceSymbol(faceSymbolOf(n), tl + Offset(s / 2, s / 2), s * 0.26f, base)
                        n++
                    } else {
                        val sz = Size(s - 6f, s - 6f)
                        val r = CornerRadius(s * 0.14f)
                        val t = tl + Offset(3f, 3f)
                        if (wrong == c) drawRoundRect(Color(0xFFFF6B7D).copy(alpha = 0.55f), t, sz, r)
                        else drawRoundRect(onSurface.copy(alpha = 0.18f), t, sz, r, style = Stroke(1.5f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 8f))))
                    }
                }
                // hinge lines between joined faces and one contour around the whole net
                val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(s * 0.12f, s * 0.08f))
                for (c in faceCells) {
                    val tl = Offset(left + c.x * s, c.y * s)
                    if (Cell(c.x + 1, c.y) in face) drawLine(Color(0xFF8A7B55), tl + Offset(s, 0f), tl + Offset(s, s), 2f, pathEffect = dash)
                    if (Cell(c.x, c.y + 1) in face) drawLine(Color(0xFF8A7B55), tl + Offset(0f, s), tl + Offset(s, s), 2f, pathEffect = dash)
                    if (Cell(c.x, c.y - 1) !in face) drawLine(Color(0xFF3A3322), tl, tl + Offset(s, 0f), 4f, androidx.compose.ui.graphics.StrokeCap.Round)
                    if (Cell(c.x, c.y + 1) !in face) drawLine(Color(0xFF3A3322), tl + Offset(0f, s), tl + Offset(s, s), 4f, androidx.compose.ui.graphics.StrokeCap.Round)
                    if (Cell(c.x - 1, c.y) !in face) drawLine(Color(0xFF3A3322), tl, tl + Offset(0f, s), 4f, androidx.compose.ui.graphics.StrokeCap.Round)
                    if (Cell(c.x + 1, c.y) !in face) drawLine(Color(0xFF3A3322), tl + Offset(s, 0f), tl + Offset(s, s), 4f, androidx.compose.ui.graphics.StrokeCap.Round)
                }
            }
            if (solved) drawRoundRect(colors.success, Offset(left, 0f), Size(boardW, totalH + cubeAreaH), CornerRadius(18f), style = Stroke(4f))
        }
    }
}
