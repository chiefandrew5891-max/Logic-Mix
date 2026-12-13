package com.akynex.logicmix.domain.visual.key

import com.akynex.logicmix.domain.hint.HintDenial
import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.visual.comp.CompGeom
import com.akynex.logicmix.domain.visual.comp.P
import com.akynex.logicmix.domain.visual.comp.Region
import com.akynex.logicmix.domain.visual.key.KeyShape.Circle
import com.akynex.logicmix.domain.visual.key.KeyShape.Rect
import com.akynex.logicmix.domain.visual.x.SearchBudget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class KeyTest {
    private val profiles get() = KeyProfiles.all
    private val tasks by lazy { KeyCatalog.specs.map { requireNotNull(KeyCatalog.task(it, SearchBudget(60_000, 120_000))) { "${it.id} was not generated" } } }
    private fun part(add: Boolean, s: KeyShape, x: Double = 0.0, y: Double = 0.0) = KeyPart(add, s, x, y)
    private fun region(vararg p: Double) = Region(listOf(List(p.size / 2) { P(p[2 * it], p[2 * it + 1]) }))

    @Test fun thirtyProfilesSixPerLevelEachOneSimpleRing() {
        assertEquals(30, profiles.size)
        assertEquals(30, profiles.map { it.id }.toSet().size)
        for (l in 1..5) assertEquals(6, profiles.indices.count { KeyProfiles.levelOf(it) == l })
        for (p in profiles) {
            assertEquals(p.id, 1, p.hole.rings.size)
            assertTrue(p.id, KeyGeom.isSimple(p.hole.rings[0]))
            assertEquals(p.id, KeyGeom.R0, KeyGeom.maxRadius(p.hole), 0.01)
            val c = KeyGeom.centroid(p.hole.rings[0])
            assertEquals(p.id, KeyGeom.C, c.x, 0.2); assertEquals(p.id, KeyGeom.C, c.y, 0.2)
        }
    }

    @Test fun noProfileIsATurnOrMirrorOfAnother() {
        val min = 4.0
        for (i in profiles.indices) for (j in i + 1 until profiles.size) {
            val a = profiles[i]; val b = profiles[j]
            val ratio = KeyGeom.area(a.hole.rings[0]) / KeyGeom.area(b.hole.rings[0])
            val bm = KeyProbe(KeyGeom.mirror(b.hole).rings[0])
            val d = KeyGeom.near(a.probe, b.probe, min); val dm = KeyGeom.near(a.probe, bm, min)
            assertTrue("${a.id} and ${b.id} are alike (dev $d, mirrored $dm, area ratio $ratio)", d >= min && dm >= min)
        }
    }

    @Test fun curvesAreSmoothAndMatchTheirParameters() {
        val c = Circle(30.0).ring()
        for (p in c) assertEquals(30.0, Math.hypot(p.x, p.y), 0.05)
        val chord = c.indices.maxOf { Math.hypot(c[it].x - c[(it + 1) % c.size].x, c[it].y - c[(it + 1) % c.size].y) }
        assertTrue("chord $chord", chord < 4.0)
        val bez = KeyShape.Bez("M 0 0 Q 20 0 20 20 L 0 20 Z").ring()
        assertTrue(bez.size > 8)
        val curve = (0..4000).map { val t = it / 4000.0; P(20 * t * (2 - t), 20 * t * t) }
        val onCurve = bez.filter { it.x > 0.1 && it.y > 0.1 && it.y < 19.9 }
        assertTrue(onCurve.size > 5)
        for (q in onCurve) assertTrue("off the true curve: $q", curve.minOf { Math.hypot(it.x - q.x, it.y - q.y) } < 0.05)
    }

    @Test fun anyTurnAngleOfAProfileStillMatches() {
        val p = profiles[24]
        for (deg in doubleArrayOf(0.0, 13.7, 37.0, 90.0, 118.0, 205.4, 301.0, 359.2)) {
            val r = KeyGeom.rotate(p.hole, deg)
            assertEquals(deg.toString(), 0.0, KeyGeom.dev(p.probe, KeyProbe(r.rings[0])).hd, 0.9)
        }
        assertEquals(0.0, KeyGeom.hd(p.probe, KeyProbe(KeyGeom.rotate(p.hole, 37.0).rings[0]), 37.0), 0.9)
        assertTrue(KeyGeom.hd(p.probe, KeyProbe(KeyGeom.rotate(p.hole, 37.0).rings[0]), 0.0) > 3.0)
    }

    @Test fun mirrorIsNotATurnForChiralProfilesButIsForSymmetricOnes() {
        for (i in 12 until 30) assertTrue("${profiles[i].id} dev=${profiles[i].mirrorDev}", profiles[i].mirrorDev >= KeyValidator.minDev[KeyProfiles.levelOf(i) - 1])
        val twice = KeyGeom.mirror(KeyGeom.mirror(profiles[16].hole))
        assertEquals(0.0, KeyGeom.hd(profiles[16].probe, KeyProbe(twice.rings[0]), 0.0), 0.01)
        val sym = KeyBuilder.raw(listOf(part(true, Circle(30.0)), part(true, Rect(10.0, 50.0))))!!
        val s = KeyBuilder.norm(sym).apply(sym)
        assertTrue(KeyGeom.mirrorDeviation(s) < 0.9)
        assertTrue(KeyGeom.rotationalOrder(s) >= 2)
        assertTrue(profiles.all { it.rotOrder == 1 })
    }

    @Test fun selfIntersectingContoursAreRejected() {
        val bow = region(0.0, 0.0, 40.0, 40.0, 40.0, 0.0, 0.0, 40.0)
        assertFalse(KeyGeom.isSimple(bow.rings[0]))
        assertTrue(KeyGeom.isSimple(region(0.0, 0.0, 40.0, 0.0, 40.0, 40.0, 0.0, 40.0).rings[0]))
        assertNull(KeyBuilder.raw(listOf(part(true, Circle(10.0)), part(true, Circle(10.0), 100.0, 0.0))))
    }

    @Test fun mutationsChangeOnlyOneControlledThing() {
        val rnd = Random(11)
        for (k in KeyMutations.kinds) {
            var made = 0
            for (i in 0 until 6) for (p in listOf(profiles[7], profiles[18], profiles[26])) {
                val c = KeyMutations.make(p, rnd, k) ?: continue
                made++
                assertEquals(k, c.reason.kind)
                assertEquals(1, c.region.rings.size)
                assertTrue(KeyGeom.isSimple(c.region.rings[0]))
                assertTrue(KeyGeom.maxRadius(c.region) <= KeyGeom.MAX_R)
                val ratio = KeyGeom.area(c.region.rings[0]) / KeyGeom.area(p.hole.rings[0])
                assertTrue(ratio in 0.8..1.25)
            }
            assertTrue("no mutant of kind $k", made > 0)
        }
        val seed = (1L..50L).first { KeyMutations.make(profiles[18], Random(it), "move_feature") != null }
        val a = KeyMutations.make(profiles[18], Random(seed), "move_feature")!!; val b = KeyMutations.make(profiles[18], Random(seed), "move_feature")!!
        assertEquals(a.reason.detail, b.reason.detail)
        assertEquals(0.0, KeyGeom.hd(KeyProbe(a.region.rings[0]), KeyProbe(b.region.rings[0]), 0.0), 1e-9)
    }

    @Test fun aSmallButRealToothIsNotLostInTheAreaTolerance() {
        val disc = KeyBuilder.raw(listOf(part(true, Circle(30.0))))!!
        val tooth = KeyBuilder.raw(listOf(part(true, Circle(30.0)), part(true, Rect(5.0, 5.0), 31.5, 0.3)))!!
        val n = KeyBuilder.norm(disc)
        val dv = KeyGeom.dev(n.apply(disc), n.apply(tooth))
        val areaShare = KeyGeom.area(n.apply(tooth).rings[0]) / KeyGeom.area(n.apply(disc).rings[0]) - 1
        assertTrue("area share $areaShare", areaShare < 0.03)
        assertTrue("local deviation ${dv.hd}", dv.hd > 2.0)
    }

    @Test fun toleranceEdges() {
        val p = profiles[3]
        fun grown(f: Double) = KeyProbe(p.hole.rings[0].map { P(KeyGeom.C + (it.x - KeyGeom.C) * f, KeyGeom.C + (it.y - KeyGeom.C) * f) })
        val shiftedIn = grown(1.01)
        assertTrue("in ${KeyGeom.hd(p.probe, shiftedIn, 0.0)}", KeyGeom.hd(p.probe, shiftedIn, 0.0) <= KeyGeom.FIT_TOL)
        val shiftedOut = grown(1.04)
        assertTrue("out ${KeyGeom.hd(p.probe, shiftedOut, 0.0)}", KeyGeom.hd(p.probe, shiftedOut, 0.0) > KeyGeom.FIT_TOL)
        assertEquals(0.0, KeyGeom.hd(p.probe, p.probe, 0.0), 1e-9)
        val back = KeyGeom.near(p.probe, KeyProbe(KeyGeom.rotate(p.hole, 20.0).rings[0]), 3.0)
        assertTrue("back $back", back < 1.0)
    }

    @Test fun viewMirrorsAndTurnIsFreeButOtherwiseUndoable() {
        val h = profiles[20].hole
        val front = KeyTransform.shown(h, KeyView.FRONT, 0.0)
        assertEquals(0.0, KeyGeom.hd(profiles[20].probe, KeyProbe(front.rings[0]), 0.0), 1e-9)
        val back = KeyTransform.shown(h, KeyView.BACK, 0.0)
        assertTrue(KeyGeom.hd(profiles[20].probe, KeyProbe(back.rings[0]), 0.0) > 3.0)
        assertTrue(KeyGeom.near(profiles[20].probe, KeyProbe(back.rings[0]), 3.0) >= 3.0)
        for (v in KeyView.values()) for (a in doubleArrayOf(0.0, 45.0, 118.0, 301.0)) {
            val u = KeyTransform.undo(KeyTransform.shown(h, v, a), v, a)
            assertEquals(0.0, KeyGeom.hd(profiles[20].probe, KeyProbe(u.rings[0]), 0.0), 0.01)
        }
    }

    @Test fun catalogPlanFollowsTheLevels() {
        assertEquals(30, KeyCatalog.specs.size)
        for (l in 1..5) assertEquals(6, KeyCatalog.specs.count { it.level == l })
        assertTrue(KeyCatalog.specs.filter { it.level == 1 }.all { it.view == KeyView.FRONT && it.angle == 0.0 })
        assertTrue(KeyCatalog.specs.filter { it.level == 2 }.all { it.view == KeyView.FRONT && it.angle in doubleArrayOf(90.0, 180.0, 270.0).toList() })
        assertTrue(KeyCatalog.specs.filter { it.level == 3 }.all { it.view == KeyView.BACK && it.angle == 0.0 })
        assertTrue(KeyCatalog.specs.filter { it.level == 4 }.all { it.view == KeyView.BACK && it.angle != 0.0 })
        assertTrue(KeyCatalog.specs.filter { it.level == 5 }.count { it.angle % 45.0 != 0.0 } >= 5)
        assertEquals(30, KeyCatalog.specs.map { it.id }.toSet().size)
        assertEquals(30, KeyCatalog.specs.map { it.profile }.toSet().size)
    }

    @Test fun everyCatalogTaskPassesTheValidator() {
        for (t in tasks) assertEquals(t.id + " " + KeyValidator.problems(t), emptyList<String>(), KeyValidator.problems(t))
    }

    @Test fun exactlyOneKeyFitsAtAnyFreeTurn() {
        for (t in tasks) {
            val fits = t.options.indices.filter { i ->
                val u = KeyProbe(KeyTransform.undo(t.options[i].shown, t.spec.view, t.spec.angle).rings[0])
                (0 until 720).any { KeyGeom.hd(t.profile.probe, u, it * 0.5, KeyGeom.FIT_TOL * 1.5) <= KeyGeom.FIT_TOL }
            }
            assertEquals(t.id, listOf(t.answer), fits)
        }
    }

    @Test fun mirroredPictureNeverMatchesAndLevel3PlusHasTheWrongViewTrap() {
        for (t in tasks) {
            val bad = KeyTransform.shown(KeyGeom.mirror(t.hole), t.spec.view, t.spec.angle)
            val other = KeyProbe(KeyTransform.undo(bad, t.spec.view, t.spec.angle).rings[0])
            if (t.level >= 3) {
                assertTrue(t.id, KeyGeom.near(t.profile.probe, other, 3.0) >= 3.0)
                assertEquals(t.id, 1, t.options.count { it.reason?.kind == "wrong_view" })
            }
        }
    }

    @Test fun noCueInSizeOrBrightnessData() {
        for (t in tasks) for (o in t.options) {
            val ratio = KeyGeom.area(o.shown.rings[0]) / KeyGeom.area(t.hole.rings[0])
            assertTrue("${t.id} $ratio", ratio in 0.75..1.33)
            assertTrue(KeyGeom.maxRadius(o.shown) <= KeyGeom.MAX_R + 0.01)
        }
    }

    @Test fun hardLevelsKeepTheWrongKeysClose() {
        for (t in tasks) {
            val near = t.difficulty.nearest
            assertTrue("${t.id} nearest $near", near >= KeyValidator.minDev[t.level - 1] * 0.95)
            assertTrue("${t.id} nearest $near too far for D${t.level}", near <= KeyValidator.targetDev[t.level - 1] * 2.2)
        }
        val d1 = tasks.filter { it.level == 1 }.map { it.difficulty.nearest }.average()
        val d5 = tasks.filter { it.level == 5 }.map { it.difficulty.nearest }.average()
        assertTrue(d1 > d5)
    }

    @Test fun generationIsDeterministic() {
        for (i in intArrayOf(1, 14, 25, 29)) {
            val s = KeyCatalog.specs[i]
            val a = KeyGenerator.generate(s)!!; val b = KeyGenerator.generate(s)!!
            assertEquals(a.answer, b.answer); assertEquals(a.attempt, b.attempt)
            for (k in 0..3) {
                assertEquals(a.options[k].reason?.detail, b.options[k].reason?.detail)
                assertEquals(0.0, KeyGeom.hd(KeyProbe(a.options[k].shown.rings[0]), KeyProbe(b.options[k].shown.rings[0]), 0.0), 1e-9)
            }
        }
    }

    @Test fun exhaustedBudgetYieldsNoTask() {
        assertNull(KeyGenerator.generate(KeyCatalog.specs[10], SearchBudget(3, 60_000)))
        val b = SearchBudget(10_000, 60_000); b.cancel()
        assertNull(KeyGenerator.generate(KeyCatalog.specs[10], b))
    }

    @Test fun gameChoosesHintsAndRestores() {
        val t = tasks[20]
        var g = KeyGame.start(t)
        assertNull(g.lastHint)
        val wrongIdx = (0..3).first { it != t.answer }
        g = g.choose(wrongIdx)!!
        assertNull(g.choose(wrongIdx))
        assertFalse(g.solved)
        val denied = g.hint { false }
        assertEquals(0, denied.hintsUsed); assertEquals(HintDenial.NOT_PERMITTED, denied.denial)
        g = g.hint(HintPermit.Local)
        assertEquals(KeyView.BACK, g.lastHint!!.view); assertNull(g.lastHint!!.marker)
        g = g.hint(); assertNotNull(g.lastHint!!.marker); assertNull(g.lastHint!!.ghost)
        g = g.hint(); assertNotNull(g.lastHint!!.ghost)
        assertEquals(HintDenial.LIMIT, g.hint().denial)
        assertEquals(3, g.hint().hintsUsed)
        val r = g.restart()
        assertTrue(r.wrong.isEmpty()); assertEquals(3, r.hintsUsed)
        val back = KeyGame.restore(t, g.encode())!!
        assertEquals(g.encode(), back.encode())
        g = g.choose(t.answer)!!
        assertTrue(g.solved)
        assertNull(g.choose(wrongIdx)); assertEquals(HintDenial.SOLVED, g.hint().denial)
        assertEquals("ky1|${t.id}|3|1|${wrongIdx}", g.encode())
        assertNull(KeyGame.restore(t, "ky1|${t.id}|9|0|"))
        assertNull(KeyGame.restore(t, "ky1|other|0|0|"))
        assertNull(KeyGame.restore(t, "ky1|${t.id}|0|0|${t.answer}"))
        assertNull(KeyGame.restore(t, null))
    }

    @Test fun hintsDoNotRevealTheAnswer() {
        for (t in tasks) {
            val ghost = KeyHints.ghost(t)
            assertTrue(t.id, ghost.rings.size == 1)
            if (t.spec.angle != 0.0) {
                val full = KeyTransform.shown(t.hole, t.spec.view, t.spec.angle)
                assertTrue(t.id, KeyGeom.hd(KeyProbe(ghost.rings[0]), KeyProbe(full.rings[0]), 0.0) > 1.0)
            }
            assertTrue(KeyDebug.report(t).contains("answer=${t.answer + 1}"))
        }
    }

    @Test fun clipperStyleBooleanStillWorksForComposition() {
        val a = region(0.0, 0.0, 40.0, 0.0, 40.0, 40.0, 0.0, 40.0)
        val b = region(20.0, 20.0, 60.0, 20.0, 60.0, 60.0, 20.0, 60.0)
        assertEquals(400.0, CompGeom.op(a, b, com.akynex.logicmix.domain.visual.comp.CompOp.INTERSECT).area, 5.0)
    }
}
