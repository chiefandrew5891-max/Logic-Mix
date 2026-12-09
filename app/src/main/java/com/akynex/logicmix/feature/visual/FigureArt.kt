package com.akynex.logicmix.feature.visual

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.visual.geo.Figure
import com.akynex.logicmix.domain.visual.geo.GeoFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Per-family artwork for pixel [Figure]s. Every look is a pure function of the cell values and positions, so a
 * transformed copy of a figure is drawn exactly like the transformed original: art can never create or hide a clue.
 */
internal enum class ArtStyle { STAMP, CRYSTAL, RINGS, GEMS, TILES, SILHOUETTE, KEY, FRAGMENT, EXTRUDE, PAPER, NET, GLASS, BLOB }

internal fun GeoFamily.artStyle(): ArtStyle = when (this) {
    GeoFamily.ROTATION -> ArtStyle.STAMP
    GeoFamily.MIRROR -> ArtStyle.CRYSTAL
    GeoFamily.MATRIX -> ArtStyle.RINGS
    GeoFamily.SEQUENCE -> ArtStyle.GEMS
    GeoFamily.ABSTRACT -> ArtStyle.TILES
    GeoFamily.SILHOUETTE -> ArtStyle.SILHOUETTE
    GeoFamily.KEYHOLE -> ArtStyle.KEY
    GeoFamily.FRAGMENT -> ArtStyle.FRAGMENT
    GeoFamily.SPATIAL -> ArtStyle.EXTRUDE
    GeoFamily.PAPER_FOLD -> ArtStyle.PAPER
    GeoFamily.CUBE_NET -> ArtStyle.NET
    GeoFamily.COMPOSE -> ArtStyle.GLASS
    GeoFamily.ODD_ONE -> ArtStyle.BLOB
}

/** A unit edge of the figure outline in cell coordinates (x1, y1, x2, y2). */
internal data class CellEdge(val x1: Int, val y1: Int, val x2: Int, val y2: Int)

/** Edges between a filled cell and a neighbour that is empty (or outside), or, when [seams], has another value. */
internal fun boundaryEdges(f: Figure, seams: Boolean = false): List<CellEdge> {
    val out = ArrayList<CellEdge>()
    fun other(x: Int, y: Int, v: Int): Boolean {
        if (x < 0 || y < 0 || x >= f.w || y >= f.h) return true
        val n = f[x, y]
        return n == 0 || (seams && n != v)
    }
    for (y in 0 until f.h) for (x in 0 until f.w) {
        val v = f[x, y]
        if (v == 0) continue
        if (other(x, y - 1, v)) out += CellEdge(x, y, x + 1, y)
        if (other(x, y + 1, v)) out += CellEdge(x, y + 1, x + 1, y + 1)
        if (other(x - 1, y, v)) out += CellEdge(x, y, x, y + 1)
        if (other(x + 1, y, v)) out += CellEdge(x + 1, y, x + 1, y + 1)
    }
    return out
}

private val Ink = Color(0xFF1E2433)
private val Hues = listOf(Color(0xFF4C9BFF), Color(0xFFFF6B7D), Color(0xFF3DDC97), Color(0xFFFFB300))
private fun hue(v: Int): Color = Hues[((v - 1) % 3 + 3) % 3]

private class Frame(val cell: Float, val left: Float, val top: Float) {
    fun x(cx: Int) = left + cx * cell
    fun y(cy: Int) = top + cy * cell
    fun cx(cx: Int) = left + (cx + 0.5f) * cell
    fun cy(cy: Int) = top + (cy + 0.5f) * cell
}

/** Draws [figure] in the style of its mechanic, centred and scaled to the available square. */
@Composable
internal fun FigureArt(figure: Figure, style: ArtStyle, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val dark = LogicMixTokens.colors.isDark
    Box(
        modifier.drawWithCache {
            val extra = if (style == ArtStyle.EXTRUDE) 0.3f else 0f
            // Margin in cells so outlines, shadows and the lock plate (which bleeds past the grid) never touch the edge.
            val m = if (style == ArtStyle.KEY && figure.cells.any { it == Figure.DARK }) 0.55f else 0.16f
            val cell = minOf(size.width / (figure.w + extra + 2 * m), size.height / (figure.h + extra + 2 * m))
            val frame = Frame(cell, (size.width - cell * (figure.w + extra)) / 2, (size.height - cell * (figure.h + extra)) / 2)
            val edges = boundaryEdges(figure, seams = false)
            val seams = boundaryEdges(figure, seams = true)
            val outer = edgePath(edges, frame)
            val seamPath = edgePath(seams, frame)
            onDrawBehind { drawFigure(figure, style, frame, outer, seamPath, ink, dark) }
        },
    )
}

