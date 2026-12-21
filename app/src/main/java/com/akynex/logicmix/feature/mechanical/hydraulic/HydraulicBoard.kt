package com.akynex.logicmix.feature.mechanical.hydraulic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.mechanical.hydraulic.HydKind
import com.akynex.logicmix.domain.mechanical.hydraulic.HydState
import com.akynex.logicmix.domain.mechanical.hydraulic.HydTask
import com.akynex.logicmix.domain.mechanical.hydraulic.HydraulicPhysics
import com.akynex.logicmix.domain.mechanical.hydraulic.Rat
import kotlin.math.floor

/**
 * Display-only board of a hydraulic task: every picture is computed from the same exact model as the check (levels per stroke
 * come from [HydraulicPhysics]); doubles are used only to draw. [progress] runs 0..1 after "Check" and plays the computed result.
 * Nothing here marks the setting as right or wrong before that.
 */
@Composable
fun HydraulicBoard(task: HydTask, state: HydState, progress: () -> Float, description: String, closedText: String, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val colors = LogicMixTokens.colors
    val strokes = remember(task) { HydraulicPhysics.showStrokes(task).coerceAtLeast(1) }
    val levels = remember(task) { (0..strokes).map { k -> HydraulicPhysics.levelsAfter(task, k).mapIndexed { i, l -> (l / task.vessels[i].capacity).toDouble().toFloat() } } }
    val ink = if (colors.isDark) Color(0xFFE8F1F6) else Color(0xFF16324A)
    Canvas(modifier.fillMaxWidth().aspectRatio(1.1f).semantics { contentDescription = description }) {
        val w = size.width
        val h = size.height
        drawRoundRect(colors.cardBrush, Offset.Zero, size, CornerRadius(16.dp.toPx()))
        drawRoundRect(colors.cardBorder, Offset.Zero, size, CornerRadius(16.dp.toPx()), style = Stroke(1.5.dp.toPx()))
        val ts = (w / density) / 360f * 11f
        val t = progress()
        when (task.kind) {
            HydKind.FILL_FORECAST, HydKind.EVENT_ORDER -> drawFill(task, levels, strokes, t, measurer, ink, ts)
            HydKind.PISTON_AREA -> drawPiston(task, state, t, measurer, ink, ts)
            else -> drawDrives(task, state, t, measurer, ink, ts, closedText)
        }
    }
}

private fun Rat.f(): Float = toDouble().toFloat()

private fun DrawScope.drawFill(task: HydTask, levels: List<List<Float>>, strokes: Int, t: Float, m: TextMeasurer, ink: Color, ts: Float) {
    val w = size.width
    val h = size.height
    val n = task.vessels.size
    val pos = t * strokes
    val k = floor(pos).toInt().coerceIn(0, strokes)
    val frac = if (k >= strokes) 0f else pos - k
    val nextK = (k + 1).coerceAtMost(strokes)
    val manifoldY = h * 0.36f
    val pumpX = w * 0.04f
    val pumpW = w * 0.16f
    val pumpTop = h * 0.08f
    val pumpH = h * 0.24f
    // pump: its piston goes down during every stroke
    cylinder(pumpX, pumpTop, pumpW, pumpH, 0.55f)
    piston(pumpX + pumpW / 2, pumpTop + pumpH * (0.2f + 0.45f * (if (t > 0f && t < 1f) frac else 0f)), pumpW * 0.8f, pumpH * 0.2f)
    label(m, "${task.pump.label()} cm³", pumpX + pumpW / 2, pumpTop + pumpH + ts * 1.6f, ink, ts)
    val firstX = w * 0.30f
    val colW = (w * 0.68f) / n
    pipe(Offset(pumpX + pumpW, pumpTop + pumpH * 0.8f), Offset(w * 0.24f, manifoldY), h * 0.03f, t > 0f)
    pipe(Offset(w * 0.24f, manifoldY), Offset(firstX + colW * (n - 0.5f), manifoldY), h * 0.03f, t > 0f)
    val open = HydraulicPhysics.openAt(task, (k + 1).coerceAtLeast(1))
    task.vessels.forEachIndexed { i, v ->
        val cx = firstX + colW * (i + 0.5f)
        val cw = colW * 0.55f
        val top = h * 0.56f
        val ch = h * 0.34f
        pipe(Offset(cx, manifoldY), Offset(cx, top), h * 0.025f, t > 0f && v.id in open)
        val level = levels[k][i] + (levels[nextK][i] - levels[k][i]) * frac
        cylinder(cx - cw / 2, top, cw, ch, if (t > 0f) level else levels[0][i])
        valve(Offset(cx, h * 0.46f), ts * 1.3f, v.id in open)
        label(m, "+${v.rate.label()}", cx + ts * 3.2f, h * 0.46f, ink, ts)
        label(m, "${v.capacity.label()} cm³", cx, top - ts * 0.9f, ink, ts)
        label(m, v.initial.label(), cx, top + ch - ts, ink.copy(alpha = 0.9f), ts)
        label(m, ('A' + i).toString(), cx, h * 0.96f, HydLooks.gold, ts * 1.2f)
    }
}

