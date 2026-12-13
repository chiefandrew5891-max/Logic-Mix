package com.akynex.logicmix.feature.visual

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import com.akynex.logicmix.domain.visual.seq.Motif
import com.akynex.logicmix.domain.visual.seq.SEQ_PALETTE
import com.akynex.logicmix.domain.visual.seq.SeqGeom
import com.akynex.logicmix.domain.visual.seq.SeqMotifs
import com.akynex.logicmix.domain.visual.seq.SeqState

/**
 * Sequence drawing. The renderer only shows what the model computed: every figure is one cached vector outline (a [Path] per motif, form and
 * count) placed with translate / rotate / scale, so no bitmaps exist and a new picture costs a few matrix operations per figure.
 */
internal object SeqPaths {
    private val cache = object : LinkedHashMap<String, Path>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Path>?) = size > 96
    }

    /** Main thread only (it is called while drawing). */
    fun get(motif: Motif, form: Int, n: Int): Path {
        val key = "$motif/$form/${if (motif == Motif.SECTOR) n else 0}"
        return cache.getOrPut(key) {
            Path().apply {
                for (s in SeqMotifs.segs(motif, form, n)) when (s[0].toInt()) {
                    0 -> moveTo(s[1].toFloat(), s[2].toFloat())
                    1 -> lineTo(s[1].toFloat(), s[2].toFloat())
                    2 -> cubicTo(s[1].toFloat(), s[2].toFloat(), s[3].toFloat(), s[4].toFloat(), s[5].toFloat(), s[6].toFloat())
                    else -> close()
                }
            }
        }
    }
}

/** The six palette slots as soft vertical gradients (built once per theme, in the figure's own unit space) plus matching outline colours. */
internal class SeqPalette(dark: Boolean) {
    private val base = listOf(0xFF1FA3A0, 0xFFF2893A, 0xFF8E5CD6, 0xFFE5527A, 0xFFF2C230, 0xFF3F7FE0).map { Color(it) }
    val colors: List<Color> = base.map { if (dark) lerp(it, Color.White, 0.08f) else it }
    val fills: List<Brush> = colors.map { c -> Brush.linearGradient(listOf(lerp(c, Color.White, 0.30f), c, lerp(c, Color.Black, 0.14f)), Offset(-0.5f, -1f), Offset(0.5f, 1f)) }
    val edges: List<Color> = colors.map { lerp(it, Color.Black, 0.42f) }
    val faint: List<Color> = colors.map { it.copy(alpha = 0.16f) }

    init { check(base.size == SEQ_PALETTE) }
}

/**
 * Draws [state] filling the square scope. [focus] dims every layer but one (used by hints); all cards use the same scale so options are
 * directly comparable and no picture can stand out by size.
 */
internal fun DrawScope.drawSeqState(state: SeqState, pal: SeqPalette, focus: Int?) {
    val radius = size.minDimension / 2f * 0.93f
    val cx = size.width / 2f; val cy = size.height / 2f
    val line = (size.minDimension / 150f).coerceAtLeast(1.2f)
    state.layers.forEachIndexed { li, l ->
        val path = SeqPaths.get(l.motif, l.form, l.n)
        val alpha = if (focus == null || focus == li) 1f else 0.28f
        for (e in SeqGeom.elements(l)) {
            val s = (e.scale * radius).toFloat()
            val sx = if (e.flip) -s else s
            withTransform({
                translate((cx + e.x * radius).toFloat(), (cy + e.y * radius).toFloat())
                rotate(e.rotDeg.toFloat(), Offset.Zero)
                scale(sx, s, Offset.Zero)
            }) {
                val w = line / s
                val c = e.color % SEQ_PALETTE
                if (e.hollow) {
                    drawPath(path, pal.faint[c], alpha = alpha)
                    drawPath(path, pal.colors[c], alpha = alpha, style = Stroke(width = w * 2.6f, join = StrokeJoin.Round))
                } else {
                    drawPath(path, pal.fills[c], alpha = alpha)
                    drawPath(path, pal.edges[c], alpha = alpha, style = Stroke(width = w * 1.3f, join = StrokeJoin.Round))
                }
            }
        }
    }
}

/** A round card showing one picture, or (state null) the unknown fifth picture. */
@Composable
internal fun SeqCardArt(
    state: SeqState?, pal: SeqPalette, bg: Color, ring: Color, focus: Int?, modifier: Modifier = Modifier, unknownMark: Color = ring,
) {
    Box(
        modifier.drawWithCache {
            val stroke = Stroke(width = size.minDimension / 60f)
            val dash = Stroke(width = size.minDimension / 60f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(size.minDimension / 14f, size.minDimension / 20f)))
            onDrawBehind {
                drawCircle(bg, radius = size.minDimension / 2f)
                if (state == null) {
                    drawCircle(unknownMark, radius = size.minDimension / 2f - stroke.width, style = dash)
                    val q = size.minDimension
                    // A question mark from two strokes keeps the card free of fonts and translations.
                    val p = Path().apply {
                        moveTo(q * 0.36f, q * 0.38f)
                        cubicTo(q * 0.36f, q * 0.18f, q * 0.66f, q * 0.18f, q * 0.66f, q * 0.38f)
                        cubicTo(q * 0.66f, q * 0.52f, q * 0.50f, q * 0.52f, q * 0.50f, q * 0.64f)
                    }
                    drawPath(p, unknownMark, style = Stroke(width = q / 16f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                    drawCircle(unknownMark, q / 28f, Offset(q * 0.50f, q * 0.80f))
                } else {
                    drawSeqState(state, pal, focus)
                    drawCircle(ring, radius = size.minDimension / 2f - stroke.width / 2f, style = stroke)
                }
            }
        },
    )
}
