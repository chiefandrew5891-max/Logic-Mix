package com.akynex.logicmix.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Фон приложения: независим от светлой/тёмной темы. CLASSIC — существующее растровое оформление без изменений. */
enum class AppBackground(val storedValue: String) {
    CLASSIC("classic"), EMERALD_WAVE("emerald_wave"), VIOLET_WAVE("violet_wave"),
    GOLDEN_WAVE("golden_wave"), HEXAGON("hexagon"), CRYSTAL("crystal"),
    /** Программный фон (Canvas): тёмный сапфир с фиолетово-синими лентами и светлый жемчужно-голубой вариант. */
    SAPPHIRE_AURORA("sapphire_aurora");

    companion object {
        fun fromStored(v: String?): AppBackground = entries.firstOrNull { it.storedValue == v } ?: CLASSIC
    }
}

val LocalAppBackground = compositionLocalOf { AppBackground.CLASSIC }

internal class BgPalette(val base0: Color, val base1: Color, val a: Color, val b: Color, val glow: Color)

internal fun palette(bg: AppBackground, dark: Boolean): BgPalette = when (bg) {
    AppBackground.EMERALD_WAVE ->
        if (dark) BgPalette(Color(0xFF03211F), Color(0xFF062E2A), Color(0xFF14B8A6), Color(0xFF10B981), Color(0xFF5EEAD4))
        else BgPalette(Color(0xFFE6FAF5), Color(0xFFCFF3EA), Color(0xFF2DD4BF), Color(0xFF34D399), Color(0xFFFFFFFF))
    AppBackground.VIOLET_WAVE ->
        if (dark) BgPalette(Color(0xFF1A0833), Color(0xFF2B0C4D), Color(0xFF9333EA), Color(0xFFD946EF), Color(0xFFE9B3FF))
        else BgPalette(Color(0xFFF5EBFF), Color(0xFFEAD5FB), Color(0xFFA855F7), Color(0xFFE879F9), Color(0xFFFFFFFF))
    AppBackground.GOLDEN_WAVE ->
        if (dark) BgPalette(Color(0xFF2A1604), Color(0xFF3B2008), Color(0xFFF59E0B), Color(0xFFFBBF24), Color(0xFFFFE08A))
        else BgPalette(Color(0xFFFFF6E0), Color(0xFFFDE9B8), Color(0xFFF59E0B), Color(0xFFFCD34D), Color(0xFFFFFFFF))
    AppBackground.HEXAGON ->
        if (dark) BgPalette(Color(0xFF070C1F), Color(0xFF101A3D), Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFF7DD3FC))
        else BgPalette(Color(0xFFEAF2FF), Color(0xFFD9E6FB), Color(0xFF3B82F6), Color(0xFF6366F1), Color(0xFFFFFFFF))
    AppBackground.CRYSTAL ->
        if (dark) BgPalette(Color(0xFF0A0F26), Color(0xFF1B1245), Color(0xFF6366F1), Color(0xFFEC4899), Color(0xFFC4B5FD))
        else BgPalette(Color(0xFFEEF0FF), Color(0xFFF3E8FF), Color(0xFF818CF8), Color(0xFFF472B6), Color(0xFFFFFFFF))
    AppBackground.SAPPHIRE_AURORA ->
        if (dark) BgPalette(Color(0xFF03204F), Color(0xFF0A2A6E), Color(0xFF9B5CF6), Color(0xFF3B6BFF), Color(0xFFD8BFFF))
        else BgPalette(Color(0xFFEAF4FF), Color(0xFFDDE6FF), Color(0xFFB08CFF), Color(0xFF4F8DFF), Color(0xFFFFFFFF))
    AppBackground.CLASSIC -> BgPalette(Color.Black, Color.Black, Color.Black, Color.Black, Color.Black)
}

/**
 * Рисует программный фон в относительных координатах. Светлая тема использует меньшую прозрачность слоёв,
 * чтобы интерфейс оставался читаемым. Рисунок детерминирован (фиксированный seed), без анимаций.
 */
fun DrawScope.drawAppBackground(bg: AppBackground, dark: Boolean) {
    val p = palette(bg, dark)
    val w = size.width
    val h = size.height
    val k = if (dark) 1f else 0.7f
    if (bg == AppBackground.SAPPHIRE_AURORA) { aurora(p, dark); return }
    drawRect(Brush.linearGradient(listOf(p.base0, p.base1, p.base0), Offset.Zero, Offset(w, h)))
    when (bg) {
        AppBackground.EMERALD_WAVE, AppBackground.VIOLET_WAVE, AppBackground.GOLDEN_WAVE -> waves(p, k, bg.ordinal)
        AppBackground.HEXAGON -> hexagons(p, k)
        AppBackground.CRYSTAL -> crystals(p, k)
        AppBackground.CLASSIC, AppBackground.SAPPHIRE_AURORA -> Unit
    }
    // Мягкое свечение сверху и затемнение/осветление краёв для читаемости контента.
    drawRect(Brush.radialGradient(listOf(p.glow.copy(alpha = 0.22f * k), Color.Transparent), Offset(w * 0.8f, h * 0.08f), w * 0.8f))
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, p.base0.copy(alpha = if (dark) 0.55f else 0.35f)), startY = h * 0.55f))
}

