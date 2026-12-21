package com.akynex.logicmix.domain.mechanical.light

import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// Port of the supplied reference GemProjection.kt (docs/img/mechanical_logic/light_path/gems): the formulas are unchanged.

data class V3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(b: V3) = V3(x + b.x, y + b.y, z + b.z)
    operator fun times(s: Double) = V3(x * s, y * s, z * s)
    fun dot(b: V3) = x * b.x + y * b.y + z * b.z
}

data class V2(val x: Double, val y: Double)
data class Facet(val vertices: List<Int>, val normal: V3)
data class Mesh(val vertices: List<V3>, val faces: List<Facet>) {
    /** Largest horizontal distance of a vertex from the girdle axis: a bound that holds for every yaw. */
    val radius: Double = vertices.maxOf { sqrt(it.x * it.x + it.y * it.y) }
    val minZ: Double = vertices.minOf { it.z }
    val maxZ: Double = vertices.maxOf { it.z }
}

data class Palette(val base: Int, val light: Int, val dark: Int)
data class ProjectedFace(val faceIndex: Int, val points: List<V2>, val argb: Int, val depth: Double)
data class ProjectedMesh(val faces: List<ProjectedFace>, val projectedVertices: List<V2>)

object GemProjection {
    const val DEFAULT_YAW = 20.0
    private val camera = V3(1 / sqrt(3.0), 1 / sqrt(3.0), 1 / sqrt(3.0))
    private val light = V3(-.85, -.35, .90).let { it * (1 / sqrt(it.dot(it))) }
    private val cos30 = sqrt(3.0) / 2.0

    fun rotateYaw(v: V3, deg: Double): V3 {
        val a = deg * PI / 180.0
        return V3(v.x * cos(a) - v.y * sin(a), v.x * sin(a) + v.y * cos(a), v.z)
    }

    fun project(v: V3, cx: Double, cy: Double, scale: Double) =
        V2(cx + scale * cos30 * (v.x - v.y), cy + scale * (.5 * (v.x + v.y) - v.z))

    /** With [glass] the facets get soft highlights and a light rim, so the cut reads as transparent; shapes and visibility stay the same. */
    fun build(mesh: Mesh, palette: Palette, yaw: Double = DEFAULT_YAW, cx: Double = 128.0, cy: Double = 128.0, scale: Double = 82.0, glass: Boolean = false): ProjectedMesh {
        val v = mesh.vertices.map { rotateYaw(it, yaw) }
        val points = v.map { project(it, cx, cy, scale) }
        val faces = mesh.faces.mapIndexedNotNull { i, f ->
            val n = rotateYaw(f.normal, yaw)
            if (n.dot(camera) <= 1e-7) null
            else ProjectedFace(i, f.vertices.map { points[it] }, shade(n, palette).let { c -> if (glass) glassify(c, n, palette) else c }, f.vertices.map { v[it].dot(camera) }.average())
        }.sortedBy { it.depth }
        return ProjectedMesh(faces, points)
    }

    private fun shade(n: V3, p: Palette): Int {
        val rim = max(0.0, 1.0 - abs(n.dot(camera)))
        val bounce = .12 * sin(2 * atan2(n.y, n.x) + .3)
        val q = if (n.z > .98) -.20 else (1.02 * n.dot(light) + .08 * rim + bounce - .08).coerceIn(-.88, .96)
        return blend(p.base, if (q >= 0) p.light else p.dark, abs(q))
    }

    private val half = (light + camera).let { it * (1 / sqrt(it.dot(it))) }

    /** Soft specular glint on facets that face the light, a pale rim on facets seen at a slant and a faint tint of the stone. */
    internal fun glassify(argb: Int, n: V3, p: Palette): Int {
        val spec = max(0.0, n.dot(half)).pow(18)
        val slant = (1.0 - abs(n.dot(camera))).pow(2)
        var c = blend(argb, p.light, 0.16 * slant + 0.10)
        c = blend(c, 0xFFFFFFFF.toInt(), (0.5 * spec).coerceAtMost(0.5))
        return c
    }

    private fun blend(a: Int, b: Int, t: Double): Int {
        fun channel(shift: Int): Int {
            val x = (a ushr shift) and 255
            val y = (b ushr shift) and 255
            return (x * (1 - t) + y * t).roundToInt().coerceIn(0, 255)
        }
        return (255 shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }
}

/** The supplied `gem_models.json`: eight meshes (by [GemCut]) and eight palettes in file order. */
class GemLibrary(val meshes: Map<GemCut, Mesh>, val palettes: List<Palette>) {
    fun mesh(cut: GemCut) = meshes.getValue(cut)
    fun palette(i: Int) = palettes[Math.floorMod(i, palettes.size)]

    companion object {
        /** Gem rotation step in degrees; the drawn yaw of a gem is DEFAULT_YAW + step * 90. */
        const val STEP_DEG = 90.0

        fun yawDegrees(step: Int) = GemProjection.DEFAULT_YAW + step * STEP_DEG

        fun parse(json: String): GemLibrary {
            val root = JSONObject(json)
            val pal = root.getJSONObject("palettes")
            val palettes = pal.keys().asSequence().toList().map { k ->
                val o = pal.getJSONObject(k)
                Palette(color(o.getString("base")), color(o.getString("light")), color(o.getString("dark")))
            }
            val models = root.getJSONArray("models")
            val meshes = HashMap<GemCut, Mesh>()
            for (i in 0 until models.length()) {
                val m = models.getJSONObject(i)
                val cut = GemCut.byId(m.getString("id")) ?: continue
                val vs = m.getJSONArray("vertices")
                val vertices = (0 until vs.length()).map { vs.getJSONArray(it).let { a -> V3(a.getDouble(0), a.getDouble(1), a.getDouble(2)) } }
                val fs = m.getJSONArray("faces")
                val faces = (0 until fs.length()).map {
                    val f = fs.getJSONObject(it)
                    val idx = f.getJSONArray("vertices")
                    val n = f.getJSONArray("normal")
                    Facet((0 until idx.length()).map { k -> idx.getInt(k) }, V3(n.getDouble(0), n.getDouble(1), n.getDouble(2)))
                }
                meshes[cut] = Mesh(vertices, faces)
            }
            return GemLibrary(meshes, palettes)
        }

        private fun color(hex: String) = (0xFF000000L or hex.removePrefix("#").toLong(16)).toInt()
    }
}
