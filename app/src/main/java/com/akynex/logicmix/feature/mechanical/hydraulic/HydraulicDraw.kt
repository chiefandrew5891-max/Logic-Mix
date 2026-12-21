package com.akynex.logicmix.feature.mechanical.hydraulic

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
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

internal fun DrawScope.fluid(x: Float, top: Float, w: Float, h: Float) {
    if (h <= 0f) return
    drawRect(Brush.verticalGradient(HydLooks.water, startY = top, endY = top + h), Offset(x, top), Size(w, h))
    drawLine(Color.White.copy(alpha = 0.5f), Offset(x, top), Offset(x + w, top), 2f)
}

/** Transparent cylinder with its liquid filled to [fill] (0..1). */
internal fun DrawScope.cylinder(x: Float, top: Float, w: Float, h: Float, fill: Float) {
    val r = CornerRadius(w * 0.12f, w * 0.12f)
    drawRoundRect(Brush.horizontalGradient(HydLooks.glass, startX = x, endX = x + w), Offset(x, top), Size(w, h), r)
    fluid(x + 2f, top + h * (1f - fill.coerceIn(0f, 1f)), w - 4f, h * fill.coerceIn(0f, 1f) - 1f)
    drawRoundRect(HydLooks.steel[0].copy(alpha = 0.85f), Offset(x, top), Size(w, h), r, style = Stroke(3f))
    drawLine(Color.White.copy(alpha = 0.25f), Offset(x + w * 0.2f, top + 6f), Offset(x + w * 0.2f, top + h - 6f), 2f, StrokeCap.Round)
}

internal fun DrawScope.pipe(a: Offset, b: Offset, thickness: Float, wet: Boolean) {
    drawLine(HydLooks.pipeEdge, a, b, thickness + 3f, StrokeCap.Round)
    drawLine(Brush.verticalGradient(HydLooks.steel, startY = minOf(a.y, b.y) - thickness, endY = maxOf(a.y, b.y) + thickness), a, b, thickness, StrokeCap.Round)
    if (wet) drawLine(HydLooks.water[1].copy(alpha = 0.85f), a, b, thickness * 0.45f, StrokeCap.Round)
}

/** A brass valve; the handle lies along the pipe when open and across it when closed (it never shows whether this is right). */
internal fun DrawScope.valve(c: Offset, size: Float, open: Boolean) {
    drawCircle(Brush.linearGradient(HydLooks.brass, Offset(c.x - size, c.y - size), Offset(c.x + size, c.y + size)), size, c)
    drawCircle(HydLooks.pipeEdge, size, c, style = Stroke(2f))
    val half = size * 1.5f
    if (open) drawLine(HydLooks.gold, Offset(c.x - half, c.y), Offset(c.x + half, c.y), size * 0.45f, StrokeCap.Round)
    else drawLine(HydLooks.gold, Offset(c.x, c.y - half), Offset(c.x, c.y + half), size * 0.45f, StrokeCap.Round)
    drawCircle(HydLooks.pipeEdge, size * 0.3f, c)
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

internal fun DrawScope.label(m: TextMeasurer, text: String, cx: Float, cy: Float, color: Color, sizeSp: Float) {
    val r = m.measure(text, TextStyle(color = color, fontSize = sizeSp.sp))
    drawText(r, topLeft = Offset(cx - r.size.width / 2f, cy - r.size.height / 2f))
}
