package com.akynex.logicmix.feature.mechanical.hydraulic

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.sp

/** Materials of the hydraulic drawing, taken from the reference SVG (steel, glass, water, brass, gold). */
internal object HydLooks {
    val steel = listOf(Color(0xFFB8C5CC), Color(0xFF7C929D), Color(0xFF405562), Color(0xFF6E8592), Color(0xFFA8BAC2))
    val glass = listOf(Color(0xFF19475C), Color(0xFF244255), Color(0xFF132C43), Color(0xFF1B4E60), Color(0xFF275A68))
    val water = listOf(Color(0xFF35DDED), Color(0xFF18B6E2), Color(0xFF076EAE))
    val brass = listOf(Color(0xFFF2D69A), Color(0xFFAC7843), Color(0xFF795331))
    val gold = Color(0xFFF2D272)
    val pipeEdge = Color(0xFF2B3E4B)
    val load = listOf(Color(0xFF8B9AA3), Color(0xFF4C5C66))
}

/** Runs [block] clipped to a rounded rectangle (anti-aliased), so anything drawn inside never leaves the exact vessel contour. */
internal inline fun DrawScope.clipRounded(x: Float, y: Float, w: Float, h: Float, radius: Float, block: DrawScope.() -> Unit) {
    if (w <= 0f || h <= 0f) return
    val r = minOf(radius, w / 2f, h / 2f).coerceAtLeast(0f)
    val path = Path().apply { addRoundRect(RoundRect(Rect(x, y, x + w, y + h), CornerRadius(r, r))) }
    clipPath(path) { block() }
}

/** Liquid spanning the horizontal band [top]..[bottom] of the (already clipped) vessel interior. */
internal fun DrawScope.fluid(x: Float, top: Float, w: Float, bottom: Float) {
    if (bottom - top <= 0f) return
    drawRect(Brush.verticalGradient(HydLooks.water, startY = top, endY = bottom), Offset(x, top), Size(w, bottom - top))
    drawLine(Color.White.copy(alpha = 0.5f), Offset(x, top), Offset(x + w, top), 2f)
}

private val glassTone = listOf(HydLooks.glass[2], HydLooks.glass[1], HydLooks.glass[2])

/** Transparent cylinder with its liquid filled to [fill] (0..1) of the inner height, clipped to the inner contour. */
internal fun DrawScope.cylinder(x: Float, top: Float, w: Float, h: Float, fill: Float) {
    val r = CornerRadius(w * 0.12f, w * 0.12f)
    val edge = 1.5f
    drawRoundRect(Brush.horizontalGradient(glassTone, startX = x, endX = x + w), Offset(x, top), Size(w, h), r)
    val innerTop = top + edge
    val innerH = h - 2 * edge
    clipRounded(x + edge, innerTop, w - 2 * edge, innerH, r.x - edge) {
        val f = fill.coerceIn(0f, 1f)
        if (f > 0f) fluid(x, innerTop + innerH * (1f - f), w, innerTop + innerH)
    }
    drawRoundRect(HydLooks.steel[0].copy(alpha = 0.85f), Offset(x, top), Size(w, h), r, style = Stroke(3f))
}

/** A connected pipe network: every polyline is drawn in the same layered passes, so joints and tees have no end-cap overlaps. */
internal class PipeNet(val thickness: Float) {
    val lines = mutableListOf<List<Offset>>()
    fun add(a: Offset, b: Offset, c: Offset? = null, d: Offset? = null): PipeNet { lines += listOfNotNull(a, b, c, d); return this }
}

private fun roundedPath(pts: List<Offset>, radius: Float): Path {
    val p = Path()
    p.moveTo(pts[0].x, pts[0].y)
    for (i in 1 until pts.size - 1) {
        val a = pts[i - 1]
        val b = pts[i]
        val c = pts[i + 1]
        val ab = (a - b).getDistance()
        val cb = (c - b).getDistance()
        val r = minOf(radius, ab / 2f, cb / 2f)
        val p1 = b + (a - b) * (r / ab)
        val p2 = b + (c - b) * (r / cb)
        p.lineTo(p1.x, p1.y)
        p.quadraticBezierTo(b.x, b.y, p2.x, p2.y)
    }
    p.lineTo(pts.last().x, pts.last().y)
    return p
}

/**
 * The whole network in layers: dark outer outline, steel wall, hollow channel, liquid, and (while a confirmed simulation runs)
 * moving dashes along the flow direction of every line listed in [flowing]. The lines point from the source to the consumer.
 */