private fun edgePath(edges: List<CellEdge>, fr: Frame) = Path().apply {
    for (e in edges) { moveTo(fr.x(e.x1), fr.y(e.y1)); lineTo(fr.x(e.x2), fr.y(e.y2)) }
}

private inline fun Figure.forCells(block: (Int, Int, Int) -> Unit) {
    for (y in 0 until h) for (x in 0 until w) { val v = this[x, y]; if (v != 0) block(x, y, v) }
}

private fun DrawScope.fillCells(f: Figure, fr: Frame, color: (Int) -> Color, grow: Float = 0.5f, dx: Float = 0f, dy: Float = 0f) {
    f.forCells { x, y, v -> drawRect(color(v), Offset(fr.x(x) - grow + dx, fr.y(y) - grow + dy), Size(fr.cell + grow * 2, fr.cell + grow * 2)) }
}

private fun DrawScope.drawFigure(f: Figure, style: ArtStyle, fr: Frame, outer: Path, seams: Path, ink: Color, dark: Boolean) {
    val c = fr.cell
    val box = Size(c * f.w, c * f.h)
    val tl = Offset(fr.left, fr.top)
    fun shade(base: Color) = Brush.verticalGradient(listOf(lerp(base, Color.White, 0.3f), base, lerp(base, Color.Black, 0.3f)), tl.y, tl.y + box.height)
    val round = Stroke(c * 0.12f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
    when (style) {
        ArtStyle.STAMP -> {
            // one solid ink-stamped shape; colour regions are separated by a thin white seam
            f.forCells { x, y, v -> drawRect(shade(hue(v)), Offset(fr.x(x) - 0.5f, fr.y(y) - 0.5f), Size(c + 1f, c + 1f)) }
            drawPath(seams, Color.White.copy(alpha = 0.55f), style = Stroke(c * 0.05f, cap = StrokeCap.Round))
            drawPath(outer, Ink, style = round)
        }
        ArtStyle.CRYSTAL -> {
            drawPath(outer, Color(0xFF7FA8C9).copy(alpha = 0.35f), style = Stroke(c * 0.3f, cap = StrokeCap.Round))
            f.forCells { x, y, v ->
                val base = lerp(hue(v), Color(0xFF9FD8F5), 0.35f)
                drawRect(Brush.linearGradient(listOf(lerp(base, Color.White, 0.5f), base, lerp(base, Color(0xFF1B4D7A), 0.45f)), Offset(fr.x(x), fr.y(y)), Offset(fr.x(x) + c, fr.y(y) + c)), Offset(fr.x(x) - 0.5f, fr.y(y) - 0.5f), Size(c + 1f, c + 1f))
                drawLine(Color.White.copy(alpha = 0.45f), Offset(fr.x(x) + c * 0.15f, fr.y(y) + c * 0.15f), Offset(fr.x(x) + c * 0.5f, fr.y(y) + c * 0.15f), c * 0.07f, StrokeCap.Round)
            }
            drawPath(outer, Color.White.copy(alpha = 0.85f), style = Stroke(c * 0.06f, cap = StrokeCap.Round))
        }
        ArtStyle.RINGS -> f.forCells { x, y, v ->
            val col = Offset(fr.cx(x), fr.cy(y)); val r = c * 0.36f; val k = hue(v)
            when (((v - 1) % 3 + 3) % 3) {
                0 -> { drawCircle(k.copy(alpha = 0.25f), r, col); drawCircle(k, r * 0.85f, col, style = Stroke(c * 0.14f)) }
                1 -> { drawPath(polygonPath(listOf(Offset(col.x, col.y - r * 1.1f), Offset(col.x + r * 0.9f, col.y), Offset(col.x, col.y + r * 1.1f), Offset(col.x - r * 0.9f, col.y))), k); drawCircle(Color.White.copy(alpha = 0.7f), r * 0.2f, col) }
                else -> { drawPath(polygonPath(listOf(Offset(col.x, col.y - r), Offset(col.x + r * 1.05f, col.y + r * 0.85f), Offset(col.x - r * 1.05f, col.y + r * 0.85f))), k); drawPath(polygonPath(listOf(Offset(col.x, col.y - r * 0.2f), Offset(col.x + r * 0.4f, col.y + r * 0.5f), Offset(col.x - r * 0.4f, col.y + r * 0.5f))), Color.White.copy(alpha = 0.6f)) }
            }
        }
        ArtStyle.GEMS -> f.forCells { x, y, v ->
            val col = Offset(fr.cx(x), fr.cy(y)); val r = c * 0.4f; val k = hue(v)
            when (((v - 1) % 3 + 3) % 3) {
                0 -> { val s = polygonPath(starPoints(col, r * 1.1f, r * 0.5f)); drawPath(s, k); drawPath(s, Ink.copy(alpha = 0.6f), style = Stroke(c * 0.03f)) }
                1 -> { val hx = polygonPath(List(6) { i -> val a = PI / 3 * i; Offset(col.x + r * cos(a).toFloat(), col.y + r * sin(a).toFloat()) }); drawPath(hx, k); drawPath(hx, Color.White.copy(alpha = 0.6f), style = Stroke(c * 0.04f)); drawCircle(Color.White.copy(alpha = 0.55f), r * 0.25f, col) }
                else -> { val t = r * 0.42f; drawPath(polygonPath(listOf(Offset(col.x - t, col.y - r), Offset(col.x + t, col.y - r), Offset(col.x + t, col.y - t), Offset(col.x + r, col.y - t), Offset(col.x + r, col.y + t), Offset(col.x + t, col.y + t), Offset(col.x + t, col.y + r), Offset(col.x - t, col.y + r), Offset(col.x - t, col.y + t), Offset(col.x - r, col.y + t), Offset(col.x - r, col.y - t), Offset(col.x - t, col.y - t))), k) }
            }
        }
        ArtStyle.TILES -> f.forCells { x, y, v ->
            val col = Offset(fr.cx(x), fr.cy(y)); val r = c * 0.42f; val k = hue(v)
            when (((v - 1) % 3 + 3) % 3) {
                0 -> for (a in 0 until 4) drawCircle(k, r * 0.5f, Offset(col.x + r * 0.5f * cos(a * PI / 2).toFloat(), col.y + r * 0.5f * sin(a * PI / 2).toFloat())).also { if (a == 3) drawCircle(Color.White.copy(alpha = 0.7f), r * 0.22f, col) }
                1 -> { drawCircle(k, r, col); drawCircle(Color.White.copy(alpha = 0.85f), r * 0.62f, col); drawCircle(k, r * 0.32f, col) }
                else -> { val d = polygonPath(listOf(Offset(col.x, col.y - r * 1.1f), Offset(col.x + r * 1.1f, col.y), Offset(col.x, col.y + r * 1.1f), Offset(col.x - r * 1.1f, col.y))); drawPath(d, k); drawPath(polygonPath(listOf(Offset(col.x, col.y - r * 0.5f), Offset(col.x + r * 0.5f, col.y), Offset(col.x, col.y + r * 0.5f), Offset(col.x - r * 0.5f, col.y))), Color.White.copy(alpha = 0.75f)) }
            }
        }
        ArtStyle.SILHOUETTE -> {
            fillCells(f, fr, { Color.Black.copy(alpha = 0.28f) }, 0.5f, c * 0.08f, c * 0.1f)
            fillCells(f, fr, { v -> if (v == Figure.DARK) (if (dark) Color(0xFF4A5472) else Color(0xFF2E3548)) else if (v == 1) Color(0xFF7D8AA3) else Color(0xFF5E6C86) })
            drawPath(outer, if (dark) Color(0xFFC3CCE4) else Ink, style = round)
        }
        ArtStyle.KEY -> {
            if (f.cells.any { it == Figure.DARK }) {
                // lock plate with the keyhole profile cut into it
                val plate = CornerRadius(c * 0.5f)
                drawRoundRect(Brush.linearGradient(listOf(Color(0xFFF6DC8A), Color(0xFFC8912B), Color(0xFF8A5E14)), tl, tl + Offset(box.width, box.height)), tl - Offset(c * 0.4f, c * 0.4f), Size(box.width + c * 0.8f, box.height + c * 0.8f), plate)
                drawRoundRect(Color(0xFF5E3F0C), tl - Offset(c * 0.4f, c * 0.4f), Size(box.width + c * 0.8f, box.height + c * 0.8f), plate, style = Stroke(c * 0.07f))
                for (sx in listOf(-0.22f, f.w + 0.22f)) for (sy in listOf(-0.22f, f.h + 0.22f)) {
                    val p = Offset(fr.left + sx * c, fr.top + sy * c)
                    drawCircle(Color(0xFF6B4A10), c * 0.1f, p); drawLine(Color(0xFF2E1F05), p - Offset(c * 0.07f, c * 0.07f), p + Offset(c * 0.07f, c * 0.07f), c * 0.03f)
                }
                fillCells(f, fr, { Color(0xFF14110D) })
                drawPath(outer, Color(0xFFFFE9A8), style = Stroke(c * 0.06f, cap = StrokeCap.Round))
            } else {
                fillCells(f, fr, { Color.Black.copy(alpha = 0.3f) }, 0.5f, c * 0.06f, c * 0.08f)
                f.forCells { x, y, _ -> drawRect(Brush.linearGradient(listOf(Color(0xFFFFE9A8), Color(0xFFD9A22E), Color(0xFF8A5E14)), tl, tl + Offset(box.width, box.height)), Offset(fr.x(x) - 0.5f, fr.y(y) - 0.5f), Size(c + 1f, c + 1f)) }
                drawPath(outer, Color(0xFF4A3208), style = round)
                drawPath(outer, Color(0xFFFFF3C4).copy(alpha = 0.7f), style = Stroke(c * 0.03f, cap = StrokeCap.Round))
            }
        }
        ArtStyle.FRAGMENT -> {
            val gap = c * 0.05f
            f.forCells { x, y, v ->
                val o = Offset(fr.x(x) + gap, fr.y(y) + gap); val s = Size(c - gap * 2, c - gap * 2)
                if (v == Figure.HIDDEN) {
                    drawRoundRect(Ink.copy(alpha = 0.55f), o, s, CornerRadius(c * 0.1f))
                    drawRoundRect(Color(0xFFFFD34D), o + Offset(c * 0.06f, c * 0.06f), Size(s.width - c * 0.12f, s.height - c * 0.12f), CornerRadius(c * 0.08f), style = Stroke(c * 0.05f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(c * 0.16f, c * 0.1f))))
                } else {
                    val k = hue(v)
                    drawRoundRect(shade(k), o, s, CornerRadius(c * 0.1f))
                    val m = Offset(fr.cx(x), fr.cy(y))
                    when (((v - 1) % 3 + 3) % 3) {
                        0 -> drawCircle(Color.White.copy(alpha = 0.7f), c * 0.12f, m)
                        1 -> { drawLine(Color.White.copy(alpha = 0.7f), m - Offset(c * 0.14f, c * 0.14f), m + Offset(c * 0.14f, c * 0.14f), c * 0.06f, StrokeCap.Round); drawLine(Color.White.copy(alpha = 0.7f), m + Offset(-c * 0.14f, c * 0.14f), m + Offset(c * 0.14f, -c * 0.14f), c * 0.06f, StrokeCap.Round) }
                        else -> drawCircle(Color.White.copy(alpha = 0.7f), c * 0.15f, m, style = Stroke(c * 0.05f))
                    }
                }
            }
        }
        ArtStyle.EXTRUDE -> {
            val d = c * 0.3f
            val sideColor = { v: Int -> lerp(hue(v), Color.Black, 0.45f) }
            for (i in 3 downTo 1) fillCells(f, fr, sideColor, 0.5f, d * i / 3f, d * i / 3f)
            f.forCells { x, y, v -> drawRect(Brush.linearGradient(listOf(lerp(hue(v), Color.White, 0.4f), hue(v)), Offset(fr.x(x), fr.y(y)), Offset(fr.x(x) + c, fr.y(y) + c)), Offset(fr.x(x) - 0.5f, fr.y(y) - 0.5f), Size(c + 1f, c + 1f)) }
            drawPath(outer, Color.White.copy(alpha = 0.6f), style = Stroke(c * 0.04f, cap = StrokeCap.Round))
        }
        ArtStyle.PAPER -> {
            val pad = c * 0.12f
            val sheet = CornerRadius(c * 0.12f)
            drawRoundRect(Color.Black.copy(alpha = 0.25f), tl + Offset(c * 0.07f, c * 0.1f), box, sheet)
            drawRoundRect(Color(0xFFF7F1DF), tl, box, sheet)
            val g = Color(0xFF7FA8D6).copy(alpha = 0.45f)
            for (i in 1 until f.w) drawLine(g, Offset(fr.x(i), tl.y + pad), Offset(fr.x(i), tl.y + box.height - pad), c * 0.015f)
            for (j in 1 until f.h) drawLine(g, Offset(tl.x + pad, fr.y(j)), Offset(tl.x + box.width - pad, fr.y(j)), c * 0.015f)
            drawRoundRect(Color(0xFFB9AE8E), tl, box, sheet, style = Stroke(c * 0.03f))
            f.forCells { x, y, v ->
                if (v == Figure.HOLE) {
                    val m = Offset(fr.cx(x), fr.cy(y))
                    drawCircle(Color(0xFFB9AE8E), c * 0.27f, m)
                    drawCircle(Color(0xFF2A2630), c * 0.22f, m)
                    drawCircle(Color.White.copy(alpha = 0.18f), c * 0.22f, m + Offset(c * 0.03f, -c * 0.03f), style = Stroke(c * 0.03f))
                }
            }
        }
        ArtStyle.NET -> {
            f.forCells { x, y, _ -> drawRect(Brush.linearGradient(listOf(Color(0xFFEAF2FF), Color(0xFF9DBCE8)), Offset(fr.x(x), fr.y(y)), Offset(fr.x(x) + c, fr.y(y) + c)), Offset(fr.x(x) - 0.5f, fr.y(y) - 0.5f), Size(c + 1f, c + 1f)) }
            drawPath(seamsOfNet(f, fr), Color(0xFF3F5F94), style = Stroke(c * 0.035f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(c * 0.12f, c * 0.08f))))
            drawPath(outer, Color(0xFF243B63), style = round)
        }
        ArtStyle.GLASS -> {
            val r = CornerRadius(c * 0.34f)
            f.forCells { x, y, v -> drawRoundRect(Color.White.copy(alpha = 0.9f), Offset(fr.x(x) - c * 0.02f, fr.y(y) - c * 0.02f), Size(c * 1.04f, c * 1.04f), r, style = Stroke(c * 0.12f)) }
            f.forCells { x, y, v -> val k = hue(v); drawRoundRect(k.copy(alpha = 0.85f), Offset(fr.x(x) + c * 0.04f, fr.y(y) + c * 0.04f), Size(c * 0.92f, c * 0.92f), r) }
            f.forCells { x, y, _ -> drawRoundRect(Color.White.copy(alpha = 0.35f), Offset(fr.x(x) + c * 0.15f, fr.y(y) + c * 0.12f), Size(c * 0.5f, c * 0.18f), CornerRadius(c * 0.09f)) }
        }
        ArtStyle.BLOB -> {
            f.forCells { x, y, v -> drawCircle(Ink.copy(alpha = 0.9f), c * 0.64f, Offset(fr.cx(x), fr.cy(y))) }
            f.forCells { x, y, v -> drawCircle(shade(hue(v)), c * 0.58f, Offset(fr.cx(x), fr.cy(y))) }
            f.forCells { x, y, _ -> drawCircle(Color.White.copy(alpha = 0.35f), c * 0.14f, Offset(fr.cx(x) - c * 0.14f, fr.cy(y) - c * 0.16f)) }
        }
    }
}

/** Inner fold lines of a net: the edges shared by two filled cells. */
private fun seamsOfNet(f: Figure, fr: Frame) = Path().apply {
    for (y in 0 until f.h) for (x in 0 until f.w) {
        if (f[x, y] == 0) continue
        if (x + 1 < f.w && f[x + 1, y] != 0) { moveTo(fr.x(x + 1), fr.y(y)); lineTo(fr.x(x + 1), fr.y(y + 1)) }
        if (y + 1 < f.h && f[x, y + 1] != 0) { moveTo(fr.x(x), fr.y(y + 1)); lineTo(fr.x(x + 1), fr.y(y + 1)) }
    }
}
