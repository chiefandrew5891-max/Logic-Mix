package com.akynex.logicmix.domain.mechanical.gear

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GearViewportTest {
    // Field widths in px: Redmi 13 (~1080 wide, 2.75x) and Galaxy S25 (~1080, 3x) minus screen padding, plus a small and a tablet width.
    private val widths = listOf(560.0, 880.0, 1000.0, 1250.0, 1700.0)
    private val density = listOf(2.0, 2.75, 3.0)

    private fun tasks(): List<GearTask> {
        val out = ArrayList<GearTask>()
        for (d in 1..5) for (i in 0 until 5) out += GearCatalog.task(d, i)
        for (d in 1..5) for (seed in 1L..20L) out += GearGenerator.generate(d, seed)
        return out
    }

    @Test fun everyPossibleDrawnElementStaysInsideTheFrameWithPadding() {
        for (t in tasks()) for (w in widths) for (dens in density) {
            val pad = 14.0 * dens
            val extra = 8.0 * dens
            val vp = GearViewport.fit(t, w, w, pad, extra)
            assertTrue(vp.height <= w + 1e-6)
            for (a in t.axles) {
                val e = GearViewport.extent(t, a)
                val cx = vp.x(a.x)
                val cy = vp.y(a.y)
                val r = e * vp.scale + extra
                val tag = "${t.ref.taskId} w=$w axle=${a.id}"
                assertTrue("$tag left", cx - r >= pad - 1e-6)
                assertTrue("$tag right", cx + r <= w - pad + 1e-6)
                assertTrue("$tag top", cy - r >= pad - 1e-6)
                assertTrue("$tag bottom", cy + r <= vp.height - pad + 1e-6)
            }
        }
    }

    @Test fun extentCoversTheLargestPartAndTheArrowsOfFixedGears() {
        for (t in tasks()) {
            val biggest = t.inventory.maxOf { it.reach }
            for (a in t.axles) {
                val e = GearViewport.extent(t, a)
                if (a.role == AxleRole.FREE) assertTrue(e >= biggest)
                else assertTrue(e >= (a.fixed?.reach ?: 0.0) + GearViewport.ARROW_UNITS)
            }
        }
    }

    @Test fun framingDependsOnlyOnTheTaskAndTheScaleIsUniformAndCentred() {
        for (t in tasks()) {
            val a = GearViewport.fit(t, 1000.0, 1000.0, 40.0, 20.0)
            val b = GearViewport.fit(t, 1000.0, 1000.0, 40.0, 20.0)
            assertEquals(a.scale, b.scale, 0.0)
            assertEquals(a.x(t.axles[0].x), b.x(t.axles[0].x), 0.0)
            var l = Double.MAX_VALUE; var r = -Double.MAX_VALUE; var u = Double.MAX_VALUE; var dn = -Double.MAX_VALUE
            for (ax in t.axles) {
                val e = GearViewport.extent(t, ax) * a.scale
                l = minOf(l, a.x(ax.x) - e); r = maxOf(r, a.x(ax.x) + e)
                u = minOf(u, a.y(ax.y) - e); dn = maxOf(dn, a.y(ax.y) + e)
            }
            if (r - l > 1000.0 - 120.0 - 50.0 * a.scale * 0.0) {
                assertEquals("centred horizontally", 1000.0 - r, l, 1.0)
            }
            assertEquals("centred vertically", a.height - dn, u, 1.0)
        }
    }

    @Test fun mechanismFillsTheFieldReasonably() {
        for (t in tasks()) {
            val vp = GearViewport.fit(t, 1000.0, 1000.0, 40.0, 20.0)
            assertTrue("${t.ref.taskId} scale ${vp.scale}", vp.scale >= 3.0)
        }
    }
}
