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
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import com.akynex.logicmix.domain.visual.comp.P
import com.akynex.logicmix.domain.visual.comp.Region
import com.akynex.logicmix.domain.visual.key.KeyFace
import com.akynex.logicmix.domain.visual.key.KeyModel
import com.akynex.logicmix.domain.visual.key.KeyScene
import com.akynex.logicmix.domain.visual.key.KeyTask
import com.akynex.logicmix.domain.visual.key.KeyV3Catalog

/**
 * Keyhole V3 drawing. The key is the [KeyScene] of [KeyModel]: one spatial model, painted face by face with soft metal gradients (no black outlines);
 * the locks are one plate shape with the very contour of the key section cut into it. Paths are built once per scene or region and only transformed
 * when drawn, so nothing geometric is recomputed on recomposition.
 */
internal class KeySceneArt(val scene: KeyScene) {
    val paths: List<Path> = scene.faces.map { f ->
        Path().apply {
            fillType = PathFillType.EvenOdd
            ring(f.poly)
            f.holes.forEach { ring(it) }
        }
    }

    private fun Path.ring(r: List<P>) {
        r.forEachIndexed { i, p -> if (i == 0) moveTo(p.x.toFloat(), p.y.toFloat()) else lineTo(p.x.toFloat(), p.y.toFloat()) }
        close()
    }
}

/** Soft metal: the light value is compressed so no face is too dark or too white; a narrow band adds the polished highlight. */
internal fun metalColor(pal: KeyPalette, shade: Double): Color {
    val s = shade + 0.22 * Math.exp(-Math.pow((shade - 0.7) / 0.07, 2.0))
    val t = (0.2 + 0.64 * s).coerceIn(0.0, 1.0).toFloat()
    return if (t < 0.5f) lerp(pal.brassDark, pal.brassMid, t * 2f) else lerp(pal.brassMid, pal.brassLight, (t - 0.5f) * 2f)
}

/** Draws the key in scene units: a soft contact shadow, then the faces far to near, then the optional hint marker on the tip. */
internal fun DrawScope.drawKeyScene(art: KeySceneArt, pal: KeyPalette, marker: P? = null, alpha: Float = 1f) {
    val faces = art.scene.faces
    translate(1.8f, 2.6f) { for (i in faces.indices) if (!faces[i].cap) drawPath(art.paths[i], Color.Black.copy(alpha = 0.07f * alpha)) }
    for (i in faces.indices) {
        val f: KeyFace = faces[i]
        val c = metalColor(pal, f.shade)
        val p = art.paths[i]
        if (f.poly.size == 4 && !f.cap) {
            val a = f.poly[0]; val b = f.poly[2]
            drawPath(p, Brush.linearGradient(listOf(metalColor(pal, f.shade - 0.07), metalColor(pal, f.shade + 0.07)), Offset(a.x.toFloat(), a.y.toFloat()), Offset(b.x.toFloat(), b.y.toFloat())), alpha = alpha)
        } else drawPath(p, c, alpha = alpha)
        drawPath(p, c.copy(alpha = alpha), style = Stroke(0.35f))
        if (f.cap) drawPath(p, Color.White.copy(alpha = 0.3f * alpha), style = Stroke(0.5f))
    }
    if (marker != null) {
        val m = art.scene.onTip(marker)
        drawCircle(pal.marker, 5f, Offset(m.x.toFloat(), m.y.toFloat()), style = Stroke(1.2f))
        drawCircle(pal.marker.copy(alpha = 0.25f), 5f, Offset(m.x.toFloat(), m.y.toFloat()))
    }
}

/** Scale and offset that centre a scene of the given box in a canvas, leaving [pad] pixels around it. */
internal fun fitScene(scene: KeyScene, w: Float, h: Float, pad: Float): Triple<Float, Float, Float> {
    val s = minOf((w - 2 * pad) / scene.width.toFloat(), (h - 2 * pad) / scene.height.toFloat())
    val ox = (w - scene.width.toFloat() * s) / 2f - scene.minX.toFloat() * s
    val oy = (h - scene.height.toFloat() * s) / 2f - scene.minY.toFloat() * s
    return Triple(s, ox, oy)
}

internal fun keySceneOf(task: KeyTask, cam: com.akynex.logicmix.domain.visual.key.KeyCamera = KeyModel.ISO): KeyScene =
    KeyModel.scene(task.profile.hole.rings[0], KeyV3Catalog.handle(task.spec), cam)

