package com.akynex.logicmix.feature.game.nummech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class CharacterRigTest {
    private val props = listOf(
        Proportions(15f, 16f, 15f, 7.5f), Proportions(11f, 12f, 11f, 7f), Proportions(20f, 20f, 19f, 7f),
        Proportions(23f, 24f, 22f, 8f), Proportions(21f, 21f, 20f, 7.5f),
    )

    @Test fun lowestFootAlwaysTouchesTheGround() {
        for (p in props) for (k in 0..40) {
            val pose = CharacterRig.pose(p, k / 40f, true, false)
            val low = listOf(pose.nearLeg, pose.farLeg).maxOf { maxOf(it.ankle.y, it.toe.y) } + p.sole
            assertEquals(0f, low, 1e-3f)
        }
    }

    @Test fun limbSegmentsKeepTheirLength() {
        for (p in props) for (k in 0..20) {
            val pose = CharacterRig.pose(p, k / 20f, true, k % 2 == 0)
            for (l in listOf(pose.nearLeg, pose.farLeg)) {
                assertEquals(p.thigh, hypot(l.knee.x - l.hip.x, l.knee.y - l.hip.y), 1e-3f)
                assertEquals(p.shin, hypot(l.ankle.x - l.knee.x, l.ankle.y - l.knee.y), 1e-3f)
            }
            for (a in listOf(pose.nearArm, pose.farArm)) assertEquals(p.arm * 0.5f, hypot(a.elbow.x - a.shoulder.x, a.elbow.y - a.shoulder.y), 1e-3f)
        }
    }

    @Test fun legsMoveInAntiPhase() {
        val p = props[3]
        val a = CharacterRig.pose(p, 0.25f, true, false)
        assertTrue(a.nearLeg.ankle.x > a.farLeg.ankle.x)
        val b = CharacterRig.pose(p, 0.75f, true, false)
        assertTrue(b.nearLeg.ankle.x < b.farLeg.ankle.x)
        assertTrue(CharacterRig.stride(p) > 0f)
    }

    @Test fun walkingBobsTheBodyButIdleBarelyMoves() {
        val p = props[2]
        val hips = (0..20).map { CharacterRig.pose(p, it / 20f, true, false).hip.y }
        assertTrue(hips.max() - hips.min() > 0.3f)
        val idle = (0..5).map { CharacterRig.pose(p, it / 5f, false, false).hip.y }
        assertTrue(idle.max() - idle.min() < 1f)
    }
}
