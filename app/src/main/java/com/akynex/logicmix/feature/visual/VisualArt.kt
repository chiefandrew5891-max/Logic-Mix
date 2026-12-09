package com.akynex.logicmix.feature.visual

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedural, per-mechanic artwork (VISUAL DIVERSITY STANDARD). Everything here is plain DrawScope code with no
 * game logic and no allocations beyond small Paths, so it is cheap to draw and can be type-checked off-device.
 */

/** Symbols stamped on cube-net faces. Purely cosmetic: assigned by face index, never part of the rules. */
internal enum class FaceSymbol { STAR, CIRCLE, TRIANGLE, DIAMOND, MOON, LEAF }

internal fun faceSymbolOf(index: Int): FaceSymbol = FaceSymbol.entries[((index % 6) + 6) % 6]

/** Vertices of an n-point star centred on [c]; pure so it can be unit-tested. */
internal fun starPoints(c: Offset, outer: Float, inner: Float, points: Int = 5): List<Offset> = List(points * 2) { i ->
    val r = if (i % 2 == 0) outer else inner
    val a = -PI / 2 + i * PI / points
    Offset(c.x + (r * cos(a)).toFloat(), c.y + (r * sin(a)).toFloat())
}

internal fun polygonPath(points: List<Offset>): Path = Path().apply {
    points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
    close()
}

internal fun DrawScope.drawFaceSymbol(symbol: FaceSymbol, c: Offset, r: Float, color: Color) {
    when (symbol) {
        FaceSymbol.STAR -> drawPath(polygonPath(starPoints(c, r, r * 0.45f)), color)
        FaceSymbol.CIRCLE -> drawCircle(color, r * 0.85f, c)
        FaceSymbol.TRIANGLE -> drawPath(polygonPath(listOf(Offset(c.x, c.y - r), Offset(c.x + r, c.y + r * 0.8f), Offset(c.x - r, c.y + r * 0.8f))), color)
        FaceSymbol.DIAMOND -> drawPath(polygonPath(listOf(Offset(c.x, c.y - r), Offset(c.x + r * 0.7f, c.y), Offset(c.x, c.y + r), Offset(c.x - r * 0.7f, c.y))), color)
        FaceSymbol.MOON -> {
            val moon = Path().apply {
                moveTo(c.x + r * 0.2f, c.y - r)
                cubicTo(c.x - r * 1.5f, c.y - r * 0.6f, c.x - r * 1.5f, c.y + r * 0.6f, c.x + r * 0.2f, c.y + r)
                cubicTo(c.x - r * 0.6f, c.y + r * 0.4f, c.x - r * 0.6f, c.y - r * 0.4f, c.x + r * 0.2f, c.y - r)
                close()
            }
            drawPath(moon, color)
        }
        FaceSymbol.LEAF -> {
            val leaf = Path().apply {
                moveTo(c.x - r, c.y + r * 0.7f)
                quadraticTo(c.x - r * 0.6f, c.y - r, c.x + r, c.y - r * 0.8f)
                quadraticTo(c.x + r * 0.8f, c.y + r * 0.7f, c.x - r, c.y + r * 0.7f)
                close()
            }
            drawPath(leaf, color)
        }
    }
}

/** Dark asphalt parking lot with lane markings; the exit gap is on the right edge at row [exitRow]. */
internal fun DrawScope.drawParkingLot(topLeft: Offset, size: Size, cols: Int, rows: Int, exitRow: Int, cell: Float) {
    val r = CornerRadius(cell * 0.3f)
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF3A3F4A), Color(0xFF262A33)), topLeft.y, topLeft.y + size.height), topLeft, size, r)
    val line = Color.White.copy(alpha = 0.18f)
    val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(cell * 0.25f, cell * 0.2f))
    for (i in 1 until rows) drawLine(line, Offset(topLeft.x, topLeft.y + i * cell), Offset(topLeft.x + size.width, topLeft.y + i * cell), strokeWidth = 2f, pathEffect = dash)
    drawRoundRect(Color(0xFFE9B949), topLeft, size, r, style = Stroke(cell * 0.06f))
    // exit gap: repaint the border segment as asphalt and add an arrow
    val ex = topLeft.x + size.width
    val ey = topLeft.y + exitRow * cell
    drawRect(Color(0xFF262A33), Offset(ex - cell * 0.12f, ey + cell * 0.08f), Size(cell * 0.24f, cell * 0.84f))
    val arrow = polygonPath(listOf(Offset(ex + cell * 0.05f, ey + cell * 0.25f), Offset(ex + cell * 0.45f, ey + cell * 0.5f), Offset(ex + cell * 0.05f, ey + cell * 0.75f)))
    drawPath(arrow, Color(0xFF4CD964))
}

