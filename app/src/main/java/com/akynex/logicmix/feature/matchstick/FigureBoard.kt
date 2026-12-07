package com.akynex.logicmix.feature.matchstick

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.GameTool
import com.akynex.logicmix.core.designsystem.GameToolRow
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.matchstick.FigureGame
import com.akynex.logicmix.domain.matchstick.FigureRule
import com.akynex.logicmix.domain.matchstick.HitSeg
import com.akynex.logicmix.domain.matchstick.Lattice
import com.akynex.logicmix.domain.matchstick.StickHit
import com.akynex.logicmix.domain.matchstick.LatticeKind
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card
import kotlin.math.atan2
import kotlin.math.hypot

/** Pixel geometry of a lattice for a canvas of the given width; also the source of the canvas height. */
internal class FigLayout(val lat: Lattice, val width: Float) {
    private val triangles = lat.kind == LatticeKind.TRIANGLE
    private val spanX = lat.a.toFloat()
    private val spanY = if (triangles) lat.a * 0.8660254f else lat.b.toFloat()
    private val pad = width * 0.1f
    val unit = minOf((width - 2 * pad) / spanX, width * 0.3f)
    private val left = (width - spanX * unit) / 2f
    val height = spanY * unit + 2 * pad

    private fun px(x: Int, y: Int): Offset =
        if (triangles) Offset(left + (x + y / 2f) * unit, pad + (spanY - y * 0.8660254f) * unit)
        else Offset(left + x * unit, pad + y * unit)

    // Triangle rows are drawn bottom-up so the big triangle points up.
    fun a(slot: Int): Offset = lat.edges[slot].let { px(it[0], it[1]) }
    fun b(slot: Int): Offset = lat.edges[slot].let { px(it[2], it[3]) }
    fun center(slot: Int): Offset = (a(slot) + b(slot)) / 2f
    fun angle(slot: Int): Float = a(slot).let { p -> b(slot).let { q -> Math.toDegrees(atan2(q.y - p.y, q.x - p.x).toDouble()).toFloat() } }
    val stickLen get() = unit * 0.84f
    val thick get() = unit * 0.13f

    fun nearest(p: Offset, candidates: List<Int>, radius: Float = unit * 0.42f): Int? {
        val sorted = candidates.sorted()
        val segs = sorted.map { HitSeg(a(it).x, a(it).y, b(it).x, b(it).y) }
        return StickHit.pick(p.x, p.y, segs, radius)?.let { sorted[it] }
    }
}

private fun DrawScope.drawFigStick(center: Offset, angle: Float, len: Float, t: Float, scale: Float = 1f) {
    val l = len * scale
    val th = t * scale
    rotate(angle, pivot = center) {
        val size = Size(l, th)
        val tl = Offset(center.x - l / 2, center.y - th / 2)
        val r = CornerRadius(th / 2)
        drawRoundRect(Color.Black.copy(alpha = 0.35f), tl + Offset(th * 0.18f, th * 0.28f), size, r)
        drawRoundRect(Wood, tl, size, r)
        drawRoundRect(Color.White.copy(alpha = 0.28f), tl + Offset(th * 0.12f, th * 0.12f), Size(l * 0.85f, th * 0.28f), CornerRadius(th / 4))
        drawRoundRect(WoodDark, tl, size, r, style = Stroke(th * 0.06f))
        val head = Offset(tl.x + th * 0.55f, center.y)
        drawCircle(Head, th * 0.62f, head)
        drawCircle(Color.White.copy(alpha = 0.35f), th * 0.2f, head - Offset(th * 0.15f, th * 0.15f))
    }
}

