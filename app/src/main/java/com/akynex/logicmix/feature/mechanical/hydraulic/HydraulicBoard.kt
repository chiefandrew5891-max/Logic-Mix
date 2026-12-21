package com.akynex.logicmix.feature.mechanical.hydraulic

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.sp
import com.akynex.logicmix.domain.help.loc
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
import com.akynex.logicmix.domain.mechanical.hydraulic.HydraulicGeometry
import com.akynex.logicmix.domain.mechanical.hydraulic.HydraulicPhysics
import com.akynex.logicmix.domain.mechanical.hydraulic.Rat
import kotlin.math.floor

/** The scene is drawn slightly smaller than the frame so outlines and plates at its edges are never cut at zoom 1x. */
private const val SCENE_INSET = 0.96f

/** Localized units of the drawing. */
class HydUnits(lang: String) {
    val cm = CM[lang]
    val cm2 = "$cm²"
    val cm3 = "$cm³"
    val n = N[lang]
    val work = "$n·$cm"
    val perStroke = PER_STROKE[lang]
    val supply = SUPPLY[lang]
    val capacity = CAPACITY[lang]
    val supplyTitle = supply.replaceFirstChar { it.uppercase() } + ":"

    private companion object {
        val CM = loc("cm", "см", "см", "cm", "cm", "cm", "cm")
        val PER_STROKE = loc("per stroke", "за хід", "за ход", "a colpo", "por carrera", "pro Hub", "par course")
        val SUPPLY = loc("supply", "запас", "запас", "scorta", "reserva", "Vorrat", "réserve")
        val CAPACITY = loc("capacity", "місткість", "ёмкость", "capacità", "capacidad", "Fassung", "capacité")
        val N = loc("N", "Н", "Н", "N", "N", "N", "N")
    }
}

/** Positions of the valves and pressure selectors of a drive scheme; the same numbers are used to draw and to hit-test. */
internal class DriveLayout(val w: Float, val h: Float, val n: Int) {
    val unit = w / 360f
    val firstX = w * 0.27f
    val colW = w * 0.71f / n
    val valveY = h * 0.775f
    val manifoldY = h * 0.85f
    val radius = unit * 10f
    fun cx(i: Int) = firstX + colW * (i + 0.5f)
    fun valve(i: Int) = Offset(cx(i), valveY)
    fun chip(i: Int) = Rect(cx(i) + radius * 2.4f, valveY - unit * 13f, cx(i) + radius * 2.4f + unit * 34f, valveY + unit * 13f)
    fun hitValve(p: Offset, i: Int) = (p - valve(i)).getDistance() <= unit * 17f
    fun hitChip(p: Offset, i: Int) = chip(i).inflate(unit * 6f).contains(p)
}

/**
 * Board of a hydraulic task inside a fixed, clipped frame: every picture is computed from the same exact model as the check
 * (doubles are used only to draw). Pinch zooms 1x-3x and one finger pans the zoomed scheme; touches are mapped back to scene
 * coordinates, and a tap never fires during or after a two-finger gesture. [progress] runs 0..1 after "Check" and plays the
 * computed result. For drive tasks ([interactive]) a tap on a valve calls [onToggle] and a tap on its selector [onPressure];
 * both only change the mechanical setting and never reveal whether it is right.
 */
