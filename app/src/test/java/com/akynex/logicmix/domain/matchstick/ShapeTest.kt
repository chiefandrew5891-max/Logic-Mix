package com.akynex.logicmix.domain.matchstick

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapeTest {
    private val all get() = (0 until ShapeLibrary.COUNT).map { ShapeLibrary.build(it) }

    @Test fun everyShapeIsSolvableInExactlyMaxMoves() {
        for (p in all) {
            assertFalse("${p.id} starts solved", p.goal.isGoal(p.start))
            assertTrue("${p.id} slots", p.slots.size <= 62)
            val reach = FigureSolver.reachSlots(p.slots.size, p.start, p.maxMoves)
            assertTrue("${p.id} unsolvable in ${p.maxMoves}", reach.any(p.goal::isGoal))
            for (k in 1 until p.maxMoves) {
                assertTrue("${p.id} solvable faster in $k", FigureSolver.reachSlots(p.slots.size, p.start, k).none(p.goal::isGoal))
            }
        }
    }

    @Test fun hintsLeadToASolution() {
        for (p in all) {
            var g = ShapeGame(p)
            repeat(p.maxMoves) {
                if (!g.solved) {
                    val m = g.hintMove()
                    assertNotNull("${p.id} no hint", m)
                    g = g.move(m!!.from, m.to)
                }
            }
            assertTrue("${p.id} hints did not solve", g.solved)
        }
    }

    @Test fun romanEquationsAreCorrectOnlyWhenArithmeticHolds() {
        assertEquals("VI + IV = X", RomanEquations.text(romanMask("VI", true, "IV", "X")))
        assertTrue(RomanEquations.isCorrect(romanMask("VI", true, "IV", "X")))
        assertFalse(RomanEquations.isCorrect(romanMask("VI", true, "IV", "IX")))
        val roman = all.filter { it.kind == ShapeKind.ROMAN }
        assertEquals(ShapeLibrary.ROMAN_COUNT, roman.size)
        assertTrue(roman.all { RomanEquations.wellFormed(it.start) })
    }

    private fun romanMask(a: String, plus: Boolean, b: String, c: String): Long {
        val m = RomanEquations::class.java.getDeclaredMethod("encode", String::class.java, Boolean::class.java, String::class.java, String::class.java)
        m.isAccessible = true
        return m.invoke(RomanEquations, a, plus, b, c) as Long
    }

    @Test fun undoAndResetRestoreAndIdsAreStable() {
        val p = ShapeLibrary.build(0)
        val g = ShapeGame(p)
        val m = g.hintMove()!!
        val after = g.move(m.from, m.to)
        assertEquals(p.start, after.undo().current)
        assertEquals(p.start, after.reset().current)
        assertEquals("matchshape-1", p.id)
        assertEquals(p.id, ShapeLibrary.byId("matchshape-1")!!.id)
    }
}
