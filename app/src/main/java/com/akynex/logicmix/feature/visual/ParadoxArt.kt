package com.akynex.logicmix.feature.visual

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import com.akynex.logicmix.domain.visual.paradox.IPt

/**
 * Procedural vector art of the geometric Area Paradox: a squared-notebook sheet and flat coloured paper pieces.
 * Everything is drawn from exact polygon vertices in sheet units (one unit = one grid square); nothing here is a bitmap.
 * Deliberately theme-independent: the sheet stays light in dark theme.
 */
internal val ParadoxPalette = listOf(
    Color(0xFF22B2A6), // teal
    Color(0xFF8A63D2), // purple
    Color(0xFFF2B33D), // gold
    Color(0xFFEE6B5C), // coral
    Color(0xFF55B26A), // green
    Color(0xFF4A93DB), // blue
)

internal fun paradoxColor(i: Int): Color = ParadoxPalette[((i % ParadoxPalette.size) + ParadoxPalette.size) % ParadoxPalette.size]

private val Ink = Color(0xFF263041)
private val PaperTop = Color(0xFFF9FCFF)
private val PaperBottom = Color(0xFFE9F2FA)
private val GridBlue = Color(0xFF8DBBE3)

/** Height of the perforated binding strip above the grid, in sheet units. */
internal const val SHEET_BAND = 0.9f

internal fun List<IPt>.toPath(u: Float, origin: Offset): Path = Path().apply {
    forEachIndexed { i, p ->
        val x = origin.x + p.x * u
        val y = origin.y + p.y * u
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Ray-casting point-in-polygon test in pixels; used for picking pieces. */
internal fun pickHit(outline: List<IPt>, u: Float, origin: Offset, at: Offset): Boolean {
    var inside = false
    var j = outline.lastIndex
    for (i in outline.indices) {
        val xi = origin.x + outline[i].x * u; val yi = origin.y + outline[i].y * u
        val xj = origin.x + outline[j].x * u; val yj = origin.y + outline[j].y * u
        if ((yi > at.y) != (yj > at.y) && at.x < (xj - xi) * (at.y - yi) / (yj - yi) + xi) inside = !inside
        j = i
    }
    return inside
}

/** Light squared paper with rounded corners, a soft shadow, a perforated binding strip and a thin blue grid aligned to [gridOrigin]. */
internal fun DrawScope.drawParadoxSheet(topLeft: Offset, size: Size, u: Float, gridOrigin: Offset) {
    val radius = CornerRadius(u * 0.55f)
    for (k in 3 downTo 1) {
        val spread = u * 0.1f * k
        drawRoundRect(Color(0xFF0B1B33).copy(alpha = 0.07f), topLeft + Offset(-spread * 0.4f, spread * 0.5f), Size(size.width + spread * 0.8f, size.height + spread), CornerRadius(radius.x + spread * 0.5f))
    }
    drawRoundRect(Brush.verticalGradient(listOf(PaperTop, PaperBottom), topLeft.y, topLeft.y + size.height), topLeft, size, radius)
    val sheet = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(topLeft, size), radius)) }
    val gridTop = topLeft.y + SHEET_BAND * u
    clipPath(sheet) {
        val line = GridBlue.copy(alpha = 0.55f)
        val w = (u * 0.03f).coerceAtLeast(1f)
        var x = gridOrigin.x - kotlin.math.floor((gridOrigin.x - topLeft.x) / u) * u
        while (x <= topLeft.x + size.width) { drawLine(line, Offset(x, gridTop), Offset(x, topLeft.y + size.height), w); x += u }
        var y = gridOrigin.y - kotlin.math.floor((gridOrigin.y - gridTop) / u) * u
        while (y <= topLeft.y + size.height) { if (y >= gridTop) drawLine(line, Offset(topLeft.x, y), Offset(topLeft.x + size.width, y), w); y += u }
        // binding strip: tinted band, tear line and punched holes
        drawRect(Color(0xFFD7E6F3), topLeft, Size(size.width, SHEET_BAND * u))
        drawLine(GridBlue.copy(alpha = 0.9f), Offset(topLeft.x, gridTop), Offset(topLeft.x + size.width, gridTop), w * 1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.18f, u * 0.14f)))
        val holes = ((size.width / (u * 1.6f)).toInt()).coerceAtLeast(3)
        val gap = size.width / holes
        for (k in 0 until holes) {
            val c = Offset(topLeft.x + gap * (k + 0.5f), topLeft.y + SHEET_BAND * u * 0.5f)
            drawCircle(Color(0xFF8FA4BA), u * 0.17f, c)
            drawCircle(Color(0xFF5E7188), u * 0.17f, c, style = Stroke(u * 0.035f))
            drawCircle(Color(0xFFF4F9FF), u * 0.09f, c + Offset(-u * 0.03f, -u * 0.03f))
        }
    }
    drawRoundRect(Color(0xFF9DB5CC), topLeft, size, radius, style = Stroke((u * 0.04f).coerceAtLeast(1.2f)))
}

/** Flat coloured paper cut-out: a faint shadow, a light-to-saturated fill, an inner edge glow and a thin ink outline. */
internal fun DrawScope.drawParadoxPiece(path: Path, color: Color, u: Float, alpha: Float = 1f, raised: Boolean = false, selected: Boolean = false) {
    val b = path.getBounds()
    val drop = u * (if (raised) 0.16f else 0.06f)
    drawPath(Path().apply { addPath(path, Offset(drop * 0.4f, drop)) }, Color(0xFF0B1B33).copy(alpha = (if (raised) 0.3f else 0.16f) * alpha))
    drawPath(path, Brush.linearGradient(listOf(lerp(color, Color.White, 0.22f), color, lerp(color, Ink, 0.12f)), b.topLeft, b.bottomRight), alpha = alpha)
    clipPath(path) { drawPath(path, Color.White.copy(alpha = 0.32f * alpha), style = Stroke(u * 0.22f, join = StrokeJoin.Round)) }
    drawPath(path, Ink.copy(alpha = 0.88f * alpha), style = Stroke((u * 0.07f).coerceAtLeast(1.6f), cap = StrokeCap.Round, join = StrokeJoin.Round))
    if (selected) drawPath(path, Color(0xFFFFC21F), style = Stroke((u * 0.16f).coerceAtLeast(3f), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** The figure the pieces must fill: a faint blue wash with a dashed edge. */
internal fun DrawScope.drawParadoxTarget(path: Path, u: Float, solved: Float = 0f) {
    drawPath(path, lerp(Color(0xFF4A93DB), Color(0xFF55B26A), solved).copy(alpha = 0.10f + 0.1f * solved))
    drawPath(path, lerp(Color(0xFF3F6FA8), Color(0xFF55B26A), solved).copy(alpha = 0.9f), style = Stroke((u * 0.07f).coerceAtLeast(1.6f), join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.3f, u * 0.2f))))
}
