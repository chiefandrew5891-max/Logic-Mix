package com.akynex.logicmix.domain.mechanical.light

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// The Light Path environments (Emerald Island, Amber Desert, Ancient Sanctuary): one parametric renderer model. Geometry, materials, the
// lighting formula and the stack / decoration algorithms come from the supplied JSON and layout files of each skin. Purely visual:
// nothing here takes part in tracing, hit testing or the puzzle state.

/** A placed module: position, non-uniform scale and yaw, as the layout files of the skins describe it. */
data class EnvInstance(val meshId: String, val x: Double, val y: Double, val z: Double, val sx: Double, val sy: Double, val sz: Double, val yawDeg: Double)
class EnvAnchor(val id: Int, val x: Double, val y: Double, val z: Double)

/** The procedural placement rules of one environment; the renderer and the puzzle know nothing else about a skin. */
interface EnvironmentLayout {
    fun terrain(width: Int, depth: Int): EnvInstance
    fun stack(seed: Long, x: Int, y: Int, visualCapTop: Double, visualSeatZ: Double, isEmpty: Boolean, footprintScale: Double): List<EnvInstance>
    fun decorations(seed: Long, width: Int, depth: Int, anchors: List<EnvAnchor>): List<EnvInstance>
}

private object EmeraldLayoutAdapter : EnvironmentLayout {
    private fun EmeraldIslandLayout.Instance.neutral() = EnvInstance(meshId, position.x, position.y, position.z, scale.x, scale.y, scale.z, yawDeg)
    override fun terrain(width: Int, depth: Int) = EmeraldIslandLayout.terrain(width, depth).neutral()
    override fun stack(seed: Long, x: Int, y: Int, visualCapTop: Double, visualSeatZ: Double, isEmpty: Boolean, footprintScale: Double) =
        EmeraldIslandLayout.stack(seed, x, y, visualCapTop, visualSeatZ, isEmpty, footprintScale).map { it.neutral() }
    override fun decorations(seed: Long, width: Int, depth: Int, anchors: List<EnvAnchor>) =
        EmeraldIslandLayout.decorations(seed, width, depth, anchors.map { EmeraldIslandLayout.Anchor(it.id, EmeraldIslandLayout.Vec3(it.x, it.y, it.z)) }).map { it.neutral() }
}

private object AmberLayoutAdapter : EnvironmentLayout {
    private fun AmberDesertLayout.Instance.neutral() = EnvInstance(meshId, position.x, position.y, position.z, scale.x, scale.y, scale.z, yawDeg)
    override fun terrain(width: Int, depth: Int) = AmberDesertLayout.terrain(width, depth).neutral()
    override fun stack(seed: Long, x: Int, y: Int, visualCapTop: Double, visualSeatZ: Double, isEmpty: Boolean, footprintScale: Double) =
        AmberDesertLayout.stack(seed, x, y, visualCapTop, visualSeatZ, isEmpty, footprintScale).map { it.neutral() }
    override fun decorations(seed: Long, width: Int, depth: Int, anchors: List<EnvAnchor>) =
        AmberDesertLayout.decorations(seed, width, depth, anchors.map { AmberDesertLayout.Anchor(it.id, AmberDesertLayout.Vec3(it.x, it.y, it.z)) }).map { it.neutral() }
}

private object SanctuaryLayoutAdapter : EnvironmentLayout {
    private fun AncientSanctuaryLayout.Instance.neutral() = EnvInstance(meshId, position.x, position.y, position.z, scale.x, scale.y, scale.z, yawDeg)
    override fun terrain(width: Int, depth: Int) = AncientSanctuaryLayout.terrain(width, depth).neutral()
    override fun stack(seed: Long, x: Int, y: Int, visualCapTop: Double, visualSeatZ: Double, isEmpty: Boolean, footprintScale: Double) =
        AncientSanctuaryLayout.stack(seed, x, y, visualCapTop, visualSeatZ, isEmpty, footprintScale).map { it.neutral() }
    override fun decorations(seed: Long, width: Int, depth: Int, anchors: List<EnvAnchor>) =
        AncientSanctuaryLayout.decorations(seed, width, depth, anchors.map { AncientSanctuaryLayout.Anchor(it.id, AncientSanctuaryLayout.Vec3(it.x, it.y, it.z)) }).map { it.neutral() }
}

/** The available environments. A new skin needs only its JSON, a layout file and an entry here. */
enum class LightEnvironment(val asset: String, val layout: EnvironmentLayout) {
    EMERALD("emerald_island.json", EmeraldLayoutAdapter),
    AMBER("amber_desert.json", AmberLayoutAdapter),
    SANCTUARY("ancient_sanctuary.json", SanctuaryLayoutAdapter),
}

