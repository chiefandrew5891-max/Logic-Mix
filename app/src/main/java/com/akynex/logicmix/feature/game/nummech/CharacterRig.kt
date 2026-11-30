package com.akynex.logicmix.feature.game.nummech

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Pure gait maths of the approved family models (no Compose types, unit-tested).
 * All lengths are SVG units of the source files (viewBox 220x260, the boy is 100%); angles are screen-clockwise radians,
 * as in Canvas.rotate. Every limb is a rigid part turned about its own pivot, so thickness and shape never change.
 * The feet stand on y = 0 of the scene; GROUND_Y is where the soles are in the SVG.
 */

internal data class Pt(val x: Float, val y: Float)

/** One filled and/or stroked outline of an approved SVG (path data is the original SVG data). */
internal class SvgShape(val d: String, val fill: Long?, val stroke: Long?, val width: Float)

/** A family member: the SVG parts by id and the SVG's own scale around the feet (the relative height of the character). */
internal class FamilyModel(val scale: Float, val parts: Map<String, List<SvgShape>>)

internal class LimbPose(val angle: Float, val lift: Float = 0f)

/** [dy] moves the whole figure down so the lowest foot touches the ground exactly (the vertical bob of a step). */
internal class FamilyPose(val dy: Float, val legL: LimbPose, val legR: LimbPose, val armL: LimbPose, val armR: LimbPose, val carry: Boolean)

internal object FamilyRig {
    /** Scene units per SVG unit for the boy (100%); a model multiplies it by its own SVG scale. */
    const val UNIT = 0.2f
    const val CENTER_X = 110f
    const val GROUND_Y = 238f
    const val HIP_Y = 181f
    const val LEG = GROUND_Y - HIP_Y
    val LEG_PIVOT_L = Pt(91f, HIP_Y)
    val LEG_PIVOT_R = Pt(125f, HIP_Y)
    val ARM_PIVOT_L = Pt(82f, 130f)
    val ARM_PIVOT_R = Pt(134f, 130f)
    val HEAD_PIVOT = Pt(109f, 120f)
    /** The raised fist of arm_right: the lantern ring hangs from here. */
    val HAND_R = Pt(178f, 146f)

    private const val MAX_SWING = 0.48f   // thigh angle at the extreme of a step, rad
    private const val ARM_SWING = 0.38f
    private const val LIFT = 7f
    private val reach = LEG * sin(MAX_SWING)

    fun scale(model: FamilyModel) = UNIT * model.scale

    /** Scene units walked per full gait cycle (two steps): the stance foot slides back exactly as fast as the body moves forward. */
    fun stride(model: FamilyModel) = 4f * reach * scale(model)

    /** Foot offset from the hip (forward positive): linear during stance (no skating), eased during the swing. */
    fun footX(phase: Float): Float {
        val p = ((phase % 1f) + 1f) % 1f
        return if (p < 0.5f) reach * (1f - 4f * p) else { val u = (p - 0.5f) * 2f; reach * (-1f + 2f * u * u * (3f - 2f * u)) }
    }

    private fun footLift(phase: Float): Float {
        val p = ((phase % 1f) + 1f) % 1f
        return if (p < 0.5f) 0f else LIFT * sin(PI.toFloat() * (p - 0.5f) * 2f)
    }

    /** 0 when the walk starts or ends (a smooth switch between standing and walking), 1 in the middle. */
    fun blend(progress: Float, edge: Float = 0.12f): Float {
        val t = (min(progress, 1f - progress) / edge).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun leg(phase: Float, b: Float): LimbPose = LimbPose(-asin((footX(phase) * b / LEG).coerceIn(-1f, 1f)), footLift(phase) * b)

    fun pose(phase: Float, blend: Float, carry: Boolean): FamilyPose {
        val l = leg(phase, blend); val r = leg(phase + 0.5f, blend)
        val low = max(LEG * cos(l.angle) - l.lift, LEG * cos(r.angle) - r.lift)
        // the arm swings forward together with the opposite leg
        val armL = LimbPose(-ARM_SWING * blend * footX(phase + 0.5f) / reach)
        val armR = if (carry) LimbPose(0f) else LimbPose(-ARM_SWING * blend * footX(phase) / reach)
        return FamilyPose(LEG - low, l, r, armL, armR, carry)
    }

    /** Position of the carried lantern ring relative to the feet (scene units, facing +x). */
    fun handPoint(model: FamilyModel, pose: FamilyPose): Pt {
        val a = pose.armR.angle
        val dx = HAND_R.x - ARM_PIVOT_R.x; val dy = HAND_R.y - ARM_PIVOT_R.y
        val x = ARM_PIVOT_R.x + dx * cos(a) - dy * sin(a)
        val y = ARM_PIVOT_R.y + dx * sin(a) + dy * cos(a)
        val k = scale(model)
        return Pt((x - CENTER_X) * k, (y + pose.dy - GROUND_Y) * k)
    }

    /** Height of the tallest point of the model above the ground, scene units (hair top is y = 13 in the SVG). */
    fun height(model: FamilyModel) = (GROUND_Y - 13f) * scale(model)

    fun maxLimbAngle() = abs(asin(reach / LEG))
}
