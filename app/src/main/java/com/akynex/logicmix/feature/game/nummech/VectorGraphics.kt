package com.akynex.logicmix.feature.game.nummech

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform

/*
 * Programmatic vector gameplay graphics of Number Logic (see docs/VECTOR_GRAPHICS_ARCHITECTURE.md).
 * Every object is drawn in its own local unit system and scaled by the caller:
 *   weight / coin: a square of side `s` whose top-left corner is the current translation;
 *   scale pan:     a square of side `p` (PAN_*), hanging point at (0.5p, 0.07p);
 *   beam / base:   scene units of ScalesView (700 x 300).
 * Static outlines are built once (top-level vals), animation frames only transform them.
 */

/** Visual kind of an object lying on a pan or in a tray. Weights have three size/colour tiers; coins are all identical. */
internal enum class ItemKind { WEIGHT_LIGHT, WEIGHT_MEDIUM, WEIGHT_HEAVY, COIN }

internal fun weightKind(tier: Int) = when (tier) { 0 -> ItemKind.WEIGHT_LIGHT; 1 -> ItemKind.WEIGHT_MEDIUM; else -> ItemKind.WEIGHT_HEAVY }

private val GoldLight = Color(0xFFFFE08A)
private val GoldMid = Color(0xFFE8B84A)
private val GoldDark = Color(0xFF9A6A18)
private val GoldLine = Color(0xFF6E4A0E)
private val DimOverlay = Color(0x99101830)

/** Unit-square outline (0..1) of a weight: handle ring on top of a rounded trapezoid. Built once. */
private val weightBody: Path = Path().apply {
    moveTo(0.26f, 0.34f); lineTo(0.74f, 0.34f)
    cubicTo(0.80f, 0.34f, 0.84f, 0.38f, 0.88f, 0.52f)
    lineTo(0.95f, 0.84f)
    cubicTo(0.97f, 0.92f, 0.93f, 0.96f, 0.86f, 0.96f)
    lineTo(0.14f, 0.96f)
    cubicTo(0.07f, 0.96f, 0.03f, 0.92f, 0.05f, 0.84f)
    lineTo(0.12f, 0.52f)
    cubicTo(0.16f, 0.38f, 0.20f, 0.34f, 0.26f, 0.34f)
    close()
}

private fun weightColors(kind: ItemKind) = when (kind) {
    ItemKind.WEIGHT_LIGHT -> Triple(Color(0xFFD9A441), Color(0xFFA86F1E), Color(0xFF6E4410))
    ItemKind.WEIGHT_MEDIUM -> Triple(Color(0xFFC98A32), Color(0xFF8E5516), Color(0xFF5A330C))
    else -> Triple(Color(0xFFB8702A), Color(0xFF7A4210), Color(0xFF4A2808))
}

/** Draws a weight in the square of side [s] whose top-left corner is ([x], [y]). The mass number is drawn by the caller. */
internal fun DrawScope.vectorWeight(kind: ItemKind, x: Float, y: Float, s: Float, dim: Boolean = false) {
    withTransform({ translate(x, y); scale(s, s, Offset.Zero) }) {
        val (hi, lo, line) = weightColors(kind)
        drawRoundRect(line, Offset(0.33f, 0.07f), Size(0.34f, 0.36f), CornerRadius(0.14f), style = Stroke(0.075f))
        drawPath(weightBody, Brush.verticalGradient(0f to hi, 1f to lo, startY = 0.34f, endY = 0.96f))
        drawPath(weightBody, line, style = Stroke(0.025f))
        drawRoundRect(Color.White.copy(alpha = 0.28f), Offset(0.2f, 0.42f), Size(0.14f, 0.36f), CornerRadius(0.07f))
        if (dim) drawPath(weightBody, DimOverlay)
    }
}

/** Draws a coin; every coin is identical except for the number the caller draws on it. [glow] marks the found coin. */
internal fun DrawScope.vectorCoin(x: Float, y: Float, s: Float, dim: Boolean = false, glow: Boolean = false) {
    val c = Offset(x + s / 2, y + s / 2)
    if (glow) drawCircle(Brush.radialGradient(listOf(Color(0xCCFFF0A0), Color.Transparent), c, s * 0.75f), s * 0.75f, c)
    val r = s * 0.47f
    drawCircle(Brush.linearGradient(listOf(GoldLight, GoldMid, GoldDark), Offset(x, y), Offset(x + s, y + s)), r, c)
    drawCircle(GoldLine, r, c, style = Stroke(s * 0.035f))
    drawCircle(GoldDark.copy(alpha = 0.8f), r * 0.78f, c, style = Stroke(s * 0.035f))
    drawCircle(Color.White.copy(alpha = 0.25f), r * 0.55f, c - Offset(r * 0.12f, r * 0.14f))
    if (dim) drawCircle(DimOverlay, r, c)
}

/** Dispatches to the weight / coin drawing. */
internal fun DrawScope.vectorItem(kind: ItemKind, x: Float, y: Float, s: Float, dim: Boolean = false, glow: Boolean = false) {
    if (kind == ItemKind.COIN) vectorCoin(x, y, s, dim, glow) else vectorWeight(kind, x, y, s, dim)
}

