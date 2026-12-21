package com.akynex.logicmix.domain.mechanical.light

// Supplied reference (docs/img/mechanical_logic/light_path/ancient_sanctuary/AncientSanctuaryLayout.kt), only the package line is added.
// LogicMIX Light Path: integration helper for Light_Path_Ancient_Sanctuary.json.
// Pure Kotlin math; adapt to existing EnvironmentLayout; no Android or JSON dependency.
// Mesh IDs are local to ancient_sanctuary_v1. This is NOT a puzzle generator.
import kotlin.math.min

object AncientSanctuaryLayout {
    data class Vec3(val x: Double, val y: Double, val z: Double)
    data class Anchor(val id: Int, val position: Vec3)
    data class Instance(
        val meshId: String,
        val position: Vec3,
        val scale: Vec3,
        val yawDeg: Double
    )
    private fun hash(seed: Long, x: Int, y: Int, k: Int): Long =
        (seed * 1315423911L + x * 73856093L + y * 19349663L +
                k * 83492791L) and 0x7fffffffL

    fun terrain(width: Int, depth: Int): Instance {
        require(width >= 1 && depth >= 1)
        return Instance("ancient_sanctuary_base",
            Vec3((width - 1) / 2.0, (depth - 1) / 2.0, 0.0),
            Vec3(width.toDouble(), depth.toDouble(), 1.0), 0.0)
    }

    // Use real world cap height / visual seat from the existing Light Path domain.
    // The full body is scaled to this height. It is not a stack of repeated stones.
    // Caller must fit footprintScale to existing collider envelope (max module XY
    // radius is 0.425 cell before scaling), without moving opticalCenter.
    fun stack(
        seed: Long, x: Int, y: Int,
        visualCapTop: Double, visualSeatZ: Double,
        isEmpty: Boolean, footprintScale: Double = 1.0
    ): List<Instance> {
        require(visualCapTop > 0.0 && footprintScale > 0.0)
        require(visualSeatZ >= visualCapTop - 1e-7)
        val capHeight = min(.10, visualCapTop * .30)
        val body = visualCapTop - capHeight
        val variant = when {
            visualCapTop < .40 -> "sanctuary_plinth"
            visualCapTop < .94 -> "pyramid_2"
            visualCapTop < 1.46 ->
                if (hash(seed, x, y, 5) % 3L != 0L) "mask_tower" else "pyramid_3"
            else ->
                if (hash(seed, x, y, 5) % 3L != 0L) "pyramid_4" else "mask_tower"
        }
        val yaw = 90.0 * (hash(seed, x, y, 11) % 4L)
        val p = Vec3(x.toDouble(), y.toDouble(), 0.0)
        val out = ArrayList<Instance>(4)
        out += Instance(variant, p, Vec3(footprintScale, footprintScale, body), yaw)
        out += Instance("stone_cap", p.copy(z = body),
            Vec3(footprintScale, footprintScale, capHeight), 0.0)
        if (!isEmpty && visualSeatZ > visualCapTop + 1e-6) {
            out += Instance("contact_holder", p.copy(z = visualCapTop),
                Vec3(footprintScale, footprintScale, visualSeatZ - visualCapTop), 0.0)
        }
        if (isEmpty) {
            // Draw as a coplanar cap-top decal using the existing depth rule.
            out += Instance("free_socket_outline", p.copy(z = visualCapTop),
                Vec3(footprintScale, footprintScale, 1.0), 0.0)
        }
        return out
    }

    // At most eight fixed, low ornamental meshes on the apron, never on a cell.
    // The full instance footprint is constrained by board size. At runtime the
    // caller may omit any decor that exceeds the actual terrain or blocks readability.
    fun decorations(seed: Long, width: Int, depth: Int, anchors: List<Anchor>): List<Instance> {
        require(width >= 1 && depth >= 1)
        if (min(width, depth) < 4) return emptyList()
        val shrink = min(1.0, min(width, depth) / 6.0)
        return anchors.sortedBy { it.id }.filter { it.id % 5 == 1 || it.id % 5 == 3 }
            .take(8).map { a ->
                val k = a.id
                val mesh = when {
                    k % 5 == 1 -> "rim_stela"
                    k / 5 % 2 == 0 -> "rim_shrine"
                    else -> "rim_fern"
                }
                val base = if (mesh == "rim_shrine") {
                    1.08 + (hash(seed, k, 0, 9) % 12L) / 100.0
                } else {
                    .75 + (hash(seed, k, 0, 9) % 20L) / 100.0
                }
                val s = base * shrink
                val zFactor = when(mesh) {
                    "rim_shrine" -> .72
                    "rim_stela" -> .63
                    else -> 1.0
                }
                Instance(mesh, Vec3((width - 1) / 2.0 + a.position.x * width,
                    (depth - 1) / 2.0 + a.position.y * depth, a.position.z),
                    Vec3(s, s, s * zFactor), 90.0 * (hash(seed, k, 0, 8) % 4L))
            }
    }
}
