package com.akynex.logicmix.domain.mechanical.gear

import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef

/** Exact rational number; speeds and ratios are compared without floating point error. */
class Frac private constructor(val num: Long, val den: Long) : Comparable<Frac> {
    operator fun times(o: Frac) = of(num * o.num, den * o.den)
    operator fun div(o: Frac) = of(num * o.den, den * o.num)
    operator fun unaryMinus() = Frac(-num, den)
    fun abs() = Frac(kotlin.math.abs(num), den)
    val sign: Int get() = java.lang.Long.signum(num)
    fun toDouble() = num.toDouble() / den
    override fun compareTo(other: Frac) = (num * other.den).compareTo(other.num * den)
    override fun equals(other: Any?) = other is Frac && num == other.num && den == other.den
    override fun hashCode() = 31 * num.hashCode() + den.hashCode()
    override fun toString() = if (den == 1L) "$num" else "$num/$den"

    companion object {
        val ONE = Frac(1, 1)
        fun of(n: Long, d: Long = 1): Frac {
            require(d != 0L) { "zero denominator" }
            val g = gcd(kotlin.math.abs(n), kotlin.math.abs(d)).coerceAtLeast(1)
            val s = if (d < 0) -1 else 1
            return Frac(s * n / g, s * d / g)
        }

        private tailrec fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)
    }
}

/**
 * One toothed ring. Rims of one piece sit on different [plane]s and never mesh with each other.
 * [module] overrides the piece module for this ring only (a compound gear may carry rings of different tooth size).
 */
data class GearRim(val plane: Int, val teeth: Int, val module: Double? = null)

/** A gear part. [module] is the default tooth size m; the pitch radius of a rim is m * Z / 2. Only equal modules can mesh. */
class GearPiece(val id: String, val rims: List<GearRim>, val module: Double = GearMath.MODULE) {
    val isCompound: Boolean get() = rims.size > 1
    fun rim(plane: Int): GearRim? = rims.firstOrNull { it.plane == plane }
    fun moduleOf(rim: GearRim): Double = rim.module ?: module
    fun radius(rim: GearRim) = GearMath.pitchRadius(moduleOf(rim), rim.teeth)
    fun outerRadius(rim: GearRim) = GearMath.tipRadius(moduleOf(rim), rim.teeth)

    /** Largest outer radius over all rims, used for bounds and hit tests. */
    val reach: Double get() = rims.maxOf { outerRadius(it) }
    fun withId(newId: String) = GearPiece(newId, rims, module)
}

enum class AxleRole { MOTOR, TARGET, FIXED, FREE }

/** A mounting point. Positions are logical units on a square board of [GearTask.size]; never pixels. */
class Axle(val id: Int, val x: Double, val y: Double, val role: AxleRole, val fixed: GearPiece? = null)

/** Required behaviour of a target: [direction] +1 clockwise / -1 counter-clockwise (null = any), [ratio] = |target speed / motor speed| (null = any). */
data class TargetSpec(val axleId: Int, val direction: Int? = null, val ratio: Frac? = null)

class GearTask(
    val ref: MechanicalTaskRef,
    val size: Double,
    val axles: List<Axle>,
    val inventory: List<GearPiece>,
    val targets: List<TargetSpec>,
) {
    val motorAxle: Axle get() = axles.first { it.role == AxleRole.MOTOR }
    val freeAxles: List<Axle> get() = axles.filter { it.role == AxleRole.FREE }
    fun axle(id: Int): Axle = axles.first { it.id == id }
    fun piece(id: String): GearPiece? = inventory.firstOrNull { it.id == id }
}

/** Mathematical state: which inventory piece sits on which free axle, and whether the mechanism runs. */
/** [solved] is set only by an explicit, successful Check; a running mechanism alone never finishes the task. */
data class GearState(val placed: Map<Int, String> = emptyMap(), val running: Boolean = false, val solved: Boolean = false)

sealed class GearAction {
    data class Place(val pieceId: String, val axleId: Int) : GearAction()
    data class Remove(val axleId: Int) : GearAction()
    object Start : GearAction()
    object Stop : GearAction()

    /** The player's explicit answer: legal only while the arrangement really solves the task. */
    object Check : GearAction()
}

object GearMath {
    const val MODULE = 1.0
    const val EPS = 1e-6

    /** Standard pressure angle of external spur gears. */
    const val PRESSURE_ANGLE_DEG = 20.0

    /** Smallest tooth count the profile supports without a visible undercut of the tooth foot. */
    const val MIN_TEETH = 10

    /** r = m * Z / 2 */
    fun pitchRadius(module: Double, teeth: Int) = module * teeth / 2.0
    fun addendum(module: Double) = module
    fun dedendum(module: Double) = 1.25 * module

    /** rb = r * cos(alpha) */
    fun baseRadius(module: Double, teeth: Int) = pitchRadius(module, teeth) * StrictMath.cos(Math.toRadians(PRESSURE_ANGLE_DEG))
    fun tipRadius(module: Double, teeth: Int) = pitchRadius(module, teeth) + addendum(module)
    fun rootRadius(module: Double, teeth: Int) = pitchRadius(module, teeth) - dedendum(module)

    /** Circular pitch p = pi * m. */
    fun circularPitch(module: Double) = Math.PI * module
}
