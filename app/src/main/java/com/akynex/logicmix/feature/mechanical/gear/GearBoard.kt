package com.akynex.logicmix.feature.mechanical.gear

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.mechanical.gear.Axle
import com.akynex.logicmix.domain.mechanical.gear.AxleRole
import com.akynex.logicmix.domain.mechanical.gear.GearAction
import com.akynex.logicmix.domain.mechanical.gear.GearPhysics
import com.akynex.logicmix.domain.mechanical.gear.GearPiece
import com.akynex.logicmix.domain.mechanical.gear.GearTask

/** A short red marker on an axle after a refused placement; [token] makes repeated refusals on one axle distinct. */
class GearFlash(val axleId: Int, val token: Int)

private const val SPEED = 1.0
private const val SNAP_RADIUS = 10.0
private const val AXLE_HIT = 8.0
private const val COLS = 6

private class Geom(val w: Float, n: Int) {
    val s = w / 100f
    val slot = w / COLS
    private val rows = ((n + COLS - 1) / COLS).coerceAtLeast(1)
    val invTop = w * 1.04f
    val height = invTop + rows * slot
    fun slotCenter(i: Int) = Offset((i % COLS + 0.5f) * slot, invTop + (i / COLS + 0.5f) * slot)
    fun axleCenter(a: Axle) = Offset(a.x.toFloat() * s, a.y.toFloat() * s)
}

private sealed class Hit {
    class Inv(val id: String) : Hit()
    class Placed(val axle: Int) : Hit()
    class Empty(val axle: Int) : Hit()
    object None : Hit()
}

private class Drag(val pieceId: String, val center: Offset)

/**
 * The gear field and the inventory under it in one canvas. Positions come from the math model only; rotation angles are
 * computed from [timeSec], which is read during drawing so a running animation redraws without recomposing.
 */
