package com.akynex.logicmix.feature.mechanical.light

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.help.HelpExample
import com.akynex.logicmix.domain.mechanical.light.GemCut
import com.akynex.logicmix.domain.mechanical.light.GemLibrary
import com.akynex.logicmix.domain.mechanical.light.GemProjection

private fun DrawScope.drawGemAt(library: GemLibrary, cut: GemCut, palette: Int, centre: Offset, size: Float) {
    val pm = GemProjection.build(library.mesh(cut), library.palette(palette), GemProjection.DEFAULT_YAW, 0.0, 0.0, 1.0)
    withTransform({ translate(centre.x, centre.y); scale(size, size, Offset.Zero) }) {
        for (f in pm.faces) {
            val path = Path()
            f.points.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x.toFloat(), p.y.toFloat()) else path.lineTo(p.x.toFloat(), p.y.toFloat()) }
            path.close()
            drawPath(path, Color(f.argb))
        }
    }
}

private val beamColor = Color(0xFF3BE6FF)

/** Teaching pictures for the Light Path instruction, drawn with the same gem meshes as the game. */
@Composable
fun LightHelpExampleView(example: HelpExample, modifier: Modifier = Modifier) {
    val library = LightAssets.library(LocalContext.current)
    val ink = MaterialTheme.colorScheme.onBackground
    val gold = LogicMixTokens.colors.gold
    when (example) {
        HelpExample.LIGHT_CUTS -> {
            val cuts = listOf(
                GemCut.EMERALD to "\u21B0", GemCut.ASSCHER to "\u21B0\u21B1", GemCut.HEXAGON to "\u21B0\u2191", GemCut.MARQUISE to "\u21B0\u2193",
                GemCut.ROUND to "\u2191", GemCut.OVAL to "\u2193", GemCut.TRILLION to "\u2195", GemCut.PRINCESS to "\u2014",
            )
            Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                cuts.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEachIndexed { i, (cut, sign) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Canvas(Modifier.size(56.dp)) { drawGemAt(library, cut, i + 1, center, size.minDimension * 0.34f) }
                                Text(sign, color = gold, fontSize = 18.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
        }
        HelpExample.LIGHT_HEIGHT -> Canvas(modifier.fillMaxWidth().height(130.dp)) {
            val u = size.width / 10f
            val base = size.height - 14.dp.toPx()
            val tops = listOf(0.8f, 1.8f, 3.0f)
            val xs = listOf(1.2f, 4.6f, 8.0f)
            tops.forEachIndexed { i, t ->
                drawRect(Color(0xFFB59E78), Offset(xs[i] * u - u * 0.7f, base - t * u * 0.75f), androidx.compose.ui.geometry.Size(u * 1.4f, t * u * 0.75f))
                drawRect(Color(0xFFD9C7A3), Offset(xs[i] * u - u * 0.8f, base - t * u * 0.75f - 5.dp.toPx()), androidx.compose.ui.geometry.Size(u * 1.6f, 5.dp.toPx()))
            }
            val ys = tops.map { base - it * u * 0.75f - 5.dp.toPx() - u * 0.34f }
            drawLine(beamColor, Offset(xs[0] * u, ys[0]), Offset(xs[1] * u, ys[1]), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            drawLine(beamColor, Offset(xs[1] * u, ys[1]), Offset(xs[2] * u, ys[2]), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            drawGemAt(library, GemCut.ROUND, 0, Offset(xs[0] * u, ys[0]), u * 0.34f)
            drawGemAt(library, GemCut.HEXAGON, 3, Offset(xs[1] * u, ys[1]), u * 0.34f)
            drawGemAt(library, GemCut.OVAL, 1, Offset(xs[2] * u, ys[2]), u * 0.34f)
        }
        else -> Canvas(modifier.fillMaxWidth().height(130.dp)) {
            val u = size.width / 10f
            val y0 = size.height * 0.72f
            val ground = Path().apply { moveTo(0f, y0); lineTo(size.width, y0) }
            drawPath(ground, ink.copy(alpha = 0.3f), style = Stroke(width = 2.dp.toPx()))
            val p0 = Offset(1.2f * u, y0 - 0.5f * u)
            val p1 = Offset(5f * u, y0 - 0.5f * u)
            val p2 = Offset(5f * u, y0 - 2.9f * u)
            val p3 = Offset(8.6f * u, y0 - 2.9f * u)
            drawLine(beamColor.copy(alpha = 0.25f), p0, p1, strokeWidth = 9.dp.toPx(), cap = StrokeCap.Round)
            drawLine(beamColor.copy(alpha = 0.25f), p1, p2, strokeWidth = 9.dp.toPx(), cap = StrokeCap.Round)
            drawLine(beamColor.copy(alpha = 0.25f), p2, p3, strokeWidth = 9.dp.toPx(), cap = StrokeCap.Round)
            drawLine(beamColor, p0, p1, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            drawLine(beamColor, p1, p2, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            drawLine(beamColor, p2, p3, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(gold, 9.dp.toPx(), p0, style = Stroke(width = 2.dp.toPx()))
            drawCircle(beamColor, 5.dp.toPx(), p0)
            drawCircle(gold, 11.dp.toPx(), p3, style = Stroke(width = 2.dp.toPx()))
            drawCircle(beamColor, 5.dp.toPx(), p3)
            drawGemAt(library, GemCut.HEXAGON, 2, p1, u * 0.36f)
            drawGemAt(library, GemCut.EMERALD, 4, p2, u * 0.36f)
        }
    }
}
