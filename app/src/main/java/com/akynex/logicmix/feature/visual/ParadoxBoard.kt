package com.akynex.logicmix.feature.visual

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akynex.logicmix.domain.visual.paradox.Oriented
import com.akynex.logicmix.domain.visual.paradox.ParadoxGame
import com.akynex.logicmix.domain.visual.place.Placement
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

private class ParTrayItem(val id: Int, val topLeft: Offset, val shape: Oriented)

/**
 * Area Paradox play surface: the sample sheet (variant A) on top, the sheet to fill (variant B) below it and a tray of loose pieces.
 * Drag a piece to move it: it snaps to the sheet grid (green ghost where it fits, red where it does not), tap to select it for rotate / flip.
 */
@Composable
internal fun ParadoxBoard(
    game: ParadoxGame,
    orient: MutableMap<Int, Pair<Int, Boolean>>,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    onPlace: (Int, Placement) -> Boolean,
    onLift: (Int) -> Unit,
    sampleLabel: String,
    boardLabel: String,
    modifier: Modifier = Modifier,
) {
    val puzzle = game.puzzle
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer()
    val solvedGlow by animateFloatAsState(if (game.solved) 1f else 0f, tween(600), label = "paradoxGlow")
    val currentGame by rememberUpdatedState(game)
    val labelColor = MaterialTheme.colorScheme.onBackground
    val trayColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    var dragId by remember(puzzle.id) { mutableStateOf<Int?>(null) }
    var dragPos by remember(puzzle.id) { mutableStateOf(Offset.Zero) }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wPx = with(density) { maxWidth.toPx() }
        val pad = with(density) { 8.dp.toPx() }
        val lift = with(density) { 36.dp.toPx() }
        val labelH = with(density) { 24.dp.toPx() }
        val region = puzzle.board
        val u = min(
            min((wPx - 2 * pad) / (region.maxX - region.minX + 2), with(density) { 40.dp.toPx() }),
            with(density) { 320.dp.toPx() } / (region.maxY - region.minY + 2 + SHEET_BAND), // keeps tall sheets and the tray on one screen
        )

        val ref = puzzle.referenceOutline
        val rMinX = ref.minOf { it.x }; val rMinY = ref.minOf { it.y }
        val rw = ref.maxOf { it.x } - rMinX; val rh = ref.maxOf { it.y } - rMinY
        val ur = min(u * 0.5f, (wPx - 2 * pad) / (rw + 2))
        val refSize = Size((rw + 2) * ur, (rh + 2 + SHEET_BAND) * ur)
        val refTop = pad + labelH
        val refTL = Offset((wPx - refSize.width) / 2, refTop)
        val refOrigin = refTL + Offset((1 - rMinX) * ur, (SHEET_BAND + 1 - rMinY) * ur)

        val boardSize = Size((region.maxX - region.minX + 2) * u, (region.maxY - region.minY + 2 + SHEET_BAND) * u)
        val boardTop = refTL.y + refSize.height + pad + labelH
        val boardTL = Offset((wPx - boardSize.width) / 2, boardTop)
        val origin = boardTL + Offset((1 - region.minX) * u, (SHEET_BAND + 1 - region.minY) * u)
        val boardBottom = boardTL.y + boardSize.height

        val tu = u * 0.6f
        fun orientation(id: Int): Pair<Int, Boolean> = orient[id] ?: game.placed[id]?.let { it.rot to it.flip } ?: (0 to false)
        fun shapeOf(id: Int): Oriented { val (r, f) = orientation(id); return puzzle.shape(id).oriented(r, f) }

        val tray = ArrayList<ParTrayItem>()
        var cx = pad; var cy = boardBottom + pad * 2; var rowH = 0f
        for (s in puzzle.shapes) {
            if (s.id in game.placed || s.id == dragId) continue
            val o = shapeOf(s.id)
            val w = o.width * tu; val h = o.height * tu
            if (cx + w > wPx - pad && cx > pad) { cx = pad; cy += rowH + pad * 1.5f; rowH = 0f }
            tray += ParTrayItem(s.id, Offset(cx, cy), o)
            cx += w + pad * 1.5f; rowH = max(rowH, h)
        }
        val trayTop = boardBottom + pad
        val totalH = max(cy + rowH + pad * 1.5f, trayTop + pad * 4)

        // Best grid anchor for a dragged piece: the nearest legal one, otherwise the nearest one (shown red).
        fun snap(id: Int, pos: Offset): Pair<Placement, Boolean>? {
            val (rot, flip) = orientation(id)
            val o = puzzle.shape(id).oriented(rot, flip)
            val fx = (pos.x - o.width * u / 2f - origin.x) / u
            val fy = (pos.y - lift - o.height * u / 2f - origin.y) / u
            if (fx < region.minX - o.width - 1 || fx > region.maxX + 1 || fy < region.minY - o.height - 1 || fy > region.maxY + 1) return null
            var best: Placement? = null; var bestOk = false; var bestD = Float.MAX_VALUE
            for (tx in floor(fx).toInt()..ceil(fx).toInt()) for (ty in floor(fy).toInt()..ceil(fy).toInt()) {
                val p = Placement(rot, flip, tx, ty)
                val ok = currentGame.canPlace(id, p)
                val d = (tx - fx) * (tx - fx) + (ty - fy) * (ty - fy)
                if ((ok && !bestOk) || (ok == bestOk && d < bestD)) { best = p; bestOk = ok; bestD = d }
            }
            return best?.let { it to bestOk }
        }

        val trayNow by rememberUpdatedState(tray as List<ParTrayItem>)
        val snapNow by rememberUpdatedState({ id: Int, pos: Offset -> snap(id, pos) })
        val placeNow by rememberUpdatedState(onPlace)
        val liftNow by rememberUpdatedState(onLift)
        val selectNow by rememberUpdatedState(onSelect)

        Canvas(
            Modifier
                .fillMaxWidth()
                .height(with(density) { totalH.toDp() })
                .pointerInput(puzzle.id, wPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val g = currentGame
                        if (g.solved) return@awaitEachGesture
                        val boardHit = g.placed.entries.reversed().firstOrNull { (id, p) -> pickHit(g.puzzle.shape(id).at(p).outline, u, origin, down.position) }?.key
                        val trayHit = trayNow.firstOrNull {
                            down.position.x in it.topLeft.x - 8..it.topLeft.x + it.shape.width * tu + 8 && down.position.y in it.topLeft.y - 8..it.topLeft.y + it.shape.height * tu + 8
                        }?.id
                        val hit = boardHit ?: trayHit ?: return@awaitEachGesture
                        val slop = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        if (slop == null) { selectNow(hit); return@awaitEachGesture }
                        selectNow(hit)
                        if (boardHit != null) {
                            g.placed[hit]?.let { orient[hit] = it.rot to it.flip }
                            liftNow(hit)
                        }
                        dragId = hit
                        dragPos = slop.position
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        drag(slop.id) { change -> change.consume(); dragPos = change.position }
                        val result = snapNow(hit, dragPos)
                        dragId = null
                        if (result != null && placeNow(hit, result.first)) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                },
        ) {
            val labelStyle = TextStyle(color = labelColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            drawText(measurer, sampleLabel, Offset(refTL.x + 4f, refTop - labelH + 2f), labelStyle)
            drawParadoxSheet(refTL, refSize, ur, refOrigin)
            drawParadoxTarget(ref.toPath(ur, refOrigin), ur)
            for ((id, p) in puzzle.reference) drawParadoxPiece(puzzle.shape(id).at(p).outline.toPath(ur, refOrigin), paradoxColor(puzzle.shape(id).color), ur)

            drawText(measurer, boardLabel, Offset(boardTL.x + 4f, boardTop - labelH + 2f), labelStyle)
            drawParadoxSheet(boardTL, boardSize, u, origin)
            drawParadoxTarget(region.outline.toPath(u, origin), u, solvedGlow)
            for ((id, p) in game.placed) {
                drawParadoxPiece(puzzle.shape(id).at(p).outline.toPath(u, origin), paradoxColor(puzzle.shape(id).color), u, selected = id == selected && !game.solved)
            }
            if (solvedGlow > 0f) drawRoundRect(Color(0xFF55B26A).copy(alpha = 0.9f * solvedGlow), boardTL, boardSize, CornerRadius(u * 0.55f), style = Stroke(4f))

            if (tray.isNotEmpty() || dragId != null) drawRoundRect(trayColor, Offset(pad / 2, trayTop), Size(size.width - pad, size.height - trayTop - pad / 2), CornerRadius(18f))
            for (item in tray) {
                val w = item.shape.width * tu; val h = item.shape.height * tu
                if (item.id == selected) drawRoundRect(Color(0xFFFFC21F), item.topLeft - Offset(6f, 6f), Size(w + 12f, h + 12f), CornerRadius(12f), style = Stroke(2.5f))
                // oriented outlines are anchored at (0, 0), so the tray scale applies directly
                drawParadoxPiece(item.shape.outline.toPath(tu, item.topLeft), paradoxColor(puzzle.shape(item.id).color), tu)
            }
            dragId?.let { id ->
                snap(id, dragPos)?.let { (p, ok) ->
                    drawParadoxPiece(puzzle.shape(id).at(p).outline.toPath(u, origin), if (ok) Color(0xFF55B26A) else Color(0xFFEE5B5B), u, alpha = 0.55f)
                }
                val o = shapeOf(id)
                val tl = dragPos - Offset(o.width * u / 2f, o.height * u / 2f + lift)
                drawParadoxPiece(o.outline.toPath(u, tl), paradoxColor(puzzle.shape(id).color), u, raised = true)
            }
        }
    }
}
