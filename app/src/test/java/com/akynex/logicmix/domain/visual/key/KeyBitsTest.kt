package com.akynex.logicmix.domain.visual.key

import com.akynex.logicmix.domain.visual.x.SearchBudget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyBitsTest {
    private val specs = listOf(
        KeySpec("kv-d1", 1, 0, KeyView.FRONT, 0.0, 11, 4, true),
        KeySpec("kv-d2", 2, 1, KeyView.FRONT, 90.0, 12, 4, true),
        KeySpec("kv-d3", 3, 2, KeyView.BACK, 0.0, 13, 6, true),
        KeySpec("kv-d4", 4, 3, KeyView.BACK, 180.0, 14, 6, true),
        KeySpec("kv-d5", 5, 4, KeyView.BACK, 37.0, 15, 8, true),
    )

    private fun gen(s: KeySpec) = KeyGenerator.generate(s, SearchBudget(60_000, 30_000), KeyBits.all[s.profile])!!

    @Test fun bitsAreSimpleRingsAndPairwiseDistinct() {
        for (b in KeyBits.all) assertTrue(b.id, b.hole.rings.size == 1 && KeyGeom.isSimple(b.hole.rings[0]))
        for (i in KeyBits.all.indices) for (j in i + 1 until KeyBits.all.size) {
            val a = KeyBits.all[i]; val b = KeyBits.all[j]
            assertTrue("${a.id}/${b.id}", KeyGeom.near(a.probe, b.probe, 6.0) >= 6.0 && KeyGeom.near(KeyProbe(KeyGeom.mirror(a.hole).rings[0]), b.probe, 6.0) >= 6.0)
        }
    }

    @Test fun prototypesHaveOneCorrectLockAndTheRequestedCount() {
        for (s in specs) {
            val t = gen(s)
            assertEquals(s.locks, t.options.size)
            assertEquals(emptyList<String>(), KeyValidator.problems(t))
            assertEquals(1, t.options.count { it.reason == null })
        }
    }

    @Test fun theRightLockIsTheViewedKeySectionUnderAFreeTurn() {
        for (s in specs) {
            val t = gen(s)
            val key = KeyTransform.shown(t.profile.hole, KeyView.FRONT, s.angle)
            for ((i, o) in t.options.withIndex()) {
                val hole = if (s.view == KeyView.BACK) KeyGeom.mirror(o.lock) else o.lock
                val seen = if (s.view == KeyView.BACK) KeyGeom.mirror(hole) else hole
                val d = KeyGeom.dev(key, seen).hd
                if (i == t.answer) assertTrue("${s.id} right lock dev=$d", d <= KeyGeom.FIT_TOL) else assertTrue("${s.id} lock $i dev=$d", d > KeyValidator.minDev[s.level - 1] * 0.95)
            }
        }
    }

    @Test fun generationIsDeterministic() {
        val a = gen(specs[4]); val b = gen(specs[4])
        assertEquals(a.answer, b.answer)
        assertEquals(a.options.map { it.reason?.detail }, b.options.map { it.reason?.detail })
    }

    @Test fun isoFrontFaceIsTheProjectedSectionAndOnlyFacingWallsAreKept() {
        val sec = KeyBits.all[2].hole.rings[0]
        val cam = KeyCamera()
        val iso = KeyIso.bit(sec, 85.0, cam)
        assertEquals(sec.size, iso.front.size)
        for ((k, p) in sec.withIndex()) {
            val q = cam.screen(p.x - KeyGeom.C, p.y - KeyGeom.C, 0.0)
            assertEquals(q.x, iso.front[k].x, 1e-9); assertEquals(q.y, iso.front[k].y, 1e-9)
        }
        assertTrue(iso.walls.isNotEmpty() && iso.walls.size < sec.size)
        for (w in iso.walls) {
            val a = sec[w.edge]; val b = sec[(w.edge + 1) % sec.size]
            val back = cam.screen(a.x - KeyGeom.C, a.y - KeyGeom.C, 85.0)
            assertEquals(back.x, w.quad[3].x, 1e-9)
            assertEquals(back.y, w.quad[3].y, 1e-9)
            assertTrue(b.x.isFinite())
        }
    }
}
