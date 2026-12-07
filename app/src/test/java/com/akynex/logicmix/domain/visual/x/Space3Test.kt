package com.akynex.logicmix.domain.visual.x

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Space3Test {
    /** Independent enumeration: signed permutation matrices with det +1 (not the BFS closure used by Rot). */
    private fun independentRotations(): Set<List<V3>> {
        val out = HashSet<List<V3>>()
        val perms = listOf(listOf(0, 1, 2), listOf(0, 2, 1), listOf(1, 0, 2), listOf(1, 2, 0), listOf(2, 0, 1), listOf(2, 1, 0))
        for (p in perms) for (sx in listOf(1, -1)) for (sy in listOf(1, -1)) for (sz in listOf(1, -1)) {
            val cols = listOf(0, 1, 2).map { j -> val a = IntArray(3); a[p[j]] = listOf(sx, sy, sz)[j]; V3(a[0], a[1], a[2]) }
            val (a, b, c) = cols
            val det = a.x * (b.y * c.z - b.z * c.y) - a.y * (b.x * c.z - b.z * c.x) + a.z * (b.x * c.y - b.y * c.x)
            if (det == 1) out += cols
        }
        return out
    }

    @Test fun twentyFourProperRotationsMatchIndependentEnumeration() {
        assertEquals(24, Rot.ALL.size)
        assertTrue(Rot.ALL.all { it.det() == 1 })
        val mine = Rot.ALL.map { r -> listOf(r.apply(V3.EX), r.apply(V3.EY), r.apply(V3.EZ)) }.toSet()
        assertEquals(independentRotations(), mine)
    }

    @Test fun rotationAlgebra() {
        for (r in Rot.ALL) {
            assertEquals(Rot.IDENTITY, r.then(r.inverse()))
            for (o in Rot.ALL) {
                val v = V3(2, -1, 3)
                assertEquals(o.apply(r.apply(v)), r.then(o).apply(v))
            }
        }
        assertEquals(V3.EZ, Rot.X90.apply(V3.EY))
        assertEquals(Rot.IDENTITY, Rot.quarter(1, 4))
    }

    private val lShape = setOf(V3(0, 0, 0), V3(1, 0, 0), V3(2, 0, 0), V3(0, 1, 0), V3(0, 0, 1))
    private val chiralBody = setOf(V3(0, 0, 0), V3(1, 0, 0), V3(1, 1, 0), V3(1, 1, 1)) // screw tetracube

    @Test fun mirrorIsNotARotation() {
        assertTrue(Vox.isChiral(chiralBody))
        val m = Vox.mirror(chiralBody)
        assertFalse(Vox.rotEquivalent(chiralBody, m))
        assertTrue(Rot.ALL.none { Vox.rotate(chiralBody, it) == Vox.normalize(m) })
        for (r in Rot.ALL) assertTrue(Vox.rotEquivalent(chiralBody, Vox.rotate(chiralBody, r)))
    }

    @Test fun symmetricBodyHasMoreThanOneSymmetry() {
        val cube = (0..1).flatMap { x -> (0..1).flatMap { y -> (0..1).map { z -> V3(x, y, z) } } }.toSet()
        assertEquals(24, Vox.symmetries(cube))
        assertEquals(1, Vox.symmetries(setOf(V3(0, 0, 0), V3(1, 0, 0), V3(2, 0, 0), V3(0, 1, 0), V3(0, 0, 1), V3(1, 1, 0), V3(2, 0, 1))))
    }

    @Test fun projectionsAreConsistentWithCoordinateSystem() {
        val w = 3; val h = 2; val d = 2
        val b = setOf(V3(0, 0, 0), V3(2, 1, 1))
        assertEquals(setOf((h - 1 - 0) * w + 0, (h - 1 - 1) * w + 2), Views.front(b, w, h).on)
        assertEquals(setOf((h - 1 - 0) * d + (d - 1 - 0), (h - 1 - 1) * d + (d - 1 - 1)), Views.side(b, h, d).on)
        assertEquals(setOf(0 * w + 0, 1 * w + 2), Views.top(b, w, d).on)
    }

    @Test fun randomBodiesProjectionsAreRealizableAndMaximalBodyReproducesThem() {
        val rnd = Random(5)
        repeat(60) {
            val b = Vox.randomBody(rnd, 6, 3, 3, 3) ?: return@repeat
            val f = Views.front(b, 3, 3); val s = Views.side(b, 3, 3); val t = Views.top(b, 3, 3)
            assertTrue(Views.realizable(f, s, t))
            val max = Views.maximalBody(f, s, t)
            assertTrue(max.containsAll(b))
            assertEquals(f, Views.front(max, 3, 3)); assertEquals(s, Views.side(max, 3, 3)); assertEquals(t, Views.top(max, 3, 3))
        }
        // a mask triple that cannot come from one body
        val f = Views.front(setOf(V3(0, 0, 0)), 2, 1); val s = Views.side(setOf(V3(0, 0, 0)), 1, 2)
        val t = Views.top(setOf(V3(1, 0, 1)), 2, 2)
        assertFalse(Views.realizable(f, s, t))
    }

    @Test fun parseKeyRoundTrip() {
        assertEquals(Vox.normalize(lShape), Vox.parse(Vox.key(lShape)))
    }
}
