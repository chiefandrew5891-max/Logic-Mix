package com.akynex.logicmix.feature.mechanical.liquidmaze

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.sp
import com.akynex.logicmix.domain.mechanical.liquidmaze.LmLayout
import com.akynex.logicmix.domain.mechanical.liquidmaze.LmOutlet
import com.akynex.logicmix.domain.mechanical.liquidmaze.LmPipe
import com.akynex.logicmix.domain.mechanical.liquidmaze.LmPipeKind
import com.akynex.logicmix.domain.mechanical.liquidmaze.LmSolution
import com.akynex.logicmix.domain.mechanical.liquidmaze.LmTask
import com.akynex.logicmix.domain.mechanical.liquidmaze.LiquidMazeLayout
import com.akynex.logicmix.feature.mechanical.hydraulic.label
import com.akynex.logicmix.feature.mechanical.hydraulic.plateLabel

/** Colours of the scene, all derived from the active theme once per frame outside the draw code. */
class LmLook(dark: Boolean) {
    val ink = if (dark) Color(0xFFE8F1F6) else Color(0xFF16324A)
    val glass = if (dark) Color(0xFFD6E8F3) else Color(0xFF5E88A6)
    val glassFill = if (dark) Color(0xFFFFFFFF).copy(alpha = 0.07f) else Color(0xFFFFFFFF).copy(alpha = 0.55f)
    val channel = if (dark) Color(0xFF0E2233) else Color(0xFFE6F2F9)
    val water = Color(0xFF2BB5F2)
    val waterDeep = Color(0xFF1C8FD0)
    val stopper = Color(0xFF6F8796)
    val stopperDark = Color(0xFF3F5462)
    val shine = Color.White.copy(alpha = if (dark) 0.35f else 0.8f)
}

/** Texts drawn on the scene. */
class LmText(val vesselUnit: String, val rateUnit: String, val source: String, val plug: String)

/** The exact solution turned into doubles for drawing; [at] gives the state at time tau (seconds of the model). */
class LmPlayback(val task: LmTask, solution: LmSolution) {
    private class Seg(val t0: Double, val t1: Double, val v0: DoubleArray, val v1: DoubleArray, val s0: Double, val s1: Double, val out: DoubleArray)

    class Frame(val vol: DoubleArray, val supply: Double, val out: DoubleArray, val feeding: Boolean)

    val endTime: Double = solution.endTime.toDouble()
    private val segs = solution.segments.map { s ->
        Seg(s.t0.toDouble(), s.t1.toDouble(), DoubleArray(s.volStart.size) { s.volStart[it].toDouble() }, DoubleArray(s.volEnd.size) { s.volEnd[it].toDouble() }, s.supplyStart.toDouble(), s.supplyEnd.toDouble(), DoubleArray(s.outflow.size) { s.outflow[it].toDouble() })
    }
    private val n = task.vessels.size
    private val start = DoubleArray(n) { task.vessels[it].initial.toDouble() }
    private val finish: DoubleArray = segs.lastOrNull()?.v1 ?: start
    private val finalSupply = segs.lastOrNull()?.s1 ?: task.supply.toDouble()

    /** Real seconds of the replay: long enough to follow, short enough not to bore. */
    val seconds: Float = (endTime * 0.45).coerceIn(3.0, 9.0).toFloat()

    fun initial() = Frame(start, task.supply.toDouble(), DoubleArray(n), false)

    fun at(tau: Double): Frame {
        if (tau <= 0.0) return initial()
        if (tau >= endTime) return Frame(finish, finalSupply, DoubleArray(n), false)
        val s = segs.firstOrNull { tau >= it.t0 && tau < it.t1 } ?: return Frame(finish, finalSupply, DoubleArray(n), false)
        val f = (tau - s.t0) / (s.t1 - s.t0)
        return Frame(DoubleArray(n) { s.v0[it] + (s.v1[it] - s.v0[it]) * f }, s.s0 + (s.s1 - s.s0) * f, s.out, true)
    }
}

private class Mapper(val s: Float, val x0: Float, val yTop: Float, val maxY: Double) {
    fun x(wx: Double) = x0 + (wx * s).toFloat()
    fun y(wy: Double) = yTop + ((maxY - wy) * s).toFloat()
    fun pt(p: com.akynex.logicmix.domain.mechanical.liquidmaze.LmPt) = Offset(x(p.x), y(p.y))
}

