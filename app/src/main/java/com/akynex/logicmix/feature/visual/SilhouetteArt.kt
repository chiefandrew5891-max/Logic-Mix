package com.akynex.logicmix.feature.visual

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import com.akynex.logicmix.domain.visual.mosaic.MCubic
import com.akynex.logicmix.domain.visual.mosaic.MGeo
import com.akynex.logicmix.domain.visual.mosaic.MPt
import com.akynex.logicmix.domain.visual.silhouette.SilPuzzle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Everything about drawing a Silhouette task that does not change while it is played: built once per task (remember), never per frame. */
internal class SilArtCache(val puzzle: SilPuzzle) {
    val outer: Path = pathOf(puzzle.outer)
    val local: List<Path> = puzzle.pieces.map { pathOf(it.local) }
    val colors: List<Color> = puzzle.pieces.map { Color(0xFF000000.toInt() or it.color) }
    val radius: List<Float> = puzzle.pieces.map { it.radius.toFloat() }

    // Flat colour with a soft light: a radial gradient from a lit corner of the piece to a slightly deeper edge. Built once per piece.
    val brushes: List<Brush> = puzzle.pieces.indices.map { i ->
        val r = radius[i]
        val c = colors[i]
        Brush.radialGradient(
            listOf(lerp(c, Color.White, 0.30f), c, lerp(c, Color.Black, 0.16f)),
            center = Offset(-r * 0.35f, -r * 0.40f), radius = r * 1.9f,
        )
    }
    val edges: List<Color> = colors.map { lerp(it, Color.Black, 0.45f) }

    /** Guide line strength of piece [i] in the empty silhouette (0 = none), from the task's guide level. */
    fun guideAlpha(i: Int): Float = when (puzzle.guide) {
        3 -> 0.55f
        2 -> 0.26f
        1 -> if (i % 3 == 0) 0.34f else 0f
        else -> 0f
    }

    /** True when board point ([wx], [wy]) lies on piece [i] placed with pivot ([px], [py]) and orientation [orient]. */
    fun hit(i: Int, px: Double, py: Double, orient: Int, wx: Double, wy: Double): Boolean {
        val a = (orient / 2) * puzzle.rotStep * PI / 180.0
        val dx = wx - px; val dy = wy - py
        var lx = dx * cos(a) + dy * sin(a)
        val ly = -dx * sin(a) + dy * cos(a)
        if (orient % 2 == 1) lx = -lx
        return MGeo.contains(puzzle.pieces[i].poly, MPt(lx, ly))
    }

    companion object {
        fun pathOf(segs: List<MCubic>) = Path().apply {
            moveTo(segs[0].p0.x.toFloat(), segs[0].p0.y.toFloat())
            for (s in segs) cubicTo(s.c1.x.toFloat(), s.c1.y.toFloat(), s.c2.x.toFloat(), s.c2.y.toFloat(), s.p3.x.toFloat(), s.p3.y.toFloat())
            close()
        }
    }
}

internal object SilArt {
    val GOLD = Color(0xFFFFD166)
    val GOOD = Color(0xFF4CD08A)

    /** Board units -> pixels: the caller translates to the board origin and scales; strokes are given in pixels via [k] = 1 / scale. */
    inline fun DrawScope.board(ox: Float, oy: Float, u: Float, block: DrawScope.() -> Unit) {
        translate(ox, oy) { scale(u, u, Offset.Zero) { block() } }
    }

    /** The empty silhouette with its inner guide lines. [glow] 0..1 lights it gold when the task is solved. */
    fun DrawScope.silhouette(art: SilArtCache, ink: Color, k: Float, glow: Float, hintSlot: Int?) {
        drawPath(art.outer, ink.copy(alpha = 0.13f))
        for (i in art.local.indices) {
            val a = art.guideAlpha(i)
            if (a <= 0f) continue
            val s = art.puzzle.solution[i]
            translate(s.x.toFloat(), s.y.toFloat()) { drawPath(art.local[i], ink.copy(alpha = a), style = Stroke(0.8f * k, join = StrokeJoin.Round)) }
        }
        if (hintSlot != null) {
            val s = art.puzzle.solution[hintSlot]
            translate(s.x.toFloat(), s.y.toFloat()) {
                drawPath(art.local[hintSlot], GOLD.copy(alpha = 0.30f))
                drawPath(art.local[hintSlot], GOLD.copy(alpha = 0.9f), style = Stroke(1.8f * k, join = StrokeJoin.Round))
            }
        }
        drawPath(art.outer, ink.copy(alpha = 0.6f), style = Stroke(1.5f * k, join = StrokeJoin.Round))
        if (glow > 0f) {
            drawPath(art.outer, GOLD.copy(alpha = 0.30f * glow), style = Stroke(7f * k, join = StrokeJoin.Round))
            drawPath(art.outer, GOLD.copy(alpha = 0.95f * glow), style = Stroke(2.4f * k, join = StrokeJoin.Round))
        }
    }

    /**
     * One piece with its pivot at ([x], [y]) (board units): the cached local Path is only transformed (mirror, rotate, translate), never rebuilt.
     * [lift] > 0 draws it raised in the hand with a larger, softer shadow.
     */
    fun DrawScope.piece(
        art: SilArtCache, i: Int, x: Float, y: Float, orient: Int, k: Float, selected: Boolean = false, glow: Boolean = false, lift: Float = 0f, seams: Float = 1f,
    ) {
        val rotDeg = (orient / 2) * art.puzzle.rotStep.toFloat()
        val mirror = orient % 2 == 1
        val a = rotDeg * PI.toFloat() / 180f
        val dx = 0.5f + lift * 1.4f; val dy = 1.2f + lift * 2.4f
        // shadow offset stays "down and right" on the screen whatever the piece orientation
        var sx = dx * cos(a) + dy * sin(a)
        val sy = -dx * sin(a) + dy * cos(a)
        if (mirror) sx = -sx
        translate(x, y) {
            rotate(rotDeg, Offset.Zero) {
                scale(if (mirror) -1f else 1f, 1f, Offset.Zero) {
                    translate(sx, sy) { drawPath(art.local[i], Color.Black.copy(alpha = 0.20f + 0.06f * lift)) }
                    drawPath(art.local[i], art.brushes[i])
                    drawPath(art.local[i], art.edges[i].copy(alpha = 0.55f + 0.35f * seams), style = Stroke((0.7f + 0.3f * seams) * k, join = StrokeJoin.Round))
                    if (selected) drawPath(art.local[i], GOLD, style = Stroke(2.2f * k, join = StrokeJoin.Round))
                    if (glow) {
                        drawPath(art.local[i], GOLD.copy(alpha = 0.28f))
                        drawPath(art.local[i], GOLD, style = Stroke(2.6f * k, join = StrokeJoin.Round))
                    }
                }
            }
        }
    }
}
