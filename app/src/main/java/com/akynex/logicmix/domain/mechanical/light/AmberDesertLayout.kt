package com.akynex.logicmix.domain.mechanical.light

// Supplied reference (docs/img/mechanical_logic/light_path/amber_desert/AmberDesertLayout.kt), only the package line is added.
// LogicMIX Light Path: integration helper for Light_Path_Amber_Desert.json.
// Pure Kotlin/JVM math; no Android or JSON parser dependency.
// Adapt to existing model/renderer. Do not use these classes as puzzle state.
// Resolve all meshId values within the amber_desert_v1 namespace.
// Render socket outlines as cap-top decals, respecting other object occlusion.
import kotlin.math.ceil
import kotlin.math.min

object AmberDesertLayout {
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

    // Terrain XY in [-0.5,+0.5] is the complete playable area;
    // irregular rim extends beyond it; Z already uses world cell units.
    fun terrain(width: Int, depth: Int): Instance {
        require(width >= 1 && depth >= 1)
        return Instance("amber_desert_base",
            Vec3((width - 1) / 2.0, (depth - 1) / 2.0, 0.0),
            Vec3(width.toDouble(), depth.toDouble(), 1.0), 0.0)
    }

    // visualCapTop is supplied by the existing Light Path platform/collision data.
    // visualSeatZ = optical center Z + min(transformed local mesh Z)*model scale.
    // Both are absolute world Z. Do not modify the optical center or ray rules.
    // footprintScale lets the caller fit every mesh to the actual existing collider envelope.
    fun stack(
        seed: Long, x: Int, y: Int,
        visualCapTop: Double, visualSeatZ: Double,
        isEmpty: Boolean, footprintScale: Double = 1.0
    ): List<Instance> {
        require(visualCapTop > 0.0)
        require(visualSeatZ >= visualCapTop - 1e-7)
        require(footprintScale > 0.0)
        val out = ArrayList<Instance>()
        val capHeight = min(.105, visualCapTop * .34)
        val body = visualCapTop - capHeight
        val n = if (body > 1e-6) ceil(body / .34).toInt() else 0
        val weights = List(n) { k -> .84 + (hash(seed, x, y, k + 21) % 33L) / 100.0 }
        val sum = weights.sum()
        var z = 0.0
        val variants = listOf("stack_stone_a", "stack_stone_b", "stack_stone_c")
        for (k in 0 until n) {
            val dz = if (k == n - 1) body - z else body * weights[k] / sum
            out += Instance(
                variants[(hash(seed, x, y, k) % 3L).toInt()],
                Vec3(x.toDouble(), y.toDouble(), z),
                Vec3(footprintScale, footprintScale, dz),
                45.0 * (hash(seed, x, y, k + 11) % 8L)
            )
            z += dz
        }
        out += Instance("stone_cap", Vec3(x.toDouble(), y.toDouble(), body),
            Vec3(footprintScale, footprintScale, capHeight),
            90.0 * (hash(seed, x, y, 4) % 4L))
        if (visualSeatZ > visualCapTop + 1e-6 && !isEmpty) {
            out += Instance("contact_holder", Vec3(x.toDouble(), y.toDouble(), visualCapTop),
                Vec3(footprintScale, footprintScale, visualSeatZ - visualCapTop), 0.0)
        }
        if (isEmpty) {
            out += Instance("free_socket_outline", Vec3(x.toDouble(), y.toDouble(), visualCapTop),
                Vec3(footprintScale, footprintScale, 1.0), 0.0)
        }
        return out
    }

    // Sandstone apron only. These decorative items use no logical cell.
    // Reference density is capped; for small boards reduce the scale further as needed.
    fun decorations(seed: Long, width: Int, depth: Int, anchors: List<Anchor>): List<Instance> {
        require(width >= 1 && depth >= 1)
        val kinds = listOf("rim_sandstone", "scrub_a", "rim_sandstone", "scrub_b", "rim_sandstone")
        val smallBoardFactor = min(1.0, min(width, depth) / 4.0)
        return anchors.sortedBy { it.id }.filter { it.id % 2 == 0 }.take(12).map { a ->
            val p = a.position
            val k = a.id
            val scale = (.65 + (hash(seed, k, 0, 9) % 30L) / 100.0) * smallBoardFactor
            Instance(
                kinds[k % kinds.size],
                Vec3((width - 1) / 2.0 + p.x * width,
                    (depth - 1) / 2.0 + p.y * depth, p.z),
                Vec3(scale, scale, scale),
                (hash(seed, k, 0, 8) % 360L).toDouble()
            )
        }
    }
}