/** Aspect ratio (width / height) of the frame that suits a layout. */
fun lmAspect(layout: LmLayout): Float = ((layout.width + 1.0) / (layout.maxY + 2.6)).toFloat().coerceIn(0.8f, 1.4f)

/**
 * Draws the whole fixed system: floor, source, glass vessels with exact liquid levels, transparent tubes and plugs. Water is
 * shown in a tube only while the replay says it flows there.
 */
internal fun DrawScope.drawLiquidMaze(
    task: LmTask,
    layout: LmLayout,
    frame: LmPlayback.Frame,
    tau: Double,
    m: TextMeasurer,
    look: LmLook,
    text: LmText,
    letters: List<String>,
) {
    val ts = ((size.width / density) / 360f * 11f).coerceAtLeast(9f)
    val linePx = ts.sp.toPx() * 1.3f
    val padPx = size.width * 0.03f
    val world = layout.width + 0.6
    val bottomReserve = linePx * 2.6f
    val s = minOf((size.width - 2 * padPx) / world.toFloat(), (size.height - 2 * padPx - bottomReserve) / (layout.maxY + 0.6).toFloat())
    val x0 = (size.width - (layout.width * s).toFloat()) / 2f
    val used = ((layout.maxY + 0.3) * s).toFloat() + bottomReserve
    val mp = Mapper(s, x0, (size.height - used) / 2f + 0.3f * s, layout.maxY)
    val line = maxOf(1.5f, s * 0.085f)

    // floor
    drawLine(look.ink.copy(alpha = 0.35f), Offset(mp.x(-0.3), mp.y(0.0)), Offset(mp.x(layout.width + 0.3), mp.y(0.0)), strokeWidth = line * 1.6f)

    // source reservoir
    val sx = mp.x(0.0)
    val sw = (layout.width * s).toFloat()
    val sTop = mp.y(layout.sourceBottom + layout.sourceH)
    val sH = (layout.sourceH * s).toFloat()
    val sourceFrac = (frame.supply / task.supply).coerceIn(0.0, 1.0).toFloat()
    drawRoundRect(look.glassFill, Offset(sx, sTop), Size(sw, sH), CornerRadius(s * 0.25f))
    if (sourceFrac > 0f) drawRect(look.water, Offset(sx + line, sTop + sH * (1 - sourceFrac)), Size(sw - 2 * line, sH * sourceFrac - line / 2))
    drawRoundRect(look.glass, Offset(sx, sTop), Size(sw, sH), CornerRadius(s * 0.25f), style = Stroke(line))
    val supplyNow = Math.round(frame.supply * 10.0) / 10.0
    val supplyText = (if (supplyNow == Math.floor(supplyNow)) supplyNow.toLong().toString() else supplyNow.toString()) + "/" + task.supply
    plateLabel(m, listOf(text.source, "$supplyText ${text.vesselUnit}"), sx + sw / 2f, sTop + sH / 2f, Color.White, ts)

    // vessels
    task.vessels.forEachIndexed { i, v ->
        val vx = mp.x(layout.vesselX[i])
        val vw = (LiquidMazeLayout.VESSEL_W * s).toFloat()
        val top = mp.y(v.rim.toDouble())
        val bottom = mp.y(v.base.toDouble())
        val vh = bottom - top
        val level = frame.vol[i].coerceIn(0.0, v.capacity.toDouble())
        val liquidH = (level / v.capacity * vh).toFloat()
        val full = level >= v.capacity - 1e-9 && tau > 0.0
        drawRoundRect(look.glassFill, Offset(vx, top), Size(vw, vh), CornerRadius(s * 0.12f))
        if (liquidH > 0f) drawRect(look.water, Offset(vx + line, bottom - liquidH), Size(vw - 2 * line, liquidH - line / 2))
        if (liquidH > 2f) drawLine(look.waterDeep, Offset(vx + line, bottom - liquidH), Offset(vx + vw - line, bottom - liquidH), strokeWidth = line)
        for (k in 1 until v.capacity) {
            val ty = mp.y((v.base + k).toDouble())
            drawLine(look.glass.copy(alpha = 0.8f), Offset(vx, ty), Offset(vx + s * (if (k % 5 == 0) 0.5f else 0.28f), ty), strokeWidth = line * 0.8f)
        }
        drawLine(look.shine, Offset(vx + s * 1.55f, top + s * 0.3f), Offset(vx + s * 1.55f, top + minOf(vh * 0.6f, s * 2.2f)), strokeWidth = line * 0.9f, cap = StrokeCap.Round)
        drawRoundRect(if (full) look.water else look.glass, Offset(vx, top), Size(vw, vh), CornerRadius(s * 0.12f), style = Stroke(if (full) line * 2.2f else line * 1.3f))
        // a bracket under a vessel that does not stand on the floor
        if (v.base > 0) drawLine(look.ink.copy(alpha = 0.55f), Offset(vx - s * 0.3f, bottom + line), Offset(vx + vw + s * 0.3f, bottom + line), strokeWidth = line * 1.6f, cap = StrokeCap.Round)
        val ly = bottom + linePx * 0.9f
        label(m, letters.getOrElse(i) { "" }, vx + vw / 2f, ly, look.ink, ts * 1.15f, bold = true)
        label(m, "${v.capacity} ${text.vesselUnit}", vx + vw / 2f, ly + linePx, look.ink, ts)
        // outlet marks
        if (v.outlet == LmOutlet.PLUG) {
            val right = task.slots[i] < task.vessels.size - 1
            val oy = mp.y(v.outletY.toDouble())
            val len = s * 0.55f
            val sxp = if (right) vx + vw else vx - len
            drawRect(look.stopper, Offset(sxp, oy - s * 0.17f), Size(len, s * 0.34f))
            val capX = if (right) vx + vw + len - s * 0.2f else vx - len
            drawRoundRect(look.stopperDark, Offset(capX, oy - s * 0.32f), Size(s * 0.2f, s * 0.64f), CornerRadius(s * 0.05f))
            plateLabel(m, listOf(text.plug), if (right) vx + vw + len + linePx * 0.2f else vx - len - linePx * 0.2f, oy - linePx * 0.95f, Color.White, ts * 0.85f)
        }
    }

    // tubes drawn over the vessel walls so each starts exactly at its outlet
    for (pipe in layout.pipes) {
        val flowing = tau > 0.0 && frame.feeding && when (pipe.kind) {
            LmPipeKind.FEED -> frame.supply > 1e-9
            else -> frame.out.getOrElse(pipe.from) { 0.0 } > 1e-9
        }
        drawTube(pipe, mp, look, s, flowing, tau)
    }
    run {
        for (pipe in layout.pipes) if (pipe.kind == LmPipeKind.FEED) {
            val p = mp.pt(pipe.pts[0])
            val idx = layout.pipes.filter { it.kind == LmPipeKind.FEED }.indexOf(pipe)
            plateLabel(m, listOf("${pipe.rate} ${text.rateUnit}"), p.x, p.y + linePx * (1.0f + 1.5f * (idx % 2)), Color.White, ts * 0.9f)
        }
        for (pipe in layout.pipes) if (pipe.kind == LmPipeKind.DRAIN) {
            val e = mp.pt(pipe.pts.last())
            drawLine(look.ink.copy(alpha = 0.7f), Offset(e.x - s * 0.4f, e.y), Offset(e.x + s * 0.4f, e.y), strokeWidth = line * 1.8f, cap = StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawTube(pipe: LmPipe, mp: Mapper, look: LmLook, s: Float, flowing: Boolean, tau: Double) {
    val path = Path()
    pipe.pts.forEachIndexed { k, p ->
        val o = mp.pt(p)
        if (k == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
    }
    drawPath(path, look.glass, style = Stroke(s * 0.4f, cap = StrokeCap.Butt, join = StrokeJoin.Round))
    drawPath(path, look.channel, style = Stroke(s * 0.27f, cap = StrokeCap.Butt, join = StrokeJoin.Round))
    if (flowing) {
        drawPath(path, look.water, style = Stroke(s * 0.23f, cap = StrokeCap.Butt, join = StrokeJoin.Round))
        val dash = PathEffect.dashPathEffect(floatArrayOf(s * 0.45f, s * 0.6f), (-(tau * s * 1.5)).toFloat())
        drawPath(path, look.shine, style = Stroke(s * 0.06f, cap = StrokeCap.Butt, join = StrokeJoin.Round, pathEffect = dash))
    }
}
