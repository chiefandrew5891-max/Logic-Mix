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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.domain.visual.dissect.DissectGame
import com.akynex.logicmix.domain.visual.dissect.DissectRules
import com.akynex.logicmix.domain.visual.x.Pl
import com.akynex.logicmix.domain.visual.x.Pt
import com.akynex.logicmix.feature.visual.DissectArt.dashLine
import com.akynex.logicmix.feature.visual.DissectArt.marker
import com.akynex.logicmix.feature.visual.DissectArt.paper
import com.akynex.logicmix.feature.visual.DissectArt.silhouette
import kotlin.math.hypot
import kotlin.math.max

/** The cut the player has lined up: its end points and whether the rules accept it (green) or not (red). */
internal class DissectCutPreview(val a: Pt, val b: Pt, val ok: Boolean)

internal class DissectSlot(val piece: Int, val center: Offset, val touch: Float)
internal class DissectTray(val slots: List<DissectSlot>, val height: Float)

/** Shelf packing by bounding circle: the cell is the same whatever the orientation, so nothing jumps around in the tray when a piece is turned. */
internal fun dissectTray(art: DissectArtCache, free: List<Int>, top: Float, width: Float, u: Float, pad: Float, minTouch: Float): DissectTray {
    val slots = ArrayList<DissectSlot>()
    var x = pad; var y = top + pad; var rowH = 0f
    for (i in free) {
        val r = max(art.shape(i, 0).radius * u, minTouch)
        val cell = 2 * r + pad
        if (x + cell > width - pad && x > pad) { x = pad; y += rowH + pad; rowH = 0f }
        slots += DissectSlot(i, Offset(x + cell / 2, y + cell / 2), r)
        x += cell; rowH = max(rowH, cell)
    }
    return DissectTray(slots, y + rowH + pad - top)
}

private inline fun DrawScope.world(ox: Float, oy: Float, u: Float, block: DrawScope.() -> Unit) {
    translate(ox, oy) { scale(u, -u, Offset.Zero) { block() } }
}

/**
 * Dissection play surface. Cutting: the sheet(s) of paper with the cutting points. Rearranging: the target silhouette on top and a tray of
 * true-shape pieces below. Layers: static composition (redrawn when the game changes) and the piece in hand (the only thing following the finger).
 */
