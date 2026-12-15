package com.akynex.logicmix.domain.visual.key

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyV3Test {
    private val tasks by lazy { KeyV3Catalog.specs.map { requireNotNull(KeyV3Catalog.task(it)) { "${it.id} was not generated" } } }

    @Test fun fiveTasksWithTheLevelLockCounts() {
        assertEquals(25, tasks.size)
        assertEquals(listOf(5, 6, 6, 8, 10), tasks.chunked(5).map { c -> c.map { it.options.size }.distinct().single() })
        assertEquals(listOf(1, 2, 3, 4, 5), tasks.chunked(5).map { c -> c.map { it.level }.distinct().single() })
        assertTrue(tasks.all { it.id.startsWith("k3-") && KeyV3Catalog.isV3(it) })
    }

    @Test fun everyTaskHasExactlyOneRightLockAndPassesTheValidator() {
        for (t in tasks) {
            assertEquals(t.id, emptyList<String>(), KeyValidator.problems(t))
            assertEquals(t.id, 1, t.options.count { it.reason == null })
            assertEquals(t.id, null, t.options[t.answer].reason)
        }
    }

    @Test fun theRightLockIsTheKeySectionAfterTheViewAndTheTurn() {
        for (t in tasks) {
            val sec = t.profile.hole
            val expect = KeyTransform.shown(sec, t.spec.view, t.spec.angle)
            val right = t.options[t.answer].shown
            assertTrue(t.id, KeyGeom.hd(KeyProbe(expect.rings[0]), KeyProbe(right.rings[0]), 0.0) <= KeyGeom.FIT_TOL)
        }
    }

    @Test fun backViewTasksAreMirroredAndTheKeyIsChiral() {
        for (t in tasks.filter { it.spec.view == KeyView.BACK }) assertTrue(t.id, t.profile.mirrorDev >= KeyValidator.minDev[t.level - 1])
        assertEquals(listOf(KeyView.FRONT, KeyView.FRONT, KeyView.BACK, KeyView.BACK, KeyView.BACK), tasks.chunked(5).map { c -> c.map { it.spec.view }.distinct().single() })
    }

    @Test fun generationIsDeterministic() {
        val a = KeyGenerator.generate(KeyV3Catalog.specs[2], profile = KeyBits.all[2])!!
        val b = KeyGenerator.generate(KeyV3Catalog.specs[2], profile = KeyBits.all[2])!!
        assertEquals(a.answer, b.answer)
        assertEquals(a.options.map { it.reason?.kind }, b.options.map { it.reason?.kind })
    }

    @Test fun theKeyIsOneSpatialObjectOnOneAxis() {
        for (h in KeyHandle.entries) for (t in tasks.take(1)) {
            val sc = KeyModel.scene(t.profile.hole.rings[0], h)
            assertTrue(sc.faces.size > 40 && sc.width > 0 && sc.height > 0)
            // the tip face is the section projected with the shared camera
            val tip = sc.faces.last()
            assertTrue(tip.cap)
            val expect = t.profile.hole.rings[0].map { sc.onTip(it) }
            assertEquals(expect.size, tip.poly.size)
            assertTrue(tip.poly.indices.all { hypot(tip.poly[it].x - expect[it].x, tip.poly[it].y - expect[it].y) < 1e-6 })
            // the axis goes up and to the right at about 30 degrees
            val ax = KeyModel.ISO.axis()
            val deg = Math.toDegrees(atan2(-ax.y, ax.x))
            assertTrue("axis angle $deg", deg in 27.0..35.0)
            // the bow lies on the same axis as the tip: its screen centre is the tip centre moved along the axis
            val bowCentre = KeyModel.ISO.screen(0.0, 0.0, 103.0); val tipCentre = KeyModel.ISO.screen(0.0, 0.0, 0.0)
            val cross = (bowCentre.x - tipCentre.x) * ax.y - (bowCentre.y - tipCentre.y) * ax.x
            assertTrue(abs(cross) < 1e-9)
        }
    }

    @Test fun bowOutlinesAreSimpleRings() {
        for (h in KeyHandle.entries) {
            val r = KeyModel.ring(h, 24.0)
            assertTrue(h.name, KeyGeom.isSimple(r))
            assertTrue(h.name, r.all { hypot(it.x, it.y) <= 24.0 + 1e-9 })
            val inner = KeyModel.ring(h, 12.0)
            assertTrue(h.name, inner.indices.all { hypot(inner[it].x, inner[it].y) < hypot(r[it].x, r[it].y) })
        }
    }

    @Test fun tenLocksCanBeChosenAndRestoredFromTheSavedState() {
        val t = tasks.last()
        val wrongIdx = t.options.indices.first { it != t.answer && it > 5 }
        val g = KeyGame.start(t).choose(wrongIdx)!!
        assertEquals(setOf(wrongIdx), g.wrong)
        val back = KeyGame.restore(t, g.encode())
        assertNotNull(back)
        assertEquals(g.wrong, back!!.wrong)
        assertTrue(KeyGame.start(t).choose(t.answer)!!.solved)
        assertEquals(null, KeyGame.start(t).choose(10))
    }

    @Test fun lockCardsKeepTheKeyAreaWithinTheValidatorFrame() {
        for (t in tasks) for (o in t.options) assertTrue(t.id, KeyGeom.maxRadius(o.shown) <= KeyGeom.MAX_R + 0.01)
    }

    private fun wrongOf(t: KeyTask, n: Int) = t.options.indices.filter { it != t.answer }[n]

    @Test fun rightOnFirstTryGivesFullReward() {
        for (t in tasks) { val g = KeyGame.start(t).choose(t.answer)!!; assertTrue(g.solved); assertEquals(1.0, g.rewardFactor, 0.0) }
    }

    @Test fun rightOnSecondTryGivesReducedReward() {
        for (t in tasks) {
            val g = KeyGame.start(t).choose(wrongOf(t, 0))!!
            assertEquals(1, g.attemptsLeft); assertTrue(!g.lost)
            assertEquals(null, g.choose(wrongOf(t, 0)))
            val s = g.choose(t.answer)!!
            assertTrue(s.solved); assertEquals(KeyGame.SECOND_TRY_REWARD, s.rewardFactor, 0.0)
        }
    }

    @Test fun twoWrongLoseAndThirdTryIsImpossible() {
        for (t in tasks) {
            val g = KeyGame.start(t).choose(wrongOf(t, 0))!!.choose(wrongOf(t, 1))!!
            assertTrue(g.lost); assertEquals(0, g.attemptsLeft); assertEquals(0.0, g.rewardFactor, 0.0)
            for (i in t.options.indices) assertEquals(null, g.choose(i))
            assertEquals(g.wrong, g.restart().wrong)
        }
    }

    @Test fun restartGivesNoFreeAttempts() {
        val t = tasks[0]
        val g = KeyGame.start(t).choose(wrongOf(t, 0))!!
        assertEquals(1, g.restart().attemptsLeft)
    }

    @Test fun lostStateSurvivesEncodeRestore() {
        val t = tasks[4]
        val g = KeyGame.start(t).choose(wrongOf(t, 0))!!.choose(wrongOf(t, 1))!!
        assertTrue(KeyGame.restore(t, g.encode())!!.lost)
    }

    @Test fun replacementIsAFreshTaskOfTheSameLevel() {
        for (t in tasks) {
            val n = requireNotNull(KeyV3Catalog.replacement(t.spec, 1))
            assertEquals(t.level, n.level); assertTrue(KeyV3Catalog.isV3(n))
            assertTrue(n.id != t.id && n.spec.profile != t.spec.profile && n.spec.seed != t.spec.seed)
            assertEquals(KeyGame.MAX_ATTEMPTS, KeyGame.start(n).attemptsLeft)
        }
    }

    @Test fun libraryFamiliesAreAllUsedAndNoTwoTasksShareGeometry() {
        assertEquals(20, tasks.count { it.profile.def.family == "library" })
        assertEquals(20, tasks.filter { it.profile.def.family == "library" }.map { it.profile.id }.distinct().size)
        for (i in tasks.indices) for (j in i + 1 until tasks.size)
            assertTrue("${tasks[i].id} ~ ${tasks[j].id}", KeyGeom.near(KeyProbe(tasks[i].profile.hole.rings[0]), KeyProbe(tasks[j].profile.hole.rings[0]), 3.0) >= 3.0 &&
                KeyGeom.near(KeyProbe(KeyGeom.mirror(tasks[i].profile.hole).rings[0]), KeyProbe(tasks[j].profile.hole.rings[0]), 3.0) >= 3.0)
    }

    @Test fun libraryDistractorsComeFromTheSameFamily() {
        for (t in tasks.filter { it.profile.def.family == "library" }) {
            val fam = t.profile.def.name
            assertTrue(t.id, t.options.filter { it.reason != null && it.reason.kind == "library" }.all { it.reason!!.detail.startsWith(fam) })
        }
    }
}
