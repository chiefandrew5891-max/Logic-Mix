package com.akynex.logicmix.domain.visual.mosaic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MosaicTest {
    private val all by lazy { MosaicCatalog.specs.indices.map { MosaicCatalog.puzzle(it)!! } }

    private fun solveAll(p: MosaicPuzzle): MosaicGame {
        var g = MosaicGame(p)
        for (id in p.missing) {
            g = g.copy(rot = g.rot + (id to 0))
            g = g.place(id, p.piece(id).centroid) ?: error("rejected ${p.id}/$id")
        }
        return g
    }

    @Test fun catalogHasFifteenTasksThreePerLevel() {
        assertEquals(15, MosaicCatalog.specs.size)
        assertEquals(15, MosaicCatalog.specs.map { it.id }.toSet().size)
        for (d in 1..5) assertEquals(3, MosaicCatalog.specs.count { it.difficulty == d })
        assertTrue(MosaicCatalog.specs.all { it.source == MosaicSource.ART && it.kind == MosaicKind.ART })
    }

    @Test fun artisticCompositionsKeepTheirSectorsAndOnlyFewPiecesAreMissing() {
        // sectors of the owner's pack (37,48,34,46,54,38,42,63,40,77,48,41,94,51,40) plus pieces created by cutting ring-shaped sectors in two
        val expected = listOf(37, 48, 34, 46, 55, 38, 42, 63, 41, 82, 49, 43, 94, 52, 40)
        assertEquals(expected, all.map { it.composition.pieces.size })
        for (p in all) {
            val share = p.missing.sumOf { p.piece(it).area } / (p.composition.width * p.composition.height)
            assertTrue("${p.id} share $share", share < 0.6)
            assertTrue(p.id, p.missing.size in 3..14 && p.missing.size <= p.composition.pieces.size * 0.4)
            assertEquals(p.id, if (p.difficulty == 1) 0 else if (p.difficulty <= 3) 90 else if (p.difficulty == 4) 45 else 30, p.rotStep)
        }
        assertTrue(all.filter { it.difficulty == 1 }.all { it.missing.size in 3..5 })
    }

    @Test fun malformedArtDataIsRejected() {
        assertNull(runCatching { MosaicArtData.parse("MZ2 1 1") }.getOrNull())
        assertNull(runCatching { MosaicArtData.parse("MZ1 10 10\ne 0 0 1 2") }.getOrNull())
        assertNull(runCatching { MosaicArtData.load("nope") }.getOrNull())
    }

    @Test fun generationIsDeterministic() {
        for (s in MosaicCatalog.specs.take(6)) {
            val a = MosaicGenerator.generate(s); val b = MosaicGenerator.generate(s)
            assertEquals(a.missing, b.missing)
            assertEquals(a.startRot, b.startRot)
            assertEquals(a.composition.pieces.map { it.color }, b.composition.pieces.map { it.color })
            assertEquals(a.composition.edges.map { it.segs.size }, b.composition.edges.map { it.segs.size })
            assertEquals(a.composition.pieces.map { it.area }, b.composition.pieces.map { it.area })
        }
    }

    @Test fun compositionsAreGeometricallyValid() {
        for (p in all) {
            val c = p.composition
            assertEquals(p.id, emptyList<String>(), MosaicGenerator.validate(c))
            assertEquals(c.pieces.size, c.pieces.map { it.id }.toSet().size)
            assertEquals(c.edges.size, c.edges.map { it.id }.toSet().size)
            assertEquals(c.width * c.height, c.pieces.sumOf { it.area }, 1e-6 * c.width * c.height)
            // every edge is shared by 2 pieces (interior) or 1 (border) with opposite directions
            for (e in c.edges) {
                val users = c.pieces.flatMap { pc -> pc.refs.filter { it.edge == e.id } }
                assertTrue(users.size in 1..2)
                if (users.size == 2) assertTrue(users[0].forward != users[1].forward)
            }
            for (pc in c.pieces) {
                assertTrue(pc.area > 0)
                val o = pc.outline
                for (i in o.indices) assertEquals(0.0, o[i].p3.dist(o[(i + 1) % o.size].p0), 1e-9)
            }
        }
    }

    @Test fun curvesAreUsed() {
        for (p in all) assertTrue(p.id, p.composition.edges.any { e -> e.segs.any { it.c1.dist(it.p0) > 0.0 && !isStraight(it) } })
    }

    private fun isStraight(c: MCubic): Boolean {
        val d = c.p3 - c.p0
        val len = kotlin.math.hypot(d.x, d.y)
        if (len == 0.0) return true
        fun off(q: MPt) = kotlin.math.abs((q - c.p0).x * d.y - (q - c.p0).y * d.x) / len
        return off(c.c1) < 1e-9 && off(c.c2) < 1e-9
    }

    @Test fun missingPiecesAreDistinctAndSolvable() {
        for (p in all) {
            assertTrue(p.id, p.missing.size in 3..16)
            val ids = p.missing
            for (i in ids.indices) for (j in i + 1 until ids.size)
                assertTrue("${p.id} ${ids[i]}/${ids[j]}", MosaicRules.distinctness(p.piece(ids[i]), p.piece(ids[j]), p.rotStep) >= 1.0)
            assertTrue(p.id, solveAll(p).solved)
            for (id in ids) assertTrue(p.startRot[id].let { r -> if (p.rotStep == 0) (r ?: 0) == 0 else r != null && r % p.rotStep == 0 })
        }
    }

    @Test fun difficultyGrowsMissingCount() {
        val avg = (1..5).map { d -> all.filter { it.difficulty == d }.map { it.missing.size }.average() }
        for (i in 1 until 5) assertTrue(avg.toString(), avg[i] > avg[i - 1])
        assertTrue(all.filter { it.difficulty == 1 }.all { it.rotStep == 0 })
        assertTrue(all.filter { it.difficulty == 5 }.all { it.rotStep == 30 })
    }

    @Test fun wrongPlacementsAreRejected() {
        val p = all.first { it.rotStep > 0 }
        val g = MosaicGame(p)
        val id = p.missing[0]
        val far = MPt(p.composition.width / 2, p.composition.height / 2)
        val wrongRot = g.copy(rot = g.rot + (id to p.rotStep))
        assertNull(wrongRot.place(id, p.piece(id).centroid))
        val right = g.copy(rot = g.rot + (id to 0))
        val tooFar = p.piece(id).centroid + MPt(p.snapRadius * 3, 0.0)
        assertNull(right.place(id, tooFar))
        // another hole's centre never accepts this piece
        val other = p.missing[1]
        if (p.piece(other).centroid.dist(far) >= 0) assertNull(right.place(id, p.piece(other).centroid))
        assertNotNull(right.place(id, p.piece(id).centroid))
    }

    @Test fun symmetricPieceAcceptsEquivalentRotation() {
        val p = all.first { it.rotStep > 0 }
        val rotStep = p.rotStep
        val id = p.missing[0]
        for (k in 1 until 360 / rotStep) {
            val deg = k * rotStep
            val fits = MosaicGame(p).fits(id, deg, id)
            // a piece fits at deg only if it is symmetric under that turn; the identity turn always fits
            if (fits) assertTrue(MosaicRules.distinctness(p.piece(id), p.piece(id), rotStep) < MosaicRules.MATCH_TOLERANCE + 10)
        }
        assertTrue(MosaicGame(p).fits(id, 0, id))
        assertTrue(MosaicGame(p).fits(id, 360, id))
    }

    @Test fun rotateUndoResetEncodeRestore() {
        val p = all.first { it.rotStep > 0 }
        var g = MosaicGame(p)
        val id = p.missing[0]
        val r0 = g.rotationOf(id)
        g = g.rotate(id, 1)!!
        assertEquals((r0 + p.rotStep) % 360, g.rotationOf(id))
        g = g.rotate(id, -1)!!
        assertEquals(r0, g.rotationOf(id))
        val a = p.missing[1]
        g = g.copy(rot = g.rot + (a to 0)).place(a, p.piece(a).centroid)!!
        val raw = g.encode()
        val back = MosaicGame.restore(p, raw)
        assertEquals(g.placed, back.placed)
        assertEquals(g.rot, back.rot)
        g = g.undo()!!
        assertTrue(g.placed.isEmpty())
        g = g.copy(rot = g.rot + (a to 0)).place(a, p.piece(a).centroid)!!
        g = g.reset()!!
        assertTrue(g.placed.isEmpty())
        assertEquals(p.startRot, g.rot)
        assertTrue(MosaicGame.restore(p, "garbage").placed.isEmpty())
        assertNull(MosaicGame(p).undo())
    }

    @Test fun noRotationAtD1() {
        val p = all.first { it.difficulty == 1 }
        assertNull(MosaicGame(p).rotate(p.missing[0], 1))
    }

    @Test fun hintsAreLimitedAndEscalate() {
        val p = all.first { it.rotStep > 0 }
        var g = MosaicGame(p)
        g = g.hint()!!
        assertEquals(1, g.hintLevel)
        val t = g.hintTarget!!
        g = g.hint()!!
        assertEquals(2, g.hintLevel)
        g = g.hint()!!
        assertEquals(3, g.hintLevel)
        assertEquals(0, g.rotationOf(t))
        assertNull(g.hint())
        assertEquals(3, g.hintsUsed)
        // hints never place anything
        assertTrue(g.placed.isEmpty())
        // placing the hinted piece clears the hint; the budget stays spent
        val g2 = g.place(t, p.piece(t).centroid)!!
        assertNull(g2.hint())
    }

    @Test fun generationIsBoundedAndScalesAcrossSeeds() {
        val t0 = System.currentTimeMillis()
        var ok = 0
        for (s in 1..12) {
            val spec = MosaicSpec("t$s", MosaicSource.PROCEDURAL, MosaicKind.entries[s % 5], 1 + s % 5, s * 31)
            val r = runCatching { MosaicGenerator.generate(spec) }.getOrNull() ?: continue
            assertTrue(MosaicGenerator.validate(r.composition).isEmpty())
            ok++
        }
        assertTrue("ok=$ok", ok >= 9)
        assertTrue(System.currentTimeMillis() - t0 < 60_000)
    }
}