@Composable
internal fun DissectBoard(
    game: DissectGame,
    texture: ImageBitmap?,
    ink: Color,
    selA: Pt?,
    selB: Pt?,
    preview: DissectCutPreview?,
    selected: Int?,
    onCutPoints: (Pt?, Pt?) -> Unit,
    onSelect: (Int?) -> Unit,
    onPickUp: (Int) -> Unit,
    onDrop: (piece: Int, rot: Int, flip: Boolean, tx: Double, ty: Double, radius: Double) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val puzzle = game.puzzle
    val pieces = game.state.pieces
    val art = remember(puzzle.id, pieces) { DissectArtCache(puzzle, pieces) }
    val tex = remember(texture) { DissectArt.textureBrush(texture) }
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val join by animateFloatAsState(if (game.solved) 1f else 0f, tween(1100), label = "dissectJoin")
    val gameNow by rememberUpdatedState(game)
    val selANow by rememberUpdatedState(selA)
    val selBNow by rememberUpdatedState(selB)
    val artNow by rememberUpdatedState(art)
    var dragPiece by remember(puzzle.id) { mutableStateOf<Int?>(null) }
    var dragTurn by remember(puzzle.id) { mutableStateOf(0) }
    var dragPos by remember(puzzle.id) { mutableStateOf(Offset.Zero) }
    var snapPl by remember(puzzle.id) { mutableStateOf<Pl?>(null) }
    var dragFrom by remember(puzzle.id) { mutableStateOf<Pt?>(null) }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wPx = with(density) { maxWidth.toPx() }
        val pad = with(density) { 10.dp.toPx() }
        val lift = with(density) { 48.dp.toPx() }
        val touch = with(density) { 30.dp.toPx() }
        val assembling = game.assembling
        val vb = if (assembling) art.tb else art.sb
        val maxR = pieces.indices.maxOf { art.shape(it, 0).radius }
        var u = DissectArt.fitScale(vb.width, vb.height, wPx - 2 * pad, wPx * 0.9f - 2 * pad)
        if (assembling) u = minOf(u, (wPx - 2 * pad) / (2 * maxR))
        val k = 1f / u
        val ox = pad + ((wPx - 2 * pad) - vb.width * u) / 2 - vb.left * u
        val oy = pad + vb.bottom * u
        val boardH = vb.height * u + 2 * pad
        val tray = remember(art, game.free, wPx, u, assembling) { if (assembling) dissectTray(art, game.free, boardH, wPx, u, pad, with(density) { 28.dp.toPx() }) else DissectTray(emptyList(), 0f) }
        val trayNow by rememberUpdatedState(tray)
        val totalH = boardH + tray.height + pad
        val snapRadius = (if (puzzle.difficulty <= 3) 36.dp else 24.dp).let { with(density) { it.toPx() } } / u

        fun toWorld(p: Offset) = Offset((p.x - ox) / u, (oy - p.y) / u)

        Box(
            Modifier
                .fillMaxWidth()
                .height(with(density) { totalH.toDp() })
                .pointerInput(puzzle.id, wPx, assembling, u) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val g = gameNow
                        if (g.solved) return@awaitEachGesture
                        val a = artNow
                        if (!g.assembling) {
                            val w = toWorld(down.position)
                            val hit = a.nearestDot(w.x, w.y, touch / u)
                            val slop = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                            if (slop == null) {
                                val first = selANow
                                when {
                                    hit == null -> onCutPoints(null, null)
                                    first == null || selBNow != null -> onCutPoints(hit.pt, null)
                                    hit.pt == first -> onCutPoints(null, null)
                                    else -> onCutPoints(first, hit.pt)
                                }
                                return@awaitEachGesture
                            }
                            val start = hit ?: return@awaitEachGesture
                            dragFrom = start.pt
                            dragPos = slop.position
                            onCutPoints(start.pt, null)
                            drag(slop.id) { change -> change.consume(); dragPos = change.position }
                            val e = toWorld(dragPos)
                            val end = a.nearestDot(e.x, e.y, touch * 1.3f / u)
                            dragFrom = null
                            onCutPoints(start.pt, end?.pt?.takeIf { it != start.pt })
                            return@awaitEachGesture
                        }
                        val w = toWorld(down.position)
                        val st = g.state
                        val onBoard = st.placed.entries.toList().asReversed().firstOrNull { (i, pl) ->
                            val s = a.shape(i, pl.rot + if (pl.flip) 8 else 0)
                            val c = a.centroidAt(i, pl)
                            s.contains(w.x - c.x, w.y - c.y)
                        }?.key
                        val inTray = if (onBoard == null) trayNow.slots.lastOrNull { hypot(it.center.x - down.position.x, it.center.y - down.position.y) <= it.touch }?.piece else null
                        val piece = onBoard ?: inTray ?: return@awaitEachGesture
                        val turn = st.turn[piece] ?: 0
                        val slop = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        if (slop == null) {
                            if (onBoard != null) { onPickUp(piece); onSelect(piece) } else onSelect(piece)
                            return@awaitEachGesture
                        }
                        if (onBoard != null) onPickUp(piece)
                        onSelect(piece)
                        dragPiece = piece; dragTurn = turn; dragPos = slop.position; snapPl = null
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        var last = 0L
                        drag(slop.id) { change ->
                            change.consume(); dragPos = change.position
                            val now = System.nanoTime()
                            if (puzzle.difficulty <= 3 && now - last > 90_000_000L) {
                                last = now
                                val c = toWorld(Offset(dragPos.x, dragPos.y - lift))
                                val sh = a.shape(piece, turn)
                                snapPl = DissectRules.snap(puzzle, gameNow.state, piece, turn % 8, turn >= 8, (c.x - sh.cx).toDouble(), (c.y - sh.cy).toDouble(), snapRadius.toDouble())
                            }
                        }
                        val c = toWorld(Offset(dragPos.x, dragPos.y - lift))
                        val sh = a.shape(piece, turn)
                        dragPiece = null; snapPl = null
                        if (onDrop(piece, turn % 8, turn >= 8, (c.x - sh.cx).toDouble(), (c.y - sh.cy).toDouble(), snapRadius.toDouble())) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                if (!assembling) drawCutting(art, game, tex, ox, oy, u, k, selA, selB, preview, dragFrom, dragPos, ink)
                else drawAssembly(art, game, tex, ink, ox, oy, u, k, tray, wPx, boardH, pad, selected, dragPiece, join)
            }
            Canvas(Modifier.fillMaxSize()) {
                val id = dragPiece ?: return@Canvas
                snapPl?.let { pl ->
                    val s = art.shape(id, pl.rot + if (pl.flip) 8 else 0)
                    val c = art.centroidAt(id, pl)
                    world(ox, oy, u) { translate(c.x, c.y) { drawPath(s.path, DissectArt.GOOD.copy(alpha = 0.45f)) } }
                }
                val s = art.shape(id, dragTurn)
                translate(dragPos.x, dragPos.y - lift) {
                    scale(u, -u, Offset.Zero) { paper(s.path, s.b, DissectArt.color(id), tex, k, lift = 1f, glow = true) }
                }
            }
        }
    }
}