/** The key card: a rounded card with a soft blue-violet aura behind the key and the key fitted to the card. */
@Composable
internal fun KeyV3Card(task: KeyTask, pal: KeyPalette, modifier: Modifier = Modifier, marker: P? = null) {
    val art = remember(task.id) { KeySceneArt(keySceneOf(task)) }
    Box(
        modifier.drawWithCache {
            val w = size.width; val h = size.height
            val (s, ox, oy) = fitScene(art.scene, w, h, minOf(w, h) * 0.12f)
            val corner = CornerRadius(h * 0.08f)
            val bg = Brush.verticalGradient(if (pal.dark) listOf(Color(0xFF14254A), Color(0xFF0C1630)) else listOf(Color(0xFFEFF3FC), Color(0xFFDDE5F5)))
            val aura1 = Brush.radialGradient(listOf(Color(0xFF7B4DFF).copy(alpha = if (pal.dark) 0.55f else 0.28f), Color.Transparent), Offset(w * 0.6f, h * 0.45f), w * 0.5f)
            val aura2 = Brush.radialGradient(listOf(Color(0xFF2F7BFF).copy(alpha = if (pal.dark) 0.42f else 0.22f), Color.Transparent), Offset(w * 0.3f, h * 0.7f), w * 0.42f)
            onDrawBehind {
                drawRoundRect(bg, cornerRadius = corner)
                drawRoundRect(aura1, cornerRadius = corner)
                drawRoundRect(aura2, cornerRadius = corner)
                translate(ox, oy) { scale(s, pivot = Offset.Zero) { drawKeyScene(art, pal, marker) } }
                drawRoundRect(pal.brassMid.copy(alpha = 0.55f), cornerRadius = corner, style = Stroke(1.4f))
            }
        },
    )
}

/** Plate size in plate units; the hole is drawn in the field 0..100 scaled by [HOLE_K] about the plate centre. */
internal const val PLATE_W = 108f
internal const val PLATE_H = 120f
internal const val HOLE_K = 0.94f

private fun plateOutline(): Path = Path().apply {
    val w = PLATE_W; val h = PLATE_H; val c = 12f
    moveTo(c, 0f); lineTo(w - c, 0f); quadraticTo(w - c * 0.5f, c * 0.5f, w, c)
    lineTo(w, h - c); quadraticTo(w - c * 0.5f, h - c * 0.5f, w - c, h)
    lineTo(c, h); quadraticTo(c * 0.5f, h - c * 0.5f, 0f, h - c)
    lineTo(0f, c); quadraticTo(c * 0.5f, c * 0.5f, c, 0f)
    close()
}

internal val PlateOutline: Path by lazy { plateOutline() }

/** A slim brass plate with a bevel, a recessed field, four small screws and the contour of the lock cut through it; all plates are identical. */
internal fun DrawScope.drawLockPlate(hole: Path, pal: KeyPalette) {
    val centre = Offset(PLATE_W / 2, PLATE_H / 2)
    translate(1.6f, 2.6f) { drawPath(PlateOutline, Color.Black.copy(alpha = 0.35f)) }
    drawPath(PlateOutline, Brush.linearGradient(listOf(pal.brassLight, pal.brassMid, pal.brassDark), Offset.Zero, Offset(PLATE_W, PLATE_H)))
    scale(0.955f, centre) { drawPath(PlateOutline, pal.brassLight.copy(alpha = 0.6f), style = Stroke(0.9f)) }
    scale(0.88f, centre) {
        drawPath(PlateOutline, Brush.linearGradient(listOf(pal.brassDark, pal.brassMid), Offset.Zero, Offset(PLATE_W, PLATE_H)))
        drawPath(PlateOutline, pal.brassEdge.copy(alpha = 0.55f), style = Stroke(0.9f))
    }
    drawPath(PlateOutline, pal.brassEdge.copy(alpha = 0.6f), style = Stroke(0.8f))
    for (c in listOf(Offset(10.5f, 10.5f), Offset(PLATE_W - 10.5f, 10.5f), Offset(10.5f, PLATE_H - 10.5f), Offset(PLATE_W - 10.5f, PLATE_H - 10.5f))) {
        drawCircle(pal.brassEdge.copy(alpha = 0.7f), 3.3f, c + Offset(0.4f, 0.7f))
        drawCircle(Brush.radialGradient(listOf(pal.brassLight, pal.brassMid), c - Offset(0.8f, 0.8f), 3.2f), 2.9f, c)
        rotate(35f, c) { drawLine(pal.brassEdge.copy(alpha = 0.8f), Offset(c.x - 1.9f, c.y), Offset(c.x + 1.9f, c.y), strokeWidth = 0.55f) }
    }
    translate(centre.x - 50f * HOLE_K, centre.y - 50f * HOLE_K) { scale(HOLE_K, pivot = Offset.Zero) { drawHole(hole, pal) } }
}

