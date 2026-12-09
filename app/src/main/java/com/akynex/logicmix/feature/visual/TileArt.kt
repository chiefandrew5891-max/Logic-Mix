package com.akynex.logicmix.feature.visual

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import com.akynex.logicmix.domain.visual.ShapeKind
import com.akynex.logicmix.domain.visual.Tile
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Art for the classic Visual Patterns tiles. A puzzle picks one of three skins from its id; inside a puzzle every
 * [ShapeKind] keeps a distinct silhouette. Each silhouette keeps the rotational symmetry of the kind it replaces, so a
 * decoration never makes two tiles that the rule treats as equal look different (and vice versa).
 */
internal const val TILE_SKINS = 3

internal fun tileSkin(puzzleId: String): Int = Math.floorMod(puzzleId.hashCode(), TILE_SKINS)

private fun polygon(c: Offset, radius: Float, n: Int, startDeg: Float): Path = Path().apply {
    for (i in 0 until n) {
        val a = (startDeg + 360f * i / n) * PI.toFloat() / 180f
        val p = Offset(c.x + radius * cos(a), c.y + radius * sin(a))
        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
}

private fun star(c: Offset, outer: Float, inner: Float, points: Int): Path = Path().apply {
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) outer else inner
        val a = (-90f + 180f * i / points) * PI.toFloat() / 180f
        val p = Offset(c.x + r * cos(a), c.y + r * sin(a))
        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
}

