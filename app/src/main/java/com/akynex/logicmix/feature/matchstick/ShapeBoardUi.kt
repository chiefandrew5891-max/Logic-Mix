package com.akynex.logicmix.feature.matchstick

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import com.akynex.logicmix.domain.matchstick.HitSeg
import com.akynex.logicmix.domain.matchstick.StickHit
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.GameTool
import com.akynex.logicmix.core.designsystem.GameToolRow
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.matchstick.MaskGoal
import com.akynex.logicmix.domain.matchstick.Pt
import com.akynex.logicmix.domain.matchstick.RomanEquations
import com.akynex.logicmix.domain.matchstick.Seg
import com.akynex.logicmix.domain.matchstick.ShapeGame
import com.akynex.logicmix.domain.matchstick.ShapeKind
import com.akynex.logicmix.domain.matchstick.ShapePuzzle
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card
import kotlin.math.atan2
import kotlin.math.hypot

/** Maps free-form board coordinates to pixels for a canvas of [width]; also decides the canvas height. */
internal class ShapeLayout(private val puzzle: ShapePuzzle, val width: Float, shrink: Float = 1f) {
    private val roman = puzzle.kind == ShapeKind.ROMAN
    private val all: List<Pt> = (puzzle.slots + puzzle.fixed).flatMap { listOf(it.a, it.b) } + listOfNotNull(puzzle.dot)
    private val minX = all.minOf { it.x }
    private val minY = all.minOf { it.y }
    private val spanX = (all.maxOf { it.x } - minX).coerceAtLeast(1f)
    private val spanY = (all.maxOf { it.y } - minY).coerceAtLeast(1f)
    private val pad = width * 0.1f
    val unit = minOf((width * shrink - 2 * pad) / spanX, width * 0.2f)
    private val left = (width - spanX * unit) / 2f
    val height = spanY * unit + 2 * pad
    val thick = unit * if (roman) 0.2f else 0.13f

    fun px(p: Pt) = Offset(left + (p.x - minX) * unit, pad + (p.y - minY) * unit)
    fun a(s: Seg) = px(s.a)
    fun b(s: Seg) = px(s.b)
    fun center(s: Seg) = (a(s) + b(s)) / 2f
    fun angle(s: Seg): Float = Math.toDegrees(atan2(s.b.y - s.a.y, s.b.x - s.a.x).toDouble()).toFloat()
    fun stickLen(s: Seg) = s.length * unit * 0.88f

    fun dist(p: Offset, s: Seg): Float {
        val u = a(s)
        val v = b(s)
        val d = v - u
        val t = (((p.x - u.x) * d.x + (p.y - u.y) * d.y) / (d.x * d.x + d.y * d.y)).coerceIn(0f, 1f)
        return hypot(p.x - (u.x + t * d.x), p.y - (u.y + t * d.y))
    }

    fun nearest(p: Offset, candidates: List<Int>, radius: Float = unit * 0.5f): Int? {
        val sorted = candidates.sorted()
        val segs = sorted.map { i -> puzzle.slots[i].let { HitSeg(a(it).x, a(it).y, b(it).x, b(it).y) } }
        return StickHit.pick(p.x, p.y, segs, radius)?.let { sorted[it] }
    }
}

private fun nameOf(figure: String): Int = when (figure) {
    "chair" -> R.string.sh_chair
    "table" -> R.string.sh_table
    "stairs" -> R.string.sh_stairs
    "house" -> R.string.sh_house
    "ship" -> R.string.sh_ship
    "car" -> R.string.sh_car
    "key" -> R.string.sh_key
    "bridge" -> R.string.sh_bridge
    "pyramid" -> R.string.sh_pyramid
    "umbrella" -> R.string.sh_umbrella
    "fish", "fish3" -> R.string.sh_fish
    "giraffe" -> R.string.sh_giraffe
    "dog" -> R.string.sh_dog
    "donkey" -> R.string.sh_donkey
    "cat" -> R.string.sh_cat
    "bird" -> R.string.sh_bird
    "arrow" -> R.string.sh_arrow
    "rhombus" -> R.string.sh_rhombus
    "hexagon" -> R.string.sh_hexagon
    else -> R.string.sh_glass
}

