package com.akynex.logicmix.domain.visual.x

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CubeFoldTest {
    private fun net(vararg rows: String): Set<P2> = rows.flatMapIndexed { y, r -> r.mapIndexedNotNull { x, c -> if (c == '#') P2(x, y) else null } }.toSet()
    private fun folds(n: Set<P2>) = CubeNets.folds(n)

    @Test fun thirtyFiveFreeHexominoesAndExactlyElevenNets() {
        assertEquals(35, CubeNets.hexominoes.size)
        assertEquals(11, CubeNets.validNets.size)
        assertEquals(24, CubeNets.invalidNets.size)
        assertTrue(CubeNets.validNets.all { folds(it) })
        assertTrue(CubeNets.invalidNets.none { folds(it) })
    }

    @Test fun knownShapes() {
        assertFalse("two caps on the same side overlap", folds(net("####", ".#..", ".#..")))
        assertFalse(folds(net("######")))
        assertFalse(folds(net("##", "##", "##")))
        assertFalse(folds(net("###", "###")))
        assertTrue(folds(net(".#..", "####", ".#..")))
        assertFalse(folds(net("##...", ".####")))
        assertTrue(folds(net("##..", ".##.", "..##")))
        assertTrue(folds(net("###..", "..###")))
    }

    @Test fun disconnectedOrWrongSizeNetsDoNotFold() {
        assertFalse(folds(net("##.##.", "..#...")))
        assertFalse(folds(net("#####")))
        assertFalse(folds(net("#.#.#.#.#.#")))
    }

    @Test fun foldedFacesAreSixDistinctNormalsWithOppositePairs() {
        for (n in CubeNets.validNets) {
            val f = CubeNets.fold(n, n.minWith(compareBy({ it.y }, { it.x })))!!
            val normals = n.map { f.normal(it) }
            assertEquals(6, normals.toSet().size)
            for (c in n) assertTrue(normals.contains(-f.normal(c)))
        }
    }

    /** The animation plan, composed hinge by hinge (a different route than the roll model), must give the same final normals. */
    @Test fun foldPlanMatchesRollModel() {
        for (p in VisualExpansionCatalog.puzzles(VxMechanic.CUBE_FOLDING).map { it as CubeFoldPuzzle }.filter { it.kind != CubeKind.NET_CHECK }) {
            val plan = p.foldPlan()
            assertEquals(6, plan.size + 1)
            val parent = plan.associate { it.cell to it }
            for (s in plan) {
                var v = V3.EY
                val chain = generateSequence(s) { parent[it.parent] }.toList() // cell -> ... -> child of base
                for (st in chain) v = Rot.quarter(st.hingeAxis, st.angleDeg / 90).apply(v)
                assertEquals("${p.id} ${s.cell}", v, s.finalNormal)
            }
        }
    }

    @Test fun symbolOrientationFollowsTheFold() {
        val n = net(".#..", "####", ".#..")
        val f = CubeNets.fold(n, P2(1, 0))!!
        // the up direction of a symbol is always tangent to its face
        for (c in n) for (r in 0..3) assertEquals(0, f.up(c, r).dot(f.normal(c)))
        // rotating the symbol by a quarter turn changes its up direction
        assertTrue((0..3).map { f.up(P2(1, 0), it) }.toSet().size == 4)
    }

    @Test fun cubeFoldPuzzlesAreUniquelySolvable() {
        for (p in VisualExpansionCatalog.puzzles(VxMechanic.CUBE_FOLDING).map { it as CubeFoldPuzzle }) {
            val truthful = CubeFoldRules.truthful(p)
            assertEquals(p.id, listOf(p.correct), truthful)
        }
    }
}
