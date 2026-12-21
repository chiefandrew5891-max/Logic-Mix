package com.akynex.logicmix.domain.mechanical.hydraulic

import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef

object HydraulicMechanism {
    /** The id of the former "Water Control" entry: it is the hydraulic mechanic, so the stable id is kept (Pipe Connection was folded into it). */
    const val ID = "ml.water_control"
}

/** Exact fraction with a positive denominator in lowest terms: all hydraulic maths is rational, so nothing is ever rounded. */
class Rat private constructor(val n: Long, val d: Long) : Comparable<Rat> {
    operator fun plus(o: Rat) = of(n * o.d + o.n * d, d * o.d)
    operator fun minus(o: Rat) = of(n * o.d - o.n * d, d * o.d)
    operator fun times(o: Rat) = of(n * o.n, d * o.d)
    operator fun div(o: Rat): Rat {
        require(o.n != 0L)
        return of(n * o.d, d * o.n)
    }
    operator fun times(k: Int) = of(n * k, d)
    override fun compareTo(other: Rat): Int = (n * other.d).compareTo(other.n * d)
    override fun equals(other: Any?) = other is Rat && n == other.n && d == other.d
    override fun hashCode() = 31 * n.hashCode() + d.hashCode()
    fun toDouble(): Double = n.toDouble() / d
    val isZero: Boolean get() = n == 0L
    val isInteger: Boolean get() = d == 1L

    /** Smallest whole number not below this value. */
    fun ceil(): Long = Math.floorDiv(n + d - 1, d)
    override fun toString() = if (d == 1L) "$n" else "$n/$d"

    /** Short decimal text for the screen: whole numbers stay whole, other values show a fraction. */
    fun label(): String = toString()

    companion object {
        val ZERO = Rat(0, 1)
        val ONE = Rat(1, 1)
        fun of(n: Long, d: Long = 1): Rat {
            require(d != 0L)
            if (n == 0L) return ZERO
            val g = gcd(Math.abs(n), Math.abs(d))
            val s = if (d < 0) -1 else 1
            return Rat(s * n / g, s * d / g)
        }
        fun of(n: Int, d: Int = 1) = of(n.toLong(), d.toLong())
        private tailrec fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)
        fun parse(s: String): Rat? {
            val p = s.split("/")
            return when (p.size) {
                1 -> p[0].toLongOrNull()?.let { of(it) }
                2 -> { val a = p[0].toLongOrNull(); val b = p[1].toLongOrNull(); if (a == null || b == null || b == 0L) null else of(a, b) }
                else -> null
            }
        }
    }
}

/** The five kinds of task, one per difficulty. */
enum class HydKind(val difficulty: Int) {
    /** D1: which vessel fills first with every doser as given. */
    FILL_FORECAST(1),

    /** D2: in what order the vessels fill when the valves are switched between phases. */
    EVENT_ORDER(2),

    /** D3: which working piston area lifts the load the required height. */
    PISTON_AREA(3),

    /** D4: valves and pressure modes of linked cylinders: lift the required ones, keep the others still. */
    DRIVE_PLAN(4),

    /** D5: all drives with a limited fluid supply and a work budget. */
    ENERGY_BUDGET(5),
    ;

    /** Tasks answered by picking one of the offered options; the others are built by switching the drives. */
    val isChoice: Boolean get() = this == FILL_FORECAST || this == EVENT_ORDER || this == PISTON_AREA
}

/** A vessel fed through its own doser: [rate] cm³ of every pump stroke goes to it while its valve is open. */
class Vessel(val id: Int, val capacity: Rat, val initial: Rat, val rate: Rat)

/** [strokes] pump strokes during which exactly the vessels in [open] have an open valve. */
class FillPhase(val strokes: Int, val open: Set<Int>)

/**
 * A working cylinder with its load [load] (N), the stroke [stroke] (cm) the load must be lifted, and [area] (cm²). A drive
 * that [required] must be lifted; any other must stay still. [maxForce] is the safety limit of the pressure switch: more force trips it.
 * In a PISTON_AREA task the single drive has no area yet: the player picks it from the options.
 */
class Drive(val id: Int, val area: Rat, val load: Rat, val stroke: Rat, val required: Boolean = true, val maxForce: Rat? = null)

/**
 * One assignment. Which fields are used depends on [kind]: FILL_FORECAST and EVENT_ORDER use [pump], [vessels], [phases]
 * (and [orders] for EVENT_ORDER); PISTON_AREA uses one drive, one pressure, [supply] and [areas]; DRIVE_PLAN and ENERGY_BUDGET use
 * [drives], [pressures] (the pressure modes the pump can be set to), [supply] and, for the last, [budget] of work in N·cm.
 */
class HydTask(
    val ref: MechanicalTaskRef,
    val kind: HydKind,
    val pump: Rat = Rat.ZERO,
    val vessels: List<Vessel> = emptyList(),
    val phases: List<FillPhase> = emptyList(),
    val orders: List<List<Int>> = emptyList(),
    val areas: List<Rat> = emptyList(),
    val drives: List<Drive> = emptyList(),
    val pressures: List<Rat> = emptyList(),
    val supply: Rat = Rat.ZERO,
    val budget: Rat? = null,
) {
    /** Number of answer options of a choice task. */
    val optionCount: Int
        get() = when (kind) {
            HydKind.FILL_FORECAST -> vessels.size + 1
            HydKind.EVENT_ORDER -> orders.size
            HydKind.PISTON_AREA -> areas.size
            else -> 0
        }
}

/**
 * The player's construction. [choice] is the picked option of a choice task (-1 none), [struck] the options a hint has crossed out,
 * [modes] the setting of every drive: 0 closed valve, k an open valve with the k-th pressure of the task.
 * Nothing here says whether it is right until the answer is checked.
 */
data class HydState(
    val choice: Int = -1,
    val modes: List<Int> = emptyList(),
    val struck: Set<Int> = emptySet(),
    val solved: Boolean = false,
)

sealed class HydAction {
    data class Choose(val option: Int) : HydAction()
    data class SetDrive(val drive: Int, val mode: Int) : HydAction()

    /** Only a hint crosses an option out. */
    data class Strike(val option: Int) : HydAction()
    object Check : HydAction()
}