@Composable
fun GearBoard(
    task: GearTask,
    placed: Map<Int, String>,
    selected: String?,
    hint: GearAction?,
    flash: GearFlash?,
    timeSec: () -> Float,
    description: String,
    onSelect: (String?) -> Unit,
    onTryPlace: (pieceId: String, axleId: Int) -> Boolean,
    onRemove: (axleId: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LogicMixTokens.colors
    val density = LocalDensity.current
    val onBg = MaterialTheme.colorScheme.onBackground
    val errorColor = MaterialTheme.colorScheme.error
    val eval = remember(task, placed) { GearPhysics.evaluate(task, placed) }
    val pieces = remember(task, placed) { GearPhysics.piecesOn(task, placed) }
    var drag by remember { mutableStateOf<Drag?>(null) }
    val active = drag?.pieceId ?: selected
    val legal = remember(task, placed, active) {
        if (active == null) emptySet() else task.freeAxles.filter { GearPhysics.canPlace(task, placed - it.id, active, it.id) }.map { it.id }.toSet()
    }
    val pulse = if (hint != null) {
        rememberInfiniteTransition(label = "gearHint").animateFloat(
            0.35f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "gearHintAlpha",
        ).value
    } else 1f
    val placedS by rememberUpdatedState(placed)
    val selectedS by rememberUpdatedState(selected)
    val onSelectS by rememberUpdatedState(onSelect)
    val onTryPlaceS by rememberUpdatedState(onTryPlace)
    val onRemoveS by rememberUpdatedState(onRemove)
    val maxReach = remember(task) { task.inventory.maxOfOrNull { it.reach } ?: 10.0 }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wPx = with(density) { maxWidth.toPx() }
        val geom = remember(wPx, task.inventory.size) { Geom(wPx, task.inventory.size) }
        val heightDp = with(density) { geom.height.toDp() }

        fun hitTest(p: Offset): Hit {
            if (p.y >= geom.invTop) {
                val col = (p.x / geom.slot).toInt()
                val row = ((p.y - geom.invTop) / geom.slot).toInt()
                val i = row * COLS + col
                val piece = task.inventory.getOrNull(i)
                return if (piece != null && col in 0 until COLS && piece.id !in placedS.values) Hit.Inv(piece.id) else Hit.None
            }
            var best: Hit = Hit.None
            var bestD = Double.MAX_VALUE
            for (a in task.freeAxles) {
                val c = geom.axleCenter(a)
                val d = StrictMath.hypot((p.x - c.x).toDouble(), (p.y - c.y).toDouble()) / geom.s
                val id = placedS[a.id]
                val limit = if (id != null) (task.piece(id)?.reach ?: AXLE_HIT) + 1.0 else AXLE_HIT
                if (d <= limit && d < bestD) {
                    bestD = d
                    best = if (id != null) Hit.Placed(a.id) else Hit.Empty(a.id)
                }
            }
            return best
        }

        fun nearestAxle(center: Offset): Axle? {
            var best: Axle? = null
            var bestD = SNAP_RADIUS
            for (a in task.freeAxles) {
                val c = geom.axleCenter(a)
                val d = StrictMath.hypot((center.x - c.x).toDouble(), (center.y - c.y).toDouble()) / geom.s
                if (d <= bestD) { bestD = d; best = a }
            }
            return best
        }

        Canvas(
            Modifier
                .fillMaxWidth()
                .height(heightDp)
                .semantics { contentDescription = description }
                .pointerInput(task, geom) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val start = down.position
                        val hit = hitTest(start)
                        var dragging = false
                        var dragPiece: String? = null
                        var origin: Int? = null
                        var last = start
                        fun finish(commit: Boolean) {
                            val piece = dragPiece
                            if (dragging && piece != null) {
                                val target = if (commit) nearestAxle(drag?.center ?: last) else null
                                drag = null
                                if (target != null) {
                                    if (!onTryPlaceS(piece, target.id)) origin?.let { onTryPlaceS(piece, it) }
                                }
                            } else if (commit) {
                                when (hit) {
                                    is Hit.Inv -> onSelectS(if (selectedS == hit.id) null else hit.id)
                                    is Hit.Empty -> {
                                        val sel = selectedS
                                        if (sel != null) onTryPlaceS(sel, hit.axle) else onSelectS(null)
                                    }
                                    is Hit.Placed -> {
                                        val sel = selectedS
                                        if (sel != null) onTryPlaceS(sel, hit.axle) else onRemoveS(hit.axle)
                                    }
                                    Hit.None -> onSelectS(null)
                                }
                            }
                        }
                        while (true) {
                            val event = awaitPointerEvent()
                            val ch = event.changes.firstOrNull { it.id == down.id }
                            if (ch == null) { finish(false); break }
                            last = ch.position
                            if (!ch.pressed) { finish(true); break }
                            if (!dragging && (ch.position - start).getDistance() > viewConfiguration.touchSlop) {
                                when (hit) {
                                    is Hit.Inv -> { dragging = true; dragPiece = hit.id; onSelectS(null) }
                                    is Hit.Placed -> {
                                        dragging = true
                                        dragPiece = placedS[hit.axle]
                                        origin = hit.axle
                                        onRemoveS(hit.axle)
                                    }
                                    else -> Unit
                                }
                            }
                            if (dragging) {
                                ch.consume()
                                val piece = dragPiece ?: continue
                                val ghost = Offset(ch.position.x, ch.position.y - 9f * geom.s)
                                val near = nearestAxle(ghost)
                                val snap = near != null && GearPhysics.canPlace(task, placedS, piece, near.id)
                                drag = Drag(piece, if (snap) geom.axleCenter(near!!) else ghost)
                            }
                        }
                    }
                },
        ) {
            val s = geom.s
            val t = timeSec()
            fun angle(axle: Int, rimIdx: Int): Double =
                eval.sim.phase(axle, rimIdx) + (eval.sim.omega[axle]?.toDouble() ?: 0.0) * t * SPEED

            // Field
            drawRoundRect(colors.cardBrush, Offset.Zero, Size(geom.w, geom.w), CornerRadius(16.dp.toPx()))
            drawRoundRect(colors.cardBorder, Offset.Zero, Size(geom.w, geom.w), CornerRadius(16.dp.toPx()), style = Stroke(1.dp.toPx()))
            for (k in 1 until 10) {
                val p = k * 10 * s
                drawLine(onBg.copy(alpha = 0.06f), Offset(p, 0f), Offset(p, geom.w), 1f)
                drawLine(onBg.copy(alpha = 0.06f), Offset(0f, p), Offset(geom.w, p), 1f)
            }

            // Free axles
            val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
            for (a in task.freeAxles) {
                val c = geom.axleCenter(a)
                val hasPiece = a.id in placed
                if (!hasPiece) {
                    val ok = a.id in legal
                    val ringColor = if (active != null && ok) colors.success else onBg.copy(alpha = 0.55f)
                    drawCircle(ringColor, 5.5f * s, c, style = Stroke(if (ok && active != null) 2.5.dp.toPx() else 1.5.dp.toPx(), pathEffect = dash))
                    drawCircle(ringColor, 1.2f * s, c)
                } else if (active != null && a.id in legal) {
                    drawCircle(colors.success.copy(alpha = 0.7f), (pieces.getValue(a.id).reach.toFloat() + 0.8f) * s, c, style = Stroke(2.dp.toPx(), pathEffect = dash))
                }
            }

            // Gears: lower plane first so compound rims stack correctly
            for (plane in intArrayOf(1, 0)) {
                for ((axleId, piece) in pieces) {
                    val axle = task.axle(axleId)
                    val c = geom.axleCenter(axle)
                    piece.rims.forEachIndexed { i, rim ->
                        if (rim.plane != plane) return@forEachIndexed
                        val look = when {
                            axle.role == AxleRole.MOTOR || axle.role == AxleRole.TARGET -> GearLooks.copper
                            plane == 1 -> GearLooks.steelDeep
                            else -> GearLooks.steel
                        }
                        drawGearRim(piece, rim, c.x, c.y, s, angle(axleId, i), look, hub = rim.plane == piece.rims.minOf { it.plane })
                    }
                }
            }

            // Motor arrow and target requirements
            val motor = task.motorAxle
            val mc = geom.axleCenter(motor)
            val motorR = (pieces[motor.id]?.reach ?: 8.0).toFloat()
            drawTurnArrow(mc.x, mc.y, (motorR + 2.6f) * s, true, GearLooks.copper.body, 2.dp.toPx())
            for (spec in task.targets) {
                val ax = task.axle(spec.axleId)
                val c = geom.axleCenter(ax)
                val r = (pieces[ax.id]?.reach ?: 8.0).toFloat()
                val on = eval.solved
                drawCircle(if (on) colors.success else GearLooks.copper.edge, (r + 1.2f) * s, c, style = Stroke(if (on) 3.dp.toPx() else 1.dp.toPx(), pathEffect = if (on) null else dash))
                spec.direction?.let { drawTurnArrow(c.x, c.y, (r + 2.8f) * s, it > 0, GearLooks.copper.body, 2.dp.toPx()) }
            }

            // Hint and refusal markers
            if (hint is GearAction.Place) {
                val a = task.axle(hint.axleId)
                drawCircle(colors.gold.copy(alpha = pulse), 6.5f * s, geom.axleCenter(a), style = Stroke(3.dp.toPx()))
            }
            if (hint is GearAction.Remove) {
                val a = task.axle(hint.axleId)
                val r = (pieces[a.id]?.reach ?: 6.0).toFloat()
                drawCircle(colors.gold.copy(alpha = pulse), (r + 1f) * s, geom.axleCenter(a), style = Stroke(3.dp.toPx()))
            }
            flash?.let { f ->
                val a = task.axle(f.axleId)
                drawCircle(errorColor.copy(alpha = 0.85f), 7f * s, geom.axleCenter(a), style = Stroke(3.dp.toPx()))
            }

            // Inventory
            val invScale = minOf(s, geom.slot * 0.46f / maxReach.toFloat())
            val usedIds = placed.values.toSet()
            task.inventory.forEachIndexed { i, piece ->
                val c = geom.slotCenter(i)
                val half = geom.slot * 0.46f
                drawRoundRect(onBg.copy(alpha = 0.08f), Offset(c.x - half, c.y - half), Size(half * 2, half * 2), CornerRadius(10.dp.toPx()))
                val dragged = drag?.pieceId == piece.id
                if (piece.id !in usedIds) {
                    drawPiece(piece, c, invScale, if (dragged) 0.3f else 1f)
                    if (selected == piece.id) {
                        drawRoundRect(colors.gold, Offset(c.x - half, c.y - half), Size(half * 2, half * 2), CornerRadius(10.dp.toPx()), style = Stroke(2.5.dp.toPx()))
                    }
                }
                if (hint is GearAction.Place && hint.pieceId == piece.id) {
                    drawRoundRect(colors.gold.copy(alpha = pulse), Offset(c.x - half, c.y - half), Size(half * 2, half * 2), CornerRadius(10.dp.toPx()), style = Stroke(3.dp.toPx()))
                }
            }

            // Dragged piece
            drag?.let { d -> task.piece(d.pieceId)?.let { drawPiece(it, d.center, s, 0.9f) } }
        }
    }
}

private fun DrawScope.drawPiece(piece: GearPiece, c: Offset, scale: Float, alpha: Float) {
    for (plane in intArrayOf(1, 0)) {
        piece.rims.forEach { rim ->
            if (rim.plane != plane) return@forEach
            val look = if (plane == 1) GearLooks.steelDeep else GearLooks.steel
            drawGearRim(piece, rim, c.x, c.y, scale, 0.0, look, alpha, hub = true)
        }
    }
}