private fun DrawScope.drawCutting(
    art: DissectArtCache, game: DissectGame, tex: androidx.compose.ui.graphics.ShaderBrush?, ox: Float, oy: Float, u: Float, k: Float,
    selA: Pt?, selB: Pt?, preview: DissectCutPreview?, dragFrom: Pt?, dragPos: Offset, ink: Color,
) {
    val p = game.puzzle
    val hint = game.shown
    world(ox, oy, u) {
        val several = game.state.pieces.size > 1
        for (i in art.world.indices) {
            val b = art.sb
            paper(art.world[i], b, if (several) DissectArt.color(i) else DissectArt.color(0), tex, k, edge = 1f, glow = hint?.key == "dsc.hint.area" && hint.items.firstOrNull() == i)
        }
        if (p.showDots) for (d in art.dots) drawCircle(Color.White.copy(alpha = 0.9f), 3.2f * k, Offset(d.x, d.y)).also { drawCircle(Color.Black.copy(alpha = 0.3f), 3.2f * k, Offset(d.x, d.y), style = Stroke(0.9f * k)) }
        if (hint != null && hint.items.size >= 2 && (hint.key == "dsc.hint.point" || hint.key == "dsc.hint.direction")) {
            val on = art.dots.filter { it.piece == hint.items[0] }
            on.getOrNull(hint.items[1])?.let { marker(Offset(it.x, it.y), k, DissectArt.GOLD, r = 6f, ring = true) }
            if (hint.key == "dsc.hint.direction" && hint.items.size >= 3) {
                val a = on.getOrNull(hint.items[1]); val b = on.getOrNull(hint.items[2])
                if (a != null && b != null) {
                    marker(Offset(b.x, b.y), k, DissectArt.GOLD, r = 6f, ring = true)
                    dashLine(Offset(a.x, a.y), Offset(b.x, b.y), DissectArt.GOLD, k, 2.4f)
                }
            }
        }
        val a = selA?.let { Offset(it.x.toDouble().toFloat(), it.y.toDouble().toFloat()) }
        val b = selB?.let { Offset(it.x.toDouble().toFloat(), it.y.toDouble().toFloat()) }
        if (a != null && b != null && preview != null) {
            val c = if (preview.ok) DissectArt.GOOD else DissectArt.BAD
            drawLine(c.copy(alpha = 0.28f), a, b, strokeWidth = 12f * k)
            dashLine(a, b, Color.White, k, 2.6f)
            marker(a, k, c, ring = true); marker(b, k, c, ring = true)
        } else if (a != null) {
            marker(a, k, DissectArt.GOLD, ring = true)
            if (dragFrom != null) {
                val to = Offset((dragPos.x - ox) / u, (oy - dragPos.y) / u)
                dashLine(a, to, Color.White.copy(alpha = 0.9f), k, 2.4f)
            }
        }
    }
}

private fun DrawScope.drawAssembly(
    art: DissectArtCache, game: DissectGame, tex: androidx.compose.ui.graphics.ShaderBrush?, ink: Color, ox: Float, oy: Float, u: Float, k: Float,
    tray: DissectTray, wPx: Float, boardH: Float, pad: Float, selected: Int?, dragId: Int?, join: Float,
) {
    val p = game.puzzle
    val hint = game.shown
    val st = game.state
    world(ox, oy, u) {
        silhouette(art, ink, k, seams = p.showSeams, glow = join)
        if (hint != null && hint.key == "dsa.hint.area" && hint.items.size >= 3) {
            val w = art.tb.width / 4f; val h = art.tb.height / 4f
            drawRect(DissectArt.GOLD.copy(alpha = 0.25f), Offset(art.tb.left + hint.items[1] * w, art.tb.top + hint.items[2] * h), Size(w, h))
            drawRect(DissectArt.GOLD.copy(alpha = 0.8f), Offset(art.tb.left + hint.items[1] * w, art.tb.top + hint.items[2] * h), Size(w, h), style = Stroke(1.6f * k))
        }
        val cx = (art.tb.left + art.tb.right) / 2; val cy = (art.tb.top + art.tb.bottom) / 2
        for ((i, pl) in st.placed) {
            if (i == dragId) continue
            val s = art.shape(i, pl.rot + if (pl.flip) 8 else 0)
            val c = art.centroidAt(i, pl)
            val spread = (1f - join) * 0.0f + if (game.solved) (1f - join) * 0.10f else 0f
            val rethink = hint?.key == "dsa.hint.rethink" && hint.items.firstOrNull() == i
            translate(c.x + (c.x - cx) * spread, c.y + (c.y - cy) * spread) {
                paper(s.path, s.b, DissectArt.color(i), tex, k, edge = 1f - 0.85f * join, glow = rethink)
            }
        }
    }
    if (st.placed.size < st.pieces.size) {
        drawRoundRect(Color.Black.copy(alpha = 0.14f), Offset(pad / 2, boardH), Size(size.width - pad, tray.height), CornerRadius(26f))
    }
    for (s in tray.slots) {
        if (s.piece == dragId) continue
        val sh = art.shape(s.piece, st.turn[s.piece] ?: 0)
        val lit = s.piece == selected || (hint != null && (hint.key == "dsa.hint.piece" || hint.key == "dsa.hint.turn") && hint.items.firstOrNull() == s.piece)
        world(s.center.x, s.center.y, u) { paper(sh.path, sh.b, DissectArt.color(s.piece), tex, k, glow = lit) }
    }
}
