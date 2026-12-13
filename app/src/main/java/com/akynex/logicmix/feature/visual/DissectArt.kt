package com.akynex.logicmix.feature.visual

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import com.akynex.logicmix.domain.visual.dissect.DissectPuzzle
import com.akynex.logicmix.domain.visual.dissect.DissectRules
import com.akynex.logicmix.domain.visual.x.Geo
import com.akynex.logicmix.domain.visual.x.Pl
import com.akynex.logicmix.domain.visual.x.Poly
import com.akynex.logicmix.domain.visual.x.Pt
import com.akynex.logicmix.domain.visual.x.Q2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** A cutting point in float world units next to its exact value. */
internal class DissectDot(val piece: Int, val pt: Pt, val x: Float, val y: Float)

/** An oriented piece around its centroid: the path, float outline (for hit tests), bounds and the centroid offset at translation zero. */
internal class DissectShape(val path: Path, val xs: FloatArray, val ys: FloatArray, val b: Rect, val cx: Float, val cy: Float, val radius: Float) {
    fun contains(x: Float, y: Float): Boolean {
        var inside = false
        var j = xs.size - 1
        for (i in xs.indices) {
            if ((ys[i] > y) != (ys[j] > y) && x < (xs[j] - xs[i]) * (y - ys[i]) / (ys[j] - ys[i]) + xs[i]) inside = !inside
            j = i
        }
        return inside
    }
}

/**
 * Everything static about one task's pieces, built once per cut state: world paths, oriented shapes (cached per piece and turn, so rotating or
 * dragging only translates ready paths), the target outline and the cutting points. Exact values stay in the domain; floats are for drawing only.
 */
internal class DissectArtCache(val puzzle: DissectPuzzle, val pieces: List<Poly>) {
    val world: List<Path> = pieces.map { polyPath(it.pts) }
    val dots: List<DissectDot> = pieces.flatMapIndexed { i, p ->
        DissectRules.gridPoints(p, puzzle.divs).map { DissectDot(i, it, it.x.toDouble().toFloat(), it.y.toDouble().toFloat()) }
    }
    val sourcePath: Path = polyPath(puzzle.source.pts)
    val targetPath: Path = Path().apply { for (loop in puzzle.targetLoops) addPath(polyPath(loop)) }
    val targetParts: List<Path> = puzzle.target.parts.map { polyPath(it.pts) }
    val tb: Rect = bounds(puzzle.targetLoops.flatten())
    val sb: Rect = bounds(puzzle.source.pts)

    private val shapes = HashMap<Int, DissectShape>()

    fun shape(piece: Int, turn: Int): DissectShape = shapes.getOrPut(piece * 16 + turn) {
        val poly = Geo.place(pieces[piece], turn % 8, turn >= 8, Pt(Q2.ZERO, Q2.ZERO))
        val x = FloatArray(poly.size) { poly.pts[it].x.toDouble().toFloat() }
        val y = FloatArray(poly.size) { poly.pts[it].y.toDouble().toFloat() }
        var a2 = 0.0; var gx = 0.0; var gy = 0.0
        for (i in x.indices) {
            val j = (i + 1) % x.size
            val c = x[i].toDouble() * y[j] - x[j].toDouble() * y[i]
            a2 += c; gx += (x[i] + x[j]) * c; gy += (y[i] + y[j]) * c
        }
        val cx = (gx / (3 * a2)).toFloat(); val cy = (gy / (3 * a2)).toFloat()
        for (i in x.indices) { x[i] -= cx; y[i] -= cy }
        var r = 0f
        for (i in x.indices) r = max(r, hypot(x[i], y[i]))
        DissectShape(polyPath(x, y), x, y, Rect(x.min(), y.min(), x.max(), y.max()), cx, cy, r)
    }

    /** World position of the centroid of [piece] when it sits at placement [pl]. */
    fun centroidAt(piece: Int, pl: Pl): Offset {
        val s = shape(piece, pl.rot + if (pl.flip) 8 else 0)
        return Offset(pl.t.x.toDouble().toFloat() + s.cx, pl.t.y.toDouble().toFloat() + s.cy)
    }

    fun nearestDot(x: Float, y: Float, radius: Float, prefer: Int? = null): DissectDot? {
        var best: DissectDot? = null; var bd = radius
        for (d in dots) {
            val dist = hypot(d.x - x, d.y - y)
            if (dist < bd || (dist == bd && best != null && d.piece == prefer)) { bd = dist; best = d }
        }
        return best
    }

    companion object {
        fun polyPath(pts: List<Pt>) = Path().apply {
            moveTo(pts[0].x.toDouble().toFloat(), pts[0].y.toDouble().toFloat())
            for (i in 1 until pts.size) lineTo(pts[i].x.toDouble().toFloat(), pts[i].y.toDouble().toFloat())
            close()
        }

        fun polyPath(x: FloatArray, y: FloatArray) = Path().apply {
            moveTo(x[0], y[0])
            for (i in 1 until x.size) lineTo(x[i], y[i])
            close()
        }

        fun bounds(pts: List<Pt>): Rect {
            val xs = pts.map { it.x.toDouble().toFloat() }; val ys = pts.map { it.y.toDouble().toFloat() }
            return Rect(xs.min(), ys.min(), xs.max(), ys.max())
        }
    }
}