/**
 * Top-view car filling [size] at [topLeft]. The long axis follows the larger side, so cars, vans (3 cells) and
 * trucks are chosen by length only; the main car [isMain] is red-lit with headlights on.
 */
internal fun DrawScope.drawCar(topLeft: Offset, size: Size, body: Color, isMain: Boolean, lengthCells: Int) {
    val horizontal = size.width >= size.height
    val len = if (horizontal) size.width else size.height
    val wid = if (horizontal) size.height else size.width
    val center = Offset(topLeft.x + size.width / 2, topLeft.y + size.height / 2)
    translate(center.x, center.y) {
        rotate(if (horizontal) 0f else 90f, Offset.Zero) {
            val x0 = -len / 2
            val y0 = -wid / 2
            val corner = CornerRadius(wid * 0.28f)
            val wheel = Color(0xFF15171C)
            val ww = len * 0.16f
            for (fx in listOf(x0 + len * 0.14f, x0 + len * 0.86f - ww)) {
                drawRoundRect(wheel, Offset(fx, y0 - wid * 0.04f), Size(ww, wid * 0.14f), CornerRadius(3f))
                drawRoundRect(wheel, Offset(fx, y0 + wid * 0.90f), Size(ww, wid * 0.14f), CornerRadius(3f))
            }
            drawRoundRect(Color.Black.copy(alpha = 0.28f), Offset(x0, y0 + wid * 0.06f), Size(len, wid), corner)
            drawRoundRect(Brush.verticalGradient(listOf(lerp(body, Color.White, 0.3f), body, lerp(body, Color.Black, 0.35f)), y0, y0 + wid), Offset(x0, y0), Size(len, wid), corner)
            val glass = Color(0xFF9FD6F2)
            val truck = lengthCells >= 3
            val cabW = if (truck) len * 0.26f else len * 0.5f
            val cabX = if (truck) x0 + len * 0.62f else x0 + len * 0.24f
            if (truck) {
                drawRoundRect(lerp(body, Color.Black, 0.15f), Offset(x0 + len * 0.06f, y0 + wid * 0.1f), Size(len * 0.5f, wid * 0.8f), CornerRadius(wid * 0.1f))
                drawRoundRect(Color.White.copy(alpha = 0.12f), Offset(x0 + len * 0.06f, y0 + wid * 0.1f), Size(len * 0.5f, wid * 0.8f), CornerRadius(wid * 0.1f), style = Stroke(2f))
            }
            drawRoundRect(glass, Offset(cabX, y0 + wid * 0.14f), Size(cabW, wid * 0.72f), CornerRadius(wid * 0.18f))
            if (!truck) drawRoundRect(lerp(body, Color.White, 0.2f), Offset(cabX + cabW * 0.18f, y0 + wid * 0.2f), Size(cabW * 0.64f, wid * 0.6f), CornerRadius(wid * 0.14f))
            val light = if (isMain) Color(0xFFFFF3A0) else Color(0xFFFFE9A8)
            drawRoundRect(light, Offset(x0 + len - len * 0.06f, y0 + wid * 0.12f), Size(len * 0.05f, wid * 0.2f), CornerRadius(2f))
            drawRoundRect(light, Offset(x0 + len - len * 0.06f, y0 + wid * 0.68f), Size(len * 0.05f, wid * 0.2f), CornerRadius(2f))
            val tail = Color(0xFFD7263D)
            drawRoundRect(tail, Offset(x0 + len * 0.01f, y0 + wid * 0.12f), Size(len * 0.04f, wid * 0.2f), CornerRadius(2f))
            drawRoundRect(tail, Offset(x0 + len * 0.01f, y0 + wid * 0.68f), Size(len * 0.04f, wid * 0.2f), CornerRadius(2f))
            if (isMain) drawRoundRect(Color(0xFFFFD34D), Offset(x0, y0), Size(len, wid), corner, style = Stroke(wid * 0.07f))
        }
    }
}

