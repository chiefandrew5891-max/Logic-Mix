package com.akynex.logicmix.feature.visual

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.domain.visual.silhouette.SilGame
import com.akynex.logicmix.domain.visual.silhouette.SilRules
import com.akynex.logicmix.feature.visual.SilArt.board
import com.akynex.logicmix.feature.visual.SilArt.piece
import com.akynex.logicmix.feature.visual.SilArt.silhouette
import kotlin.math.hypot
import kotlin.math.max

private const val MARGIN_UNITS = 8f
private const val TRAY_SCALE = 0.55f

/** A piece held by the finger: [center] is where its pivot is drawn on the screen (pixels). */
private class Hand(val piece: Int, val grab: Offset)

/**
 * Silhouette on top, tray of free pieces below, all in one gesture surface. Three layers keep the work per frame small:
 * the static silhouette and tray, the pieces (redrawn when the game changes) and the piece in hand (redrawn on every finger move).
 * Paths are cached per task; a drag only changes the transform.
 */
@Composable
internal fun SilhouetteBoard(game: SilGame, ink: Color, selected: Int?, onSelect: (Int?) -> Unit, onPlace: (Int, Double, Double) -> Unit, onPick: (Int) -> Unit, onRotate: (Int) -> Unit) {
    val puzzle = game.puzzle
    val art = remember(puzzle.id) { SilArtCache(puzzle) }
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val gameNow by rememberUpdatedState(game)
    val selNow by rememberUpdatedState(selected)
    val onSelectNow by rememberUpdatedState(onSelect)
    val onPlaceNow by rememberUpdatedState(onPlace)
    val onPickNow by rememberUpdatedState(onPick)
    val onRotateNow by rememberUpdatedState(onRotate)
    var hand by remember(puzzle.id) { mutableStateOf<Hand?>(null) }
    var handPos by remember(puzzle.id) { mutableStateOf(Offset.Zero) }
    var ghost by remember(puzzle.id) { mutableStateOf<Int?>(null) }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wPx = with(density) { maxWidth.toPx() }
        val pad = with(density) { 8.dp.toPx() }
        val lift = with(density) { 48.dp.toPx() }
        val minTouch = with(density) { 26.dp.toPx() }
        val m = MARGIN_UNITS
        val u = (wPx - 2 * pad) / (puzzle.width.toFloat() + 2 * m)
        val boardH = (puzzle.height.toFloat() + 2 * m) * u + pad
        val ox = pad + m * u
        val oy = pad + m * u
        val ut = u * TRAY_SCALE

        // Stable shelf packing by bounding circle: the cell does not depend on orientation or placement, so nothing jumps while playing.
        val tray = remember(puzzle.id, wPx, u) {
            val centers = ArrayList<Offset>(); val radii = ArrayList<Float>()
            var x = pad; var y = boardH + pad * 1.5f; var rowH = 0f
            for (i in art.radius.indices) {
                val r = max(art.radius[i] * ut, minTouch)
                val cell = 2 * r + pad
                if (x + cell > wPx - pad && x > pad) { x = pad; y += rowH + pad; rowH = 0f }
                centers += Offset(x + r, y + r); radii += r
                x += cell; rowH = max(rowH, 2 * r)
            }
            Triple(centers, radii, y + rowH + pad * 1.5f)
        }
        val totalH = tray.third
        val gameState = game.state

        Canvas(Modifier.fillMaxWidth().height(with(density) { totalH.toDp() })) {
            drawRoundRect(ink.copy(alpha = 0.06f), Offset(0f, boardH), Size(size.width, totalH - boardH), CornerRadius(18f))
            val hinted = game.shown
            val areaSlot = if (hinted?.key == "area") hinted.params.getOrNull(0) else null
            board(ox, oy, u) { silhouette(art, ink, 1f / u, if (game.solved) 1f else 0f, areaSlot) }
            ghost?.let { s ->
                board(ox, oy, u) {
                    val sp = puzzle.solution[s]
                    translate(sp.x.toFloat(), sp.y.toFloat()) { drawPath(art.local[s], SilArt.GOOD.copy(alpha = 0.35f)) }
                }
            }
        }
        Canvas(Modifier.fillMaxWidth().height(with(density) { totalH.toDp() })) {
            val held = hand?.piece
            val hinted = game.shown
            val hintPiece = if (hinted != null && hinted.key != "area") hinted.items.getOrNull(0) else null
            val order = gameState.pos.indices.filter { it != held && gameState.pos[it] != null }.sortedBy { if (it == selected) 1 else 0 }
            board(ox, oy, u) {
                for (i in order) {
                    val p = gameState.pos[i]!!
                    piece(art, i, p.x.toFloat(), p.y.toFloat(), gameState.orient[i], 1f / u, selected = i == selected, glow = i == hintPiece)
                }
            }
            for (i in gameState.pos.indices) {
                if (gameState.pos[i] != null || i == held) continue
                translate(tray.first[i].x, tray.first[i].y) {
                    scale(ut, ut, Offset.Zero) { piece(art, i, 0f, 0f, gameState.orient[i], 1f / ut, selected = i == selected, glow = i == hintPiece) }
                }
            }
        }
        Canvas(
            Modifier.fillMaxWidth().height(with(density) { totalH.toDp() }).pointerInput(puzzle.id, wPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val g0 = gameNow
                    val s0 = g0.state
                    val at = down.position
                    val wx = ((at.x - ox) / u).toDouble(); val wy = ((at.y - oy) / u).toDouble()
                    // board pieces first (topmost = selected, then highest index), then tray cells
                    val onBoard = s0.pos.indices.filter { s0.pos[it] != null }.sortedWith(compareByDescending<Int> { it == selNow }.thenByDescending { it })
                        .firstOrNull { i -> val p = s0.pos[i]!!; art.hit(i, p.x, p.y, s0.orient[i], wx, wy) }
                    val inTray = if (onBoard == null && at.y >= boardH) s0.pos.indices.firstOrNull { i -> s0.pos[i] == null && hypot(at.x - tray.first[i].x, at.y - tray.first[i].y) <= tray.second[i] } else null
                    val i = onBoard ?: inTray
                    if (i == null) { onSelectNow(null); return@awaitEachGesture }
                    val slop = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                    if (slop == null) {
                        if (selNow == i) onRotateNow(i) else onSelectNow(i)
                        return@awaitEachGesture
                    }
                    onSelectNow(i)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val fromBoard = onBoard != null
                    val p0 = s0.pos[i]
                    val grab = if (fromBoard && p0 != null) Offset(ox + p0.x.toFloat() * u, oy + p0.y.toFloat() * u) - at else Offset(0f, -lift)
                    hand = Hand(i, grab)
                    handPos = at + grab
                    var last = at
                    drag(slop.id) { change ->
                        change.consume()
                        last = change.position
                        handPos = last + grab
                        val s = gameNow.state
                        val gx = ((handPos.x - ox) / u * 1000).toInt(); val gy = ((handPos.y - oy) / u * 1000).toInt()
                        val slot = if (handPos.y < boardH) SilRules.snapSlot(puzzle, s, i, gx, gy) else null
                        if (slot != ghost) ghost = slot
                    }
                    val center = last + grab
                    hand = null; ghost = null
                    if (center.y < boardH - pad) onPlaceNow(i, ((center.x - ox) / u).toDouble(), ((center.y - oy) / u).toDouble())
                    else if (fromBoard) onPickNow(i)
                }
            },
        ) {
            val h = hand ?: return@Canvas
            val s = gameNow.state
            board(ox, oy, u) {
                piece(art, h.piece, (handPos.x - ox) / u, (handPos.y - oy) / u, s.orient[h.piece], 1f / u, selected = true, lift = 1f)
            }
        }
    }
}