/**
 * Coloured-paper renderer. All DrawScope helpers work in world units inside a transform of the form translate(origin) + scale(u, -u),
 * so one screen pixel is [k] = 1 / u world units; line widths and dashes are given in pixels times k.
 */
internal object DissectArt {
    private val PALETTE = intArrayOf(0xFFF2B632.toInt(), 0xFF2BB3A6.toInt(), 0xFFF26B5E.toInt(), 0xFF8C6BE0.toInt(), 0xFF4FA8F0.toInt(), 0xFF2FB87A.toInt())
    val GOLD = Color(0xFFFFD25A)
    val GOOD = Color(0xFF3FD27E)
    val BAD = Color(0xFFFF5A4F)
    private const val TEX_PX = 1.2f

    fun color(i: Int) = Color(PALETTE[i % PALETTE.size])

    fun textureBrush(img: ImageBitmap?): ShaderBrush? = img?.let { ShaderBrush(ImageShader(it, TileMode.Repeated, TileMode.Repeated)) }

    /** One sheet of paper: soft shadow, flat colour with a gentle sheen, fibre texture clipped to the outline and a thin light edge. */
    fun DrawScope.paper(path: Path, b: Rect, base: Color, tex: ShaderBrush?, k: Float, lift: Float = 0f, edge: Float = 1f, glow: Boolean = false) {
        translate(1.4f * k * (1f + lift * 2f), -2.4f * k * (1f + lift * 2f)) {
            drawPath(path, Color.Black.copy(alpha = 0.20f + 0.14f * lift))
            drawPath(path, Color.Black.copy(alpha = 0.10f), style = Stroke(3f * k, join = StrokeJoin.Round))
        }
        drawPath(path, Brush.linearGradient(listOf(lerp(base, Color.White, 0.16f), base, lerp(base, Color.Black, 0.12f)), start = Offset(b.left, b.top), end = Offset(b.right, b.bottom)))
        clipPath(path) {
            if (tex != null) {
                val s = k * TEX_PX
                scale(s, s, Offset.Zero) {
                    drawRect(tex, Offset(b.left / s, b.top / s), Size(b.width / s, b.height / s), alpha = 0.38f, blendMode = BlendMode.Overlay)
                }
            }
            drawPath(path, Color.Black.copy(alpha = 0.16f), style = Stroke(5f * k, join = StrokeJoin.Round))
        }
        drawPath(path, Color.White.copy(alpha = 0.85f * edge), style = Stroke(1.3f * k))
        if (glow) drawPath(path, GOLD.copy(alpha = 0.9f), style = Stroke(3.2f * k, join = StrokeJoin.Round))
    }

    /** Target silhouette: neutral translucent fill, bold outline (and, early on, dashed seams of the solution). */
    fun DrawScope.silhouette(c: DissectArtCache, ink: Color, k: Float, seams: Boolean, glow: Float = 0f) {
        drawPath(c.targetPath, ink.copy(alpha = 0.13f))
        if (seams) for (p in c.targetParts) drawPath(p, ink.copy(alpha = 0.32f), style = Stroke(1f * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f * k, 5f * k))))
        if (glow > 0f) {
            drawPath(c.targetPath, GOLD.copy(alpha = 0.22f * glow), style = Stroke(16f * k, join = StrokeJoin.Round))
            drawPath(c.targetPath, GOLD.copy(alpha = 0.40f * glow), style = Stroke(8f * k, join = StrokeJoin.Round))
        }
        drawPath(c.targetPath, if (glow > 0f) lerp(ink.copy(alpha = 0.8f), GOLD, glow) else ink.copy(alpha = 0.8f), style = Stroke(2.6f * k, join = StrokeJoin.Round))
    }

    fun DrawScope.dashLine(a: Offset, b: Offset, color: Color, k: Float, width: Float = 2.2f) {
        drawLine(color, a, b, strokeWidth = width * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f * k, 5f * k)))
    }

    fun DrawScope.marker(at: Offset, k: Float, color: Color, r: Float = 5f, ring: Boolean = false) {
        if (ring) drawCircle(color.copy(alpha = 0.35f), r * 2.3f * k, at)
        drawCircle(Color.Black.copy(alpha = 0.25f), (r + 1.4f) * k, at + Offset(0.6f * k, -0.9f * k))
        drawCircle(color, r * k, at)
        drawCircle(Color.Black.copy(alpha = 0.35f), r * k, at, style = Stroke(1f * k))
    }

    fun fitScale(w: Float, h: Float, boxW: Float, boxH: Float) = min(boxW / max(w, 1e-3f), boxH / max(h, 1e-3f))
}
