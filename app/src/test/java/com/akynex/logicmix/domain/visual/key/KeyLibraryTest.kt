package com.akynex.logicmix.domain.visual.key

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyLibraryTest {
    @Test fun everyMasterIsOneSimpleRing() {
        for (f in 0 until 20) {
            val p = assertNotNull("family ${f + 1}", KeyLibrary.profile(f)).let { KeyLibrary.profile(f)!! }
            assertTrue("K${f + 1}", p.hole.rings.size == 1 && KeyGeom.isSimple(p.hole.rings[0]))
        }
    }

    @Test fun report() {
        val sb = StringBuilder()
        for (f in 0 until 20) {
            val pr = KeyLibrary.profile(f)!!
            sb.append("K%02d chir=%.1f:".format(f + 1, pr.mirrorDev))
            for (i in 1 until 10) {
                val raw = KeyBuilder.raw(listOf(KeyPart(true, KeyShape.Poly(KeyLibrary.parse(KeyLibraryData.families[f][i]))))) ?: run { sb.append(" x"); null } ?: continue
                val r = pr.norm.apply(raw)
                sb.append(" %.1f/%.2f/%.0f".format(KeyGeom.near(pr.probe, KeyProbe(r.rings[0]), 30.0), KeyGeom.area(r.rings[0]) / KeyGeom.area(pr.hole.rings[0]), KeyGeom.maxRadius(r)))
            }
            sb.append('\n')
        }
        java.io.File("/tmp/library-report.txt").writeText(sb.toString())
    }

    @Test fun generationTimes() {
        val sb = StringBuilder()
        for (sp in KeyV3Catalog.specs) {
            val t0 = System.nanoTime()
            val t = KeyV3Catalog.task(sp)
            sb.append("${sp.id} L${sp.level} prof=${sp.profile} ${(System.nanoTime() - t0) / 1_000_000} ms ${if (t == null) "FAIL" else "ok attempt=${t.attempt}"}\n")
        }
        java.io.File("/tmp/gen-times.txt").writeText(sb.toString())
    }
}
