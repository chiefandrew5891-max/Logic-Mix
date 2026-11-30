package com.akynex.logicmix.feature.game.nummech

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/*
 * Pure skeleton maths of the vector characters (no Compose types, unit-tested).
 * Side view, character faces +x. Units are scene units; the feet stand on y = 0, up is negative y.
 * Joint angles are measured from the downward vertical, forward (+x) positive.
 */

internal data class Pt(val x: Float, val y: Float)

internal class LegPose(val hip: Pt, val knee: Pt, val ankle: Pt, val toe: Pt)
internal class ArmPose(val shoulder: Pt, val elbow: Pt, val hand: Pt)
internal class BodyPose(val hip: Pt, val neck: Pt, val head: Pt, val nearLeg: LegPose, val farLeg: LegPose, val nearArm: ArmPose, val farArm: ArmPose, val lean: Float)

/** Segment lengths of one character. */
internal class Proportions(val leg: Float, val torso: Float, val arm: Float, val headR: Float) {
    val thigh get() = leg * 0.5f
    val shin get() = leg * 0.5f
    val foot get() = leg * 0.26f
    val sole get() = leg * 0.07f
}

internal object CharacterRig {
    const val SWING = 0.55f // max thigh angle, rad
    private const val KNEE = 0.85f
    private const val ARM_SWING = 0.6f
    private const val TWO_PI = (2.0 * Math.PI).toFloat()

    /** Distance travelled per full gait cycle (two steps): the swing of both legs, so the stance foot moves back as fast as the body moves forward. */
    fun stride(p: Proportions) = 4f * p.leg * sin(SWING)

    private fun arm(shoulder: Pt, p: Proportions, angle: Float, flex: Float): ArmPose {
        val u = p.arm * 0.5f
        val elbow = Pt(shoulder.x + u * sin(angle), shoulder.y + u * cos(angle))
        val a2 = angle + flex
        return ArmPose(shoulder, elbow, Pt(elbow.x + u * sin(a2), elbow.y + u * cos(a2)))
    }

    /** Leg of the given gait phase (0..1) with the hip at the origin; ankle/toe heights are relative to the hip. */
    fun leg(p: Proportions, phase: Float, walking: Boolean): LegPose {
        val s = sin(TWO_PI * phase); val c = cos(TWO_PI * phase)
        val th = if (walking) SWING * s else 0.05f * s
        // the knee bends only while the leg swings forward, and the leg is straight at heel strike
        val flex = if (walking) 0.08f + KNEE * max(0f, c).pow(1.3f) else 0.04f
        val knee = Pt(p.thigh * sin(th), p.thigh * cos(th))
        val psi = th - flex
        val ankle = Pt(knee.x + p.shin * sin(psi), knee.y + p.shin * cos(psi))
        val f = (-psi * 0.6f).coerceIn(-0.25f, 0.6f)
        return LegPose(Pt(0f, 0f), knee, ankle, Pt(ankle.x + p.foot * cos(f), ankle.y + p.foot * sin(f)))
    }

    private fun bottom(p: Proportions, l: LegPose) = max(l.ankle.y, l.toe.y) + p.sole

    /** Full pose: the hip height is chosen so that the lower foot touches the ground exactly (y = 0), which gives a natural vertical bob. */
    fun pose(p: Proportions, phase: Float, walking: Boolean, carry: Boolean): BodyPose {
        val near = leg(p, phase, walking); val far = leg(p, phase + 0.5f, walking)
        val h = max(bottom(p, near), bottom(p, far))
        fun lift(l: LegPose) = LegPose(Pt(0f, -h), Pt(l.knee.x, l.knee.y - h), Pt(l.ankle.x, l.ankle.y - h), Pt(l.toe.x, l.toe.y - h))
        val lean = if (walking) 0.08f else 0f
        val hip = Pt(0f, -h)
        val neck = Pt(hip.x + p.torso * sin(lean), hip.y - p.torso * cos(lean))
        val head = Pt(neck.x + p.headR * 0.55f * sin(lean) + p.headR * 0.12f, neck.y - p.headR * 0.95f)
        val shoulder = Pt(hip.x + p.torso * 0.88f * sin(lean), hip.y - p.torso * 0.88f * cos(lean))
        val sw = if (walking) ARM_SWING * sin(TWO_PI * phase) else 0.04f
        val nearArm = if (carry) arm(shoulder, p, 0.55f, 0.9f) else arm(shoulder, p, -sw, 0.3f + 0.25f * max(0f, sin(TWO_PI * phase)))
        val farArm = arm(shoulder, p, sw, 0.3f + 0.25f * max(0f, -sin(TWO_PI * phase)))
        return BodyPose(hip, neck, head, lift(near), lift(far), nearArm, farArm, lean)
    }
}