/**
 * Shuffle bag over the environments: each cycle uses all of them in a random order, and a cycle never starts with the
 * environment that ended the previous one, so the same map never comes twice in a row. Independent of the puzzle maths.
 */
class EnvironmentRotation(private val random: java.util.Random = java.util.Random(), private val all: List<LightEnvironment> = LightEnvironment.values().toList(), start: LightEnvironment? = null) {
    private val bag = ArrayDeque<LightEnvironment>()
    private var last: LightEnvironment? = start

    fun next(): LightEnvironment {
        if (bag.isEmpty()) {
            var order = all.shuffled(random)
            if (all.size > 1 && order.first() == last) order = order.drop(1) + order.first()
            bag.addAll(order)
        }
        return bag.removeFirst().also { last = it }
    }
}

class IslandMaterial(val base: Int, val light: Int, val dark: Int)
class IslandFace(val vertices: IntArray, val normal: V3, val material: IslandMaterial, val doubleSided: Boolean)
class IslandMesh(val vertices: List<V3>, val faces: List<IslandFace>)

class EnvironmentModel(val meshes: Map<String, IslandMesh>, val anchors: List<EnvAnchor>, val light: V3) {
    companion object {
        fun parse(json: String): EnvironmentModel {
            val root = JSONObject(json)
            fun v3(a: JSONArray) = V3(a.getDouble(0), a.getDouble(1), a.getDouble(2))
            fun argb(hex: String) = (0xFF000000L or hex.removePrefix("#").toLong(16)).toInt()
            val mats = root.getJSONObject("materials")
            val materials = mats.keys().asSequence().associateWith {
                val m = mats.getJSONObject(it)
                IslandMaterial(argb(m.getString("base")), argb(m.getString("light")), argb(m.getString("dark")))
            }
            fun mesh(o: JSONObject): IslandMesh {
                val vs = o.getJSONArray("vertices")
                val fs = o.getJSONArray("faces")
                return IslandMesh(
                    (0 until vs.length()).map { v3(vs.getJSONArray(it)) },
                    (0 until fs.length()).map {
                        val f = fs.getJSONObject(it)
                        val idx = f.getJSONArray("vertices")
                        IslandFace(IntArray(idx.length()) { k -> idx.getInt(k) }, v3(f.getJSONArray("normal")), materials.getValue(f.getString("material")), f.optBoolean("doubleSided", false))
                    },
                )
            }
            val meshes = HashMap<String, IslandMesh>()
            val terrain = root.getJSONObject("terrain")
            val base = terrain.getJSONObject("mesh")
            meshes[base.getString("id")] = mesh(base)
            val modules = root.getJSONObject("modules")
            modules.keys().forEach { meshes[it] = mesh(modules.getJSONObject(it)) }
            val an = terrain.getJSONArray("decorationAnchors")
            val anchors = (0 until an.length()).map {
                val a = an.getJSONObject(it)
                val p = a.getJSONArray("position")
                EnvAnchor(a.getInt("id"), p.getDouble(0), p.getDouble(1), p.getDouble(2))
            }
            val l = v3(root.getJSONObject("lighting").getJSONArray("referenceLightTowardSource"))
            return EnvironmentModel(meshes, anchors, DeviceModel.unit(l))
        }
    }
}

/** One placed module in world units: vertices and face normals are computed once (after the non-uniform scaling). */
class IslandPiece(val meshId: String, val vertices: Array<V3>, val faces: List<IslandFace>, val normals: Array<V3>)

class EnvironmentScene(val model: EnvironmentModel, val task: LightTask, val layout: EnvironmentLayout) {
    val terrain: IslandPiece
    val decorations: List<IslandPiece>

    /** Per pedestal: the stone blocks bottom to top, then the cap. */
    val stacks: List<List<IslandPiece>>

    init {
        val seed = task.ref.seed
        terrain = place(layout.terrain(task.width, task.depth))
        decorations = layout.decorations(seed, task.width, task.depth, model.anchors).map { place(it) }
        stacks = task.pedestals.map { p ->
            val top = LightLayout.capTop(p.h)
            layout.stack(seed, p.x, p.y, top, top, false, FOOTPRINT).map { place(it) }
        }
    }

    /** A narrow holder between the cap top and the bottom of the mounted object, if it sits above the cap. */
    fun holder(p: Int, seatZ: Double): List<IslandPiece> = extras(p, seatZ, false).filter { it.meshId == "contact_holder" }