@Composable
internal fun ShapeContent(state: MatchUiState, game: ShapeGame, vm: MatchstickViewModel) {
    val colors = LogicMixTokens.colors
    val p = game.puzzle
    val name = stringResource(nameOf(p.figure))
    val instruction = when (p.kind) {
        ShapeKind.FLIP_X -> stringResource(R.string.sh_goal_flip_x, name, p.maxMoves)
        ShapeKind.FLIP_Y -> stringResource(R.string.sh_goal_flip_y, name, p.maxMoves)
        ShapeKind.TURN -> stringResource(R.string.sh_goal_turn, name, p.maxMoves)
        ShapeKind.CHERRY -> stringResource(R.string.sh_goal_cherry, name, p.maxMoves)
        ShapeKind.MORPH -> stringResource(R.string.sh_goal_morph, name, stringResource(nameOf(p.other.orEmpty())), p.maxMoves)
        ShapeKind.ROMAN -> stringResource(R.string.sh_goal_roman, p.maxMoves)
    }
    Text(instruction, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text(
        stringResource(R.string.match_moves, game.movesUsed, p.maxMoves),
        style = LogicMixTokens.typography.titleMedium,
        color = colors.gold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    if (p.kind == ShapeKind.ROMAN) {
        Text(
            RomanEquations.text(game.current),
            style = LogicMixTokens.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    } else if (p.kind != ShapeKind.CHERRY) {
        Text(stringResource(R.string.mf_target), color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        ShapeTarget(p)
    }
    ShapeBoard(state, game, vm)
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
private fun ShapeTarget(p: ShapePuzzle) {
    val dark = LogicMixTokens.colors.isDark
    val color = LogicMixTokens.colors.gold
    val goal = (p.goal as? MaskGoal)?.masks?.firstOrNull() ?: return
    var width by remember { mutableStateOf(0f) }
    val density = LocalDensity.current
    val shown = if (width > 0f) ShapeLayout(p, width, 0.6f).height else 100f
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(with(density) { shown.toDp() } + 12.dp)
            .onSizeChanged { width = it.width.toFloat() }
            .clip(LogicMixTokens.radii.medium)
            .background(if (dark) Color(0xFF14264F) else Color(0xFFF7F5FF))
            .border(BorderStroke(1.dp, LogicMixTokens.colors.cardBorder), LogicMixTokens.radii.medium),
    ) {
        val l = ShapeLayout(p, size.width, 0.6f)
        val dy = (size.height - l.height) / 2f
        for (i in p.slots.indices) {
            if (goal shr i and 1L == 0L) continue
            drawLine(color, l.a(p.slots[i]) + Offset(0f, dy), l.b(p.slots[i]) + Offset(0f, dy), strokeWidth = l.thick * 0.9f, cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun ShapeBoard(state: MatchUiState, game: ShapeGame, vm: MatchstickViewModel) {
    val currentGame by rememberUpdatedState(game)
    val p = game.puzzle
    val slots = p.slots
    var width by remember { mutableStateOf(0f) }
    var dragFrom by remember { mutableStateOf<Int?>(null) }
    var dragPos by remember { mutableStateOf(Offset.Zero) }
    var dragTarget by remember { mutableStateOf<Int?>(null) }
    val density = LocalDensity.current
    val heightDp = with(density) { ShapeLayout(p, if (width > 0f) width else 100f).height.toDp() }
    val teal = MaterialTheme.colorScheme.secondary
    val gold = LogicMixTokens.colors.gold
    val dark = LogicMixTokens.colors.isDark
    val inactive = game.solved
    val alwaysSlots = p.kind == ShapeKind.ROMAN

    fun occupied(g: ShapeGame) = slots.indices.filter { g.current shr it and 1L == 1L }
    fun targets(g: ShapeGame, from: Int) = slots.indices.filter { g.canMove(from, it) }

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(heightDp)
            .onSizeChanged { width = it.width.toFloat() }
            .clip(LogicMixTokens.radii.medium)
            .background(if (dark) Color(0xFF14264F) else Color(0xFFF7F5FF))
            .border(BorderStroke(1.dp, LogicMixTokens.colors.cardBorder), LogicMixTokens.radii.medium)
            .pointerInput(inactive, p) {
                if (inactive) return@pointerInput
                detectDragGestures(
                    onDragStart = { o ->
                        val g = currentGame
                        val l = ShapeLayout(p, size.width.toFloat())
                        val from = l.nearest(o, occupied(g).filter { targets(g, it).isNotEmpty() })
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
                            val l = ShapeLayout(p, size.width.toFloat())
                            val target = l.nearest(dragPos, targets(currentGame, from), l.unit * 0.6f)
                            if (target != null && target != dragTarget) vm.dragMoved()
                            dragTarget = target
                        }
                    },
                    onDragEnd = {
                        val from = dragFrom
                        val to = dragTarget
                        dragFrom = null
                        dragTarget = null
                        if (from != null && to != null) vm.shapePlace(from, to)
                    },
                    onDragCancel = {
                        dragFrom = null
                        dragTarget = null
                    },
                )
            },
    ) {
        val l = ShapeLayout(p, size.width)
        val from = dragFrom
        val ghosts = if (from != null) targets(game, from) else emptyList()
        val hint = state.shapeHint
        for (i in slots.indices) {
            if (game.current shr i and 1L != 0L) continue
            val hot = i == dragTarget
            val hinted = hint?.to == i
            val show = hot || hinted || i in ghosts || alwaysSlots
            if (!show) continue
            val s = slots[i]
            val c = l.center(s)
            val color = when {
                hot || hinted -> teal
                i in ghosts -> if (dark) Color.White.copy(alpha = 0.22f) else Color(0xFF6C3FE0).copy(alpha = 0.45f)
                else -> if (dark) Color.White.copy(alpha = 0.08f) else Color(0xFF6C3FE0).copy(alpha = 0.22f)
            }
            rotate(l.angle(s), pivot = c) {
                val len = l.stickLen(s)
                drawRoundRect(
                    color,
                    Offset(c.x - len / 2, c.y - l.thick / 2),
                    Size(len, l.thick),
                    CornerRadius(l.thick / 2),
                    style = Stroke(if (hot || hinted) l.thick * 0.22f else l.thick * 0.1f),
                )
            }
        }
        for (s in p.fixed) drawShapeStick(l, s, 1f)
        for (i in slots.indices) {
            if (game.current shr i and 1L == 0L || i == from) continue
            drawShapeStick(l, slots[i], 1f)
            if (hint?.from == i) drawCircle(gold, l.unit * 0.18f, l.center(slots[i]), style = Stroke(l.thick * 0.25f))
        }
        p.dot?.let {
            val c = l.px(it)
            drawCircle(Color(0xFFD7263D), l.unit * 0.2f, c)
            drawCircle(Color.White.copy(alpha = 0.55f), l.unit * 0.06f, c - Offset(l.unit * 0.06f, l.unit * 0.06f))
        }
        if (from != null) {
            val s = slots[from]
            drawShapeStick(l, s, 1.12f, dragPos)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawShapeStick(l: ShapeLayout, s: Seg, scale: Float, at: Offset? = null) {
    val center = at ?: l.center(s)
    val len = l.stickLen(s) * scale
    val th = l.thick * scale
    rotate(l.angle(s), pivot = center) {
        val size = Size(len, th)
        val tl = Offset(center.x - len / 2, center.y - th / 2)
        val r = CornerRadius(th / 2)
        drawRoundRect(Color.Black.copy(alpha = 0.35f), tl + Offset(th * 0.18f, th * 0.28f), size, r)
        drawRoundRect(Wood, tl, size, r)
        drawRoundRect(Color.White.copy(alpha = 0.28f), tl + Offset(th * 0.12f, th * 0.12f), Size(len * 0.85f, th * 0.28f), CornerRadius(th / 4))
        drawRoundRect(WoodDark, tl, size, r, style = Stroke(th * 0.06f))
        val head = Offset(tl.x + th * 0.55f, center.y)
        drawCircle(Head, th * 0.62f, head)
        drawCircle(Color.White.copy(alpha = 0.35f), th * 0.2f, head - Offset(th * 0.15f, th * 0.15f))
    }
}
