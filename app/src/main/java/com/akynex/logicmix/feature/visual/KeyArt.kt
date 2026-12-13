package com.akynex.logicmix.feature.visual

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import com.akynex.logicmix.domain.visual.comp.P
import com.akynex.logicmix.domain.visual.comp.Region
import com.akynex.logicmix.domain.visual.key.KeyGeom

/**
 * Keyhole drawing. Every picture is the same square field 0..100 as the geometry, so a key and the lock are drawn from the same contour at the same
 * scale; paths are built once per region (in field units) and only scaled when drawn. All four keys use one metal and one light direction, so
 * neither colour nor brightness can point at the right one. The vector contour is the same polyline the validator measures.
 */
internal class KeyPalette(val dark: Boolean) {
    val card = if (dark) Color(0xFF132D50) else Color(0xFFF1F4FA)
    val cardEdge = if (dark) Color(0xFF436985) else Color(0xFF9FB0C8)
    val plateTop = if (dark) Color(0xFF4A586B) else Color(0xFFC3CCD8)
    val plateBottom = if (dark) Color(0xFF2A3544) else Color(0xFF8E9AAC)
    val holeTop = Color(0xFF05070B)
    val holeBottom = Color(0xFF151C27)
    val brassLight = Color(0xFFF3DA92)
    val brassMid = Color(0xFFD4A94C)
    val brassDark = Color(0xFF8B6322)
    val brassEdge = Color(0xFF5A3F12)
    val success = Color(0xFF55D6A0)
    val marker = Color(0xFFFF8A65)
    val ghost = Color(0xFFFFD54F)
}

internal fun keyPath(r: Region): Path = Path().apply {
    r.rings[0].forEachIndexed { i, p -> if (i == 0) moveTo(p.x.toFloat(), p.y.toFloat()) else lineTo(p.x.toFloat(), p.y.toFloat()) }
    close()
}

private val FIELD_F = 100f

/** A steel plate with brushed lines and four screws. */
internal fun DrawScope.drawPlate(pal: KeyPalette) {
    drawRoundRect(Brush.verticalGradient(listOf(pal.plateTop, pal.plateBottom), 0f, FIELD_F), cornerRadius = CornerRadius(6f))
    for (y in 6..94 step 4) drawLine(Color.White.copy(alpha = if (pal.dark) 0.035f else 0.07f), Offset(3f, y.toFloat()), Offset(97f, y + 0.6f), strokeWidth = 0.35f)
    for (c in listOf(Offset(7f, 7f), Offset(93f, 7f), Offset(7f, 93f), Offset(93f, 93f))) {
        drawCircle(pal.plateBottom.copy(alpha = 0.9f), 2.6f, c)
        drawCircle(pal.plateTop, 1.9f, c)
        drawLine(pal.plateBottom, Offset(c.x - 1.3f, c.y + 0.4f), Offset(c.x + 1.3f, c.y - 0.4f), strokeWidth = 0.45f)
    }
    drawRoundRect(pal.cardEdge, cornerRadius = CornerRadius(6f), style = Stroke(0.8f))
}

/** A hole in the plate: lit lower rim, dark upper rim, deep inner shadow. */
internal fun DrawScope.drawHole(path: Path, pal: KeyPalette) {
    translate(0f, 0.9f) { drawPath(path, Color.White.copy(alpha = if (pal.dark) 0.3f else 0.55f), style = Stroke(0.9f)) }
    translate(0f, -0.7f) { drawPath(path, Color.Black.copy(alpha = 0.55f), style = Stroke(0.9f)) }
    drawPath(path, Brush.verticalGradient(listOf(pal.holeTop, pal.holeBottom), 0f, FIELD_F))
    clipPath(path) {
        drawPath(path, Color.Black.copy(alpha = 0.6f), style = Stroke(5f))
        translate(0f, 1.8f) { drawPath(path, Color.Black.copy(alpha = 0.35f), style = Stroke(3f)) }
    }
}

/** A brass key section with a bevel and a soft shadow; the light always comes from the upper left. */
internal fun DrawScope.drawKey(path: Path, pal: KeyPalette, alpha: Float = 1f) {
    translate(0.9f, 1.4f) { drawPath(path, Color.Black.copy(alpha = 0.35f * alpha)) }
    drawPath(path, Brush.linearGradient(listOf(pal.brassLight, pal.brassMid, pal.brassDark), Offset(0f, 0f), Offset(FIELD_F, FIELD_F)), alpha = alpha)
    clipPath(path) {
        drawPath(path, pal.brassDark.copy(alpha = 0.55f * alpha), style = Stroke(3.6f))
        translate(-0.8f, -0.8f) { drawPath(path, Color.White.copy(alpha = 0.5f * alpha), style = Stroke(1f)) }
    }
    drawPath(path, pal.brassEdge.copy(alpha = alpha), style = Stroke(0.7f))
}

