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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akynex.logicmix.domain.mechanical.gear.GearInventoryLayout
import com.akynex.logicmix.domain.mechanical.gear.GearInventoryPlan
import com.akynex.logicmix.domain.mechanical.gear.GearTile
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.mechanical.gear.Axle
import com.akynex.logicmix.domain.mechanical.gear.AxleRole
import com.akynex.logicmix.domain.mechanical.gear.GearAction
import com.akynex.logicmix.domain.mechanical.gear.GearPhysics
import com.akynex.logicmix.domain.mechanical.gear.GearPiece
import com.akynex.logicmix.domain.mechanical.gear.GearTask

private const val SPEED = 1.0
private const val SNAP_RADIUS = 10.0
private const val AXLE_HIT = 8.0
private const val COLS = 8

private class Geom(val w: Float, val plan: GearInventoryPlan, task: GearTask) {
    // The view is framed on the construction (all axles with room for their parts), centred, one scale for every part.
    private val margin = task.inventory.map { it.reach }.average().coerceIn(6.0, 14.0)
    private val minX: Double
    private val maxX: Double
    private val minY: Double
    private val maxY: Double
    init {
        var x0 = Double.MAX_VALUE; var x1 = -Double.MAX_VALUE; var y0 = Double.MAX_VALUE; var y1 = -Double.MAX_VALUE
        for (a in task.axles) {
            val r = a.fixed?.reach ?: margin
            x0 = minOf(x0, a.x - r); x1 = maxOf(x1, a.x + r); y0 = minOf(y0, a.y - r); y1 = maxOf(y1, a.y + r)
        }
        minX = x0; maxX = x1; minY = y0; maxY = y1
    }
    private val spanX = (maxX - minX).coerceAtLeast(50.0)
    private val spanY = (maxY - minY).coerceAtLeast(40.0)
    val s = minOf(w / spanX.toFloat(), 0.95f * w / spanY.toFloat())
    val fieldH = spanY.toFloat() * s
    private val ox = ((minX + maxX) / 2).toFloat() - w / (2f * s)
    private val oy = ((minY + maxY) / 2).toFloat() - fieldH / (2f * s)
    val slot = w / COLS
    val invTop = fieldH + w * 0.03f
    val height = invTop + plan.rows * slot
    /** Pixels per board unit in the inventory: one preview scale for all parts, independent of the field scale. */
    val previewScale = (plan.scale * slot).toFloat()
    fun tileRect(t: GearTile) = Offset(t.col * slot, invTop + t.row * slot) to Size(t.w * slot, t.h * slot)
    fun tileCenter(t: GearTile) = Offset((t.col + t.w / 2f) * slot, invTop + (t.row + t.h / 2f) * slot)
    fun axleCenter(a: Axle) = Offset((a.x.toFloat() - ox) * s, (a.y.toFloat() - oy) * s)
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
    timeSec: () -> Float,
    description: String,
    locked: Boolean,
    solved: Boolean,
    onSelect: (String?) -> Unit,
    onTryPlace: (pieceId: String, axleId: Int) -> Boolean,
    onRemove: (axleId: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LogicMixTokens.colors
    val density = LocalDensity.current
    val onBg = MaterialTheme.colorScheme.onBackground
    val eval = remember(task, placed) { GearPhysics.evaluate(task, placed) }
    val pieces = remember(task, placed) { GearPhysics.piecesOn(task, placed) }
    var drag by remember { mutableStateOf<Drag?>(null) }
    val active = drag?.pieceId ?: selected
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
    val lockedS by rememberUpdatedState(locked)
    val measurer = rememberTextMeasurer()
    val plan = remember(task) { GearInventoryLayout.pack(task.inventory, COLS) }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wPx = with(density) { maxWidth.toPx() }
        val geom = remember(wPx, plan, task) { Geom(wPx, plan, task) }
        val heightDp = with(density) { geom.height.toDp() }

        fun hitTest(p: Offset): Hit {
            if (p.y >= geom.invTop) {
                val tile = plan.tiles.firstOrNull { t ->
                    val (o, sz) = geom.tileRect(t)
                    p.x >= o.x && p.x < o.x + sz.width && p.y >= o.y && p.y < o.y + sz.height
                }
                val piece = tile?.let { task.inventory.getOrNull(it.piece) }
                return if (piece != null && piece.id !in placedS.values) Hit.Inv(piece.id) else Hit.None
            }
            var best: Hit = Hit.None
            var bestD = Double.MAX_VALUE
            for (a in task.freeAxles) {
                val c = geom.axleCenter(a)
                val d = StrictMath.hypot((p.x - c.x).toDouble(), (p.y - c.y).toDouble()) / geom.s
                val id = placedS[a.id]
                val limit = if (id != null) maxOf((task.piece(id)?.reach ?: AXLE_HIT) + 1.0, AXLE_HIT) else AXLE_HIT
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
                        if (lockedS) return@awaitEachGesture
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
                                val snap = near != null
                                drag = Drag(piece, if (snap) geom.axleCenter(near) else ghost)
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
            drawRoundRect(colors.cardBrush, Offset.Zero, Size(geom.w, geom.fieldH), CornerRadius(16.dp.toPx()))
            drawRoundRect(colors.cardBorder, Offset.Zero, Size(geom.w, geom.fieldH), CornerRadius(16.dp.toPx()), style = Stroke(1.dp.toPx()))
            for (k in 1 until 10) {
                val gx = geom.axleCenter(Axle(0, k * 10.0, k * 10.0, AxleRole.FREE))
                if (gx.x in 0f..geom.w) drawLine(onBg.copy(alpha = 0.06f), Offset(gx.x, 0f), Offset(gx.x, geom.fieldH), 1f)
                if (gx.y in 0f..geom.fieldH) drawLine(onBg.copy(alpha = 0.06f), Offset(0f, gx.y), Offset(geom.w, gx.y), 1f)
            }

            // Free axles
            val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
            for (a in task.freeAxles) {
                val c = geom.axleCenter(a)
                val hasPiece = a.id in placed
                if (!hasPiece) {
                    // the same neutral ring for every axle; it says nothing about which part fits
                    val ringColor = onBg.copy(alpha = if (active != null) 0.8f else 0.55f)
                    drawCircle(ringColor, 5.5f * s, c, style = Stroke(if (active != null) 2.5.dp.toPx() else 1.5.dp.toPx(), pathEffect = dash))
                    drawCircle(ringColor, 1.2f * s, c)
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
                val on = solved
                drawCircle(if (on) colors.success else GearLooks.copper.edge, (r + 1.2f) * s, c, style = Stroke(if (on) 3.dp.toPx() else 1.dp.toPx(), pathEffect = if (on) null else dash))
                spec.direction?.let { drawTurnArrow(c.x, c.y, (r + 2.8f) * s, it > 0, GearLooks.copper.body, 2.dp.toPx()) }
            }

            // Hint markers (only from the Hint button)
            if (hint is GearAction.Place) {
                val a = task.axle(hint.axleId)
                drawCircle(colors.gold.copy(alpha = pulse), 6.5f * s, geom.axleCenter(a), style = Stroke(3.dp.toPx()))
            }
            if (hint is GearAction.Remove) {
                val a = task.axle(hint.axleId)
                val r = (pieces[a.id]?.reach ?: 6.0).toFloat()
                drawCircle(colors.gold.copy(alpha = pulse), (r + 1f) * s, geom.axleCenter(a), style = Stroke(3.dp.toPx()))
            }

            // Inventory: static tiles, a used part leaves an empty placeholder so nothing is rearranged
            val usedIds = placed.values.toSet()
            val corner = CornerRadius(10.dp.toPx())
            val pad = 3.dp.toPx()
            plan.tiles.forEach { tile ->
                val piece = task.inventory[tile.piece]
                val (o, sz) = geom.tileRect(tile)
                val tl = Offset(o.x + pad, o.y + pad)
                val ts = Size(sz.width - 2 * pad, sz.height - 2 * pad)
                val c = geom.tileCenter(tile)
                drawRoundRect(onBg.copy(alpha = 0.08f), tl, ts, corner)
                drawRoundRect(colors.cardBorder, tl, ts, corner, style = Stroke(1.dp.toPx()))
                val dragged = drag?.pieceId == piece.id
                if (piece.id !in usedIds) {
                    drawPiece(piece, c, geom.previewScale, if (dragged) 0.3f else 1f)
                    if (selected == piece.id) drawRoundRect(colors.gold, tl, ts, corner, style = Stroke(2.5.dp.toPx()))
                } else {
                    drawRoundRect(onBg.copy(alpha = 0.25f), tl, ts, corner, style = Stroke(1.dp.toPx(), pathEffect = dash))
                }
                if (hint is GearAction.Place && hint.pieceId == piece.id) {
                    drawRoundRect(colors.gold.copy(alpha = pulse), tl, ts, corner, style = Stroke(3.dp.toPx()))
                }
                letterBadge(measurer, ('A' + tile.piece).toString(), Offset(tl.x + 6.dp.toPx() + 11.dp.toPx(), tl.y + 6.dp.toPx() + 11.dp.toPx()), 11.dp.toPx(), onBg, colors.gold)
            }

            // Letters of placed inventory parts stay the same on the field
            for ((axleId, piece) in pieces) {
                val idx = task.inventory.indexOfFirst { it.id == piece.id }
                if (idx < 0 || piece.reach.toFloat() * s < 16.dp.toPx()) continue
                val r = (piece.reach.toFloat() * s * 0.28f).coerceIn(8.dp.toPx(), 11.dp.toPx())
                letterBadge(measurer, ('A' + idx).toString(), geom.axleCenter(task.axle(axleId)), r, onBg, colors.gold, fill = colors.cardBrush)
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

/** Letter in a ring, in the same style as the Visual Logic answer badges: gold border, bold 12sp, theme text colour. */
private fun DrawScope.letterBadge(measurer: TextMeasurer, letter: String, c: Offset, r: Float, textColor: Color, border: Color, fill: Brush? = null) {
    if (fill != null) drawCircle(fill, r, c) else drawCircle(Color.Transparent, r, c)
    drawCircle(border.copy(alpha = 0.8f), r, c, style = Stroke(1.5.dp.toPx()))
    val layout = measurer.measure(letter, TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold))
    drawText(layout, color = textColor, topLeft = Offset(c.x - layout.size.width / 2f, c.y - layout.size.height / 2f))
}
