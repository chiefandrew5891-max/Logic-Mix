package com.akynex.logicmix.domain.visual.comp

import com.akynex.logicmix.domain.hint.HintDenial
import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.visual.x.SearchBudget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class CompTest {
    private fun rect(x0: Double, y0: Double, x1: Double, y1: Double) = Region(listOf(listOf(P(x0, y0), P(x1, y0), P(x1, y1), P(x0, y1))))
    private fun near(exp: Double, got: Double, tol: Double = 0.02) = assertTrue("expected $exp got $got", Math.abs(exp - got) <= exp * tol + 1.0)
    private val a = rect(10.0, 10.0, 50.0, 50.0)
    private val b = rect(30.0, 30.0, 70.0, 70.0)

    @Test fun fourOperationsOnPartialOverlap() {
        near(2800.0, CompGeom.op(a, b, CompOp.UNION).area)
        near(400.0, CompGeom.op(a, b, CompOp.INTERSECT).area)
        near(1200.0, CompGeom.op(a, b, CompOp.DIFF).area)
        near(2400.0, CompGeom.op(a, b, CompOp.XOR).area)
        assertEquals(1, CompGeom.op(a, b, CompOp.UNION).rings.size)
        assertEquals(2, CompGeom.op(a, b, CompOp.XOR).rings.size.coerceAtMost(2))
    }

    @Test fun differenceDependsOnOrder() {
        near(1200.0, CompGeom.op(b, a, CompOp.DIFF).area)
        assertFalse(CompGeom.equivalent(CompGeom.op(a, b, CompOp.DIFF), CompGeom.op(b, a, CompOp.DIFF)))
    }

    @Test fun containmentMakesHolesAndIslands() {
        val big = rect(10.0, 10.0, 90.0, 90.0); val small = rect(30.0, 30.0, 60.0, 60.0)
        assertTrue(CompGeom.equivalent(CompGeom.op(big, small, CompOp.UNION), big))
        assertTrue(CompGeom.equivalent(CompGeom.op(big, small, CompOp.INTERSECT), small))
        val hole = CompGeom.op(big, small, CompOp.DIFF)
        assertEquals(2, hole.rings.size); near(6400.0 - 900.0, hole.area)
        assertTrue(CompGeom.equivalent(hole, CompGeom.op(big, small, CompOp.XOR)))
        assertTrue(CompGeom.op(small, big, CompOp.DIFF).isEmpty)
        val island = CompGeom.op(hole, rect(40.0, 40.0, 50.0, 50.0), CompOp.UNION)
        assertEquals(3, island.rings.size); near(5500.0 + 100.0, island.area)
    }

    @Test fun disjointAndSeparatedByGap() {
        val c = rect(60.0, 10.0, 90.0, 40.0)
        assertTrue(CompGeom.op(rect(10.0, 10.0, 40.0, 40.0), c, CompOp.INTERSECT).isEmpty)
        assertEquals(2, CompGeom.op(rect(10.0, 10.0, 40.0, 40.0), c, CompOp.UNION).rings.size)
        val near = rect(40.01, 10.0, 70.0, 40.0)
        assertEquals(2, CompGeom.op(rect(10.0, 10.0, 40.0, 40.0), near, CompOp.UNION).rings.size)
    }

    @Test fun concaveShapeGivesSeveralComponents() {
        val u = Region(listOf(listOf(P(10.0, 10.0), P(30.0, 10.0), P(30.0, 60.0), P(50.0, 60.0), P(50.0, 10.0), P(70.0, 10.0), P(70.0, 80.0), P(10.0, 80.0))))
        val bar = rect(0.0, 20.0, 90.0, 40.0)
        val r = CompGeom.op(u, bar, CompOp.INTERSECT)
        assertEquals(2, r.rings.size); near(800.0, r.area)
        assertEquals(3, CompGeom.op(bar, u, CompOp.DIFF).rings.size)
    }

    @Test fun setIdentitiesHoldOnTheWholeLibrary() {
        val rng = Random(5)
        var checked = 0
        for (k1 in CompShapes.kinds) for (k2 in CompShapes.kinds) {
            val p = CompShapes.place(CompShapes.make(k1, 3), 26.0, rng.nextDouble() * 360, false, 44.0 + rng.nextDouble() * 6, 46.0)
            val q = CompShapes.place(CompShapes.make(k2, 7), 24.0, rng.nextDouble() * 360, false, 56.0, 52.0 + rng.nextDouble() * 6)
            val u = CompGeom.op(p, q, CompOp.UNION).area; val i = CompGeom.op(p, q, CompOp.INTERSECT).area
            val d = CompGeom.op(p, q, CompOp.DIFF).area; val x = CompGeom.op(p, q, CompOp.XOR).area
            near(p.area + q.area, u + i, 0.03); near(p.area - i, d, 0.03); near(u - i, x, 0.03)
            checked++
        }
        assertEquals(CompShapes.kinds.size * CompShapes.kinds.size, checked)
    }

    @Test fun canonicalFormIgnoresStartWindingAndComponentOrder() {
        val r = CompGeom.op(CompShapes.place(CompShapes.make("ring"), 30.0, 10.0, false, 45.0, 50.0), CompShapes.place(CompShapes.make("star5"), 30.0, 0.0, false, 58.0, 50.0), CompOp.XOR)
        val rng = Random(1)
        val shuffled = Region(r.rings.shuffled(rng).map { ring -> val s = rng.nextInt(ring.size); (ring.drop(s) + ring.take(s)).let { if (rng.nextBoolean()) it.reversed() else it } })
        assertEquals(CompGeom.canonical(r), CompGeom.canonical(shuffled))
        assertTrue(CompGeom.equivalent(r, shuffled))
        assertFalse(CompGeom.equivalent(r, CompGeom.op(r, rect(40.0, 40.0, 60.0, 60.0), CompOp.DIFF)))
    }

    @Test fun transformsAreExactAndComposeAsExpected() {
        val s = CompShapes.place(CompShapes.make("arrow"), 25.0, 20.0, false, 40.0, 60.0)
        assertEquals(CompGeom.canonical(s), CompGeom.canonical(CompGeom.rotate(CompGeom.rotate(CompGeom.rotate(CompGeom.rotate(s, 1), 1), 1), 1)))
        assertEquals(CompGeom.canonical(CompGeom.rotate(s, 2)), CompGeom.canonical(CompGeom.rotate(CompGeom.rotate(s, 1), 1)))
        assertEquals(CompGeom.canonical(s), CompGeom.canonical(CompGeom.mirror(CompGeom.mirror(s))))
        val p = CompGeom.rotate(rect(60.0, 45.0, 70.0, 55.0), 1)   // clockwise: east goes south
        assertTrue(p.contains(P(50.0, 65.0)))
        assertFalse(CompGeom.equivalent(s, CompGeom.mirror(s)))
    }

    @Test fun expressionsParsePrintAndRespectBrackets() {
        val e = CompExpr.parse("(Ar|B)^(C&Dm)")
        assertEquals("(A90° ∪ B) △ (C ∩ D↔)", CompExpr.text(e))
        assertEquals(3, CompExpr.opCount(e)); assertEquals(2, CompExpr.depth(e)); assertEquals(4, CompExpr.leaves(e).size)
        val regs = listOf(a, b, rect(20.0, 40.0, 80.0, 60.0))
        val left = CompExpr.eval(CompExpr.parse("(A|B)&C"), regs); val right = CompExpr.eval(CompExpr.parse("A|(B&C)"), regs)
        assertFalse(CompGeom.equivalent(left, right))
        assertEquals(2, CompExpr.steps(CompExpr.parse("(A|B)&C"), regs).size)
        assertEquals("A ∪ B", CompExpr.text(CompExpr.firstOp(CompExpr.parse("(A|B)&C"))!!))
    }

    private val tasks by lazy { CompCatalog.specs.map { CompCatalog.task(it, SearchBudget(60_000, 60_000)) } }

    @Test fun catalogHasTwentyTasksFourPerLevel() {
        assertEquals(20, CompCatalog.specs.size)
        for (d in 1..5) assertEquals(4, CompCatalog.specs.count { it.difficulty == d })
        assertEquals(20, CompCatalog.specs.map { it.id }.toSet().size)
        assertEquals(20, CompCatalog.specs.map { it.template + it.pool }.toSet().size)
    }

    @Test fun everyCatalogTaskGeneratesAndPassesTheValidator() {
        for (t in tasks) {
            assertNotNull(t); t!!
            assertEquals(t.id, emptyList<String>(), CompValidator.problems(t))
            assertEquals(1, t.options.count { it.reason == null })
            assertEquals(3, t.options.count { it.reason != null })
            assertTrue(Math.abs(t.difficulty.level - t.level) <= 1)
            assertTrue(t.id, t.options.all { CompValidator.readable(it.region) })
        }
    }

    @Test fun answerEqualsTheRecomputedExpressionAndNoDistractorDoes() {
        for (t in tasks.filterNotNull()) {
            val truth = CompExpr.eval(t.expr, t.operands.map { it.region })
            assertTrue(CompGeom.equivalent(truth, t.correct))
            for ((i, o) in t.options.withIndex()) if (i != t.answer) { assertFalse(CompGeom.equivalent(truth, o.region)); assertTrue(o.reason!!.kind.isNotBlank()) }
        }
    }

    @Test fun distractorsAreTypicalMistakes() {
        val kinds = tasks.filterNotNull().flatMap { t -> t.options.mapNotNull { it.reason?.kind } }.toSet()
        assertTrue(kinds.toString(), kinds.containsAll(listOf("op_swap", "skip")))
        assertTrue(kinds.size >= 5)
        for (t in tasks.filterNotNull().filter { it.level >= 4 }) assertTrue(t.id, t.options.mapNotNull { it.reason?.kind }.toSet().size >= 2)
    }

    @Test fun mistakesDifferByExactlyOneChange() {
        val e = CompExpr.parse("(A|Bm)&Cr")
        val ms = CompMistakes.all(e)
        assertTrue(ms.any { it.reason.kind == "paren" } && ms.any { it.reason.kind == "rotation" } && ms.any { it.reason.kind == "mirror" } && ms.any { it.reason.kind == "skip" })
        for (m in ms) assertFalse(CompExpr.text(m.expr) == CompExpr.text(e))
        val d = CompMistakes.all(CompExpr.parse("A\\B")).map { it.reason.kind }
        assertTrue("order" in d)
    }

    @Test fun generationIsDeterministicAndShufflesTheAnswerPosition() {
        val spec = CompCatalog.specs[12]
        val x = CompGenerator.generate(spec)!!; val y = CompGenerator.generate(spec)!!
        assertEquals(x.answer, y.answer); assertEquals(x.attempt, y.attempt)
        assertEquals(x.options.map { CompGeom.canonical(it.region) }, y.options.map { CompGeom.canonical(it.region) })
        assertTrue(tasks.filterNotNull().map { it.answer }.toSet().size >= 3)
    }

    @Test fun exhaustedBudgetYieldsNoTask() {
        assertNull(CompGenerator.generate(CompCatalog.specs[19], SearchBudget(3, 60_000)))
        val b = SearchBudget(1_000, 60_000); b.cancel()
        assertNull(CompGenerator.generate(CompCatalog.specs[0], b))
    }

    @Test fun operandsShareOneFrameAndKeepTheirPositions() {
        for (t in tasks.filterNotNull()) for (o in t.operands) {
            assertTrue(o.region.rings.all { r -> r.all { it.x in 0.0..FIELD && it.y in 0.0..FIELD } })
        }
        val t = tasks[0]!!
        val cx = t.operands.map { o -> o.region.rings.flatten().map { it.x }.average() }
        assertTrue("operands must not be re-centred independently", cx.zipWithNext().any { (p, q) -> Math.abs(p - q) > 0.5 })
    }

    @Test fun hintsAreCappedNeverChargedWhenDeniedAndNeverRestored() {
        val t = tasks[2]!!
        var g = CompGame.start(t)
        assertNull(g.lastHint)
        val denied = g.hint { false }
        assertEquals(0, denied.hintsUsed); assertEquals(HintDenial.NOT_PERMITTED, denied.denial)
        g = g.hint(HintPermit.Local).hint().hint()
        assertEquals(3, g.hintsUsed); assertEquals(3, g.lastHint!!.level)
        val over = g.hint(); assertEquals(3, over.hintsUsed); assertEquals(HintDenial.LIMIT, over.denial)
        assertEquals(3, g.restart().hintsUsed)
        val wrongIdx = (0..3).first { it != t.answer }
        assertEquals(setOf(wrongIdx), g.choose(wrongIdx)!!.wrong)
        assertNull(g.choose(wrongIdx)!!.choose(wrongIdx))
        assertTrue(g.choose(t.answer)!!.solved)
        assertEquals(HintDenial.SOLVED, g.choose(t.answer)!!.hint().denial)
    }

    @Test fun hintsDoNotNameTheAnswerAndKeyRegionIsReal() {
        for (t in tasks.filterNotNull()) {
            assertTrue(t.keyRegion.area >= 100.0)
            assertTrue(t.options.none { CompGeom.equivalent(it.region, t.keyRegion) && it.reason == null && t.steps.size > 1 } || t.steps.size == 1)
        }
    }

    @Test fun stateSurvivesEncodeAndRestoreButCannotLowerHints() {
        val t = tasks[5]!!
        val wrongIdx = (0..3).first { it != t.answer }
        val g = CompGame.start(t).hint().choose(wrongIdx)!!
        val r = CompGame.restore(t, g.encode())!!
        assertEquals(g.hintsUsed, r.hintsUsed); assertEquals(g.wrong, r.wrong); assertFalse(r.solved)
        assertNull(CompGame.restore(t, "cp1|other|1|0|"))
        assertNull(CompGame.restore(t, "cp1|${t.id}|9|0|"))
        assertNull(CompGame.restore(t, "cp1|${t.id}|1|0|${t.answer}"))
        assertNull(CompGame.restore(t, null))
        val s = CompGame.restore(t, g.choose(t.answer)!!.encode())!!
        assertTrue(s.solved)
    }

    @Test fun debugReportShowsSeedExpressionAndReasons() {
        val rep = CompDebug.report(tasks[16]!!)
        assertTrue(rep.contains("seed=") && rep.contains("expr=") && rep.contains("step 1") && rep.contains("answer=") && rep.contains("diff="))
    }
}
