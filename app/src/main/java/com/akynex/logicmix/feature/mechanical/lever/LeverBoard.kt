package com.akynex.logicmix.feature.mechanical.lever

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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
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
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.mechanical.lever.LeverAction
import com.akynex.logicmix.domain.mechanical.lever.LeverLayout
import com.akynex.logicmix.domain.mechanical.lever.LeverPt
import com.akynex.logicmix.domain.mechanical.lever.LeverSlot
import com.akynex.logicmix.domain.mechanical.lever.LeverSlotKind
import com.akynex.logicmix.domain.mechanical.lever.LeverState
import com.akynex.logicmix.domain.mechanical.lever.LeverTask
import kotlin.math.cos
import kotlin.math.sin

private const val COLS = 4
private const val SNAP = 9.0 // board units

/** Object palette: muted copper, steel blue and neutral shades. */
internal class LeverLook(val body: Color, val edge: Color)

internal object LeverLooks {
    val copper = LeverLook(Color(0xFFD9A06D), Color(0xFF5B3A20))
    val support = LeverLook(Color(0xFFC98B55), Color(0xFF4E3220))
    val steel = LeverLook(Color(0xFFA9BBCC), Color(0xFF34465A))
    val beam = LeverLook(Color(0xFFBCCAD8), Color(0xFF3A4C60))
    val shine = Color(0xFFE6EDF3)
    val hole = Color(0xFF24313F)
    val ink = Color(0xFF14110E)
}

private class Geom(val w: Float, task: LeverTask, padPx: Float, extraPx: Float) {
    // Framing comes from the task only (see LeverLayout.fit), so nothing shifts while playing.
    private val vp = LeverLayout.fit(task, w.toDouble(), w * 1.15, padPx.toDouble(), extraPx.toDouble())
    val s = vp.scale.toFloat()
    val fieldH = vp.height.toFloat()
    val slot = w / COLS
    val tileH = slot * 1.05f
    val invTop = fieldH + w * 0.03f
    val rows = (task.inventory.size + COLS - 1) / COLS
    val height = invTop + rows * tileH
    fun pt(p: LeverPt) = Offset(vp.x(p.x).toFloat(), vp.y(p.y).toFloat())
    fun tileOrigin(i: Int) = Offset((i % COLS) * slot, invTop + (i / COLS) * tileH)
}

private sealed class Hit {
    class Inv(val id: String) : Hit()
    class Placed(val slot: Int) : Hit()
    class Empty(val slot: Int) : Hit()
    class Pivot(val beam: Int, val x: Int) : Hit()
    object None : Hit()
}

private class Drag(val weightId: String, val center: Offset)

private const val RING_DROP = 3.0 // ring of an empty seat hangs this far below its rope
private val ROPE_F = LeverLayout.ROPE.toFloat()
private val DROP_F = RING_DROP.toFloat()

/**
 * The lever field and the inventory under it in one canvas. Beams stay level and every seat looks the same until the
 * player presses Check; after a win the beams settle with a short damped swing that is read from [timeSec] while drawing.
 */
