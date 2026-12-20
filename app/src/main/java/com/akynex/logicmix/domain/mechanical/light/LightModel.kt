package com.akynex.logicmix.domain.mechanical.light

import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef

object LightMechanism {
    /** Stable catalog id of Light Path (listed as "Mirror Beam" in the original catalog, number 7). */
    const val ID = "ml.mirror_beam"
}

/**
 * A primitive integer direction in logical units: [x], [y] along the floor and [h] height levels. The world vector is
 * (x, y, 0.5 * h), so a gem port such as (0, 2, 1) rises one level (half a unit) over two cells.
 */
data class Dir3(val x: Int, val y: Int, val h: Int) {
    operator fun unaryMinus() = Dir3(-x, -y, -h)

    /** Turned [k] quarter turns counter-clockwise about the vertical axis; the height part is unchanged. */
    fun turned(k: Int): Dir3 = when (Math.floorMod(k, 4)) {
        0 -> this
        1 -> Dir3(-y, x, h)
        2 -> Dir3(-x, -y, h)
        else -> Dir3(y, -x, h)
    }

    val horizontalLength: Int get() = Math.abs(x) + Math.abs(y)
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

/** A pedestal: its top carries the optical centre of height level [h] (world z = [LightWorld.z]). It is solid below. */
data class Pedestal(val x: Int, val y: Int, val h: Int)

/** A rock column: it blocks any beam below the top of height level [h] inside its cell. */
data class Rock(val x: Int, val y: Int, val h: Int)

/**
 * A gem of the task. A fixed gem stays on [startSlot] with [startYaw] and can neither move nor turn. [inPort] and
 * [outPort] are the outward directions of its optical entrance and exit in the gem's own frame at yaw 0; a gem turned by
 * yaw quarter turns has them turned the same way. The cut and the colour never change the optics.
 */
data class LightGem(
    val id: Int, val cut: GemCut, val palette: Int, val fixed: Boolean, val startSlot: Int, val startYaw: Int,
    val inPort: Dir3, val outPort: Dir3,
) {
    fun entrance(yaw: Int) = inPort.turned(yaw)
    fun exit(yaw: Int) = outPort.turned(yaw)
}

/** The emitter stands on pedestal [slot] and sends the beam along [dir]. */
data class LightSource(val slot: Int, val dir: Dir3)

/** The receiver on pedestal [slot] has its round aperture facing [port] (outward); light must arrive along -[port]. */
data class LightReceiver(val slot: Int, val port: Dir3)

/**
 * One Light Path assignment. [width] x [depth] is the floor grid (one pedestal per cell at most), heights run 0 until [levels]. Pedestals are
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
    val receiver: LightReceiver,
    val gems: List<LightGem>,
    val canMove: Boolean,
) {
    val receiverSlot: Int get() = receiver.slot

    /** Gems the player may take and turn. */
    val loose: List<LightGem> = gems.filter { !it.fixed }
    private val reserved: Set<Int> = buildSet { add(source.slot); add(receiverSlot); gems.filter { it.fixed }.forEach { add(it.startSlot) } }

    /** Pedestals a loose gem may stand on. */
    val freeSlots: List<Int> = pedestals.indices.filter { it !in reserved }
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