/** Fixed part of the balance: stable plate, column and the hub. [pivotX]/[pivotY] is the beam axis. */
internal fun DrawScope.vectorScaleBase(pivotX: Float, pivotY: Float) {
    val postBottom = 268f
    val post = Path().apply {
        moveTo(pivotX - 9f, pivotY); lineTo(pivotX + 9f, pivotY)
        lineTo(pivotX + 15f, postBottom); lineTo(pivotX - 15f, postBottom); close()
    }
    drawPath(post, Brush.horizontalGradient(0f to GoldDark, 0.4f to GoldLight, 1f to GoldDark, startX = pivotX - 15f, endX = pivotX + 15f))
    val foot = Path().apply {
        moveTo(pivotX - 70f, 290f); cubicTo(pivotX - 70f, 276f, pivotX - 40f, 270f, pivotX, 268f)
        cubicTo(pivotX + 40f, 270f, pivotX + 70f, 276f, pivotX + 70f, 290f); close()
    }
    drawPath(foot, Brush.verticalGradient(0f to GoldLight, 1f to GoldDark, startY = 268f, endY = 290f))
    drawPath(foot, GoldLine, style = Stroke(1.6f))
    drawRoundRect(Brush.verticalGradient(0f to GoldMid, 1f to GoldDark, startY = 288f, endY = 296f), Offset(pivotX - 100f, 288f), Size(200f, 8f), CornerRadius(4f))
}

/** Beam (draw inside a rotation about the axis), with hanging knobs at ±[knobDx], and the hub. */
internal fun DrawScope.vectorScaleBeam(pivotX: Float, pivotY: Float, knobDx: Float, knobDy: Float) {
    val half = knobDx + 12f
    val bar = Path().apply {
        moveTo(pivotX - half, pivotY - 3f)
        cubicTo(pivotX - half * 0.5f, pivotY - 8f, pivotX - 20f, pivotY - 9f, pivotX, pivotY - 9f)
        cubicTo(pivotX + 20f, pivotY - 9f, pivotX + half * 0.5f, pivotY - 8f, pivotX + half, pivotY - 3f)
        lineTo(pivotX + half, pivotY + 3f)
        cubicTo(pivotX + half * 0.5f, pivotY + 3f, pivotX + 20f, pivotY + 9f, pivotX, pivotY + 9f)
        cubicTo(pivotX - 20f, pivotY + 9f, pivotX - half * 0.5f, pivotY + 3f, pivotX - half, pivotY + 3f)
        close()
    }
    drawPath(bar, Brush.verticalGradient(0f to GoldLight, 0.5f to GoldMid, 1f to GoldDark, startY = pivotY - 9f, endY = pivotY + 9f))
    drawPath(bar, GoldLine, style = Stroke(1.4f))
    for (sg in listOf(-1f, 1f)) {
        val k = Offset(pivotX + sg * knobDx, pivotY + knobDy)
        drawCircle(GoldMid, 7f, k); drawCircle(GoldLine, 7f, k, style = Stroke(1.5f))
    }
    drawCircle(Brush.radialGradient(listOf(GoldLight, GoldDark), Offset(pivotX - 3f, pivotY - 3f), 16f), 12f, Offset(pivotX, pivotY))
    drawCircle(GoldLine, 12f, Offset(pivotX, pivotY), style = Stroke(1.6f))
}

private val panBowl: Path = Path().apply {
    moveTo(0.04f, 0.795f); lineTo(0.96f, 0.795f)
    cubicTo(0.90f, 0.93f, 0.70f, 0.97f, 0.5f, 0.97f)
    cubicTo(0.30f, 0.97f, 0.10f, 0.93f, 0.04f, 0.795f)
    close()
}

/** Back half of a pan (chains and the inner back rim) in a square of side [p]; the hanging point is (x + p/2, y + 0.07p). */
internal fun DrawScope.vectorPanBack(x: Float, y: Float, p: Float) {
    withTransform({ translate(x, y) }) {
        val top = Offset(p * 0.5f, p * 0.07f)
        for (cx in listOf(0.1f, 0.9f)) drawLine(GoldDark, top, Offset(p * cx, p * 0.775f), p * 0.014f, StrokeCap.Round)
        drawLine(GoldDark, top, Offset(p * 0.5f, p * 0.78f), p * 0.01f, StrokeCap.Round)
        drawCircle(GoldMid, p * 0.03f, top)
        drawOval(GoldDark, Offset(p * 0.04f, p * 0.755f), Size(p * 0.92f, p * 0.08f))
    }
}

/** Front of the bowl: it covers the lower edge of the objects and has its top edge at the front rim line. */
internal fun DrawScope.vectorPanFront(x: Float, y: Float, p: Float) {
    withTransform({ translate(x, y); scale(p, p, Offset.Zero) }) {
        drawPath(panBowl, Brush.verticalGradient(0f to GoldLight, 0.35f to GoldMid, 1f to GoldDark, startY = 0.795f, endY = 0.97f))
        drawPath(panBowl, GoldLine, style = Stroke(0.01f))
        drawLine(Color.White.copy(alpha = 0.5f), Offset(0.08f, 0.80f), Offset(0.92f, 0.80f), 0.012f, StrokeCap.Round)
    }
}
