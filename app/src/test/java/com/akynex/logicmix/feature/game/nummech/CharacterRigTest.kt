package com.akynex.logicmix.feature.game.nummech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos

class CharacterRigTest {
    private val models = listOf(FamilyGeometry.SISTER, FamilyGeometry.BOY, FamilyGeometry.MOTHER, FamilyGeometry.FATHER, FamilyGeometry.GRANDPA)

    @Test fun everyModelCarriesTheOriginalSvgParts() {
        for (m in models) {
            for (id in listOf("leg_left", "leg_right", "backpack", "arm_left", "arm_right", "body", "head")) assertTrue(id, m.parts[id].orEmpty().isNotEmpty())
            for (shape in m.parts.values.flatten()) assertTrue(shape.d.startsWith("M") && (shape.fill != null || shape.stroke != null))
        }
    }

    @Test fun relativeHeightsComeFromTheSvgScale() {
        val h = models.map { FamilyRig.height(it) }
        assertEquals(0.8f, h[0] / h[1], 0.03f) // the head tops differ slightly between files, the scale is the SVG's own
        assertTrue(h[0] < h[1] && h[1] < h[4] && h[4] < h[2] && h[2] < h[3])
        assertEquals(listOf(0.8f, 1f, 1.12f, 1.19f, 1.08f), models.map { it.scale })
    }

    @Test fun lowestFootAlwaysTouchesTheGround() {
        for (k in 0..80) {
            val pose = FamilyRig.pose(k / 40f, 1f, k % 2 == 0)
            val l = FamilyRig.LEG * cos(pose.legL.angle) - pose.legL.lift
            val r = FamilyRig.LEG * cos(pose.legR.angle) - pose.legR.lift
            assertEquals(FamilyRig.LEG, maxOf(l, r) + pose.dy, 1e-3f)
        }
        assertEquals(0f, FamilyRig.pose(0.3f, 0f, false).dy, 1e-4f)
    }

    @Test fun legsAndArmsMoveInAntiPhase() {
        val a = FamilyRig.pose(0.1f, 1f, false)
        assertTrue(a.legL.angle * a.legR.angle < 0f)
        assertTrue(a.armL.angle * a.armR.angle < 0f)
        assertTrue(a.legL.angle * a.armL.angle < 0f) // an arm swings with the opposite leg: same-side limbs are in anti-phase
        assertTrue(FamilyRig.stride(models[3]) > FamilyRig.stride(models[0]))
    }

    @Test fun standingPoseIsStraightAndBlendIsSmooth() {
        val p = FamilyRig.pose(0.37f, 0f, false)
        assertEquals(0f, p.legL.angle, 1e-6f); assertEquals(0f, p.armR.angle, 1e-6f)
        assertEquals(0f, FamilyRig.blend(0f), 0f); assertEquals(1f, FamilyRig.blend(0.5f), 0f); assertEquals(0f, FamilyRig.blend(1f), 0f)
    }

    @Test fun stanceFootDoesNotSlide() {
        // while a foot is on the ground its offset changes linearly, exactly by the distance the body travels
        val dPhase = 0.01f
        for (k in 0 until 10) {
            val ph = 0.02f + k * 0.045f
            val back = FamilyRig.footX(ph) - FamilyRig.footX(ph + dPhase)
            assertEquals(FamilyRig.stride(FamilyGeometry.BOY) / FamilyRig.scale(FamilyGeometry.BOY) * dPhase, back, 1e-3f)
        }
    }

    @Test fun lanternFollowsTheCarryingHand() {
        for (m in models) {
            val pose = FamilyRig.pose(0.2f, 1f, true)
            val h = FamilyRig.handPoint(m, pose)
            assertTrue(h.x > 0f && h.y < 0f && abs(h.y) < FamilyRig.height(m))
            assertEquals(0f, pose.armR.angle, 0f)
        }
    }
}