@Composable
internal fun FigureContent(state: MatchUiState, game: FigureGame, vm: MatchstickViewModel) {
    val colors = LogicMixTokens.colors
    val p = game.puzzle
    val tri = p.countsTriangles
    val instruction = when (p.rule) {
        FigureRule.PICTURE -> stringResource(R.string.mf_goal_picture, p.maxMoves)
        FigureRule.MOVE_COUNT -> stringResource(if (tri) R.string.mf_goal_move_tr else R.string.mf_goal_move_sq, p.maxMoves, p.goal)
        FigureRule.REMOVE_COUNT -> stringResource(if (tri) R.string.mf_goal_remove_tr else R.string.mf_goal_remove_sq, p.maxMoves, p.goal)
    }
    Text(instruction, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text(
        stringResource(R.string.match_moves, game.movesUsed, p.maxMoves),
        style = LogicMixTokens.typography.titleMedium,
        color = colors.gold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    if (p.rule == FigureRule.PICTURE) {
        Text(stringResource(R.string.mf_target), color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        TargetPreview(game)
    } else {
        Text(
            stringResource(if (tri) R.string.mf_now_tr else R.string.mf_now_sq, game.counted),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    FigureBoard(state, game, vm)
    if (game.solved) {
        Card {
            Text(stringResource(R.string.mf_solved), style = LogicMixTokens.typography.headlineMedium, color = colors.success, textAlign = TextAlign.Center)
            Text(
                if (state.xpAwarded > 0) stringResource(R.string.game_xp_earned, state.xpAwarded) else stringResource(R.string.game_no_xp),
                style = LogicMixTokens.typography.titleMedium,
                color = colors.gold,
            )
        }
        ActionButton(stringResource(R.string.match_next), vm::next, filled = true)
    } else {
        if (game.failed) {
            Text(stringResource(R.string.match_wrong), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        if (state.noHint) {
            Text(stringResource(R.string.match_no_hint), color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        GameToolRow(
            listOf(
                GameTool(stringResource(R.string.match_undo), vm::undo, game.canUndo),
                GameTool(stringResource(R.string.match_reset), vm::reset, game.movesUsed > 0),
                GameTool(stringResource(R.string.match_hint), vm::hint),
            ),
        )
    }
}

@Composable
private fun TargetPreview(game: FigureGame) {
    val dark = LogicMixTokens.colors.isDark
    val color = LogicMixTokens.colors.gold
    val target = game.puzzle.target
    val lat = game.puzzle.lattice
    var width by remember { mutableStateOf(0f) }
    val density = LocalDensity.current
    val shown = if (width > 0f) FigLayout(lat, width * 0.6f).height else 100f
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(with(density) { shown.toDp() } + 12.dp)
            .onSizeChanged { width = it.width.toFloat() }
            .clip(LogicMixTokens.radii.medium)
            .background(if (dark) Color(0xFF14264F) else Color(0xFFF7F5FF))
            .border(BorderStroke(1.dp, LogicMixTokens.colors.cardBorder), LogicMixTokens.radii.medium),
    ) {
        val l = FigLayout(lat, size.width * 0.6f)
        val dx = (size.width - l.width) / 2f
        val dy = (size.height - l.height) / 2f
        for (i in 0 until lat.size) {
            if (target shr i and 1L == 0L) continue
            drawLine(color, l.a(i) + Offset(dx, dy), l.b(i) + Offset(dx, dy), strokeWidth = l.thick * 0.9f, cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun FigureBoard(state: MatchUiState, game: FigureGame, vm: MatchstickViewModel) {
    val currentGame by rememberUpdatedState(game)
    val lat = game.puzzle.lattice
    var width by remember { mutableStateOf(0f) }
    var dragFrom by remember { mutableStateOf<Int?>(null) }
    var dragPos by remember { mutableStateOf(Offset.Zero) }
    var dragTarget by remember { mutableStateOf<Int?>(null) }
    val density = LocalDensity.current
    val heightDp = with(density) { FigLayout(lat, if (width > 0f) width else 100f).height.toDp() }
    val teal = MaterialTheme.colorScheme.secondary
    val gold = LogicMixTokens.colors.gold
    val dark = LogicMixTokens.colors.isDark
    val inactive = game.solved
    val removeOnly = game.removeOnly

    fun occupied(g: FigureGame) = (0 until lat.size).filter { g.current shr it and 1L == 1L }
    fun targets(g: FigureGame, from: Int) = (0 until lat.size).filter { g.canMove(from, it) }

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(heightDp)
            .onSizeChanged { width = it.width.toFloat() }
            .clip(LogicMixTokens.radii.medium)
            .background(if (dark) Color(0xFF14264F) else Color(0xFFF7F5FF))
            .border(BorderStroke(1.dp, LogicMixTokens.colors.cardBorder), LogicMixTokens.radii.medium)
            .pointerInput(inactive, removeOnly, lat) {
                if (inactive) return@pointerInput
                if (removeOnly) {
                    detectTapGestures { o ->
                        val g = currentGame
                        val at = FigLayout(lat, size.width.toFloat()).nearest(o, occupied(g).filter { g.canRemove(it) })
                        if (at != null) vm.figPlace(at, -1)
                    }
                } else {
                    detectDragGestures(
                        onDragStart = { o ->
                            val g = currentGame
                            val from = FigLayout(lat, size.width.toFloat()).nearest(o, occupied(g).filter { targets(g, it).isNotEmpty() })
                            if (from != null) {
                                dragFrom = from
                                dragPos = o
                                dragTarget = null
                                vm.pickUp()
                            }
                        },
                        onDrag = { change, delta ->
                            val from = dragFrom
                            if (from != null) {
                                change.consume()
                                dragPos += delta
                                val l = FigLayout(lat, size.width.toFloat())
                                val target = l.nearest(dragPos, targets(currentGame, from), l.unit * 0.5f)
                                if (target != null && target != dragTarget) vm.dragMoved()
                                dragTarget = target
                            }
                        },
                        onDragEnd = {
                            val from = dragFrom
                            val to = dragTarget
                            dragFrom = null
                            dragTarget = null
                            if (from != null && to != null) vm.figPlace(from, to)
                        },
                        onDragCancel = {
                            dragFrom = null
                            dragTarget = null
                        },
                    )
                }
            },
    ) {
        val l = FigLayout(lat, size.width)
        val from = dragFrom
        val ghosts = if (from != null) targets(game, from) else emptyList()
        val hint = state.figHint
        if (!removeOnly) {
            for (i in 0 until lat.size) {
                if (game.current shr i and 1L != 0L) continue
                val hot = i == dragTarget
                val hinted = hint?.to == i
                val c = l.center(i)
                val color = when {
                    hot || hinted -> teal
                    i in ghosts -> if (dark) Color.White.copy(alpha = 0.22f) else Color(0xFF6C3FE0).copy(alpha = 0.45f)
                    else -> if (dark) Color.White.copy(alpha = 0.08f) else Color(0xFF6C3FE0).copy(alpha = 0.22f)
                }
                rotate(l.angle(i), pivot = c) {
                    drawRoundRect(
                        color,
                        Offset(c.x - l.stickLen / 2, c.y - l.thick / 2),
                        Size(l.stickLen, l.thick),
                        CornerRadius(l.thick / 2),
                        style = Stroke(if (hot || hinted) l.thick * 0.22f else l.thick * 0.1f),
                    )
                }
            }
        }
        for (i in 0 until lat.size) {
            if (game.current shr i and 1L == 0L || i == from) continue
            drawFigStick(l.center(i), l.angle(i), l.stickLen, l.thick)
            if (hint?.from == i) drawCircle(gold, l.unit * 0.18f, l.center(i), style = Stroke(l.thick * 0.25f))
        }
        if (from != null) drawFigStick(dragPos, l.angle(from), l.stickLen, l.thick, scale = 1.12f)
    }
}