internal fun DrawScope.drawPipeNet(net: PipeNet, flowing: Set<Int>, flowPhase: Float, dark: Boolean) {
    if (net.lines.isEmpty()) return
    val t = net.thickness
    val paths = net.lines.map { roundedPath(it, t * 1.6f) }
    val round = Stroke(width = t + 6f, cap = StrokeCap.Butt, join = StrokeJoin.Round)
    paths.forEach { drawPath(it, HydLooks.pipeEdge, style = round) }
    paths.forEach { drawPath(it, HydLooks.steel[2], style = Stroke(width = t, cap = StrokeCap.Butt, join = StrokeJoin.Round)) }
    paths.forEach { drawPath(it, HydLooks.steel[0].copy(alpha = 0.55f), style = Stroke(width = t * 0.55f, cap = StrokeCap.Butt, join = StrokeJoin.Round)) }
    val channel = t * 0.6f
    paths.forEach { drawPath(it, if (dark) Color(0xFF0E2433) else Color(0xFF21465A), style = Stroke(width = channel, cap = StrokeCap.Butt, join = StrokeJoin.Round)) }
    paths.forEach { drawPath(it, HydLooks.water[1], style = Stroke(width = channel * 0.8f, cap = StrokeCap.Butt, join = StrokeJoin.Round)) }
    paths.forEachIndexed { i, p ->
        if (i in flowing) drawPath(p, Color.White.copy(alpha = 0.75f), style = Stroke(width = channel * 0.3f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(t * 0.5f, t * 1.4f), -flowPhase * t * 3.8f)))
    }
}

/**
 * Brass ball valve with a pseudo-3D handle. [closed] runs 0 (open) .. 1 (closed): the lever turns 90 degrees about the stem towards the viewer,
 * so its projected length shrinks to a small end-on circle while the through-channel fades out and the ball becomes solid brass.
 * [axis] is the unit direction of the pipe, [stem] the unit direction in which the stem rises.
 */
internal fun DrawScope.ballValve(c: Offset, r: Float, axis: Offset, stem: Offset, closed: Float) {
    val k = closed.coerceIn(0f, 1f)
    val rad = k * (Math.PI.toFloat() / 2f)
    // couplings on both sides
    for (sign in listOf(-1f, 1f)) {
        val a = c + axis * (sign * r * 1.05f)
        val b = c + axis * (sign * r * 1.5f)
        drawLine(HydLooks.pipeEdge, a, b, r * 1.35f + 3f, StrokeCap.Butt)
        drawLine(HydLooks.steel[1], a, b, r * 1.35f, StrokeCap.Butt)
    }
    drawCircle(Brush.radialGradient(HydLooks.brass, c - Offset(r * 0.3f, r * 0.3f), r * 1.5f), r, c)
    drawCircle(HydLooks.pipeEdge, r, c, style = Stroke(2f))
    if (k < 0.98f) {
        val a = c - axis * (r * 0.92f)
        val b = c + axis * (r * 0.92f)
        val alpha = 1f - k
        drawLine(Color(0xFF3A2514).copy(alpha = alpha), a, b, r * 0.78f * alpha + 1f, StrokeCap.Butt)
        drawLine(HydLooks.water[0].copy(alpha = alpha), a, b, r * 0.62f * alpha + 1f, StrokeCap.Butt)
    }
    // stem, then the lever: its in-plane length is cos(angle); at 90 degrees only the end-on grip remains
    val stemEnd = c + stem * (r * 1.55f)
    drawLine(HydLooks.pipeEdge, c + stem * (r * 0.8f), stemEnd, r * 0.38f + 2f, StrokeCap.Butt)
    drawLine(HydLooks.steel[1], c + stem * (r * 0.8f), stemEnd, r * 0.38f, StrokeCap.Butt)
    val lever = r * 2.1f * kotlin.math.cos(rad)
    val tip = stemEnd + axis * lever
    if (lever > 1f) {
        drawLine(HydLooks.pipeEdge, stemEnd, tip, r * 0.5f + 2f, StrokeCap.Round)
        drawLine(HydLooks.gold, stemEnd, tip, r * 0.5f, StrokeCap.Round)
    }
    val grip = r * (0.3f + 0.2f * kotlin.math.sin(rad))
    drawCircle(HydLooks.pipeEdge, grip + 1.5f, tip)
    drawCircle(HydLooks.gold, grip, tip)
    drawCircle(Color.White.copy(alpha = 0.55f), grip * 0.35f, tip - Offset(grip * 0.25f, grip * 0.25f))
}

/** A piston head of width [w] with its rod rising [rod] above it. */
internal fun DrawScope.piston(cx: Float, y: Float, w: Float, rod: Float) {
    drawRect(Brush.verticalGradient(HydLooks.steel, startY = y - rod, endY = y), Offset(cx - w * 0.08f, y - rod), Size(w * 0.16f, rod))
    drawRoundRect(Brush.horizontalGradient(HydLooks.steel, startX = cx - w / 2, endX = cx + w / 2), Offset(cx - w / 2 + 2f, y - 7f), Size(w - 4f, 14f), CornerRadius(4f, 4f))
}

