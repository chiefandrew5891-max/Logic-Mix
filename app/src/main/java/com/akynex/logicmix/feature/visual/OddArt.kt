package com.akynex.logicmix.feature.visual

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import com.akynex.logicmix.domain.visual.odd.C_ALT
import com.akynex.logicmix.domain.visual.odd.C_HOLE
import com.akynex.logicmix.domain.visual.odd.C_INK
import com.akynex.logicmix.domain.visual.odd.C_MAIN
import com.akynex.logicmix.domain.visual.odd.K
import com.akynex.logicmix.domain.visual.odd.OD_PALETTE
import com.akynex.logicmix.domain.visual.odd.OddGeo
import com.akynex.logicmix.domain.visual.odd.OdFig
import com.akynex.logicmix.domain.visual.odd.OdPart
import com.akynex.logicmix.domain.visual.odd.Pt
import com.akynex.logicmix.domain.visual.odd.ROLE_MAIN
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Odd One Out drawing. The model is only displayed: every figure is a list of primitives in unit coordinates (circle of radius 1), turned into one
 * [Path] per area part inside drawWithCache, so a card is rebuilt only when its size or figure changes. No bitmaps are used. Styles:
 * 0 flat, 1 ink (black and white lines), 2 solid (extruded copies), 3 art (radial gradient and edge). All four cards use the same scale.
 */
internal class OddPalette(dark: Boolean) {
    private val base = listOf(0xFF1FA3A0, 0xFFF2893A, 0xFF8E5CD6, 0xFFE5527A, 0xFFF2C230, 0xFF3F7FE0).map { Color(it) }
    val colors: List<Color> = base.map { if (dark) lerp(it, Color.White, 0.08f) else it }
    val ink = Color(0xFF1C1F28)
    val paper = Color.White

    init { check(base.size == OD_PALETTE) }

    fun of(fig: OdFig, c: Int, bg: Color): Color = when (val r = fig.resolve(c)) { C_INK -> ink; C_HOLE -> bg; else -> colors[r.mod(OD_PALETTE)] }
}

private fun path(pts: List<Pt>, sx: Float, cx: Float, cy: Float): Path = Path().apply {
    pts.forEachIndexed { i, p -> val x = cx + p.x.toFloat() * sx; val y = cy + p.y.toFloat() * sx; if (i == 0) moveTo(x, y) else lineTo(x, y) }
    close()
}

@Composable
internal fun OddCardArt(fig: OdFig, pal: OddPalette, cardBg: Color, ring: Color, focusMask: Int?, modifier: Modifier = Modifier) {
    Box(
        modifier.drawWithCache {
            val s = size.minDimension
            val r = s * 0.44f * fig.sizePct / 100f
            val c = s / 2f
            val lw = (r * 0.06f).coerceAtLeast(2f)
            val prepared = fig.parts.map { p -> OddPrepared(p, OddGeo.outline(p)?.let { path(it, r, c, c) }) }
            onDrawBehind {
                drawRoundRect(cardBg, cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.08f))
                drawRoundRect(ring, cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.08f), style = Stroke(s * 0.012f))
                for (q in prepared) {
                    val dim = focusMask != null && (q.part.role >= 4 || (focusMask and (1 shl q.part.role)) == 0)
                    drawPart(q, fig, pal, cardBg, r, c, lw, if (dim) 0.22f else 1f)
                }
            }
        },
    )
}

private class OddPrepared(val part: OdPart, val path: Path?)

private fun DrawScope.drawPart(q: OddPrepared, fig: OdFig, pal: OddPalette, bg: Color, r: Float, c: Float, lw: Float, alpha: Float) {
    val p = q.part
    fun pt(i: Int) = Offset(c + p.pts[i].x.toFloat() * r, c + p.pts[i].y.toFloat() * r)
    val hole = p.color == C_HOLE
    val ink = fig.style == 1
    when (p.k) {
        K.POLY, K.BLOB, K.ELLIPSE -> {
            val path = q.path ?: return
            val col = pal.of(fig, p.color, bg)
            if (ink) {
                drawPath(path, if (hole || (p.role == ROLE_MAIN && p.color != C_INK)) pal.paper else pal.ink, alpha = alpha)
                drawPath(path, pal.ink, alpha = alpha, style = Stroke(lw * 1.4f, join = StrokeJoin.Round))
            } else if (hole) {
                drawPath(path, bg, alpha = alpha)
                drawPath(path, Color(0xFFC8C2B8), alpha = alpha, style = Stroke(lw * 0.5f, join = StrokeJoin.Round))
            } else {
                val edge = lerp(col, Color.Black, if (fig.style == 3) 0.45f else 0.25f)
                if (fig.style == 2) for (i in 8 downTo 1) translate(i * r * 0.012f, i * r * 0.0145f) { drawPath(path, lerp(col, Color.Black, 0.45f), alpha = alpha) }
                if (fig.style == 3) {
                    val b = path.getBounds()
                    drawPath(path, Brush.radialGradient(listOf(lerp(col, Color.White, 0.45f), col), b.center - Offset(b.width * 0.06f, b.height * 0.08f), maxOf(b.width, b.height) * 0.62f), alpha = alpha)
                } else drawPath(path, col, alpha = alpha)
                drawPath(path, edge, alpha = alpha, style = Stroke(lw * if (fig.style == 3) 0.9f else 0.6f, join = StrokeJoin.Round))
            }
        }
        K.DOT -> {
            val col = if (ink) pal.ink else pal.of(fig, p.color, bg)
            val rad = p.r.toFloat() * r
            if (fig.style == 2) drawCircle(lerp(col, Color.Black, 0.45f), rad, pt(0) + Offset(r * 0.03f, r * 0.04f), alpha)
            drawCircle(col, rad, pt(0), alpha)
            drawCircle(if (ink) pal.ink else lerp(col, Color.Black, 0.4f), rad, pt(0), alpha, Stroke(lw * 0.6f))
        }
        K.RING -> drawCircle(if (ink) pal.ink else Color(0xFFAAA49A), p.r.toFloat() * r, pt(0), alpha, Stroke(lw * 0.6f))
        K.SEG, K.LINE -> {
            val col = if (ink) pal.ink else pal.of(fig, p.color, bg)
            for (i in 0 until p.pts.size - 1) drawLine(col, Offset(c + p.pts[i].x.toFloat() * r, c + p.pts[i].y.toFloat() * r), Offset(c + p.pts[i + 1].x.toFloat() * r, c + p.pts[i + 1].y.toFloat() * r), lw * 1.4f, StrokeCap.Round, alpha = alpha)
        }
        K.ARROW -> {
            val a = pt(0); val b = pt(1)
            drawLine(pal.ink, a, b, lw * 1.4f, StrokeCap.Round, alpha = alpha)
            val ang = atan2(b.y - a.y, b.x - a.x); val h = r * 0.15f
            val head = Path().apply {
                moveTo(b.x, b.y)
                lineTo(b.x - h * cos(ang - 0.5f), b.y - h * sin(ang - 0.5f))
                lineTo(b.x - h * cos(ang + 0.5f), b.y - h * sin(ang + 0.5f))
                close()
            }
            drawPath(head, pal.ink, alpha = alpha)
        }
    }
}
