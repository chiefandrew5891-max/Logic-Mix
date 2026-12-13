package com.akynex.logicmix.feature.visual

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.domain.visual.mosaic.MPt
import com.akynex.logicmix.domain.visual.mosaic.MosaicGame
import com.akynex.logicmix.feature.visual.MosaicArt.came
import com.akynex.logicmix.feature.visual.MosaicArt.glass
import com.akynex.logicmix.feature.visual.MosaicArt.hole
import com.akynex.logicmix.feature.visual.MosaicArt.loose
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Where a loose piece sits in the tray: the centre of its (rotation-proof) cell and its touch radius, in pixels. */
internal class MosaicTraySlot(val id: Int, val center: Offset, val touch: Float)

internal class MosaicTrayLayout(val slots: List<MosaicTraySlot>, val height: Float)

/** Shelf packing by bounding circle: the cell does not change when a piece is rotated, so nothing jumps around in the tray. */
internal fun mosaicTrayLayout(cache: MosaicArtCache, ids: List<Int>, top: Float, width: Float, scale: Float, pad: Float, minTouch: Float): MosaicTrayLayout {
    val slots = ArrayList<MosaicTraySlot>()
    var x = pad; var y = top + pad; var rowH = 0f
    for (id in ids) {
        val r = max(cache.puzzle.piece(id).radius.toFloat() * scale, minTouch)
        val cell = 2 * r + pad
        if (x + cell > width - pad && x > pad) { x = pad; y += rowH + pad; rowH = 0f }
        slots += MosaicTraySlot(id, Offset(x + cell / 2, y + cell / 2), r)
        x += cell; rowH = max(rowH, cell)
    }
    return MosaicTrayLayout(slots, y + rowH + pad - top)
}

/** The static composition: placed pieces, holes (merged on D3+ when neighbouring holes touch), lead came, hints and the solve light sweep. */
internal fun DrawScope.drawMosaicBoard(cache: MosaicArtCache, game: MosaicGame, tex: androidx.compose.ui.graphics.ShaderBrush?, origin: Offset, u: Float, sweep: Float) {
    val p = game.puzzle
    val comp = p.composition
    val missing = p.missing.toHashSet()
    val holes = HashSet<Int>().also { s -> for (id in p.missing) if (id !in game.placed) s += id }
    val merge = p.difficulty >= 3
    val saturation = if (game.solved) (0.65f + 0.35f * min(1f, sweep * 2f)) else 1f
    val whole = androidx.compose.ui.geometry.Rect(0f, 0f, comp.width.toFloat(), comp.height.toFloat())
    translate(origin.x, origin.y) {
        scale(u, u, Offset.Zero) {
            for (piece in comp.pieces) {
                val b = cache.boardBounds[piece.id]
                if (piece.id in holes) hole(cache.board[piece.id], whole) else glass(cache.board[piece.id], cache.colors[piece.id], b, tex, saturation)
            }
            for (id in holes) {
                clipPath(cache.board[id]) {
                    for (r in comp.pieces[id].refs) {
                        val users = comp.edgePieces[r.edge].orEmpty()
                        if (merge && users.size == 2 && users.all { it in holes }) continue
                        drawPath(cache.edges[r.edge], Color.Black.copy(alpha = 0.5f), style = Stroke(MosaicArt.LEAD_W * 4.2f))
                    }
                }
            }
            val edgeGlow = if (sweep > 0f && sweep < 1f) sin(PI.toFloat() * sweep) else 0f
            for (e in comp.edges) {
                val users = comp.edgePieces[e.id].orEmpty()
                if (merge && users.size == 2 && users.all { it in holes }) continue
                came(cache.edges[e.id], glow = edgeGlow)
            }
            if (p.difficulty == 1) {
                for (id in holes) drawPath(cache.board[id], MosaicArt.GLOW.copy(alpha = 0.55f), style = Stroke(MosaicArt.LEAD_W * 0.8f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.2f, 2.2f))))
            }
            val target = game.hintTarget
            if (target != null && game.hintLevel >= 1 && target in holes) {
                drawPath(cache.board[target], MosaicArt.GLOW.copy(alpha = 0.28f))
                drawPath(cache.board[target], MosaicArt.GLOW, style = Stroke(MosaicArt.LEAD_W * 1.8f))
                if (game.hintLevel >= 3) {
                    val c = comp.pieces[target].centroid
                    translate(c.x.toFloat(), c.y.toFloat()) {
                        drawPath(cache.local[target], Color.White.copy(alpha = 0.85f), style = Stroke(MosaicArt.LEAD_W * 0.7f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.6f, 1.6f))))
                    }
                }
            }
            drawRect(MosaicArt.LEAD, Offset.Zero, Size(comp.width.toFloat(), comp.height.toFloat()), style = Stroke(MosaicArt.LEAD_W * 1.2f))
            if (sweep > 0f && sweep < 1f) {
                val w = comp.width.toFloat(); val h = comp.height.toFloat()
                val x0 = -w * 0.4f + (w * 1.8f) * sweep
                clipRect(0f, 0f, w, h) {
                    drawRect(
                        Brush.linearGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.5f), Color.Transparent),
                            start = Offset(x0 - h * 0.25f, 0f), end = Offset(x0 + h * 0.25f, h),
                        ),
                        Offset.Zero, Size(w, h),
                    )
                }
            }
        }
    }
}

