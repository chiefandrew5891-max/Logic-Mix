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
import com.akynex.logicmix.core.help.currentAppLanguageTag
import com.akynex.logicmix.domain.help.HelpExample
import com.akynex.logicmix.domain.help.loc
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
private val entranceColor = Color(0xFFFFB02E)
private val outline = Color(0xCC101820)

private fun DrawScope.arrow(from: Offset, to: Offset, color: Color) {
    val d = to - from
    val len = d.getDistance()
    if (len < 1f) return
    val u = Offset(d.x / len, d.y / len)
    val n = Offset(-u.y, u.x)
    val head = 7.dp.toPx()
    val base = to - u * head
    val tri = Path().apply {
        moveTo(to.x, to.y); lineTo(base.x + n.x * head * 0.6f, base.y + n.y * head * 0.6f); lineTo(base.x - n.x * head * 0.6f, base.y - n.y * head * 0.6f); close()
    }
    drawLine(outline, from, base, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
    drawLine(color, from, base, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
    drawPath(tri, outline, style = Stroke(width = 2.dp.toPx()))
    drawPath(tri, color)
}

private class PortScheme(val title: com.akynex.logicmix.domain.help.Loc, val entrance: Offset?, val exit: Offset?)

/** Entrance, exit, turn, rise and descent, as small side or plan pictures of one gem. Vectors point from the gem outwards. */
private val schemes = listOf(
    PortScheme(loc("Entrance", "Вхід", "Вход", "Ingresso", "Entrada", "Eingang", "Entrée"), Offset(-1f, 0f), null),
    PortScheme(loc("Exit", "Вихід", "Выход", "Uscita", "Salida", "Ausgang", "Sortie"), null, Offset(1f, 0f)),
    PortScheme(loc("Turn", "Поворот", "Поворот", "Svolta", "Giro", "Drehung", "Virage"), Offset(-1f, 0f), Offset(0f, -1f)),
    PortScheme(loc("Rise", "Підйом", "Подъём", "Salita", "Subida", "Anstieg", "Montée"), Offset(-1f, 0f), Offset(0.8f, -0.8f)),
    PortScheme(loc("Descent", "Спуск", "Спуск", "Discesa", "Bajada", "Abstieg", "Descente"), Offset(-1f, 0f), Offset(0.8f, 0.8f)),
)

/** Teaching pictures for the Light Path instruction, drawn with the same gem meshes as the game. */
@Composable
fun LightHelpExampleView(example: HelpExample, modifier: Modifier = Modifier) {
    val library = LightAssets.library(LocalContext.current)
    val ink = MaterialTheme.colorScheme.onBackground
    val gold = LogicMixTokens.colors.gold
    val lang = currentAppLanguageTag()
    when (example) {
        HelpExample.LIGHT_CUTS -> {
            Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                schemes.forEachIndexed { i, s ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Canvas(Modifier.size(58.dp)) {
                            val c = center
                            val r = size.minDimension * 0.42f
                            drawLine(ink.copy(alpha = 0.18f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = 1.dp.toPx())
                            drawGemAt(library, GemCut.values()[i + 1], i + 1, c, size.minDimension * 0.2f)
                            s.entrance?.let { v -> val l = v.getDistance(); val u = Offset(v.x / l, v.y / l); arrow(c + u * r, c + u * (r * 0.4f), entranceColor) }
                            s.exit?.let { v -> val l = v.getDistance(); val u = Offset(v.x / l, v.y / l); arrow(c + u * (r * 0.4f), c + u * r, beamColor) }
                        }
                        Text(s.title[lang], color = ink, fontSize = 11.sp, textAlign = TextAlign.Center)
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
            // a lower stone does not touch a beam that passes above it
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
            for ((a, b) in listOf(p0 to p1, p1 to p2, p2 to p3)) {
                drawLine(beamColor.copy(alpha = 0.25f), a, b, strokeWidth = 9.dp.toPx(), cap = StrokeCap.Round)
                drawLine(beamColor, a, b, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            }
            // emitter (filled lens) and receiver (round aperture with a gold rim)
            drawRect(Color(0xFF8E96A3), Offset(p0.x - 0.5f * u, p0.y - 0.35f * u), androidx.compose.ui.geometry.Size(0.8f * u, 0.7f * u))
            drawCircle(beamColor, 4.dp.toPx(), Offset(p0.x + 0.3f * u, p0.y))
            drawCircle(Color(0xFF1B2330), 11.dp.toPx(), p3)
            drawCircle(gold, 11.dp.toPx(), p3, style = Stroke(width = 2.dp.toPx()))
            drawCircle(beamColor, 5.dp.toPx(), p3)
            drawGemAt(library, GemCut.HEXAGON, 2, p1, u * 0.36f)
            drawGemAt(library, GemCut.EMERALD, 4, p2, u * 0.36f)
            arrow(p1 + Offset(-1.7f * u, 0f), p1 + Offset(-0.6f * u, 0f), entranceColor)
            arrow(p1 + Offset(0f, -0.6f * u), p1 + Offset(0f, -1.7f * u), beamColor)
        }
    }
}