    /** The outline of a free landing socket on the cap of pedestal [p]. */
    fun socket(p: Int): List<IslandPiece> = extras(p, 0.0, true).filter { it.meshId == "free_socket_outline" }

    private fun extras(p: Int, seatZ: Double, empty: Boolean): List<IslandPiece> {
        val ped = task.pedestals[p]
        val top = LightLayout.capTop(ped.h)
        return layout.stack(task.ref.seed, ped.x, ped.y, top, maxOf(seatZ, top), empty, FOOTPRINT).map { place(it) }
    }

    /** All static vertices, for fitting the picture. */
    val bounds: List<V3> by lazy { (listOf(terrain) + decorations + stacks.flatten()).flatMap { it.vertices.asList() } }

    private fun place(i: EnvInstance): IslandPiece {
        val mesh = model.meshes.getValue(i.meshId)
        val a = Math.toRadians(i.yawDeg)
        val c = cos(a)
        val s = sin(a)
        val vs = Array(mesh.vertices.size) {
            val v = mesh.vertices[it]
            val x = v.x * i.sx
            val y = v.y * i.sy
            // game cells span [x, x + 1], the supplied layout puts cell centres on integers
            V3(x * c - y * s + i.x + 0.5, x * s + y * c + i.y + 0.5, v.z * i.sz + i.z)
        }
        val ns = Array(mesh.faces.size) { k ->
            val f = mesh.faces[k]
            val nx = f.normal.x / i.sx
            val ny = f.normal.y / i.sy
            val e = V3(nx * c - ny * s, nx * s + ny * c, f.normal.z / i.sz)
            val n = newell(f.vertices.map { vs[it] })
            if (n == null) DeviceModel.unit(e) else if (n.dot(e) < 0) V3(-n.x, -n.y, -n.z) else n
        }
        return IslandPiece(i.meshId, vs, mesh.faces, ns)
    }

    private fun newell(p: List<V3>): V3? {
        var x = 0.0
        var y = 0.0
        var z = 0.0
        for (k in p.indices) {
            val a = p[k]
            val b = p[(k + 1) % p.size]
            x += (a.y - b.y) * (a.z + b.z)
            y += (a.z - b.z) * (a.x + b.x)
            z += (a.x - b.x) * (a.y + b.y)
        }
        val l = sqrt(x * x + y * y + z * z)
        return if (l < 1e-12) null else V3(x / l, y / l, z / l)
    }

    companion object {
        /** Footprint scale of the stones: keeps the cap inside the collision radius of a pedestal. */
        const val FOOTPRINT = 0.92
    }
}

object IslandProjection {
    private val CAM = DeviceModel.unit(V3(1.0, 1.0, 1.0))

    /**
     * The visible faces of [pieces] seen by a camera turned by [yaw] around the vertical axis through ([cx], [cy]), in
     * projection units of scale 1. Each piece is sorted back to front on its own; the pieces keep their order.
     */
    fun project(model: EnvironmentModel, pieces: List<IslandPiece>, yaw: Double, cx: Double, cy: Double): List<ProjectedFace> {
        val out = ArrayList<ProjectedFace>()
        val l = model.light
        for (piece in pieces) {
            val rv = piece.vertices.map {
                if (yaw == 0.0) it else GemProjection.rotateYaw(V3(it.x - cx, it.y - cy, it.z), yaw).let { r -> V3(r.x + cx, r.y + cy, r.z) }
            }
            val pts = rv.map { GemProjection.project(it, 0.0, 0.0, 1.0) }
            val local = ArrayList<ProjectedFace>()
            piece.faces.forEachIndexed { k, f ->
                var n = GemProjection.rotateYaw(piece.normals[k], yaw)
                var facing = n.dot(CAM)
                if (f.doubleSided && facing < 0) {
                    n = V3(-n.x, -n.y, -n.z)
                    facing = -facing
                }
                if (facing <= 1e-7) return@forEachIndexed
                val q = (0.76 * n.dot(l) + 0.10).coerceIn(-0.75, 0.8)
                val argb = if (q >= 0) DeviceProjection.mixColor(f.material.base, f.material.light, q) else DeviceProjection.mixColor(f.material.base, f.material.dark, -q)
                var d = 0.0
                for (i in f.vertices) d += rv[i].dot(CAM)
                local.add(ProjectedFace(k, f.vertices.map { pts[it] }, argb, d / f.vertices.size))
            }
            out.addAll(local.sortedBy { it.depth })
        }
        return out
    }
}
