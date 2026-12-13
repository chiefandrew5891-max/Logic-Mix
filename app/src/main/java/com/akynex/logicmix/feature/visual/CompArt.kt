package com.akynex.logicmix.feature.visual

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import com.akynex.logicmix.domain.visual.comp.FIELD
import com.akynex.logicmix.domain.visual.comp.Region

/**
 * Composition drawing. Every card is the same square frame 0..100 (the shared coordinate system), so operands keep their size and position and
 * nothing is centred on its own. Regions are filled with the even-odd rule, which is how the geometry core defines them, so holes and islands
 * appear exactly as computed. The [Path] for a region is built once (in field units) and only scaled when drawn.
 */
internal class CompPalette(dark: Boolean) {
    val card = if (dark) Color(0xFF132D50) else Color(0xFFF1F4FA)
    val grid = if (dark) Color(0xFF41617B) else Color(0xFFB8C4D6)
    val edge = if (dark) Color(0xFFE1EAF2) else Color(0xFF2A3A55)
    val frame = if (dark) Color(0xFF436985) else Color(0xFF9FB0C8)
    val operands = listOf(0xFF51BDE2, 0xFFF1B94C, 0xFFBD94EF, 0xFFEE8099).map { Color(it) }
    /** One colour for every answer card, so colour never hints at the right one. */
    val result = Color(0xFF65CDB0)
    val key = Color(0xFFFFD54F)
}

internal class CompLayer(val region: Region, val color: Color, val alpha: Float = 1f, val outline: Boolean = true)

private fun toPath(r: Region): Path = Path().apply {
    fillType = PathFillType.EvenOdd
    for (ring in r.rings) {
        ring.forEachIndexed { i, p -> if (i == 0) moveTo(p.x.toFloat(), p.y.toFloat()) else lineTo(p.x.toFloat(), p.y.toFloat()) }
        close()
    }
}

@Composable
internal fun CompField(layers: List<CompLayer>, pal: CompPalette, modifier: Modifier = Modifier) {
    val paths = remember(layers) { layers.map { toPath(it.region) } }
    Box(
        modifier.drawWithCache {
            val k = size.minDimension / FIELD.toFloat()
            val dash = PathEffect.dashPathEffect(floatArrayOf(3f * k, 5f * k))
            onDrawBehind {
                drawRoundRect(pal.card, cornerRadius = CornerRadius(6f * k))
                for (g in listOf(25f, 50f, 75f)) {
                    val c = pal.grid.copy(alpha = if (g == 50f) 0.75f else 0.35f)
                    drawLine(c, Offset(g * k, 0f), Offset(g * k, size.height), strokeWidth = k * 0.5f, pathEffect = dash)
                    drawLine(c, Offset(0f, g * k), Offset(size.width, g * k), strokeWidth = k * 0.5f, pathEffect = dash)
                }
                scale(k, pivot = Offset.Zero) {
                    layers.forEachIndexed { i, l ->
                        drawPath(paths[i], l.color.copy(alpha = l.alpha))
                        if (l.outline) drawPath(paths[i], pal.edge.copy(alpha = l.alpha), style = Stroke(0.7f))
                    }
                }
                drawRoundRect(pal.frame, cornerRadius = CornerRadius(6f * k), style = Stroke(k * 0.8f))
            }
        },
    )
}