/**
 * Mosaic play surface: the picture with holes on top and a tray of true-shape loose pieces underneath. Three layers keep drag cheap:
 * the static composition (redrawn only when the game changes), the tray, and the piece in hand (the only thing that follows the finger).
 */
@Composable
internal fun MosaicBoard(
    game: MosaicGame,
    texture: ImageBitmap?,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    onPlace: (Int, MPt) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val puzzle = game.puzzle
    val cache = remember(puzzle.id) { MosaicArtCache(puzzle) }
    val tex = remember(texture) { MosaicArt.textureBrush(texture) }
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val sweepState = animateFloatAsState(if (game.solved) 1f else 0f, tween(1500), label = "mosaicSweep")
    val currentGame by rememberUpdatedState(game)
    var dragId by remember(puzzle.id) { mutableStateOf<Int?>(null) }
    var dragPos by remember(puzzle.id) { mutableStateOf(Offset.Zero) }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wPx = with(density) { maxWidth.toPx() }
        val pad = with(density) { 8.dp.toPx() }
        val lift = with(density) { 44.dp.toPx() }
        val u = (wPx - 2 * pad) / puzzle.composition.width.toFloat()
        val origin = Offset(pad, pad)
        val boardH = puzzle.composition.height.toFloat() * u
        val tu = u * 0.8f
        val trayTop = origin.y + boardH + pad
        val tray = remember(puzzle.id, game.free, wPx) { mosaicTrayLayout(cache, game.free, trayTop, wPx, tu, pad, with(density) { 26.dp.toPx() }) }
        val totalH = trayTop + tray.height + pad
        val trayNow by rememberUpdatedState(tray)
        val placeNow by rememberUpdatedState(onPlace)
        val selectNow by rememberUpdatedState(onSelect)

        fun boardPoint(pos: Offset): MPt = MPt(((pos.x - origin.x) / u).toDouble(), ((pos.y - lift - origin.y) / u).toDouble())

        Box(
            Modifier
                .fillMaxWidth()
                .height(with(density) { totalH.toDp() })
                .pointerInput(puzzle.id, wPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (currentGame.solved) return@awaitEachGesture
                        val hit = trayNow.slots.lastOrNull { (it.center - down.position).getDistance() <= it.touch }?.id ?: return@awaitEachGesture
                        val slop = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        if (slop == null) { selectNow(hit); return@awaitEachGesture }
                        selectNow(hit)
                        dragId = hit
                        dragPos = slop.position
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        drag(slop.id) { change -> change.consume(); dragPos = change.position }
                        val dropped = boardPoint(dragPos)
                        dragId = null
                        if (placeNow(hit, dropped)) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawMosaicBoard(cache, game, tex, origin, u, sweepState.value)
            }
            Canvas(Modifier.fillMaxSize()) {
                if (game.free.isNotEmpty()) {
                    drawRoundRect(Color.Black.copy(alpha = 0.16f), Offset(pad / 2, trayTop), Size(size.width - pad, tray.height), androidx.compose.ui.geometry.CornerRadius(22f))
                }
                for (s in tray.slots) {
                    if (s.id == dragId) continue
                    translate(s.center.x, s.center.y) {
                        rotate(game.rotationOf(s.id).toFloat(), Offset.Zero) {
                            scale(tu, tu, Offset.Zero) {
                                loose(cache.local[s.id], cache.colors[s.id], cache.localBounds[s.id], tex, lift = 0f, glow = s.id == selected || (game.hintLevel >= 2 && game.hintTarget == s.id))
                            }
                        }
                    }
                }
            }
            Canvas(Modifier.fillMaxSize()) {
                val id = dragId ?: return@Canvas
                previewSlotOf(game, id, dragPos, ::boardPoint)?.let { slot ->
                    translate(origin.x, origin.y) { scale(u, u, Offset.Zero) { drawPath(cache.board[slot], Color(0xFF55D68A).copy(alpha = 0.45f)) } }
                }
                translate(dragPos.x, dragPos.y - lift) {
                    rotate(game.rotationOf(id).toFloat(), Offset.Zero) {
                        scale(u, u, Offset.Zero) { loose(cache.local[id], cache.colors[id], cache.localBounds[id], tex, lift = 1f, glow = false) }
                    }
                }
            }
        }
    }
}

/** On the easier levels (D1-D2) the hole under a correctly oriented piece lights up green before the drop; harder levels give no such help. */
private fun previewSlotOf(game: MosaicGame, dragId: Int?, dragPos: Offset, point: (Offset) -> MPt): Int? {
    if (dragId == null || game.puzzle.difficulty > 2) return null
    return game.slotFor(dragId, game.rotationOf(dragId), point(dragPos))
}