/** Sapphire Aurora: calm sapphire field, soft corner glow and two crossing luminous ribbons along the bottom edge. */
private fun DrawScope.aurora(p: BgPalette, dark: Boolean) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(p.base0, p.base1, p.base0)))
    val corner = if (dark) Color(0xFF0B6CC4) else Color(0xFF7FD3F0)
    drawRect(Brush.radialGradient(listOf(corner.copy(alpha = if (dark) 0.30f else 0.35f), Color.Transparent), Offset(0f, 0f), w * 1.1f))
    if (!dark) drawRect(Brush.radialGradient(listOf(p.a.copy(alpha = 0.22f), Color.Transparent), Offset(w, h * 0.45f), w * 0.9f))
    val turquoise = if (dark) p.b else Color(0xFF3CC8D8)
    ribbon(w, h, fromLeft = true, fill = p.a, edge = p.glow, dark = dark)
    ribbon(w, h, fromLeft = false, fill = if (dark) p.b else turquoise, edge = if (dark) Color(0xFF9CC2FF) else p.a, dark = dark)
}

private fun DrawScope.ribbon(w: Float, h: Float, fromLeft: Boolean, fill: Color, edge: Color, dark: Boolean) {
    fun x(v: Float) = if (fromLeft) w * v else w * (1f - v)
    val top = h * (if (fromLeft) 0.80f else 0.74f)
    val line = Path().apply {
        moveTo(x(-0.05f), top)
        cubicTo(x(0.18f), top + h * 0.02f, x(0.28f), h * 0.97f, x(0.58f), h * 1.02f)
    }
    val area = Path().apply {
        addPath(line)
        lineTo(x(-0.05f), h * 1.02f); close()
    }
    val a = if (dark) 1f else 0.8f
    drawPath(area, Brush.linearGradient(listOf(fill.copy(alpha = 0.50f * a), Color.Transparent), Offset(x(0f), top), Offset(x(0.6f), h * 1.02f)))
    drawPath(line, edge.copy(alpha = 0.16f * a), style = Stroke(width = w * 0.03f))
    drawPath(line, edge.copy(alpha = 0.85f * a), style = Stroke(width = (w * 0.004f).coerceAtLeast(1.5f)))
}

private fun DrawScope.waves(p: BgPalette, k: Float, salt: Int) {
    val w = size.width
    val h = size.height
    val rnd = Random(700 + salt)
    for (i in 0 until 6) {
        val y = h * (0.12f + 0.15f * i)
        val amp = h * (0.05f + 0.02f * rnd.nextFloat())
        val path = Path().apply {
            moveTo(-w * 0.1f, y)
            cubicTo(w * 0.25f, y - amp * 2, w * 0.45f, y + amp * 2, w * 0.7f, y - amp)
            cubicTo(w * 0.85f, y - amp * 2, w * 1.0f, y + amp, w * 1.1f, y)
            lineTo(w * 1.1f, h * 1.1f); lineTo(-w * 0.1f, h * 1.1f); close()
        }
        val c = if (i % 2 == 0) p.a else p.b
        drawPath(path, Brush.verticalGradient(listOf(c.copy(alpha = 0.26f * k), Color.Transparent), startY = y - amp * 2, endY = y + h * 0.3f))
        drawPath(
            Path().apply {
                moveTo(-w * 0.1f, y)
                cubicTo(w * 0.25f, y - amp * 2, w * 0.45f, y + amp * 2, w * 0.7f, y - amp)
                cubicTo(w * 0.85f, y - amp * 2, w * 1.0f, y + amp, w * 1.1f, y)
            },
            p.glow.copy(alpha = 0.30f * k), style = Stroke(width = (w * 0.004f).coerceAtLeast(1f)),
        )
    }
}

private fun DrawScope.hexagons(p: BgPalette, k: Float) {
    val r = size.width / 7f
    val dx = r * 1.5f
    val dy = r * 0.866f * 2
    val rnd = Random(4242)
    var col = 0
    var x = -r
    while (x < size.width + r) {
        var y = -dy + if (col % 2 == 0) 0f else dy / 2
        while (y < size.height + dy) {
            val hex = Path().apply {
                for (i in 0 until 6) {
                    val a = PI / 3 * i
                    val px = x + r * 0.96f * cos(a).toFloat()
                    val py = y + r * 0.96f * sin(a).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            val t = rnd.nextFloat()
            if (t > 0.72f) drawPath(hex, (if (t > 0.88f) p.a else p.b).copy(alpha = 0.10f * k))
            drawPath(hex, p.glow.copy(alpha = (0.10f + 0.16f * t) * k), style = Stroke(width = 1.2f))
            y += dy
        }
        x += dx; col++
    }
}

private fun DrawScope.crystals(p: BgPalette, k: Float) {
    val w = size.width
    val h = size.height
    val rnd = Random(9001)
    for (i in 0 until 14) {
        val cx = w * rnd.nextFloat()
        val cy = h * rnd.nextFloat()
        val r = w * (0.18f + 0.3f * rnd.nextFloat())
        val n = 3 + rnd.nextInt(3)
        val rot = rnd.nextFloat() * 6.28f
        val poly = Path().apply {
            for (j in 0 until n) {
                val a = rot + 2 * PI.toFloat() * j / n
                val px = cx + r * cos(a)
                val py = cy + r * sin(a)
                if (j == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        val c = if (i % 2 == 0) p.a else p.b
        drawPath(poly, Brush.linearGradient(listOf(c.copy(alpha = 0.22f * k), Color.Transparent), Offset(cx - r, cy - r), Offset(cx + r, cy + r)))
        drawPath(poly, p.glow.copy(alpha = 0.28f * k), style = Stroke(width = 1.5f))
    }
}

/** Миниатюра и полноэкранный фон используют одну и ту же отрисовку. */
@androidx.compose.runtime.Composable
fun ProgrammaticBackground(bg: AppBackground, dark: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) { clipRect { drawAppBackground(bg, dark) } }
}
