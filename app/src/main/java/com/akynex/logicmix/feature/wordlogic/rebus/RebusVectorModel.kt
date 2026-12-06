package com.akynex.logicmix.feature.wordlogic.rebus

import org.json.JSONArray
import org.json.JSONObject

/** Gradient of a vector picture (user-space units); [matrix] is the original gradientTransform as [a b c d e f]. */
class VGradient(
    val linear: Boolean,
    val x1: Float, val y1: Float, val x2: Float, val y2: Float,
    val cx: Float, val cy: Float, val r: Float,
    val matrix: FloatArray,
    val offsets: FloatArray,
    /** 0xRRGGBB per stop. */
    val rgb: IntArray,
    val stopAlpha: FloatArray,
)

/** One path of a picture with its transform ([a b c d e f]) and original paint. */
class VElement(
    val d: String,
    val matrix: FloatArray,
    val fillRgb: Int?,
    val fillGradient: Int?,
    val fillAlpha: Float,
    val evenOdd: Boolean,
    val strokeRgb: Int?,
    val strokeGradient: Int?,
    val strokeWidth: Float,
    val strokeAlpha: Float,
    val cap: String?,
    val join: String?,
    val miterLimit: Float?,
    val dash: FloatArray?,
)

class VectorModel(val viewX: Float, val viewY: Float, val viewW: Float, val viewH: Float, val gradients: List<VGradient>, val elements: List<VElement>)

/** Reads the JSON model written by tools/rebus_svg_to_model.py. Pure Kotlin so the shipped assets can be validated on the JVM. */
object RebusVectorParser {
    fun parse(json: String): VectorModel {
        val o = JSONObject(json)
        val vb = o.getJSONArray("vb")
        val gradients = o.getJSONArray("g").objects().map { g ->
            val stops = g.getJSONArray("s")
            VGradient(
                linear = g.getString("k") == "l",
                x1 = g.optDouble("x1").toFloat(), y1 = g.optDouble("y1").toFloat(), x2 = g.optDouble("x2").toFloat(), y2 = g.optDouble("y2").toFloat(),
                cx = g.optDouble("cx").toFloat(), cy = g.optDouble("cy").toFloat(), r = g.optDouble("r").toFloat(),
                matrix = g.getJSONArray("m").floats(),
                offsets = FloatArray(stops.length()) { stops.getJSONArray(it).getDouble(0).toFloat() },
                rgb = IntArray(stops.length()) { rgb(stops.getJSONArray(it).getString(1)) },
                stopAlpha = FloatArray(stops.length()) { stops.getJSONArray(it).getDouble(2).toFloat() },
            )
        }
        val elements = o.getJSONArray("e").objects().map { e ->
            val alpha = e.optDouble("o", 1.0).toFloat()
            VElement(
                d = e.getString("d"),
                matrix = e.getJSONArray("m").floats(),
                fillRgb = if (e.has("f")) rgb(e.getString("f")) else null,
                fillGradient = if (e.has("g")) e.getInt("g") else null,
                fillAlpha = alpha * e.optDouble("fo", 1.0).toFloat(),
                evenOdd = e.optInt("eo", 0) == 1,
                strokeRgb = if (e.has("s")) rgb(e.getString("s")) else null,
                strokeGradient = if (e.has("sg")) e.getInt("sg") else null,
                strokeWidth = e.optDouble("sw", 1.0).toFloat(),
                strokeAlpha = alpha * e.optDouble("so", 1.0).toFloat(),
                cap = e.optString("cap").ifEmpty { null },
                join = e.optString("join").ifEmpty { null },
                miterLimit = if (e.has("ml")) e.getDouble("ml").toFloat() else null,
                dash = if (e.has("da")) e.getJSONArray("da").floats() else null,
            )
        }
        return VectorModel(vb.getDouble(0).toFloat(), vb.getDouble(1).toFloat(), vb.getDouble(2).toFloat(), vb.getDouble(3).toFloat(), gradients, elements)
    }

    private fun rgb(hex: String) = hex.removePrefix("#").toInt(16)
    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    private fun JSONArray.floats() = FloatArray(length()) { getDouble(it).toFloat() }
}
