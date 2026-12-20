package com.akynex.logicmix.domain.mechanical.light

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

// The supplied optical devices (docs/img/mechanical_logic/light_path/devices): Sunstar emitter and Aether Orb receiver.
// The geometry, materials and shading formula are used exactly as delivered in the JSON files; this file only parses
// and projects them. Purely visual: nothing here takes part in tracing or in the puzzle state.

/** A flat-shaded material; [active] is the lit look of the receiver. */
data class DeviceMaterial(val base: Int, val light: Int, val dark: Int, val emissive: Double, val active: DeviceMaterial?)

data class DeviceFace(val vertices: IntArray, val normal: V3, val material: String)
class DeviceMesh(val vertices: List<V3>, val faces: List<DeviceFace>)

data class BeamStyle(val outer: Int, val middle: Int, val core: Int, val widths: List<Double>, val opacities: List<Double>)
data class DeviceHalo(val radius: Double, val color: Int, val opacities: List<Double>, val multipliers: List<Double>, val alwaysOn: Boolean)

class DeviceModel(
    val id: String,
    val scale: Double,
    val anchor: V3,
    val materials: Map<String, DeviceMaterial>,
    val meshes: List<DeviceMesh>,
    val halo: DeviceHalo,
    val beam: BeamStyle,
    val lightToward: V3,
    val cameraToward: V3,
) {
    /** Distance from the optical centre to the beam anchor on the surface, in world units. */
    val anchorDistance: Double get() = anchor.x * scale

    companion object {
        fun parse(json: String): DeviceModel {
            val root = JSONObject(json)
            fun v3(a: JSONArray) = V3(a.getDouble(0), a.getDouble(1), a.getDouble(2))
            fun doubles(a: JSONArray) = (0 until a.length()).map { a.getDouble(it) }
            fun material(o: JSONObject): DeviceMaterial = DeviceMaterial(
                color(o.getString("base")), color(o.getString("light")), color(o.getString("dark")), o.getDouble("emissive"),
                o.optJSONObject("active")?.let { material(it) },
            )
            val mats = root.getJSONObject("materials")
            val materials = mats.keys().asSequence().associateWith { material(mats.getJSONObject(it)) }
            val ms = root.getJSONArray("meshes")
            val meshes = (0 until ms.length()).map {
                val m = ms.getJSONObject(it)
                val vs = m.getJSONArray("vertices")
                val fs = m.getJSONArray("faces")
                DeviceMesh(
                    (0 until vs.length()).map { i -> v3(vs.getJSONArray(i)) },
                    (0 until fs.length()).map { i ->
                        val f = fs.getJSONObject(i)
                        val idx = f.getJSONArray("vertices")
                        DeviceFace(IntArray(idx.length()) { k -> idx.getInt(k) }, v3(f.getJSONArray("normal")), f.getString("material"))
                    },
                )
            }
            val fx = root.getJSONObject("visualEffects")
            val bs = root.getJSONObject("beamStyle")
            val lighting = root.getJSONObject("lighting")
            return DeviceModel(
                root.getString("id"), root.getDouble("recommendedWorldScale"), v3(root.getJSONArray("beamVisualSurfaceAnchor")), materials, meshes,
                DeviceHalo(fx.getDouble("haloRadiusLocal"), color(fx.getString("haloColor")), doubles(fx.getJSONArray("haloOpacityLayers")), doubles(fx.getJSONArray("haloRadiusMultipliers")), fx.getBoolean("alwaysOn")),
                BeamStyle(color(bs.getString("outerGlowColor")), color(bs.getString("middleColor")), color(bs.getString("coreColor")), doubles(bs.getJSONArray("strokeWidthRelativeToCell")), doubles(bs.getJSONArray("strokeOpacity"))),
                unit(v3(lighting.getJSONArray("lightTowardSource"))), unit(v3(lighting.getJSONArray("cameraTowardEyeReference"))),
            )
        }

        private fun color(hex: String) = (0xFF000000L or hex.removePrefix("#").toLong(16)).toInt()
        fun unit(v: V3): V3 = sqrt(v.dot(v)).let { if (it < 1e-12) v else V3(v.x / it, v.y / it, v.z / it) }
    }
}

