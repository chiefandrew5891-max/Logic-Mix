package com.akynex.logicmix.feature.wordlogic.rebus

import android.content.Context
import android.graphics.Canvas as AndroidCanvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min

/** A parsed picture ready to draw: android paths and shaders are built once and reused for every frame and puzzle. */
class RebusVectorDrawing(private val model: VectorModel) {
    private class Item(val path: Path, val matrix: Matrix, val fill: Paint?, val stroke: Paint?)

    private val items: List<Item> = model.elements.map { e ->
        val path = PathParser().parsePathString(e.d).toPath().asAndroidPath()
        if (e.evenOdd) path.fillType = Path.FillType.EVEN_ODD
        Item(path, affine(e.matrix), fillPaint(e), strokePaint(e))
    }

    private fun affine(m: FloatArray) = Matrix().apply { setValues(floatArrayOf(m[0], m[2], m[4], m[1], m[3], m[5], 0f, 0f, 1f)) }

    private fun shader(g: VGradient, alpha: Float): Shader? {
        if (g.offsets.size < 2) return null
        val colors = IntArray(g.offsets.size) { i -> ((g.stopAlpha[i] * alpha * 255f + 0.5f).toInt().coerceIn(0, 255) shl 24) or g.rgb[i] }
        val s: Shader = when {
            g.linear -> LinearGradient(g.x1, g.y1, g.x2, g.y2, colors, g.offsets, Shader.TileMode.CLAMP)
            g.r > 0f -> RadialGradient(g.cx, g.cy, g.r, colors, g.offsets, Shader.TileMode.CLAMP)
            else -> return null
        }
        s.setLocalMatrix(affine(g.matrix))
        return s
    }

    private fun argb(rgb: Int, alpha: Float) = ((alpha * 255f + 0.5f).toInt().coerceIn(0, 255) shl 24) or rgb

    private fun fillPaint(e: VElement): Paint? {
        val g = e.fillGradient
        val rgb = e.fillRgb
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        if (g != null) p.shader = shader(model.gradients[g], e.fillAlpha) ?: return null
        else if (rgb != null) p.color = argb(rgb, e.fillAlpha)
        else return null
        return p
    }

    private fun strokePaint(e: VElement): Paint? {
        val g = e.strokeGradient
        val rgb = e.strokeRgb
        if (g == null && rgb == null) return null
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = e.strokeWidth }
        if (g != null) p.shader = shader(model.gradients[g], e.strokeAlpha) ?: return null
        else if (rgb != null) p.color = argb(rgb, e.strokeAlpha)
        p.strokeCap = when (e.cap) { "round" -> Paint.Cap.ROUND; "square" -> Paint.Cap.SQUARE; else -> Paint.Cap.BUTT }
        p.strokeJoin = when (e.join) { "round" -> Paint.Join.ROUND; "bevel" -> Paint.Join.BEVEL; else -> Paint.Join.MITER }
        e.miterLimit?.let { p.strokeMiter = it }
        e.dash?.takeIf { it.size >= 2 }?.let { p.pathEffect = DashPathEffect(it, 0f) }
        return p
    }

    /** Draws the picture centred and scaled to fit [width] x [height]. */
    fun draw(canvas: AndroidCanvas, width: Float, height: Float) {
        val scale = min(width / model.viewW, height / model.viewH)
        canvas.save()
        canvas.translate((width - model.viewW * scale) / 2f, (height - model.viewH * scale) / 2f)
        canvas.scale(scale, scale)
        canvas.translate(-model.viewX, -model.viewY)
        for (item in items) {
            canvas.save()
            canvas.concat(item.matrix)
            item.fill?.let { canvas.drawPath(item.path, it) }
            item.stroke?.let { canvas.drawPath(item.path, it) }
            canvas.restore()
        }
        canvas.restore()
    }
}

/** Loads the bundled pictures lazily from assets (offline) and keeps the parsed result. */
object RebusVectors {
    private val cache = ConcurrentHashMap<String, RebusVectorDrawing>()

    fun get(context: Context, concept: String): RebusVectorDrawing? {
        val entry = RebusVectorCatalog.entries[concept] ?: return null
        return cache[entry.file] ?: runCatching {
            val json = context.applicationContext.assets.open("${RebusVectorCatalog.ASSET_DIR}/${entry.file}.json").bufferedReader().use { it.readText() }
            RebusVectorDrawing(RebusVectorParser.parse(json))
        }.getOrNull()?.also { cache[entry.file] = it }
    }
}

/** Draws one Rebus concept from its original vector artwork. */
@Composable
fun RebusPicture(concept: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val drawing = remember(concept) { RebusVectors.get(context, concept) }
    Canvas(modifier) {
        drawing?.draw(drawContext.canvas.nativeCanvas, size.width, size.height)
    }
}
