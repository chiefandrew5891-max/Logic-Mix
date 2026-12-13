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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import com.akynex.logicmix.domain.visual.mosaic.MCubic
import com.akynex.logicmix.domain.visual.mosaic.MosaicPuzzle
import kotlin.math.max

/**
 * Stained-glass renderer. All geometry is built once per puzzle: a closed cubic [Path] per piece in board units and one in its own
 * local frame (around the centroid), plus one [Path] per shared edge. Dragging only transforms these cached paths.
 */
internal class MosaicArtCache(val puzzle: MosaicPuzzle) {
    private val comp = puzzle.composition
    val board: Array<Path> = Array(comp.pieces.size) { cubicPath(comp.pieces[it].outline) }
    val local: Array<Path> = Array(comp.pieces.size) { cubicPath(comp.pieces[it].local) }
    val edges: Array<Path> = Array(comp.edges.size) { cubicPath(comp.edges[it].segs, close = false) }
    val boardBounds: Array<Rect> = Array(comp.pieces.size) { Rect(comp.pieces[it].minX.toFloat(), comp.pieces[it].minY.toFloat(), comp.pieces[it].maxX.toFloat(), comp.pieces[it].maxY.toFloat()) }
    val localBounds: Array<Rect> = Array(comp.pieces.size) {
        val p = comp.pieces[it]
        Rect((p.minX - p.centroid.x).toFloat(), (p.minY - p.centroid.y).toFloat(), (p.maxX - p.centroid.x).toFloat(), (p.maxY - p.centroid.y).toFloat())
    }
    val colors: IntArray = IntArray(comp.pieces.size) { comp.pieces[it].color }

    private fun cubicPath(cs: List<MCubic>, close: Boolean = true): Path = Path().apply {
        moveTo(cs.first().p0.x.toFloat(), cs.first().p0.y.toFloat())
        for (c in cs) cubicTo(c.c1.x.toFloat(), c.c1.y.toFloat(), c.c2.x.toFloat(), c.c2.y.toFloat(), c.p3.x.toFloat(), c.p3.y.toFloat())
        if (close) close()
    }
}

internal object MosaicArt {
    val LEAD = Color(0xFF2B1D14)
    val GOLD = Color(0xFFD9A93F)
    val STONE_LIGHT = Color(0xFF5A5262)
    val STONE_DARK = Color(0xFF332D3A)
    val GLOW = Color(0xFFFFD25A)

    /** Lead came width in board units (the whole board is 120 units wide), so lines scale with the board. */
    const val LEAD_W = 1.15f
    private const val TEX_K = 11f

    fun textureBrush(img: ImageBitmap?): ShaderBrush? = img?.let { ShaderBrush(ImageShader(it, TileMode.Repeated, TileMode.Repeated)) }

    /**
     * One coloured glass piece. [path] and [b] share a coordinate system (board or piece-local) which the caller has already transformed
     * to the screen, so the gradient and the texture move and rotate with the piece.
     */
    fun DrawScope.glass(path: Path, argb: Int, b: Rect, tex: ShaderBrush?, saturation: Float = 1f) {
        val base = Color(argb).let { if (saturation < 1f) lerp(it, Color(0xFFFFF3D0), (1f - saturation) * 0.35f) else it }
        val w = b.width; val h = b.height
        drawPath(path, Brush.linearGradient(listOf(lerp(base, Color.White, 0.26f), base, lerp(base, Color.Black, 0.34f)), start = b.topLeft, end = b.bottomRight))
        clipPath(path) {
            if (tex != null) {
                scale(1f / TEX_K, Offset.Zero) {
                    drawRect(tex, Offset(b.left * TEX_K, b.top * TEX_K), Size(w * TEX_K, h * TEX_K), alpha = 0.34f, blendMode = BlendMode.Overlay)
                }
            }
            drawRect(
                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.20f), Color.Transparent), center = Offset(b.left + w * 0.3f, b.top + h * 0.25f), radius = max(w, h) * 0.75f),
                b.topLeft, b.size,
            )
            drawPath(path, Color.Black.copy(alpha = 0.26f), style = Stroke(LEAD_W * 3.2f, join = StrokeJoin.Round))
        }
    }

    /** A recessed hole: dark stone with a faint gradient, so the picture clearly has a piece missing. */
    fun DrawScope.hole(path: Path, b: Rect) {
        val brush = Brush.linearGradient(listOf(STONE_LIGHT, STONE_DARK), start = b.topLeft, end = b.bottomRight)
        drawPath(path, brush)
        drawPath(path, brush, style = Stroke(0.5f)) // closes anti-aliasing seams between neighbouring (merged) holes
    }

    /** Lead came: dark outer line, thinner gold core and dashed highlights, always following the exact curve. */
    fun DrawScope.came(path: Path, w: Float = LEAD_W, glow: Float = 0f) {
        drawPath(path, LEAD, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, GOLD, style = Stroke(w * 0.36f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, Color.White.copy(alpha = 0.55f), style = Stroke(w * 0.11f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 4f, w * 9f))))
        if (glow > 0f) drawPath(path, GLOW.copy(alpha = 0.55f * glow), style = Stroke(w * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    /** A loose piece in the tray or in the hand: soft shadow, glass, lead outline. [lift] makes the shadow longer and adds a glow. */
    fun DrawScope.loose(path: Path, argb: Int, b: Rect, tex: ShaderBrush?, lift: Float, glow: Boolean) {
        val o = LEAD_W * (0.7f + lift * 1.6f)
        clipShadow(path, o, 0.22f + 0.2f * lift)
        glass(path, argb, b, tex)
        drawPath(path, LEAD, style = Stroke(LEAD_W * 1.15f, join = StrokeJoin.Round))
        drawPath(path, GOLD, style = Stroke(LEAD_W * 0.4f, join = StrokeJoin.Round))
        if (glow) drawPath(path, GLOW.copy(alpha = 0.8f), style = Stroke(LEAD_W * 1.4f, join = StrokeJoin.Round))
        else if (lift > 0f) drawPath(path, GLOW.copy(alpha = 0.35f * lift), style = Stroke(LEAD_W * 2.6f, join = StrokeJoin.Round))
    }

    private fun DrawScope.clipShadow(path: Path, offset: Float, alpha: Float) {
        translate(offset * 0.5f, offset) {
            drawPath(path, Color.Black.copy(alpha = alpha))
            drawPath(path, Color.Black.copy(alpha = alpha * 0.6f), style = Stroke(LEAD_W * 2f, join = StrokeJoin.Round))
        }
    }
}
