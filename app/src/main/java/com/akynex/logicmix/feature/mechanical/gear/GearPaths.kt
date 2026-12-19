package com.akynex.logicmix.feature.mechanical.gear

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.domain.mechanical.gear.GearMath
import com.akynex.logicmix.domain.mechanical.gear.GearPiece
import com.akynex.logicmix.domain.mechanical.gear.GearRim

/** Two-to-three colour set of one gear part (flat vector art, no textures). */
class GearLook(val body: Color, val edge: Color, val window: Color)

object GearLooks {
    val copper = GearLook(Color(0xFFC27B47), Color(0xFF4E3220), Color(0xFF9B5F36))
    val steel = GearLook(Color(0xFF8AA0B5), Color(0xFF26364A), Color(0xFF677F96))
    val steelDeep = GearLook(Color(0xFF6A8196), Color(0xFF1F2D3F), Color(0xFF4F667C))
}

/** Tooth outlines are built once per (teeth, module) in logical units around the origin and then only transformed. */
object GearPaths {
    private val cache = HashMap<Long, Path>()
    private const val ROOT_DEPTH = 1.1
    private const val BASE_HALF = 0.30
    private const val TIP_HALF = 0.17

    fun outline(teeth: Int, module: Double): Path {
        val key = teeth * 100_000L + (module * 100).toLong()
        return cache.getOrPut(key) { build(teeth, module) }
    }

    private fun build(teeth: Int, module: Double): Path {
        val r = GearMath.pitchRadius(module, teeth)
        val rootR = (r - ROOT_DEPTH * module).toFloat()
        val tipR = (r + GearMath.addendum(module)).toFloat()
        val pitch = 2.0 * Math.PI / teeth
        val p = Path()
        for (i in 0 until teeth) {
            val c = i * pitch
            fun pt(rad: Float, a: Double) = Offset((rad * StrictMath.cos(a)).toFloat(), (rad * StrictMath.sin(a)).toFloat())
            val a = pt(rootR, c - BASE_HALF * pitch)
            val b = pt(tipR, c - TIP_HALF * pitch)
            val d = pt(tipR, c + TIP_HALF * pitch)
            val e = pt(rootR, c + BASE_HALF * pitch)
            if (i == 0) p.moveTo(a.x, a.y) else p.lineTo(a.x, a.y)
            p.lineTo(b.x, b.y)
            p.lineTo(d.x, d.y)
            p.lineTo(e.x, e.y)
        }
        p.close()
        return p
    }

    fun rootRadius(module: Double, teeth: Int) = (GearMath.pitchRadius(module, teeth) - ROOT_DEPTH * module).toFloat()
}

/** Draws one toothed ring centred at ([cx],[cy]) pixels; [s] is pixels per logical unit, [angle] radians (clockwise on screen). */
fun DrawScope.drawGearRim(piece: GearPiece, rim: GearRim, cx: Float, cy: Float, s: Float, angle: Double, look: GearLook, alpha: Float = 1f, hub: Boolean = true) {
    val path = GearPaths.outline(rim.teeth, piece.module)
    val rootR = GearPaths.rootRadius(piece.module, rim.teeth)
    val line = 1.4.dp.toPx() / s
    withTransform({
        translate(cx, cy)
        rotate(Math.toDegrees(angle).toFloat(), Offset.Zero)
        scale(s, s, Offset.Zero)
    }) {
        drawPath(path, look.body, alpha = alpha)
        drawPath(path, look.edge, alpha = alpha, style = Stroke(width = line))
        if (rim.teeth >= 12) {
            val win = rootR * 0.78f
            drawCircle(look.window, win, Offset.Zero, alpha = alpha)
            for (k in 0 until 3) {
                val a = Math.toRadians(90.0 + k * 120.0)
                drawLine(
                    look.body, Offset.Zero,
                    Offset((win * StrictMath.cos(a)).toFloat(), (win * StrictMath.sin(a)).toFloat()),
                    strokeWidth = rootR * 0.26f, cap = StrokeCap.Butt, alpha = alpha,
                )
            }
            drawCircle(look.edge, win, Offset.Zero, alpha = alpha * 0.9f, style = Stroke(width = line * 0.8f))
        }
        if (hub) {
            val h = maxOf(1.6f, rootR * 0.24f)
            drawCircle(look.body, h, Offset.Zero, alpha = alpha)
            drawCircle(look.edge, h, Offset.Zero, alpha = alpha, style = Stroke(width = line))
            drawCircle(look.edge, h * 0.42f, Offset.Zero, alpha = alpha)
        }
    }
}

/** Curved arrow around ([cx],[cy]) at [radius] pixels showing the turning direction. */
fun DrawScope.drawTurnArrow(cx: Float, cy: Float, radius: Float, clockwise: Boolean, color: Color, width: Float) {
    val sweep = if (clockwise) 250f else -250f
    val start = -125f
    val arc = Path()
    val steps = 24
    for (i in 0..steps) {
        val a = Math.toRadians((start + sweep * i / steps).toDouble())
        val x = cx + radius * StrictMath.cos(a).toFloat()
        val y = cy + radius * StrictMath.sin(a).toFloat()
        if (i == 0) arc.moveTo(x, y) else arc.lineTo(x, y)
    }
    drawPath(arc, color, style = Stroke(width = width, cap = StrokeCap.Round))
    val endA = Math.toRadians((start + sweep).toDouble())
    val tx = (-StrictMath.sin(endA) * (if (clockwise) 1 else -1)).toFloat()
    val ty = (StrictMath.cos(endA) * (if (clockwise) 1 else -1)).toFloat()
    val ex = cx + radius * StrictMath.cos(endA).toFloat()
    val ey = cy + radius * StrictMath.sin(endA).toFloat()
    val head = width * 2.6f
    val nx = -ty
    val ny = tx
    val tip = Path().apply {
        moveTo(ex + tx * head, ey + ty * head)
        lineTo(ex + nx * head * 0.6f, ey + ny * head * 0.6f)
        lineTo(ex - nx * head * 0.6f, ey - ny * head * 0.6f)
        close()
    }
    drawPath(tip, color)
}