/** One answer card: the plate with the lock contour as shown (view and turn applied). Every card looks the same before it is chosen. */
@Composable
internal fun KeyLockPlateView(region: Region, pal: KeyPalette, modifier: Modifier = Modifier) {
    val hole = remember(region) { keyPath(region) }
    Box(
        modifier.drawWithCache {
            val k = size.width / PLATE_W
            onDrawBehind { scale(k, pivot = Offset.Zero) { drawLockPlate(hole, pal) } }
        },
    )
}

/**
 * What the solve animation shows at [t] ms: the key is turned in space until the tip faces us, then flipped (back view) and turned in the plane to
 * the position of the lock, then it slides into the hole, then the fit is confirmed. The same [KeyScene] geometry is used throughout.
 */
internal class KeySolveV3Plan(val back: Boolean, val angle: Double) {
    val hold = 500f
    val spin = 1000f
    val align = if (back || angle != 0.0) 1100f else 0f
    val insert = 800f
    val confirm = 700f
    val total = hold + spin + align + insert + confirm

    private fun seg(t: Float, from: Float, len: Float) = if (len <= 0f) 0f else ((t - from) / len).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
    fun spinP(t: Float) = seg(t, hold, spin)
    fun alignP(t: Float) = seg(t, hold + spin, align)
    fun insertP(t: Float) = seg(t, hold + spin + align, insert)
    fun confirmP(t: Float) = seg(t, hold + spin + align + insert, confirm)

    /** 0 chosen, 1 spinning, 2 aligning, 3 inserting, 4 confirmed. */
    fun stage(t: Float) = when {
        t < hold -> 0
        t < hold + spin -> 1
        t < hold + spin + align -> 2
        t < hold + spin + align + insert -> 3
        else -> 4
    }

    companion object { const val STEPS = 16 }
}

/** The solved task on the plate of the right lock. Scenes for the camera steps are built lazily and kept, so a frame only draws. */
@Composable
internal fun KeySolveV3View(task: KeyTask, shown: Region, plan: KeySolveV3Plan, pal: KeyPalette, time: () -> Float, modifier: Modifier = Modifier) {
    val hole = remember(shown) { keyPath(shown) }
    val iso = KeyModel.ISO
    val arts = remember(task.id) { arrayOfNulls<KeySceneArt>(KeySolveV3Plan.STEPS + 1) }
    fun art(step: Int): KeySceneArt = arts[step] ?: KeySceneArt(keySceneOf(task, com.akynex.logicmix.domain.visual.key.KeyCamera(iso.yaw * (1 - step / KeySolveV3Plan.STEPS.toDouble()), iso.pitch * (1 - step / KeySolveV3Plan.STEPS.toDouble())))).also { arts[step] = it }
    Box(
        modifier.drawWithCache {
            val k = size.width / PLATE_W
            val c = Offset(PLATE_W / 2, PLATE_H / 2)
            val endScale = HOLE_K / com.akynex.logicmix.domain.visual.key.KeyModel.SECTION_SCALE.toFloat()
            onDrawBehind {
                val t = time()
                scale(k, pivot = Offset.Zero) {
                    drawLockPlate(hole, pal)
                    val sp = plan.spinP(t); val al = plan.alignP(t); val ins = plan.insertP(t); val cf = plan.confirmP(t)
                    val a = art(Math.round(sp * KeySolveV3Plan.STEPS))
                    val fit = fitScene(art(0).scene, PLATE_W, PLATE_H, 9f).first
                    val s = (fit + (endScale - fit) * ins) * (1f + 0.06f * (1f - ins) * ins)
                    val flip = if (plan.back) Math.cos(Math.PI * al).toFloat() else 1f
                    val px = ((a.scene.minX + a.scene.maxX) / 2).toFloat() * (1f - ins)
                    val py = ((a.scene.minY + a.scene.maxY) / 2).toFloat() * (1f - ins)
                    translate(c.x, c.y) {
                        rotate(plan.angle.toFloat() * al, Offset.Zero) {
                            scale(flip, 1f, Offset.Zero) { scale(s, pivot = Offset.Zero) { translate(-px, -py) { drawKeyScene(a, pal) } } }
                        }
                    }
                    if (cf > 0f) {
                        drawPath(PlateOutline, pal.success.copy(alpha = 0.22f * cf))
                        translate(c.x - 50f * HOLE_K, c.y - 50f * HOLE_K) { scale(HOLE_K, pivot = Offset.Zero) { drawPath(hole, pal.success.copy(alpha = 0.95f * cf), style = Stroke(1.8f)) } }
                    }
                }
            }
        },
    )
}