@Composable
fun LeverBoard(
    task: LeverTask,
    state: LeverState,
    selected: String?,
    hint: LeverAction?,
    timeSec: () -> Float,
    description: String,
    locked: Boolean,
    solved: Boolean,
    onSelect: (String?) -> Unit,
    onTryPlace: (weightId: String, slotId: Int) -> Boolean,
    onRemove: (slotId: Int) -> Unit,
    onMovePivot: (beam: Int, x: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LogicMixTokens.colors
    val density = LocalDensity.current
    val onBg = MaterialTheme.colorScheme.onBackground
    var drag by remember { mutableStateOf<Drag?>(null) }
    val active = drag?.weightId ?: selected
    val pulse = if (hint != null) {
        rememberInfiniteTransition(label = "leverHint").animateFloat(
            0.35f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "leverHintAlpha",
        ).value
    } else 1f
    val neutral = remember(task, state.pivots) { LeverLayout.geometry(task, state) }
    val neutralS by rememberUpdatedState(neutral)
    val stateS by rememberUpdatedState(state)
    val selectedS by rememberUpdatedState(selected)
    val onSelectS by rememberUpdatedState(onSelect)
    val onTryPlaceS by rememberUpdatedState(onTryPlace)
    val onRemoveS by rememberUpdatedState(onRemove)
    val onMovePivotS by rememberUpdatedState(onMovePivot)
    val lockedS by rememberUpdatedState(locked)
    val measurer = rememberTextMeasurer()

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wPx = with(density) { maxWidth.toPx() }
        val geom = remember(wPx, task, density) { Geom(wPx, task, with(density) { 14.dp.toPx() }, with(density) { 8.dp.toPx() }) }
        val heightDp = with(density) { geom.height.toDp() }

        fun ringCenter(s: LeverSlot): Offset {
            val p = neutralS.slots.getValue(s.id)
            return geom.pt(LeverPt(p.x, p.y + LeverLayout.ROPE + RING_DROP))
        }

        fun hitTest(p: Offset): Hit {
            if (p.y >= geom.invTop) {
                val i = ((p.x / geom.slot).toInt()).coerceIn(0, COLS - 1) + ((p.y - geom.invTop) / geom.tileH).toInt() * COLS
                val w = task.inventory.getOrNull(i) ?: return Hit.None
                return if (w.id !in stateS.placed.values) Hit.Inv(w.id) else Hit.None
            }
            val s = geom.s
            var best: Hit = Hit.None
            var bestD = Double.MAX_VALUE
            for (slot in task.freeSlots) {
                val sp = geom.pt(neutralS.slots.getValue(slot.id))
                val id = stateS.placed[slot.id]
                val cy: Float
                val limit: Double
                if (id != null) {
                    val m = task.weight(id)?.mass ?: 1
                    val h = LeverLayout.weightHeight(m).toFloat()
                    cy = sp.y + (ROPE_F + h / 2f) * s
                    limit = maxOf(h / 2.0 + ROPE_F / 2.0, 5.0)
                } else {
                    cy = ringCenter(slot).y
                    limit = 5.5
                }
                val d = StrictMath.hypot((p.x - sp.x).toDouble(), (p.y - cy).toDouble()) / s
                if (d <= limit && d < bestD) {
                    bestD = d
                    best = if (id != null) Hit.Placed(slot.id) else Hit.Empty(slot.id)
                }
            }
            if (best !is Hit.None) return best
            for (b in task.beams) if (b.movable) {
                val c = neutralS.pivots[b.id]
                val cur = stateS.pivotOf(task, b.id)
                for (q in b.pivots) {
                    val o = geom.pt(LeverPt(c.x + (q - cur) * LeverLayout.U, c.y - 4.6))
                    val d = StrictMath.hypot((p.x - o.x).toDouble(), (p.y - o.y).toDouble()) / s
                    if (d <= 4.2 && d < bestD) { bestD = d; best = Hit.Pivot(b.id, q) }
                }
            }
            return best
        }

        fun nearestSlot(center: Offset): LeverSlot? {
            var best: LeverSlot? = null
            var bestD = SNAP
            for (slot in task.freeSlots) {
                val c = ringCenter(slot)
                val d = StrictMath.hypot((center.x - c.x).toDouble(), (center.y - c.y).toDouble()) / geom.s
                if (d <= bestD) { bestD = d; best = slot }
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
                        var dragWeight: String? = null
                        var origin: Int? = null
                        var last = start
                        fun finish(commit: Boolean) {
                            val w = dragWeight
                            if (dragging && w != null) {
                                val target = if (commit) nearestSlot(drag?.center ?: last) else null
                                drag = null
                                if (target != null) {
                                    if (!onTryPlaceS(w, target.id)) origin?.let { onTryPlaceS(w, it) }
                                } else if (!commit) origin?.let { onTryPlaceS(w, it) }
                            } else if (commit) {
                                when (hit) {
                                    is Hit.Inv -> onSelectS(if (selectedS == hit.id) null else hit.id)
                                    is Hit.Empty -> {
                                        val sel = selectedS
                                        if (sel != null) onTryPlaceS(sel, hit.slot) else onSelectS(null)
                                    }
                                    is Hit.Placed -> {
                                        val sel = selectedS
                                        if (sel != null) onTryPlaceS(sel, hit.slot) else onRemoveS(hit.slot)
                                    }
                                    is Hit.Pivot -> { onSelectS(null); onMovePivotS(hit.beam, hit.x) }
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
                                    is Hit.Inv -> { dragging = true; dragWeight = hit.id; onSelectS(null) }
                                    is Hit.Placed -> {
                                        dragging = true
                                        dragWeight = stateS.placed[hit.slot]
                                        origin = hit.slot
                                        onRemoveS(hit.slot)
                                    }
                                    else -> Unit
                                }
                            }
                            if (dragging) {
                                ch.consume()
                                val w = dragWeight ?: continue
                                val ghost = Offset(ch.position.x, ch.position.y - 9f * geom.s)
                                val near = nearestSlot(ghost)
                                drag = Drag(w, if (near != null) ringCenter(near) else ghost)
                            }
                        }
                    }
                },
        ) {
            val s = geom.s
            val u = LeverLayout.U.toFloat()
            val t = timeSec().toDouble()
            val g = if (solved) LeverLayout.geometry(task, state) { b -> LeverLayout.swing(t, task.depth(b)) } else neutral
            val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))

            // Field
            drawRoundRect(colors.cardBrush, Offset.Zero, Size(geom.w, geom.fieldH), CornerRadius(16.dp.toPx()))
            drawRoundRect(colors.cardBorder, Offset.Zero, Size(geom.w, geom.fieldH), CornerRadius(16.dp.toPx()), style = Stroke(1.dp.toPx()))

            val standing = task.beams.size == 1
            val ringAlpha = if (active != null) 0.85f else 0.6f

            if (standing) {
                // Single lever: a solid support stands under the beam; its apex is exactly the pivot
                val pv0 = g.pivots[0].let { geom.pt(it) }
                val groundY = pv0.y + 17f * s
                val half = 4.6f * s
                val foot = half + 0.6f * s
                drawLine(LeverLooks.support.edge, Offset(pv0.x - foot, groundY), Offset(pv0.x + foot, groundY), 1.6f * s, StrokeCap.Round)
                drawLine(LeverLooks.shine, Offset(pv0.x - foot, groundY - 0.4f * s), Offset(pv0.x + foot, groundY - 0.4f * s), 0.5f * s, StrokeCap.Round)
                val tri = Path().apply {
                    moveTo(pv0.x, pv0.y)
                    lineTo(pv0.x + half, groundY - 0.8f * s)
                    lineTo(pv0.x - half, groundY - 0.8f * s)
                    close()
                }
                drawPath(Brush.horizontalGradient(listOf(LeverLooks.support.body, LeverLooks.support.body.copy(alpha = 0.78f)), pv0.x - half, pv0.x + half), tri)
                drawPath(tri, LeverLooks.support.edge, style = Stroke(0.9f * s, join = StrokeJoin.Round))
                drawLine(LeverLooks.shine.copy(alpha = 0.7f), Offset(pv0.x - 0.6f * s, pv0.y + 4f * s), Offset(pv0.x - half * 0.55f, groundY - 2.5f * s), 0.6f * s, StrokeCap.Round)
                drawCircle(LeverLooks.support.edge, 0.7f * s, Offset(pv0.x, groundY - 3.2f * s))
            } else {
                // Hanging system: ceiling rail over every place the top beam can hang from
                val root = task.beams[0]
                val rootP = neutral.pivots[0]
                val rootCur = state.pivotOf(task, 0)
                val railL = geom.pt(LeverPt(rootP.x + (root.pivots.min() - rootCur) * LeverLayout.U - 4, 0.0))
                val railR = geom.pt(LeverPt(rootP.x + (root.pivots.max() - rootCur) * LeverLayout.U + 4, 0.0))
                drawLine(LeverLooks.beam.edge, railL, railR, 2.6f * s, StrokeCap.Round)
                drawLine(LeverLooks.beam.body, railL, railR, 1.4f * s, StrokeCap.Round)
            }

            for (beam in task.beams) {
                val p = state.pivotOf(task, beam.id)
                val a = if (solved) LeverLayout.swing(t, task.depth(beam.id)) else 0.0
                val dx = cos(a).toFloat(); val dy = sin(a).toFloat()
                val pv = geom.pt(g.pivots[beam.id])
                fun at(k: Double) = Offset(pv.x + (k.toFloat() - p) * u * s * dx, pv.y + (k.toFloat() - p) * u * s * dy)
                val nx = -dy; val ny = dx
                if (!standing) {
                    // Hanger rod from the rail or from the parent's mark down to the hinge, with an eye at the upper end
                    val top = task.parentSlot(beam.id)?.let { geom.pt(g.slots.getValue(it.id)) } ?: Offset(pv.x, geom.pt(LeverPt(0.0, 0.0)).y)
                    drawLine(LeverLooks.support.edge, top, pv, 1.3f * s, StrokeCap.Round)
                    drawLine(LeverLooks.support.body, top, pv, 0.7f * s, StrokeCap.Round)
                    drawCircle(LeverLooks.support.edge, 1.1f * s, top, style = Stroke(0.6f * s))
                }
                // Beam: outline, pastel body and a light top edge
                val l = at(0.0); val r = at(beam.length.toDouble())
                drawLine(if (solved) colors.success else LeverLooks.beam.edge, l, r, 5.6f * s, StrokeCap.Round)
                drawLine(LeverLooks.beam.body, l, r, 4.4f * s, StrokeCap.Round)
                drawLine(LeverLooks.shine, Offset(l.x - nx * 1.2f * s, l.y - ny * 1.2f * s), Offset(r.x - nx * 1.2f * s, r.y - ny * 1.2f * s), 1.1f * s, StrokeCap.Round)
                for (k in 0..beam.length) {
                    val m = at(k.toDouble())
                    drawCircle(LeverLooks.hole, 0.85f * s, m)
                    drawLine(LeverLooks.beam.edge.copy(alpha = 0.75f), Offset(m.x + nx * 3.2f * s, m.y + ny * 3.2f * s), Offset(m.x + nx * 4.4f * s, m.y + ny * 4.4f * s), 0.5f * s)
                }
                // Hinge at the pivot
                drawCircle(LeverLooks.support.body, 2.2f * s, pv)
                drawCircle(LeverLooks.support.edge, 2.2f * s, pv, style = Stroke(0.7f * s))
                drawCircle(LeverLooks.hole, 0.8f * s, pv)
                // Possible supports: the same neutral marks for every option
                if (beam.movable) for (q in beam.pivots) {
                    val m = at(q.toDouble())
                    val c = Offset(m.x - nx * 4.6f * s, m.y - ny * 4.6f * s)
                    drawCircle(onBg.copy(alpha = ringAlpha), 1.6f * s, c, style = Stroke(1.5.dp.toPx(), pathEffect = dash))
                }
            }

            // Weights and empty seats
            for (slot in task.slots) {
                if (slot.kind == LeverSlotKind.LINK) continue
                val sp = geom.pt(g.slots.getValue(slot.id))
                val mass: Int
                val look: LeverLook
                if (slot.kind == LeverSlotKind.FIXED) { mass = slot.mass; look = LeverLooks.steel }
                else {
                    val id = state.placed[slot.id]
                    if (id == null) {
                        val c = Offset(sp.x, sp.y + (ROPE_F + DROP_F) * s)
                        val ring = onBg.copy(alpha = if (active != null) 0.8f else 0.55f)
                        drawCircle(ring, 3f * s, c, style = Stroke(if (active != null) 2.5.dp.toPx() else 1.5.dp.toPx(), pathEffect = dash))
                        if (hint is LeverAction.Place && hint.slotId == slot.id) drawCircle(colors.gold.copy(alpha = pulse), 3.8f * s, c, style = Stroke(3.dp.toPx()))
                        continue
                    }
                    mass = task.weight(id)?.mass ?: 1
                    look = LeverLooks.copper
                }
                drawWeight(measurer, mass, sp.x, sp.y, s, look, 1f, rope = true)
                if (hint is LeverAction.Remove && hint.slotId == slot.id) {
                    val hh = LeverLayout.weightHeight(mass).toFloat()
                    drawCircle(colors.gold.copy(alpha = pulse), (hh / 2f + 1.5f) * s, Offset(sp.x, sp.y + (ROPE_F + hh / 2f) * s), style = Stroke(3.dp.toPx()))
                }
            }
            if (hint is LeverAction.MovePivot) {
                val beam = task.beams[hint.beam]
                val p = state.pivotOf(task, hint.beam)
                val pv = geom.pt(g.pivots[hint.beam])
                val c = Offset(pv.x + (hint.x - p) * u * s, pv.y - 4.6f * s)
                if (beam.movable) drawCircle(colors.gold.copy(alpha = pulse), 2.3f * s, c, style = Stroke(3.dp.toPx()))
            }

            // Inventory: static tiles, a used weight leaves an empty placeholder so nothing is rearranged
            val usedIds = state.placed.values.toSet()
            val corner = CornerRadius(10.dp.toPx())
            val pad = 3.dp.toPx()
            val band = 20.dp.toPx()
            val previewScale = (geom.tileH - 2 * pad - band - 8.dp.toPx()) / (LeverLayout.weightHeight(12).toFloat() + 2f)
            task.inventory.forEachIndexed { i, w ->
                val o = geom.tileOrigin(i)
                val tl = Offset(o.x + pad, o.y + pad)
                val ts = Size(geom.slot - 2 * pad, geom.tileH - 2 * pad)
                val c = Offset(o.x + geom.slot / 2f, o.y + pad + band + (geom.tileH - 2 * pad - band) / 2f)
                drawRoundRect(onBg.copy(alpha = 0.08f), tl, ts, corner)
                drawRoundRect(colors.cardBorder, tl, ts, corner, style = Stroke(1.dp.toPx()))
                if (w.id !in usedIds) {
                    val dragged = drag?.weightId == w.id
                    drawWeight(measurer, w.mass, c.x, c.y - LeverLayout.weightHeight(w.mass).toFloat() * previewScale / 2f, previewScale, LeverLooks.copper, if (dragged) 0.3f else 1f, rope = false)
                    if (selected == w.id) drawRoundRect(colors.gold, tl, ts, corner, style = Stroke(2.5.dp.toPx()))
                } else {
                    drawRoundRect(onBg.copy(alpha = 0.25f), tl, ts, corner, style = Stroke(1.dp.toPx(), pathEffect = dash))
                }
                if (hint is LeverAction.Place && hint.weightId == w.id) drawRoundRect(colors.gold.copy(alpha = pulse), tl, ts, corner, style = Stroke(3.dp.toPx()))
                letterLabel(measurer, ('A' + i).toString(), Offset(tl.x + 8.dp.toPx(), tl.y + 3.dp.toPx()), colors.gold)
            }

            // Dragged weight
            drag?.let { d ->
                val m = task.weight(d.weightId)?.mass ?: 1
                drawWeight(measurer, m, d.center.x, d.center.y - LeverLayout.weightHeight(m).toFloat() * s / 2f, s, LeverLooks.copper, 0.9f, rope = false)
            }
        }
    }
}

