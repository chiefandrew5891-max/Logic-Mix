package com.akynex.logicmix.feature.visual

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.domain.visual.paradox.IPt
import com.akynex.logicmix.domain.visual.paradox.ParadoxKind
import com.akynex.logicmix.domain.visual.paradox.ParadoxPuzzle
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

private class ExplainScene(
    val pieces: List<Pair<Path, Color>>,
    val target: Path,
    val slivers: List<Path>,
    val lineFrom: Offset,
    val lineTo: Offset,
)

private val LineColor = Color(0xFF1E5FD1)
private val SliverColor = Color(0xFFEE5B5B)

/** The sheet whose pieces leave a free area: the player's solution when the gap appears, the sample otherwise. */
private fun ParadoxPuzzle.gappedPlacements() = if (gapAppears) solution else reference
private fun ParadoxPuzzle.gappedOutline() = if (gapAppears) board.outline else referenceOutline

/** Point of the explained sliver that the magnifier looks at: its tip for a bent edge, its middle for a thin gap. */
private fun focusOf(p: ParadoxPuzzle): Pair<Float, Float> {
    val pts: List<IPt> = p.slivers.filter { it.gain }.ifEmpty { p.slivers }.first().outline
    if (p.kind == ParadoxKind.SQUARE_TO_RECTANGLE) return pts.map { it.x }.average().toFloat() to pts.map { it.y }.average().toFloat()
    val (a, b) = p.apparentLine
    val dx = (b.x - a.x).toFloat(); val dy = (b.y - a.y).toFloat()
    val far = pts.maxBy { abs(dx * (it.y - a.y) - dy * (it.x - a.x)) / sqrt(dx * dx + dy * dy) }
    return far.x.toFloat() to far.y.toFloat()
}

/**
 * After solving: the sheet with the gap, the straight line that "should" be there, the thin slivers that hide the difference
 * and a magnifier looking at the place where the edges bend. Plays once and again on tap; it stops with the composition.
 */
@Composable
internal fun ParadoxExplain(puzzle: ParadoxPuzzle, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val progress = remember(puzzle.id) { Animatable(0f) }
    var replay by remember(puzzle.id) { mutableIntStateOf(0) }
    LaunchedEffect(puzzle.id, replay) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(4200, easing = LinearEasing))
    }
    val outline = puzzle.gappedOutline()
    val minX = outline.minOf { it.x }; val minY = outline.minOf { it.y }
    val w = outline.maxOf { it.x } - minX; val h = outline.maxOf { it.y } - minY
    val zoom = if (puzzle.kind == ParadoxKind.SQUARE_TO_RECTANGLE) 8f else 2.4f
    val focus = remember(puzzle.id) { focusOf(puzzle) }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wPx = with(density) { maxWidth.toPx() }
        val u = min(min((wPx - 16f) / (w + 2), with(density) { 36.dp.toPx() }), with(density) { 260.dp.toPx() } / (h + 2 + SHEET_BAND))
        val sheetSize = Size((w + 2) * u, (h + 2 + SHEET_BAND) * u)
        val sheetTL = Offset((wPx - sheetSize.width) / 2, 8f)
        val origin = sheetTL + Offset((1 - minX) * u, (SHEET_BAND + 1 - minY) * u)
        val scene = remember(puzzle.id, u, origin) {
            ExplainScene(
                pieces = puzzle.gappedPlacements().map { (id, p) -> puzzle.shape(id).at(p).outline.toPath(u, origin) to paradoxColor(puzzle.shape(id).color) },
                target = outline.toPath(u, origin),
                slivers = puzzle.slivers.filter { it.gain }.ifEmpty { puzzle.slivers }.map { it.outline.toPath(u, origin) },
                lineFrom = origin + Offset(puzzle.apparentLine.first.x * u, puzzle.apparentLine.first.y * u),
                lineTo = origin + Offset(puzzle.apparentLine.second.x * u, puzzle.apparentLine.second.y * u),
            )
        }
        val focusPx = origin + Offset(focus.first * u, focus.second * u)
        val lensR = 3f * u

        Canvas(
            Modifier
                .fillMaxWidth()
                .height(with(density) { (sheetSize.height + 16f).toDp() })
                .pointerInput(puzzle.id) { detectTapGestures { replay++ } },
        ) {
            val t = progress.value
            val lineP = ((t - 0.08f) / 0.25f).coerceIn(0f, 1f)
            val sliverA = ((t - 0.35f) / 0.2f).coerceIn(0f, 1f)
            val lensP = ((t - 0.55f) / 0.3f).coerceIn(0f, 1f)
            drawParadoxSheet(sheetTL, sheetSize, u, origin)
            drawScene(scene, u, lineP, sliverA)
            if (lensP > 0f) {
                val r = lensR * lensP
                val lens = Path().apply { addOval(androidx.compose.ui.geometry.Rect(focusPx, r)) }
                clipPath(lens) {
                    drawRect(Color(0xFFF9FCFF), focusPx - Offset(r, r), Size(r * 2, r * 2))
                    withTransform({ scale(zoom, zoom, focusPx) }) { drawScene(scene, u / zoom, lineP, sliverA, magnified = true) }
                }
                drawCircle(Color(0xFF263041), r, focusPx, style = Stroke((u * 0.12f).coerceAtLeast(3f)))
                val dir = Offset(0.7071f, 0.7071f)
                drawLine(Color(0xFF263041), focusPx + dir * r, focusPx + dir * (r + u * 1.1f), (u * 0.22f).coerceAtLeast(5f), StrokeCap.Round)
            }
        }
    }
}

private fun DrawScope.drawScene(s: ExplainScene, u: Float, lineP: Float, sliverA: Float, magnified: Boolean = false) {
    drawPath(s.target, Color(0xFF4A93DB).copy(alpha = 0.1f))
    for ((path, color) in s.pieces) drawParadoxPiece(path, color, u)
    for (sliver in s.slivers) drawPath(sliver, SliverColor.copy(alpha = 0.55f * sliverA))
    val end = lerp(s.lineFrom, s.lineTo, lineP)
    if (lineP > 0f) drawLine(LineColor, s.lineFrom, end, (u * 0.1f).coerceAtLeast(if (magnified) 0.5f else 2f), pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.35f, u * 0.22f)))
}
