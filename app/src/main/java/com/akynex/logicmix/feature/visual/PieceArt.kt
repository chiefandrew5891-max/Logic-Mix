package com.akynex.logicmix.feature.visual

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.akynex.logicmix.domain.visual.place.Lattice
import com.akynex.logicmix.domain.visual.place.PlaceFamily

/** Corner offsets of one lattice cell around its centre: a square, or a pointy-top hexagon (circumradius = cell size). */
internal fun cellCorners(grid: Grid): List<Offset> =
    if (grid.lattice == Lattice.SQUARE) {
        val h = grid.s / 2
        listOf(Offset(-h, -h), Offset(h, -h), Offset(h, h), Offset(-h, h))
    } else List(6) { i ->
        val a = Math.toRadians(60.0 * i - 30.0)
        Offset(grid.s * kotlin.math.cos(a).toFloat(), grid.s * kotlin.math.sin(a).toFloat())
    }

/** Outline of a union of cells: every cell edge with no neighbouring cell across it (or, with [inner], the shared edges). */
internal fun outlinePath(grid: Grid, centers: List<Offset>, inner: Boolean = false): Path {
    val corners = cellCorners(grid)
    val tol = grid.s * 0.4f
    val path = Path()
    for (c in centers) for (i in corners.indices) {
        val a = corners[i]; val b = corners[(i + 1) % corners.size]
        val nb = Offset(c.x + a.x + b.x, c.y + a.y + b.y)
        val has = centers.any { (it - nb).getDistanceSquared() < tol * tol }
        if (has == inner) { path.moveTo(c.x + a.x, c.y + a.y); path.lineTo(c.x + b.x, c.y + b.y) }
    }
    return path
}

private fun DrawScope.fillCells(grid: Grid, centers: List<Offset>, scratch: Path, dx: Float, dy: Float, grow: Float, paint: (Path) -> Unit) {
    val corners = cellCorners(grid)
    for (c in centers) {
        scratch.rewind()
        corners.forEachIndexed { i, o ->
            val x = c.x + o.x * grow + dx; val y = c.y + o.y * grow + dy
            if (i == 0) scratch.moveTo(x, y) else scratch.lineTo(x, y)
        }
        scratch.close()
        paint(scratch)
    }
}

/**
 * A whole piece drawn as ONE object: cells are fused (no gaps), only the outer contour is stroked and inner seams are
 * minimal. Each family has its own material so Polyomino, Hex, Dissection, Silhouette and Area Paradox pieces differ.
 */
internal fun DrawScope.drawPiece(
    grid: Grid, centers: List<Offset>, color: Color, alpha: Float = 1f, lift: Float = 1f,
    outline: Path = outlinePath(grid, centers), seams: Path? = null, highlight: Color? = null,
) {
    if (centers.isEmpty()) return
    val s = grid.s
    val scratch = Path()
    val top = centers.minOf { it.y } - grid.halfH
    val bottom = centers.maxOf { it.y } + grid.halfH
    val light = lerp(color, Color.White, 0.38f)
    val dark = lerp(color, Color.Black, 0.3f)
    val round = { w: Float -> Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round) }
    val seam = seams ?: outlinePath(grid, centers, inner = true)
    when (grid.family) {
        PlaceFamily.HEX -> {
            fillCells(grid, centers, scratch, 0f, s * 0.07f * lift, 1f) { drawPath(it, Color.Black.copy(alpha = 0.22f * alpha * lift)) }
            fillCells(grid, centers, scratch, 0f, 0f, 1.02f) { drawPath(it, Brush.verticalGradient(listOf(light, color, dark), top, bottom), alpha = alpha) }
            fillCells(grid, centers, scratch, 0f, 0f, 0.58f) { drawPath(it, Color.White.copy(alpha = 0.3f * alpha), style = Stroke(s * 0.05f)) }
            drawPath(outline, lerp(color, Color.White, 0.65f).copy(alpha = alpha), style = round(s * 0.12f))
            drawPath(outline, dark.copy(alpha = alpha), style = round(s * 0.05f))
        }
        PlaceFamily.PARADOX -> {
            fillCells(grid, centers, scratch, 0f, 0f, 1f) { drawPath(it, color.copy(alpha = 0.92f * alpha)) }
            drawPath(seam, Color(0xFF2B3140).copy(alpha = 0.3f * alpha), style = Stroke(s * 0.02f))
            drawPath(outline, Color(0xFF2B3140).copy(alpha = alpha), style = round(s * 0.06f))
        }
        PlaceFamily.DISSECTION -> {
            fillCells(grid, centers, scratch, s * 0.03f, s * 0.05f * lift, 1f) { drawPath(it, Color.Black.copy(alpha = 0.2f * alpha * lift)) }
            fillCells(grid, centers, scratch, 0f, 0f, 1.01f) { drawPath(it, color.copy(alpha = alpha)) }
            drawPath(outline, Color.White.copy(alpha = 0.9f * alpha), style = round(s * 0.07f))
            drawPath(outline, dark.copy(alpha = alpha), style = round(s * 0.025f))
        }
        PlaceFamily.SILHOUETTE -> {
            fillCells(grid, centers, scratch, s * 0.04f, s * 0.07f * lift, 1f) { drawPath(it, Color.Black.copy(alpha = 0.22f * alpha * lift)) }
            fillCells(grid, centers, scratch, 0f, 0f, 1.01f) { drawPath(it, lerp(color, Color(0xFF8A8F9C), 0.35f).copy(alpha = alpha)) }
            drawPath(outline, Color(0xFF1E2433).copy(alpha = alpha), style = round(s * 0.07f))
        }
        else -> { // POLYOMINO: soft raised plate, one rim, hairline seams
            fillCells(grid, centers, scratch, 0f, s * 0.08f * lift, 1f) { drawPath(it, Color.Black.copy(alpha = 0.22f * alpha * lift)) }
            fillCells(grid, centers, scratch, 0f, 0f, 1.01f) { drawPath(it, Brush.verticalGradient(listOf(light, color, dark), top, bottom), alpha = alpha) }
            drawPath(seam, Color.White.copy(alpha = 0.14f * alpha), style = Stroke(s * 0.02f))
            drawPath(outline, dark.copy(alpha = alpha), style = round(s * 0.07f))
            drawPath(outline, Color.White.copy(alpha = 0.3f * alpha), style = round(s * 0.02f))
        }
    }
    if (highlight != null) drawPath(outline, highlight, style = round(s * 0.09f))
}

/** The empty target area as one recessed region (Silhouette, Dissection): fused fill with a single dashed contour. */
internal fun DrawScope.drawRegion(grid: Grid, centers: List<Offset>, outline: Path, fill: Color, edge: Color, dashed: Boolean) {
    val scratch = Path()
    fillCells(grid, centers, scratch, 0f, 0f, 1.01f) { drawPath(it, fill) }
    drawPath(outline, edge, style = Stroke(grid.s * 0.06f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(grid.s * 0.2f, grid.s * 0.14f)) else null))
}