@Composable
fun HydraulicBoard(
    task: HydTask,
    state: HydState,
    progress: () -> Float,
    description: String,
    units: HydUnits,
    closedText: String,
    resetText: String,
    interactive: Boolean,
    onToggle: (Int) -> Unit,
    onPressure: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val colors = LogicMixTokens.colors
    val strokes = remember(task) { HydraulicPhysics.showStrokes(task).coerceAtLeast(1) }
    val levels = remember(task) { (0..strokes).map { k -> HydraulicPhysics.levelsAfter(task, k).mapIndexed { i, l -> (l / task.vessels[i].capacity).toDouble().toFloat() } } }
    val ink = if (colors.isDark) Color(0xFFE8F1F6) else Color(0xFF16324A)
    val driveKind = task.kind == HydKind.DRIVE_PLAN || task.kind == HydKind.ENERGY_BUDGET
    // the handle turns 90 degrees into the picture when a valve is closed
    val closedAnim = if (driveKind) task.drives.indices.map { i -> animateFloatAsState(if (state.modes.getOrElse(i) { 0 } > 0) 0f else 1f, tween(280), label = "valve$i").value } else emptyList()
    var zoom by remember(task) { mutableFloatStateOf(1f) }
    var tx by remember(task) { mutableFloatStateOf(0f) }
    var ty by remember(task) { mutableFloatStateOf(0f) }
    val stateNow by rememberUpdatedState(state)
    val toggleNow by rememberUpdatedState(onToggle)
    val pressureNow by rememberUpdatedState(onPressure)
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.fillMaxWidth().aspectRatio(1.1f).clip(shape).background(colors.cardBrush).border(1.5.dp, colors.cardBorder, shape)
            .semantics { contentDescription = description }
            .pointerInput(task, interactive) {
                val w = size.width.toFloat()
                val h = size.height.toFloat()
                fun clampT() {
                    tx = tx.coerceIn(w - w * zoom, 0f)
                    ty = ty.coerceIn(h - h * zoom, 0f)
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var multi = false
                    var moved = false
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.count { it.pressed } >= 2) {
                            multi = true
                            val c = event.calculateCentroid()
                            val z0 = zoom
                            val z1 = (z0 * event.calculateZoom()).coerceIn(1f, 3f)
                            val pan = event.calculatePan()
                            val sx = (c.x - tx) / z0
                            val sy = (c.y - ty) / z0
                            zoom = z1
                            tx = c.x - sx * z1 + pan.x
                            ty = c.y - sy * z1 + pan.y
                            clampT()
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (!multi) {
                            val ch = event.changes.first()
                            if (!moved && (ch.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                            if (moved) {
                                if (zoom > 1f) {
                                    val d = ch.positionChange()
                                    tx += d.x
                                    ty += d.y
                                    clampT()
                                }
                                ch.consume()
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    if (!multi && !moved && interactive && driveKind) {
                        val c = Offset(w / 2f, h / 2f)
                        val p = Offset((down.position.x - tx) / zoom, (down.position.y - ty) / zoom).let { c + (it - c) / SCENE_INSET }
                        val lay = DriveLayout(w, h, task.drives.size)
                        for (i in task.drives.indices) {
                            if (lay.hitValve(p, i)) { toggleNow(i); break }
                            if (lay.hitChip(p, i)) { pressureNow(i); break }
                        }
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val ts = (size.width / density) / 360f * 11f
            val t = progress()
            val center = Offset(size.width / 2f, size.height / 2f)
            withTransform({ translate(tx, ty); scale(zoom, zoom, Offset.Zero); scale(SCENE_INSET, SCENE_INSET, center) }) {
                when (task.kind) {
                    HydKind.FILL_FORECAST, HydKind.EVENT_ORDER -> drawFill(task, levels, strokes, t, measurer, ink, ts, units, colors.isDark)
                    HydKind.PISTON_AREA -> drawPiston(task, stateNow, t, measurer, ink, ts, units, colors.isDark)
                    else -> drawDrives(task, stateNow, t, closedAnim, measurer, ink, ts, units, closedText, colors.isDark)
                }
            }
        }
        if (zoom > 1.02f) {
            Text(
                resetText,
                fontSize = 13.sp,
                color = ink,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).clip(RoundedCornerShape(10.dp)).background(colors.cardBorder.copy(alpha = 0.55f))
                    .clickable { zoom = 1f; tx = 0f; ty = 0f }.padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

/** Capacity above the tank (large, bold) and the supply on a plate inside it. */
private fun DrawScope.tankLabels(m: TextMeasurer, c: Float, top: Float, h: Float, cap: Rat, supply: Rat, un: HydUnits, ink: Color, ts: Float) {
    val tpx = ts.sp.toPx()
    label(m, "${cap.label()} ${un.cm3}", c, top - tpx * 1.5f, ink, ts * 1.5f, bold = true)
    plateLabel(m, listOf(un.supplyTitle, "${supply.label()} ${un.cm3}"), c, top + h * 0.5f, HydLooks.gold, ts)
}

private fun Rat.f(): Float = toDouble().toFloat()

private fun DrawScope.drawFill(task: HydTask, levels: List<List<Float>>, strokes: Int, t: Float, m: TextMeasurer, ink: Color, ts: Float, un: HydUnits, dark: Boolean) {
    val w = size.width
    val h = size.height
    val u = w / 360f
    val n = task.vessels.size
    val pos = t * strokes
    val k = floor(pos).toInt().coerceIn(0, strokes)
    val frac = if (k >= strokes) 0f else pos - k
    val nextK = (k + 1).coerceAtMost(strokes)
    val manifoldY = h * 0.85f
    val bottomY = h * 0.66f
    val running = t > 0f && t < 1f
    // all vessels and the tank share one volume scale: heights follow capacities, widths the common diameter
    val supply = HydraulicGeometry.supply(task)
    val cap = HydraulicGeometry.tankCapacity(supply)
    val tpx = ts.sp.toPx()
    val firstX = w * 0.38f
    val colW = (w * 0.60f) / n
    val geo = HydraulicGeometry.fill(
        task.vessels.map { it.capacity.toDouble() }, cap.toDouble(),
        tankWidth = (w * 0.21f).toDouble(), tankMaxHeight = (h * 0.50f).toDouble(), vesselMaxHeight = (h * 0.38f).toDouble(),
        minWidth = (colW * 0.30f).toDouble(), maxWidth = (colW * 0.62f).toDouble(),
    )
    val tankW = geo.tank.width.toFloat()
    val tankH = geo.tank.height.toFloat()
    val tankX = w * 0.02f
    val tankC = tankX + tankW / 2
    val pumpC = Offset(w * 0.30f, manifoldY)
    val net = PipeNet(h * 0.03f).add(Offset(tankC, bottomY), Offset(tankC, manifoldY), Offset(firstX + colW * (n - 0.5f), manifoldY))
    task.vessels.forEachIndexed { i, _ -> net.add(Offset(firstX + colW * (i + 0.5f), manifoldY), Offset(firstX + colW * (i + 0.5f), bottomY)) }
    val open = HydraulicPhysics.openAt(task, (k + 1).coerceAtLeast(1))
    val flowing = if (running) buildSet { add(0); task.vessels.forEachIndexed { i, v -> if (v.id in open) add(i + 1) } } else emptySet()
    drawPipeNet(net, flowing, t * strokes * 2f, dark)
    // tank with a bottom outlet: its level falls by what the pump has delivered; the pump is the only source of pressure on the line
    val tankFill = if (t > 0f) ((supply.f() - task.pump.f() * pos) / cap.f()).coerceIn(0f, 1f) else HydraulicGeometry.fillFraction(supply, cap).toFloat()
    cylinder(tankX, bottomY - tankH, tankW, tankH, tankFill)
    tankLabels(m, tankC, bottomY - tankH, tankH, cap, supply, un, ink, ts)
    val pr = u * (12f + 2f * (if (running) 1f - frac else 0f))
    drawCircle(Brush.radialGradient(HydLooks.brass, pumpC - Offset(u * 4f, u * 4f), u * 20f), pr, pumpC)
    drawCircle(HydLooks.pipeEdge, pr, pumpC, style = Stroke(2f))
    label(m, "P", pumpC.x, pumpC.y, HydLooks.pipeEdge, ts * 1.1f)
    label(m, "${task.pump.label()} ${un.cm3}", pumpC.x, pumpC.y + u * 14f + tpx * 1.2f, ink, ts)
    label(m, un.perStroke, pumpC.x, pumpC.y + u * 14f + tpx * 2.7f, ink.copy(alpha = 0.8f), ts * 0.9f)
    task.vessels.forEachIndexed { i, v ->
        val cx = firstX + colW * (i + 0.5f)
        val box = geo.vessels[i]
        val cw = box.width.toFloat()
        val vh = box.height.toFloat()
        val vTop = bottomY - vh
        val level = levels[k][i] + (levels[nextK][i] - levels[k][i]) * frac
        cylinder(cx - cw / 2, vTop, cw, vh, if (t > 0f) level else levels[0][i])
        val isOpen = v.id in open
        ballValve(Offset(cx, h * 0.775f), u * 10f, Offset(0f, -1f), Offset(-1f, 0f), if (isOpen) 0f else 1f)
        label(m, "+${v.rate.label()}", cx + u * 30f, h * 0.775f, ink, ts)
        label(m, "${v.capacity.label()} ${un.cm3}", cx, vTop - tpx * 1.5f, ink, ts * 1.25f, bold = true)
        label(m, v.initial.label(), cx, bottomY - minOf(tpx * 2.2f, vh / 2f), Color.White, ts * 1.1f, bold = true)
        label(m, ('A' + i).toString(), cx, h * 0.95f, HydLooks.gold, ts * 1.2f)
    }
}

private fun DrawScope.drawPiston(task: HydTask, state: HydState, t: Float, m: TextMeasurer, ink: Color, ts: Float, un: HydUnits, dark: Boolean) {
    val w = size.width
    val h = size.height
    val u = w / 360f
    val drive = task.drives.first()
    val p = task.pressures.first()
    val maxArea = task.areas.maxOrNull() ?: Rat.ONE
    val area = task.areas.getOrNull(state.choice)
    val shown = area ?: task.areas.minOrNull() ?: Rat.ONE
    val cw = HydraulicGeometry.pistonWidth(shown, maxArea, w * 0.38).toFloat()
    val cx = w * 0.66f
    val top = h * 0.40f
    val ch = h * 0.30f
    val bottom = top + ch
    val manifoldY = h * 0.85f
    // source tank with a bottom intake, a pump and a pipe to the lower pressure chamber
    val tankX = w * 0.02f
    val tankW = w * 0.20f
    val tankTop = h * 0.40f
    val tankH = h * 0.38f
    val tankC = tankX + tankW / 2
    val net = PipeNet(h * 0.03f).add(Offset(tankC, tankTop + tankH), Offset(tankC, manifoldY), Offset(cx, manifoldY), Offset(cx, bottom))
    val stroke = drive.stroke.f()
    val travel = ch * 0.75f
    val scaleY = travel / stroke
    val reach = if (area != null && HydraulicPhysics.force(p, area) >= drive.load) minOf(drive.stroke, task.supply / area) else Rat.ZERO
    val lift = if (t > 0f) reach.f() * scaleY * t else 0f
    drawPipeNet(net, if (t > 0f && t < 1f && lift > 0f) setOf(0) else emptySet(), t * 2f, dark)
    val used = if (area != null && t > 0f) (reach.f() * area.f() * t) else 0f
    val supply = task.supply.f()
    val cap = HydraulicGeometry.tankCapacity(task.supply).f()
    cylinder(tankX, tankTop, tankW, tankH, ((supply - used) / cap).coerceIn(0f, 1f))
    tankLabels(m, tankC, tankTop, tankH, HydraulicGeometry.tankCapacity(task.supply), task.supply, un, ink, ts)
    drawCircle(Brush.radialGradient(HydLooks.brass, Offset(w * 0.3f, manifoldY - u * 4f), u * 20f), u * 13f, Offset(w * 0.33f, manifoldY))
    drawCircle(HydLooks.pipeEdge, u * 13f, Offset(w * 0.33f, manifoldY), style = Stroke(2f))
    label(m, "P", w * 0.33f, manifoldY, HydLooks.pipeEdge, ts * 1.1f)
    label(m, "p = ${p.label()} ${un.n}/${un.cm2}", w * 0.33f, manifoldY + u * 24f, ink, ts)
    val headBase = bottom - h * 0.05f
    val loadRest = top - h * 0.01f
    val loadH = h * 0.07f
    workingCylinder(cx - cw / 2, top, cw, ch, headBase - lift, loadRest - lift - loadH)
    weight(cx, loadRest - lift, cw * 0.8f, loadH, "${drive.load.label()} ${un.n}", m, ts)
    val goalY = loadRest - stroke * scaleY
    drawLine(HydLooks.gold, Offset(cx - cw * 0.75f, goalY), Offset(cx + cw * 0.75f, goalY), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
    label(m, "x = ${drive.stroke.label()} ${un.cm}", cx, goalY - ts * 1.1f, HydLooks.gold, ts)
    label(m, if (area != null) "S = ${area.label()} ${un.cm2}" else "S = ?", cx, manifoldY + u * 24f, ink, ts)
}

private fun DrawScope.drawDrives(task: HydTask, state: HydState, t: Float, closed: List<Float>, m: TextMeasurer, ink: Color, ts: Float, un: HydUnits, closedText: String, dark: Boolean) {
    val w = size.width
    val h = size.height
    val n = task.drives.size
    val lay = DriveLayout(w, h, n)
    val u = lay.unit
    val report = HydraulicPhysics.drives(task, state.modes)
    val used = report.volume.f()
    val supply = task.supply.f()
    val running = t > 0f && t < 1f
    val top = h * 0.40f
    val ch = h * 0.30f
    val bottom = top + ch
    val tankX = w * 0.02f
    val tankW = w * 0.19f
    val tankTop = h * 0.40f
    val tankH = h * 0.38f
    val tankC = tankX + tankW / 2
    // bottom intake from the tank, one common pressure line, and one branch to the lower chamber of every cylinder
    val net = PipeNet(h * 0.03f).add(Offset(tankC, tankTop + tankH), Offset(tankC, lay.manifoldY), Offset(lay.cx(n - 1), lay.manifoldY))
    for (i in 0 until n) net.add(Offset(lay.cx(i), lay.manifoldY), Offset(lay.cx(i), bottom))
    val flowing = if (running) buildSet { if (report.moved.any { it }) add(0); report.moved.forEachIndexed { i, mv -> if (mv) add(i + 1) } } else emptySet()
    drawPipeNet(net, flowing, t * 2f, dark)
    val cap = HydraulicGeometry.tankCapacity(task.supply).f()
    cylinder(tankX, tankTop, tankW, tankH, ((supply - used * t) / cap).coerceIn(0f, 1f))
    tankLabels(m, tankC, tankTop, tankH, HydraulicGeometry.tankCapacity(task.supply), task.supply, un, ink, ts)
    val pumpC = Offset(w * 0.245f, lay.manifoldY)
    drawCircle(Brush.radialGradient(HydLooks.brass, pumpC - Offset(u * 4f, u * 4f), u * 20f), u * 12f, pumpC)
    drawCircle(HydLooks.pipeEdge, u * 12f, pumpC, style = Stroke(2f))
    label(m, "P", pumpC.x, pumpC.y, HydLooks.pipeEdge, ts * 1.1f)
    val maxArea = task.drives.maxOf { it.area }
    val maxStroke = task.drives.maxOf { it.stroke.f() }.coerceAtLeast(1f)
    val scale = ch * 0.75f / maxStroke
    task.drives.forEachIndexed { i, d ->
        val cx = lay.cx(i)
        val cw = HydraulicGeometry.pistonWidth(d.area, maxArea, lay.colW * 0.62).toFloat()
        val mode = state.modes.getOrElse(i) { 0 }
        val stroke = d.stroke.f()
        val lift = if (report.moved[i]) stroke * scale * t else 0f
        val headBase = bottom - h * 0.05f
        val loadRest = top - h * 0.01f
        val loadH = h * 0.07f
        workingCylinder(cx - cw / 2, top, cw, ch, headBase - lift, loadRest - lift - loadH)
        weight(cx, loadRest - lift, cw * 0.9f, loadH, "${d.load.label()} ${un.n}", m, ts)
        val goalY = loadRest - stroke * scale
        drawLine(HydLooks.gold.copy(alpha = if (d.required) 1f else 0.35f), Offset(cx - cw * 0.7f, goalY), Offset(cx + cw * 0.7f, goalY), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
        ballValve(lay.valve(i), lay.radius, Offset(0f, -1f), Offset(-1f, 0f), closed.getOrElse(i) { 1f })
        val chip = lay.chip(i)
        val chipShape = CornerRadius(chip.height / 2f)
        drawRoundRect(if (mode > 0) HydLooks.gold.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.18f), chip.topLeft, chip.size, chipShape)
        drawRoundRect(if (mode > 0) HydLooks.gold else ink.copy(alpha = 0.5f), chip.topLeft, chip.size, chipShape, style = Stroke(1.5f))
        label(m, if (mode > 0) "P=${task.pressures[mode - 1].label()} ▾" else "$closedText ▾", chip.center.x, chip.center.y, if (mode > 0) HydLooks.gold else ink.copy(alpha = 0.8f), ts * 0.95f)
        label(m, "${'A' + i} · S=${d.area.label()} ${un.cm2}", cx, h * 0.915f, ink, ts)
        val sub = "x=${d.stroke.label()} ${un.cm}" + (d.maxForce?.let { " · F≤${it.label()} ${un.n}" } ?: "")
        label(m, sub, cx, h * 0.965f, ink.copy(alpha = 0.85f), ts * 0.95f)
    }
    task.budget?.let { label(m, "W ≤ ${it.label()} ${un.work}", w * 0.62f, h * 0.035f, HydLooks.gold, ts * 1.1f) }
}
