package com.akynex.logicmix.feature.wordlogic.rebus

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser

/** Fixed colours of the art roles (the drawings were checked on light and dark cards). */
private fun ArtRole.color(): Color = when (this) {
    ArtRole.MAIN -> Color(0xFFE8604C)
    ArtRole.ACCENT -> Color(0xFF2FA7A0)
    ArtRole.LIGHT -> Color(0xFFFFF4DA)
    ArtRole.DARK -> Color(0xFF3B2F4F)
    ArtRole.OUTLINE -> Color(0xFF3B2F4F)
}

/** Draws one [RebusArt] concept; paths are parsed once per concept and reused for every recomposition and puzzle. */
@Composable
fun RebusPicture(concept: String, modifier: Modifier = Modifier) {
    val pieces = remember(concept) { RebusArt.concepts[concept].orEmpty() }
    val paths = remember(concept) { pieces.map { PathParser().parsePathString(it.d).toPath() } }
    Canvas(modifier) {
        val scale = size.minDimension / 100f
        val dx = (size.width - 100f * scale) / 2f
        val dy = (size.height - 100f * scale) / 2f
        withTransform({
            translate(dx, dy)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            pieces.forEachIndexed { i, piece ->
                if (piece.stroke) drawPath(paths[i], piece.role.color(), style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                else drawPath(paths[i], piece.role.color(), style = Fill)
            }
        }
    }
}