class OpticalDevices(val emitter: DeviceModel, val receiver: DeviceModel)

/** The projected faces of one device in screen units of scale 1 around its optical centre, back to front. */
class ProjectedDevice(val faces: List<ProjectedFace>)

object DeviceProjection {
    private val UP = V3(0.0, 0.0, 1.0)

    private fun cross(a: V3, b: V3) = V3(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x)

    /** The local frame (forward, right, up) of a device that faces [forward]. */
    fun frame(forward: V3): Triple<V3, V3, V3> {
        val f = DeviceModel.unit(forward)
        val ref = if (abs(f.z) > 0.98) V3(0.0, 1.0, 0.0) else UP
        val right = DeviceModel.unit(cross(ref, f))
        return Triple(f, right, cross(f, right))
    }

    /** The lowest world Z of [model] facing [forward], relative to its optical centre. */
    fun minZ(model: DeviceModel, forward: V3): Double {
        val (f, r, u) = frame(forward)
        return model.meshes.flatMap { it.vertices }.minOf { (it.x * f.z + it.y * r.z + it.z * u.z) * model.scale }
    }

    fun glowStep(glow: Double, steps: Int = 16) = (glow.coerceIn(0.0, 1.0) * steps).roundToInt()

    /**
     * Projects [model] facing [forward] (world vector), seen by a camera turned by [yaw] degrees; [glow] 0..1 blends
     * the receiver materials to their active look. Faces turned away from the viewer are dropped, the rest are sorted by depth.
     */
    fun build(model: DeviceModel, forward: V3, yaw: Double, glow: Double = 0.0): ProjectedDevice {
        val (f, r, u) = frame(forward)
        val cam = model.cameraToward
        val l = model.lightToward
        val h = DeviceModel.unit(V3(l.x + cam.x, l.y + cam.y, l.z + cam.z))
        fun toWorld(v: V3) = V3(v.x * f.x + v.y * r.x + v.z * u.x, v.x * f.y + v.y * r.y + v.z * u.y, v.x * f.z + v.y * r.z + v.z * u.z)
        val out = ArrayList<ProjectedFace>()
        for (mesh in model.meshes) {
            val world = mesh.vertices.map { GemProjection.rotateYaw(toWorld(it) * model.scale, yaw) }
            val points = world.map { GemProjection.project(it, 0.0, 0.0, 1.0) }
            for (face in mesh.faces) {
                val n = GemProjection.rotateYaw(toWorld(face.normal), yaw)
                val facing = n.dot(cam)
                if (facing <= 1e-7) continue
                val m = model.materials.getValue(face.material)
                var depth = 0.0
                for (i in face.vertices) depth += world[i].dot(cam)
                val q = (0.74 * n.dot(l) + 0.08 * (1 - abs(facing)) + 0.58 * max(0.0, n.dot(h)).pow(10) + 0.17 * mix(m.emissive, m.active?.emissive ?: m.emissive, glow) - 0.07).coerceIn(-0.9, 0.98)
                val base = mixColor(m.base, m.active?.base ?: m.base, glow)
                val light = mixColor(m.light, m.active?.light ?: m.light, glow)
                val dark = mixColor(m.dark, m.active?.dark ?: m.dark, glow)
                val argb = if (q >= 0) mixColor(base, light, q) else mixColor(base, dark, -q)
                out.add(ProjectedFace(out.size, face.vertices.map { points[it] }, argb, depth / face.vertices.size))
            }
        }
        return ProjectedDevice(out.sortedBy { it.depth })
    }

    private fun mix(a: Double, b: Double, t: Double) = a * (1 - t) + b * t

    internal fun mixColor(a: Int, b: Int, t: Double): Int {
        fun channel(shift: Int): Int {
            val x = (a ushr shift) and 255
            val y = (b ushr shift) and 255
            return (x * (1 - t) + y * t).roundToInt().coerceIn(0, 255)
        }
        return (255 shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }
}