/** Squared-notebook sheet. Deliberately theme-independent: it stays paper-white in dark theme, softened to avoid glare. */
internal fun DrawScope.drawNotebookSheet(topLeft: Offset, size: Size, cell: Float, gridOrigin: Offset) {
    val r = CornerRadius(14f)
    drawRoundRect(Color(0xFFF4F1E8), topLeft, size, r)
    val grid = Color(0xFF8FB8DE).copy(alpha = 0.55f)
    var x = gridOrigin.x - kotlin.math.floor((gridOrigin.x - topLeft.x) / cell) * cell
    while (x <= topLeft.x + size.width) { drawLine(grid, Offset(x, topLeft.y), Offset(x, topLeft.y + size.height), 1f); x += cell }
    var y = gridOrigin.y - kotlin.math.floor((gridOrigin.y - topLeft.y) / cell) * cell
    while (y <= topLeft.y + size.height) { drawLine(grid, Offset(topLeft.x, y), Offset(topLeft.x + size.width, y), 1f); y += cell }
    drawLine(Color(0xFFE57373).copy(alpha = 0.6f), Offset(topLeft.x + cell * 0.45f, topLeft.y), Offset(topLeft.x + cell * 0.45f, topLeft.y + size.height), 2f)
    drawRoundRect(Color(0xFF9AA3B2), topLeft, size, r, style = Stroke(2f))
}

private val CubeShade = listOf(1f, 0.82f, 0.64f)

/**
 * Small pseudo-isometric cube. [fold] 0..1 morphs three flat faces (laid in a row) into the assembled corner view,
 * so a solved net can "fold up". Faces carry the same cosmetic symbols as the net; no rule data is used.
 */
internal fun DrawScope.drawIsoCube(top: Offset, e: Float, fold: Float, palette: FamilyPalette) {
    val ax = e * 0.866f; val ay = e * 0.5f
    val iso = listOf(
        listOf(Offset(0f, 0f), Offset(ax, ay), Offset(0f, e), Offset(-ax, ay)),
        listOf(Offset(-ax, ay), Offset(0f, e), Offset(0f, 2 * e), Offset(-ax, e + ay)),
        listOf(Offset(0f, e), Offset(ax, ay), Offset(ax, e + ay), Offset(0f, 2 * e)),
    )
    val fx = -1.5f * e * 0.9f
    val flat = List(3) { i ->
        val x0 = fx + i * e * 0.9f * 1.05f + e * 0.45f; val y0 = e * 0.45f
        listOf(Offset(x0, y0), Offset(x0 + e * 0.9f, y0), Offset(x0 + e * 0.9f, y0 + e * 0.9f), Offset(x0, y0 + e * 0.9f))
    }
    val t = fold.coerceIn(0f, 1f)
    for (i in 0 until 3) {
        val q = List(4) { k -> androidx.compose.ui.geometry.lerp(flat[i][k], iso[i][k], t) + top }
        val base = lerp(Color(0xFFFFFFFF), Color.Black, 1f - CubeShade[i]).let { lerp(it, palette.piece(i), 0.2f) }
        val path = polygonPath(q)
        drawPath(path, base)
        drawPath(path, Color(0xFF3A3322), style = Stroke(e * 0.04f, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        val u = q[1] - q[0]; val v = q[3] - q[0]
        val m = androidx.compose.ui.graphics.Matrix(floatArrayOf(u.x, u.y, 0f, 0f, v.x, v.y, 0f, 0f, 0f, 0f, 1f, 0f, q[0].x, q[0].y, 0f, 1f))
        withTransform({ transform(m) }) { drawFaceSymbol(faceSymbolOf(i), Offset(0.5f, 0.5f), 0.26f, palette.piece(i)) }
    }
}