/** A mechanical weight with a hanging ring and a tapered body; its size grows with the mass, the number stays the exact value. */
internal fun DrawScope.drawWeight(measurer: TextMeasurer, mass: Int, cx: Float, top: Float, s: Float, look: LeverLook, alpha: Float, rope: Boolean) {
    val w = LeverLayout.weightWidth(mass).toFloat() * s
    val h = LeverLayout.weightHeight(mass).toFloat() * s
    val y0 = if (rope) top + LeverLayout.ROPE.toFloat() * s else top
    val ringR = 1.3f * s
    if (rope) drawLine(look.edge.copy(alpha = alpha), Offset(cx, top), Offset(cx, y0 - ringR), 0.7f * s)
    drawCircle(look.edge.copy(alpha = alpha), ringR, Offset(cx, y0 - ringR * 0.2f), style = Stroke(0.7f * s))
    val inset = w * 0.14f
    val body = Path().apply {
        moveTo(cx - w / 2f + inset, y0)
        lineTo(cx + w / 2f - inset, y0)
        lineTo(cx + w / 2f, y0 + h)
        lineTo(cx - w / 2f, y0 + h)
        close()
    }
    drawPath(body, Brush.verticalGradient(listOf(look.body.copy(alpha = alpha), look.body.copy(alpha = alpha * 0.82f)), y0, y0 + h))
    drawPath(body, look.edge.copy(alpha = alpha), style = Stroke(0.8f * s, join = StrokeJoin.Round))
    drawLine(LeverLooks.shine.copy(alpha = alpha * 0.8f), Offset(cx - w / 2f + inset + 0.9f * s, y0 + 1.0f * s), Offset(cx - w / 2f + 1.3f * s, y0 + h - 1.2f * s), 0.6f * s, StrokeCap.Round)
    val layout = measurer.measure(mass.toString(), TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold))
    drawText(layout, color = LeverLooks.ink.copy(alpha = alpha), topLeft = Offset(cx - layout.size.width / 2f, y0 + h * 0.55f - layout.size.height / 2f))
}

/** Plain bold letter in its own band of the card, in the Visual Logic answer style (gold, no ring), so it never touches the weight. */
private fun DrawScope.letterLabel(measurer: TextMeasurer, letter: String, topLeft: Offset, color: Color) {
    val layout = measurer.measure(letter, TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold))
    drawText(layout, color = color, topLeft = topLeft)
}