internal fun DrawScope.weight(cx: Float, bottom: Float, w: Float, h: Float, label: String, m: TextMeasurer, textSize: Float) {
    drawRoundRect(Brush.verticalGradient(HydLooks.load, startY = bottom - h, endY = bottom), Offset(cx - w / 2, bottom - h), Size(w, h), CornerRadius(6f, 6f))
    drawRoundRect(HydLooks.pipeEdge, Offset(cx - w / 2, bottom - h), Size(w, h), CornerRadius(6f, 6f), style = Stroke(2f))
    label(m, label, cx, bottom - h / 2, Color.White, textSize)
}

internal fun DrawScope.label(m: TextMeasurer, text: String, cx: Float, cy: Float, color: Color, sizeSp: Float, bold: Boolean = false) {
    val r = m.measure(text, TextStyle(color = color, fontSize = sizeSp.sp, fontWeight = if (bold) FontWeight.Bold else null))
    // the text box is kept inside the board frame so nothing is cut off
    val x = (cx - r.size.width / 2f).coerceIn(0f, (size.width - r.size.width).coerceAtLeast(0f))
    val y = (cy - r.size.height / 2f).coerceIn(0f, (size.height - r.size.height).coerceAtLeast(0f))
    drawText(r, topLeft = Offset(x, y))
}

/** Text on a dark rounded plate: readable on liquid and glass in both themes. */
internal fun DrawScope.plateLabel(m: TextMeasurer, lines: List<String>, cx: Float, cy: Float, color: Color, sizeSp: Float) {
    val rs = lines.map { m.measure(it, TextStyle(color = color, fontSize = sizeSp.sp)) }
    val wMax = rs.maxOf { it.size.width }
    val hSum = rs.sumOf { it.size.height }
    val pad = sizeSp.sp.toPx() * 0.3f
    // the plate is kept inside the board frame so nothing is cut off
    val cxc = cx.coerceIn(wMax / 2f + pad, (size.width - wMax / 2f - pad).coerceAtLeast(wMax / 2f + pad))
    val cyc = cy.coerceIn(hSum / 2f + pad, (size.height - hSum / 2f - pad).coerceAtLeast(hSum / 2f + pad))
    drawRoundRect(Color.Black.copy(alpha = 0.55f), Offset(cxc - wMax / 2f - pad, cyc - hSum / 2f - pad), Size(wMax + pad * 2, hSum + pad * 2), CornerRadius(pad, pad))
    var y = cyc - hSum / 2f
    for (r in rs) { drawText(r, topLeft = Offset(cxc - r.size.width / 2f, y)); y += r.size.height }
}

/**
 * Working cylinder with its pressure chamber at the bottom: liquid lies directly under the piston head (at [headY]),
 * the rod leaves through the top cap and is drawn up to [rodTop]; the load stays outside.
 */
internal fun DrawScope.workingCylinder(x: Float, top: Float, w: Float, h: Float, headY: Float, rodTop: Float) {
    val bottom = top + h
    val r = CornerRadius(w * 0.1f, w * 0.1f)
    drawRoundRect(Brush.horizontalGradient(glassTone, startX = x, endX = x + w), Offset(x, top), Size(w, h), r)
    val edge = 1.5f
    clipRounded(x + edge, top + edge, w - 2 * edge, h - 2 * edge, r.x - edge) {
        fluid(x, headY.coerceIn(top + 4f, bottom - 2f), w, bottom - edge)
    }
    // rod, head, cap
    drawRect(Brush.horizontalGradient(HydLooks.steel, startX = x + w * 0.44f, endX = x + w * 0.56f), Offset(x + w * 0.44f, rodTop), Size(w * 0.12f, headY - rodTop))
    drawRoundRect(Brush.horizontalGradient(HydLooks.steel, startX = x, endX = x + w), Offset(x + 3f, headY - 6f), Size(w - 6f, 12f), CornerRadius(4f, 4f))
    drawRoundRect(HydLooks.steel[0].copy(alpha = 0.85f), Offset(x, top), Size(w, h), r, style = Stroke(3f))
    drawRoundRect(Brush.horizontalGradient(HydLooks.steel, startX = x - 3f, endX = x + w + 3f), Offset(x - 3f, top - 6f), Size(w + 6f, 12f), CornerRadius(4f, 4f))
    drawRoundRect(HydLooks.pipeEdge, Offset(x - 3f, top - 6f), Size(w + 6f, 12f), CornerRadius(4f, 4f), style = Stroke(1.5f))
    drawRect(Brush.horizontalGradient(HydLooks.steel, startX = x + w * 0.44f, endX = x + w * 0.56f), Offset(x + w * 0.44f, rodTop), Size(w * 0.12f, top - rodTop))
}
