package com.akynex.logicmix.feature.visual

import com.akynex.logicmix.domain.visual.geo.Figure
import com.akynex.logicmix.domain.visual.place.CubeNets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

class VisualGeometryTest {
    private fun fig(vararg rows: String): Figure {
        val w = rows.first().length
        return Figure(w, rows.size, rows.flatMap { r -> r.map { if (it == '.') 0 else it - '0' } })
    }

    private fun edgeCount(f: Figure, seams: Boolean = false) = boundaryEdges(f, seams).size

    @Test fun singleCellHasFourEdges() = assertEquals(4, edgeCount(fig("1")))

    @Test fun barsHavePerimeterEdges() {
        assertEquals(10, edgeCount(fig("1111")))
        assertEquals(10, edgeCount(fig("1", "1", "1", "1")))
    }

    @Test fun lShapeAndConcaveContour() {
        assertEquals(8, edgeCount(fig("1.", "11")))
        assertEquals(12, edgeCount(fig("111", "1.1")))
        assertEquals(12, edgeCount(fig("1.1", "111")))
    }

    @Test fun holeAddsInnerRing() = assertEquals(16, edgeCount(fig("111", "1.1", "111")))

    @Test fun noInteriorEdgesAndNoDuplicates() {
        val f = fig("1111", "1111", "1.11")
        val edges = boundaryEdges(f)
        assertEquals(edges.size, edges.toSet().size)
        for (e in edges) {
            // a unit edge between two filled cells is interior and must not be reported
            val horizontal = e.y1 == e.y2
            val a = if (horizontal) f.cellOrZero(e.x1, e.y1 - 1) else f.cellOrZero(e.x1 - 1, e.y1)
            val b = if (horizontal) f.cellOrZero(e.x1, e.y1) else f.cellOrZero(e.x1, e.y1)
            assertTrue("edge $e is interior", a == 0 || b == 0)
        }
    }

    @Test fun seamsSeparateDifferentValuesOnly() {
        val f = fig("12", "11")
        assertEquals(8, edgeCount(f))
        assertEquals(8 + 2 + 2, edgeCount(f, seams = true) )
    }

    @Test fun invariantUnderRotationAndReflection() {
        val f = fig("1.1", "111", "11.")
        val n = edgeCount(f)
        for (d in listOf(90, 180, 270)) assertEquals(n, edgeCount(f.rotate(d)))
        assertEquals(n, edgeCount(f.flipH()))
        assertEquals(n, edgeCount(f.flipV()))
    }

    @Test fun everyNetFoldsIntoAUnitCube() {
        for (net in CubeNets.nets) {
            val plan = foldPlan(net)
            assertEquals(6, plan.size)
            assertEquals(6, plan.map { it.symbol }.toSet().size)
            val flat = foldedCorners(plan, 0, 0f)
            assertEquals(net.sortedWith(compareBy({ it.y }, { it.x })).size, 6)
            assertTrue(flat.all { it.z == 0f })

            val corners = plan.indices.map { foldedCorners(plan, it, (Math.PI / 2).toFloat()) }
            val key = { p: V3 -> Triple((p.x * 1000).roundToInt(), (p.y * 1000).roundToInt(), (p.z * 1000).roundToInt()) }
            assertEquals("8 cube vertices for $net", 8, corners.flatten().map(key).toSet().size)
            val planes = corners.map { f ->
                val axes = listOf(f.map { it.x }, f.map { it.y }, f.map { it.z })
                val flatAxis = axes.indices.filter { i -> axes[i].all { abs(it - axes[i][0]) < 1e-3f } }
                assertEquals("each face lies in an axis plane", 1, flatAxis.size)
                flatAxis[0] to (axes[flatAxis[0]][0] * 1000).roundToInt()
            }
            assertEquals("six distinct faces", 6, planes.toSet().size)
            corners.forEach { f -> for (i in 0..3) assertEquals(1f, dist(f[i], f[(i + 1) % 4]), 1e-3f) }
        }
    }

    @Test fun foldHingesStayJoinedWhileFolding() {
        val plan = foldPlan(CubeNets.nets.first())
        for (t in listOf(0f, 0.3f, 0.7f, 1f)) {
            val c = plan.indices.map { foldedCorners(plan, it, t * (Math.PI / 2).toFloat()) }
            for ((i, f) in plan.withIndex()) {
                val p = f.parent ?: continue
                val shared = c[i].count { a -> c[p].any { b -> dist(a, b) < 1e-3f } }
                assertTrue("face $i keeps its hinge at t=$t", shared >= 2)
            }
        }
    }

    private fun dist(a: V3, b: V3) = kotlin.math.sqrt((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y) + (a.z - b.z) * (a.z - b.z))
    private fun Figure.cellOrZero(x: Int, y: Int) = if (x < 0 || y < 0 || x >= w || y >= h) 0 else this[x, y]
}
