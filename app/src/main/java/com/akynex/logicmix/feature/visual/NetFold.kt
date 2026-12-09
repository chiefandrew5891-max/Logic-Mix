package com.akynex.logicmix.feature.visual

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import com.akynex.logicmix.domain.visual.place.Cell
import kotlin.math.cos
import kotlin.math.sin

internal data class V3(val x: Float, val y: Float, val z: Float)

/** One face of the net. [parent] is the index of the face it hinges on (null for the fixed base) with the hinge edge. */
internal class FoldFace(val cell: Cell, val symbol: Int, val parent: Int?, val e0x: Float, val e0y: Float, val nx: Float, val ny: Float)

/**
 * Hinge tree of a net: a breadth-first walk from the first scanned cell, so every face except the base hangs on
 * the edge it shares with an already placed neighbour. [symbol] is the scan-order index that the flat net uses.
 */
internal fun foldPlan(cells: Collection<Cell>): List<FoldFace> {
    val scan = cells.sortedWith(compareBy({ it.y }, { it.x }))
    val index = scan.withIndex().associate { it.value to it.index }
    val set = cells.toSet()
    val out = ArrayList<FoldFace>()
    val placed = HashMap<Cell, Int>()
    val queue = ArrayDeque<Cell>()
    queue.add(scan.first())
    out += FoldFace(scan.first(), index.getValue(scan.first()), null, 0f, 0f, 0f, 0f)
    placed[scan.first()] = 0
    while (queue.isNotEmpty()) {
        val p = queue.removeFirst()
        for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
            val n = Cell(p.x + dx, p.y + dy)
            if (n !in set || n in placed) continue
            val ex = if (dx == 1) p.x + 1f else if (dx == -1) p.x.toFloat() else p.x.toFloat()
            val ey = if (dy == 1) p.y + 1f else p.y.toFloat()
            placed[n] = out.size
            out += FoldFace(n, index.getValue(n), placed.getValue(p), ex, ey, dx.toFloat(), dy.toFloat())
            queue.add(n)
        }
    }
    return out
}

private fun rotateAboutHinge(p: V3, f: FoldFace, theta: Float): V3 {
    // tangent runs along the hinge edge, normal points from the parent into the child; the child swings downwards
    val tx = -f.ny; val ty = f.nx
    val vx = p.x - f.e0x; val vy = p.y - f.e0y
    val a = vx * tx + vy * ty
    val b = vx * f.nx + vy * f.ny
    val c = p.z
    val cs = cos(theta); val sn = sin(theta)
    val b2 = b * cs + c * sn
    val c2 = -b * sn + c * cs
    return V3(f.e0x + a * tx + b2 * f.nx, f.e0y + a * ty + b2 * f.ny, c2)
}

/** The four corners (clockwise from top-left in the flat net) of face [i] after every hinge has turned by [theta]. */
internal fun foldedCorners(plan: List<FoldFace>, i: Int, theta: Float): List<V3> {
    val c = plan[i].cell
    return listOf(0 to 0, 1 to 0, 1 to 1, 0 to 1).map { (dx, dy) ->
        var p = V3(c.x + dx.toFloat(), c.y + dy.toFloat(), 0f)
        var k: Int? = i
        while (k != null) {
            val f = plan[k]
            if (f.parent != null) p = rotateAboutHinge(p, f, theta)
            k = f.parent
        }
        p
    }
}

private fun smooth(t: Float) = t * t * (3f - 2f * t)

/**
 * Draws the net folding into a cube. At [t] = 0 it is the flat net in its board position (cell size [s], board origin
 * [origin]); at 1 it is an isometric cube of edge [edge] centred on [centre]. Pure geometry of the real hinges: faces
 * swing down by [t] * 90 degrees, so printed sides end up outside and the symbols stay on their own faces.
 */
internal fun DrawScope.drawFoldedNet(plan: List<FoldFace>, t: Float, origin: Offset, s: Float, centre: Offset, edge: Float, palette: FamilyPalette) {
    val theta = t * (Math.PI.toFloat() / 2f)
    val v = smooth(t)
    val k = 0.866f
    fun proj(p: V3): Offset {
        val topX = p.x; val topY = p.y
        val isoX = (p.x - p.y) * k; val isoY = (p.x + p.y) * 0.5f - p.z
        return Offset(topX + (isoX - topX) * v, topY + (isoY - topY) * v)
    }
    val final = plan.indices.flatMap { foldedCorners(plan, it, Math.PI.toFloat() / 2f) }.map { isoOf(it, k) }
    val minX = final.minOf { it.x }; val maxX = final.maxOf { it.x }
    val minY = final.minOf { it.y }; val maxY = final.maxOf { it.y }
    val scale = s + (edge - s) * v
    val flatShift = origin
    val cubeShift = Offset(centre.x - (minX + maxX) / 2f * edge, centre.y - (minY + maxY) / 2f * edge)
    val shift = Offset(flatShift.x + (cubeShift.x - flatShift.x) * v, flatShift.y + (cubeShift.y - flatShift.y) * v)
    val faces = plan.indices.map { i ->
        val q = foldedCorners(plan, i, theta)
        val depth = q.sumOf { (it.z + (it.x + it.y) * v).toDouble() }
        Triple(i, q, depth)
    }.sortedBy { it.third }
    for ((i, q, _) in faces) {
        val pts = q.map { val o = proj(it); Offset(shift.x + o.x * scale, shift.y + o.y * scale) }
        val path = Path().apply { moveTo(pts[0].x, pts[0].y); for (j in 1..3) lineTo(pts[j].x, pts[j].y); close() }
        val shade = faceLight(q)
        val base = lerp(Color(0xFFF3EEDD), palette.piece(plan[i].symbol), 0.22f)
        drawPath(path, Brush.linearGradient(listOf(lerp(Color.White, Color.Black, 1f - shade), lerp(base, Color.Black, 1f - shade)), pts[0], pts[2]))
        drawPath(path, Color(0xFF3A3322), style = Stroke(scale * 0.035f, join = StrokeJoin.Round))
        val u = pts[1] - pts[0]; val w = pts[3] - pts[0]
        val m = Matrix(floatArrayOf(u.x, u.y, 0f, 0f, w.x, w.y, 0f, 0f, 0f, 0f, 1f, 0f, pts[0].x, pts[0].y, 0f, 1f))
        withTransform({ transform(m) }) { drawFaceSymbol(faceSymbolOf(plan[i].symbol), Offset(0.5f, 0.5f), 0.26f, palette.piece(plan[i].symbol)) }
    }
}

private fun isoOf(p: V3, k: Float) = Offset((p.x - p.y) * k, (p.x + p.y) * 0.5f - p.z)

/** 0.6..1 brightness from the face normal, with the light high on the viewer's side. */
private fun faceLight(q: List<V3>): Float {
    val ux = q[1].x - q[0].x; val uy = q[1].y - q[0].y; val uz = q[1].z - q[0].z
    val wx = q[3].x - q[0].x; val wy = q[3].y - q[0].y; val wz = q[3].z - q[0].z
    val nx = uy * wz - uz * wy; val ny = uz * wx - ux * wz; val nz = ux * wy - uy * wx
    val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
    val d = kotlin.math.abs((nx * 0.35f + ny * 0.45f + nz * 0.82f) / len)
    return 0.62f + 0.38f * d.coerceIn(0f, 1f)
}