private fun DrawScope.drawPiston(task: HydTask, state: HydState, t: Float, m: TextMeasurer, ink: Color, ts: Float) {
    val w = size.width
    val h = size.height
    val drive = task.drives.first()
    val p = task.pressures.first()
    val maxArea = task.areas.maxOrNull() ?: Rat.ONE
    val area = task.areas.getOrNull(state.choice)
    val shown = area ?: task.areas.minOrNull() ?: Rat.ONE
    val cw = w * 0.14f + w * 0.26f * (shown / maxArea).f()
    val cx = w * 0.64f
    val top = h * 0.40f
    val ch = h * 0.50f
    // pressure source and liquid supply
    drawCircle(HydLooks.brass[1], w * 0.09f, Offset(w * 0.16f, h * 0.2f))
    drawCircle(HydLooks.pipeEdge, w * 0.09f, Offset(w * 0.16f, h * 0.2f), style = Stroke(3f))
    label(m, "p=${p.label()}", w * 0.16f, h * 0.2f, Color.White, ts)
    cylinder(w * 0.08f, h * 0.52f, w * 0.16f, h * 0.38f, 1f)
    label(m, "${task.supply.label()} cm³", w * 0.16f, h * 0.52f + h * 0.19f, Color.White, ts)
    pipe(Offset(w * 0.16f, h * 0.29f), Offset(w * 0.16f, h * 0.52f), h * 0.025f, t > 0f)
    pipe(Offset(w * 0.24f, h * 0.88f), Offset(cx, h * 0.88f), h * 0.025f, t > 0f)
    val stroke = drive.stroke.f()
    val scaleY = ch * 0.5f / stroke
    var lift = 0f
    if (area != null && t > 0f) {
        val force = HydraulicPhysics.force(p, area) >= drive.load
        val reach = if (force) minOf(drive.stroke, task.supply / area) else Rat.ZERO
        lift = reach.f() * scaleY * t
    }
    cylinder(cx - cw / 2, top, cw, ch, 0.12f + 0.3f * (lift / (ch * 0.5f)).coerceIn(0f, 1f))
    val headY = top + ch * 0.62f - lift
    piston(cx, headY, cw, ch * 0.35f)
    weight(cx, headY - ch * 0.35f, cw * 0.8f, ts * 3.2f, "${drive.load.label()} N", m, ts)
    // target height
    val goalY = top + ch * 0.62f - drive.stroke.f() * scaleY
    drawLine(HydLooks.gold, Offset(cx - cw * 0.75f, goalY), Offset(cx + cw * 0.75f, goalY), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
    label(m, "x=${drive.stroke.label()} cm", cx + cw * 0.75f + ts * 2.6f, goalY, HydLooks.gold, ts)
    label(m, if (area != null) "S=${area.label()} cm²" else "S=?", cx, top + ch + ts * 1.2f, ink, ts)
}

private fun DrawScope.drawDrives(task: HydTask, state: HydState, t: Float, m: TextMeasurer, ink: Color, ts: Float, closedText: String) {
    val w = size.width
    val h = size.height
    val n = task.drives.size
    val report = HydraulicPhysics.drives(task, state.modes)
    val used = report.volume.f()
    val supply = task.supply.f()
    // reservoir
    cylinder(w * 0.04f, h * 0.22f, w * 0.13f, h * 0.62f, ((supply - used * t) / supply).coerceIn(0f, 1f))
    label(m, "${task.supply.label()} cm³", w * 0.105f, h * 0.88f, ink, ts)
    val manifoldY = h * 0.18f
    val firstX = w * 0.26f
    val colW = (w * 0.72f) / n
    pipe(Offset(w * 0.105f, h * 0.22f), Offset(w * 0.105f, manifoldY), h * 0.03f, t > 0f)
    pipe(Offset(w * 0.105f, manifoldY), Offset(firstX + colW * (n - 0.5f), manifoldY), h * 0.03f, t > 0f)
    task.drives.forEachIndexed { i, d ->
        val cx = firstX + colW * (i + 0.5f)
        val cw = colW * (0.35f + 0.1f * d.area.f() / 5f)
        val mode = state.modes.getOrElse(i) { 0 }
        val top = h * 0.40f
        val ch = h * 0.40f
        pipe(Offset(cx, manifoldY), Offset(cx, top), h * 0.025f, t > 0f && report.moved[i])
        valve(Offset(cx, h * 0.29f), ts * 1.3f, mode > 0)
        label(m, if (mode > 0) "p=${task.pressures[mode - 1].label()}" else closedText, cx, h * 0.355f, if (mode > 0) HydLooks.gold else ink.copy(alpha = 0.7f), ts)
        val stroke = d.stroke.f()
        val scale = ch * 0.5f / maxOf(stroke, 1f)
        val lift = if (report.moved[i]) stroke * scale * t else 0f
        cylinder(cx - cw / 2, top, cw, ch, 0.15f + (if (report.moved[i]) 0.45f * t else 0f))
        val headY = top + ch * 0.65f - lift
        piston(cx, headY, cw, ch * 0.3f)
        weight(cx, headY - ch * 0.3f, cw * 0.85f, ts * 2.8f, "${d.load.label()} N", m, ts)
        val goalY = top + ch * 0.65f - stroke * scale
        drawLine(HydLooks.gold.copy(alpha = if (d.required) 1f else 0.35f), Offset(cx - cw * 0.7f, goalY), Offset(cx + cw * 0.7f, goalY), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
        label(m, "S=${d.area.label()} · x=${d.stroke.label()}", cx, top + ch + ts * 1.1f, ink, ts)
        d.maxForce?.let { label(m, "F≤${it.label()}", cx, top + ch + ts * 2.6f, ink.copy(alpha = 0.8f), ts) }
        label(m, ('A' + i).toString(), cx, h * 0.96f, HydLooks.gold, ts * 1.2f)
    }
    task.budget?.let { label(m, "W≤${it.label()} N·cm", w * 0.62f, h * 0.06f, HydLooks.gold, ts * 1.1f) }
}
