package com.akynex.logicmix.domain.mechanical.light

import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef

object LightMechanism {
    /** Stable catalog id of Light Path (listed as "Mirror Beam" in the original catalog, number 7). */
    const val ID = "ml.mirror_beam"
}

/** A lattice point of the world: x, y on the floor grid, z the height level. All optics is exact integer arithmetic. */
data class Pt(val x: Int, val y: Int, val z: Int)

/**
 * Horizontal heading in quarter turns counter-clockwise seen from above: 0 = +X, 1 = +Y, 2 = -X, 3 = -Y.
 * A gem turned by [yaw] quarter turns faces heading [yaw]; the same numbers drive the drawn rotation of its mesh.
 */
object Heading {
    private val DX = intArrayOf(1, 0, -1, 0)
    private val DY = intArrayOf(0, 1, 0, -1)
    fun dx(h: Int) = DX[Math.floorMod(h, 4)]
    fun dy(h: Int) = DY[Math.floorMod(h, 4)]
}

/** The eight cuts of the supplied gem models; [id] is the model id in `gem_models.json`. */
enum class GemCut(val id: String) {
    ROUND("round"), EMERALD("emerald"), PRINCESS("princess"), OVAL("oval"),
    MARQUISE("marquise"), TRILLION("trillion"), ASSCHER("asscher"), HEXAGON("hexagon");

    companion object {
        fun byId(id: String) = values().firstOrNull { it.id == id }
    }
}

/** Number of colour palettes in `gem_palettes.json`; colour never affects optics. */
const val GEM_PALETTES = 8

/** A pedestal: the top is at height level [h]; its body is solid below that. A gem on it has its centre at (x, y, h). */
data class Pedestal(val x: Int, val y: Int, val h: Int)

/** A rock column: it blocks every lattice point of its column from the floor up to height level [h] inclusive. */
data class Rock(val x: Int, val y: Int, val h: Int)

/** A gem of the task. A fixed gem stays on [startSlot] with [startYaw] and can neither move nor turn. */
data class LightGem(val id: Int, val cut: GemCut, val palette: Int, val fixed: Boolean, val startSlot: Int, val startYaw: Int)

/** The emitter stands on pedestal [slot] and sends the beam along [heading] with vertical step [dz] (-1, 0 or 1). */
data class LightSource(val slot: Int, val heading: Int, val dz: Int)

/**
 * One Light Path assignment. [width] x [depth] is the floor grid, heights run 0 until [levels]. Pedestals are
 * "slots"; the source, the receiver and fixed gems occupy theirs. If [canMove] is false loose gems keep their start
 * pedestal and may only be turned.
 */
class LightTask(
    val ref: MechanicalTaskRef,
    val width: Int,
    val depth: Int,
    val levels: Int,
    val pedestals: List<Pedestal>,
    val rocks: List<Rock>,
    val source: LightSource,
    val receiverSlot: Int,
    val gems: List<LightGem>,
    val canMove: Boolean,
) {
    val sourcePoint: Pt get() = point(source.slot)
    val receiverPoint: Pt get() = point(receiverSlot)
    fun point(slot: Int) = pedestals[slot].let { Pt(it.x, it.y, it.h) }

    /** Gems the player may take and turn. */
    val loose: List<LightGem> = gems.filter { !it.fixed }
    private val reserved: Set<Int> = buildSet { add(source.slot); add(receiverSlot); gems.filter { it.fixed }.forEach { add(it.startSlot) } }

    /** Pedestals a loose gem may stand on. */
    val freeSlots: List<Int> = pedestals.indices.filter { it !in reserved }
    private val slotAt: Map<Pt, Int> = pedestals.indices.associateBy { point(it) }
    fun slotAtPoint(p: Pt): Int = slotAt[p] ?: -1
}

/**
 * [slot] and [yaw] per gem id (fixed gems keep their start values). [checked] is set when the player has pressed
 * Check and been right.
 */
data class LightState(val slots: List<Int>, val yaws: List<Int>, val solved: Boolean = false) {
    fun key() = slots.joinToString(",") + "/" + yaws.joinToString(",")
}

sealed class LightAction {
    data class Rotate(val gem: Int) : LightAction()
    data class Move(val gem: Int, val slot: Int) : LightAction()
    object Check : LightAction()
}

/** What a hint says: the pedestal a gem belongs on and the quarter turns to give it from where it stands now. */
sealed class LightHint {
    data class Place(val gem: Int, val slot: Int) : LightHint()
    data class Turn(val gem: Int, val slot: Int, val steps: Int) : LightHint()
}