private fun rosette(c: Offset, r: Float, lobes: Int): Path = Path().apply {
    val steps = lobes * 8
    for (i in 0 until steps) {
        val a = 2 * PI.toFloat() * i / steps
        val rr = r * (0.9f + 0.1f * cos(lobes * a))
        val p = Offset(c.x + rr * cos(a), c.y + rr * sin(a))
        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
}

// Points up at rotation 0, like the classic arrow.
private fun arrow(c: Offset, s: Float, notch: Boolean): Path = Path().apply {
    val w = s * 0.22f
    moveTo(c.x, c.y - s / 2)
    lineTo(c.x + s / 2, c.y)
    lineTo(c.x + w, c.y)
    lineTo(c.x + w, c.y + s / 2)
    if (notch) lineTo(c.x, c.y + s * 0.3f)
    lineTo(c.x - w, c.y + s / 2)
    lineTo(c.x - w, c.y)
    lineTo(c.x - s / 2, c.y)
    close()
}

private fun triangle(c: Offset, s: Float): Path = Path().apply {
    moveTo(c.x, c.y - s / 2); lineTo(c.x + s / 2, c.y + s / 2); lineTo(c.x - s / 2, c.y + s / 2); close()
}

private fun diamond(c: Offset, s: Float): Path = Path().apply {
    moveTo(c.x, c.y - s / 2); lineTo(c.x + s / 2, c.y); lineTo(c.x, c.y + s / 2); lineTo(c.x - s / 2, c.y); close()
}

private fun capsule(c: Offset, s: Float): Path = Path().apply {
    val w = s * 0.18f
    addRoundRect(androidx.compose.ui.geometry.RoundRect(c.x - w / 2, c.y - s / 2, c.x + w / 2, c.y + s / 2, CornerRadius(w / 2)))
}

private fun roundSquare(c: Offset, s: Float): Path = Path().apply {
    addRoundRect(androidx.compose.ui.geometry.RoundRect(c.x - s / 2, c.y - s / 2, c.x + s / 2, c.y + s / 2, CornerRadius(s * 0.14f)))
}

private fun circle(c: Offset, s: Float): Path = Path().apply {
    addOval(androidx.compose.ui.geometry.Rect(c.x - s / 2, c.y - s / 2, c.x + s / 2, c.y + s / 2))
}

internal fun tileShape(kind: ShapeKind, skin: Int, c: Offset, s: Float): Path = when (skin) {
    1 -> when (kind) {
        ShapeKind.CIRCLE -> rosette(c, s / 2, 12)
        ShapeKind.SQUARE -> polygon(c, s / 2 / cos(PI.toFloat() / 8), 8, 22.5f)
        ShapeKind.TRIANGLE -> triangle(c, s)
        ShapeKind.DIAMOND -> star(c, s / 2, s * 0.2f, 4)
        ShapeKind.ARROW -> arrow(c, s, true)
        ShapeKind.LINE -> capsule(c, s)
    }
    2 -> when (kind) {
        ShapeKind.CIRCLE -> circle(c, s)
        ShapeKind.SQUARE -> roundSquare(c, s)
        ShapeKind.TRIANGLE -> triangle(c, s)
        ShapeKind.DIAMOND -> star(c, s / 2, s * 0.32f, 8)
        ShapeKind.ARROW -> arrow(c, s, false)
        ShapeKind.LINE -> capsule(c, s)
    }
    else -> when (kind) {
        ShapeKind.CIRCLE -> circle(c, s)
        ShapeKind.SQUARE -> roundSquare(c, s)
        ShapeKind.TRIANGLE -> triangle(c, s)
        ShapeKind.DIAMOND -> diamond(c, s)
        ShapeKind.ARROW -> arrow(c, s, false)
        ShapeKind.LINE -> capsule(c, s)
    }
}

internal fun tileCenters(tile: Tile): Pair<List<Offset>, Float> = when {
    tile.slot in 0..3 -> listOf(listOf(.28f, .28f), listOf(.72f, .28f), listOf(.72f, .72f), listOf(.28f, .72f))[tile.slot].let { listOf(Offset(it[0], it[1])) to .3f }
    tile.count == 2 -> listOf(Offset(.3f, .5f), Offset(.7f, .5f)) to .34f
    tile.count == 3 -> listOf(Offset(.5f, .3f), Offset(.3f, .7f), Offset(.7f, .7f)) to .3f
    tile.count >= 4 -> listOf(Offset(.3f, .3f), Offset(.7f, .3f), Offset(.3f, .7f), Offset(.7f, .7f)) to .3f
    else -> listOf(Offset(.5f, .5f)) to .52f
}

internal fun DrawScope.drawTileArt(tile: Tile, fill: Color, outline: Color, skin: Int) {
    val (centers, relSize) = tileCenters(tile)
    val side = size.minDimension
    val s = side * relSize
    val line = side * 0.035f
    val stroke = Stroke(width = line, join = StrokeJoin.Round)
    centers.forEach { rel ->
        val c = Offset(rel.x * side, rel.y * side)
        rotate(tile.rotation.toFloat(), c) {
            val path = tileShape(tile.kind, skin, c, s)
            val light = lerp(fill, Color.White, 0.45f)
            val dark = lerp(fill, Color.Black, 0.32f)
            when (skin) {
                1 -> {
                    drawPath(path, fill)
                    drawPath(path, outline, style = stroke)
                    // Inset ring: same silhouette at 60%, so it follows the shape and its symmetry.
                    drawPath(tileShape(tile.kind, skin, c, s * 0.6f), Color.White.copy(alpha = 0.75f), style = Stroke(width = line * 0.7f, join = StrokeJoin.Round))
                }
                2 -> {
                    drawPath(path, fill.copy(alpha = 0.2f))
                    drawPath(path, fill, style = Stroke(width = line * 2.2f, join = StrokeJoin.Round, cap = StrokeCap.Round))
                    drawPath(path, outline.copy(alpha = 0.5f), style = Stroke(width = line * 0.5f, join = StrokeJoin.Round))
                    if (tile.kind == ShapeKind.CIRCLE) drawCircle(fill, s * 0.12f, c)
                }
                else -> {
                    val b = Brush.linearGradient(listOf(light, fill, dark), Offset(c.x - s / 2, c.y - s / 2), Offset(c.x + s / 2, c.y + s / 2))
                    drawPath(path, b)
                    drawPath(path, outline, style = stroke)
                    if (tile.kind == ShapeKind.DIAMOND) {
                        drawLine(Color.White.copy(alpha = 0.5f), Offset(c.x - s / 2, c.y), Offset(c.x + s / 2, c.y), line * 0.6f)
                        drawLine(Color.White.copy(alpha = 0.5f), Offset(c.x, c.y - s / 2), Offset(c.x, c.y + s / 2), line * 0.6f)
                    }
                }
            }
        }
    }
}