/** The lock: a plate with the hole; an optional marker ring (hint 2) over one contour point. */
@Composable
internal fun KeyLockView(hole: Region, pal: KeyPalette, modifier: Modifier = Modifier, marker: P? = null) {
    val path = remember(hole) { keyPath(hole) }
    Box(
        modifier.drawWithCache {
            val k = size.minDimension / FIELD_F
            onDrawBehind {
                scale(k, pivot = Offset.Zero) {
                    drawPlate(pal)
                    drawHole(path, pal)
                    if (marker != null) {
                        drawCircle(pal.marker, 7.5f, Offset(marker.x.toFloat(), marker.y.toFloat()), style = Stroke(1.6f))
                        drawCircle(pal.marker.copy(alpha = 0.25f), 7.5f, Offset(marker.x.toFloat(), marker.y.toFloat()))
                    }
                }
            }
        },
    )
}

/** One answer card: the key section on a neutral card; [ghost] draws only a dashed outline (hint 3). */
@Composable
internal fun KeySectionView(region: Region, pal: KeyPalette, modifier: Modifier = Modifier, ghost: Boolean = false) {
    val path = remember(region) { keyPath(region) }
    Box(
        modifier.drawWithCache {
            val k = size.minDimension / FIELD_F
            onDrawBehind {
                scale(k, pivot = Offset.Zero) {
                    drawRoundRect(pal.card, cornerRadius = CornerRadius(6f))
                    if (ghost) drawPath(path, pal.ghost, style = Stroke(1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 2.5f))))
                    else drawKey(path, pal)
                    drawRoundRect(pal.cardEdge, cornerRadius = CornerRadius(6f), style = Stroke(0.8f))
                }
            }
        },
    )
}

/** What the solve animation shows at [t] milliseconds: the flip (view change) comes before the turn, the turn before the fit. */
internal class KeySolvePlan(val back: Boolean, val angle: Double) {
    val select = 700f
    val flip = if (back) 1100f else 0f
    val turn = if (angle != 0.0) 1200f else 0f
    val fit = 900f
    val total = select + flip + turn + fit

    private fun seg(t: Float, from: Float, len: Float) = if (len <= 0f) 0f else ((t - from) / len).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
    fun flipP(t: Float) = seg(t, select, flip)
    fun turnP(t: Float) = seg(t, select + flip, turn)
    fun fitP(t: Float) = seg(t, select + flip + turn, fit)

    /** 0 selected, 1 flipping, 2 turning, 3 fitting. */
    fun stage(t: Float) = when {
        t < select -> 0
        t < select + flip -> 1
        t < select + flip + turn -> 2
        else -> 3
    }
}

/**
 * The solved task: the picked key is flipped over about the vertical axis when it is seen from the handle (a change of the side we look from, not a
 * turn in the plane), then turned in the plane to the lock's orientation, then its outline is laid over the hole. Reads [time] only while drawing.
 */
@Composable
internal fun KeySolveView(lock: Region, shown: Region, plan: KeySolvePlan, pal: KeyPalette, time: () -> Float, modifier: Modifier = Modifier) {
    val holePath = remember(lock) { keyPath(lock) }
    val keyPath = remember(shown) { keyPath(shown) }
    Box(
        modifier.drawWithCache {
            val k = size.minDimension / FIELD_F
            val c = Offset(KeyGeom.C.toFloat(), KeyGeom.C.toFloat())
            onDrawBehind {
                val t = time()
                scale(k, pivot = Offset.Zero) {
                    drawPlate(pal)
                    drawHole(holePath, pal)
                    val sx = if (plan.back) Math.cos(Math.PI * plan.flipP(t)).toFloat() else 1f
                    val turned = (if (plan.back) plan.angle else -plan.angle).toFloat() * plan.turnP(t)
                    val lift = 1f + 0.05f * (1f - plan.fitP(t))
                    rotate(turned, c) { scale(sx * lift, lift, c) { drawKey(keyPath, pal) } }
                    val f = plan.fitP(t)
                    if (f > 0f) {
                        drawPath(holePath, pal.success.copy(alpha = 0.9f * f), style = Stroke(1.8f))
                        drawPath(holePath, pal.success.copy(alpha = 0.18f * f))
                    }
                }
            }
        },
    )
}
