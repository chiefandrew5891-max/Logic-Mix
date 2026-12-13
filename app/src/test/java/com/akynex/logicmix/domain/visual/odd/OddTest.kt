package com.akynex.logicmix.domain.visual.odd

import com.akynex.logicmix.domain.hint.HintDenial
import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.hint.HintRequest
import com.akynex.logicmix.domain.visual.odd.OddBuild.poly
import com.akynex.logicmix.domain.visual.odd.OddBuild.reg
import com.akynex.logicmix.domain.visual.x.SearchBudget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI

class OddTest {
    private val tasks by lazy { OddCatalog.specs.map { OddCatalog.task(it)!! } }

    private fun regular(n: Int, rot: Double = 0.0) = OdFig(listOf(poly(reg(n, 0.9, rot))))

    private fun graphFig(nodes: List<Pt>, edges: List<Pair<Int, Int>>) =
        OdFig(edges.map { OddBuild.seg(nodes[it.first], nodes[it.second]) } + nodes.map { OddBuild.dot(it, 0.08, C_MAIN, ROLE_STRUCT) })

    // ---- catalog -------------------------------------------------------------------------------------------------------------------

    @Test fun catalogHasFivePerLevelWithUniqueIds() {
        assertEquals(25, OddCatalog.specs.size)
        assertEquals(25, OddCatalog.specs.map { it.id }.toSet().size)
        for (d in 1..5) assertEquals(5, OddCatalog.specs.count { it.difficulty == d })
    }

    @Test fun catalogCoversManyFamiliesAndStyles() {
        assertTrue(OddCatalog.specs.map { it.kind }.toSet().size >= 12)
        assertEquals(setOf(0, 1, 2, 3), OddCatalog.specs.map { it.style }.toSet())
        for (d in 1..5) assertTrue(OddCatalog.specs.filter { it.difficulty == d }.map { it.kind }.toSet().size >= 3)
    }

    @Test fun answerPositionsAreBalanced() {
        for (p in 0..3) assertTrue("position $p", OddCatalog.specs.count { it.answerPos == p } in 5..8)
        for (d in 1..5) assertTrue(OddCatalog.specs.filter { it.difficulty == d }.map { it.answerPos }.toSet().size >= 3)
    }

    @Test fun everyTaskIsValidAndMatchesItsDeclaredLevel() {
        for (t in tasks) {
            assertEquals("${t.id} level", t.spec.difficulty, t.difficulty.level)
            assertEquals("${t.id} intended feature", t.answer, OddFeatures.byId[t.feature]!!.isolates(t.figs))
            // the answer is recomputed from geometry, never trusted from the spec
            assertEquals(t.spec.answerPos, t.answer)
            val iso = OddFeatures.isolations(t.figs)
            assertTrue("${t.id} alternative rule", iso.values.none { it >= 0 && it != t.answer })
            assertTrue("${t.id} decor", iso.filter { it.value == t.answer }.keys.none { it in OddFeatures.decor && it != t.feature })
            assertTrue(t.rule.kind in OddKinds.ruleKinds)
        }
    }

    @Test fun generationIsDeterministic() {
        for (s in OddCatalog.specs) {
            val a = OddGenerator.generate(s)!!; val b = OddGenerator.generate(s)!!
            assertEquals(a.attempt, b.attempt)
            assertEquals(a.figs.map { OddSig.of(it).map { p -> "${p.label}${"%.4f".format(p.x)}${"%.4f".format(p.y)}" } }, b.figs.map { OddSig.of(it).map { p -> "${p.label}${"%.4f".format(p.x)}${"%.4f".format(p.y)}" } })
            assertEquals(a.figs.map { it.hue to it.sizePct }, b.figs.map { it.hue to it.sizePct })
        }
    }

    /** Every logical variant (not only those in the catalog) must generate valid tasks for several seeds, whatever the answer position. */
    @Test fun everyFamilyVariantGeneratesUniqueAnswers() {
        val v = listOf(
            "curve" to 0, "curve" to 1, "convex" to 0, "convex" to 1, "holes" to 0, "parallel" to 0, "sides" to 0, "sides" to 1, "sides" to 2,
            "petals" to 0, "petals" to 1, "nest" to 0, "congruent" to 0, "mirror" to 0, "mirror" to 1, "symmetry" to 0, "symmetry" to 1,
            "symmetry" to 2, "symmetry" to 3, "ring_order" to 0, "ring_order" to 1, "ring_color" to 0, "ring_color" to 1, "ring_color" to 2,
            "graph" to 0, "graph" to 1, "graph" to 2, "graph" to 3,
        )
        for ((kind, variant) in v) for (seed in 1L..4L) {
            val n1 = when (kind) { "holes" -> 2; "symmetry" -> if (variant == 0) 3 else 5; "ring_order" -> 5; "ring_color" -> if (variant == 2) 5 else 6; "graph" -> if (variant == 0) 0 else 2; else -> 0 }
            val n2 = when (kind) { "holes" -> 3; "nest" -> 1; "symmetry" -> 4; "graph" -> if (variant == 0) 0 else n1 + 1; else -> 0 }
            val s = OddSpec("x", 3, kind, variant, 0, 1, VARY_TURN or VARY_SIZE, n1, n2, 0, seed * 101, (seed % 4).toInt())
            val t = OddGenerator.generate(s)
            assertNotNull("$kind/$variant seed $seed", t)
            assertEquals(s.answerPos, OddFeatures.byId[t!!.feature]!!.isolates(t.figs))
            assertNull(OddGenerator.check(t.figs, t.answer, OddDraft(t.figs, t.rule, t.feature, t.cat, t.group, t.focus)).second)
        }
    }

    // ---- geometry ------------------------------------------------------------------------------------------------------------------

    @Test fun rotationKeepsCongruenceMirrorDoesNot() {
        val base = OddBuild.asymPoly(java.util.Random(5), 8)
        val a = OdFig(listOf(poly(base)))
        val rot = OddXf.fig(a, 77)
        val mir = OddXf.fig(a, 31, true)
        assertTrue(OddSig.congruent(OddSig.of(a), OddSig.of(rot), false))
        assertFalse(OddSig.congruent(OddSig.of(a), OddSig.of(mir), false))
        assertTrue(OddSig.congruent(OddSig.of(a), OddSig.of(mir), true))
    }

    @Test fun symmetryCounts() {
        for (n in 3..8) {
            val s = OddSig.of(regular(n, 0.4))
            assertEquals(n, OddSig.axes(s)); assertEquals(n, OddSig.rotOrder(s))
        }
        assertEquals(OddSig.CIRCLE, OddSig.axes(OddSig.of(OdFig(listOf(OddBuild.disc(Pt(0.0, 0.0), 0.9))))))
        val oval = OdFig(listOf(OddBuild.oval(Pt(0.0, 0.0), 0.9, 0.5, 0.7)))
        assertEquals(2, OddSig.axes(OddSig.of(oval))); assertEquals(2, OddSig.rotOrder(OddSig.of(oval)))
        val chiral = OdFig(listOf(OddBuild.poly(listOf(Pt(0.9, 0.0), Pt(0.2, 0.3), Pt(0.0, 0.9), Pt(-0.5, 0.1), Pt(-0.6, -0.7)))))
        assertEquals(0, OddSig.axes(OddSig.of(chiral)))
    }

    @Test fun numberAndContourProperties() {
        val f = OddFeatures.byId
        val sixes = listOf(regular(6), regular(8), regular(10), regular(5))
        assertEquals(3, f["cornersEven"]!!.isolates(sixes))
        assertEquals(3, f["cornersPrime"]!!.isolates(sixes))
        assertEquals(0, f["cornersMult3"]!!.isolates(sixes))
        val mix = listOf(regular(3), regular(9), regular(6), regular(4))
        assertEquals(3, f["cornersMult3"]!!.isolates(mix))
        val circle = OdFig(listOf(OddBuild.disc(Pt(0.0, 0.0), 0.9)))
        assertEquals(3, f["curved"]!!.isolates(listOf(circle, circle, circle, regular(3))))
        val rect = OdFig(listOf(poly(listOf(Pt(-.8, -.5), Pt(.8, -.5), Pt(.8, .5), Pt(-.8, .5)))))
        val quad = OdFig(listOf(poly(listOf(Pt(-.8, -.5), Pt(.6, -.3), Pt(.9, .5), Pt(-.4, .7)))))
        assertEquals(3, f["hasParallel"]!!.isolates(listOf(rect, rect, rect, quad)))
        val dent = OdFig(listOf(poly(listOf(Pt(0.9, 0.0), Pt(0.0, 0.2), Pt(-0.9, 0.0), Pt(0.0, 0.9)))))
        assertEquals(3, f["convex"]!!.isolates(listOf(regular(5), regular(6), regular(7), dent)))
    }

    @Test fun holesAreComputedFromParts() {
        fun withHoles(k: Int) = OdFig(listOf(OddBuild.disc(Pt(0.0, 0.0), 0.9)) + List(k) { OddBuild.disc(Pt(-0.4 + 0.3 * it, 0.0), 0.1, C_HOLE, ROLE_INNER) })
        assertEquals(2, OddFeatures.byId["holes"]!!.isolates(listOf(withHoles(3), withHoles(3), withHoles(2), withHoles(3))))
    }

    @Test fun topologyIsComputedByGraphMaths() {
        val sq = listOf(Pt(-.5, -.5), Pt(.5, -.5), Pt(.5, .5), Pt(-.5, .5))
        val cycle = graphFig(sq, listOf(0 to 1, 1 to 2, 2 to 3, 3 to 0))
        val path = graphFig(sq, listOf(0 to 1, 1 to 2, 2 to 3))
        val bow = graphFig(sq, listOf(0 to 2, 1 to 3))
        val two = graphFig(sq, listOf(0 to 1, 2 to 3))
        assertEquals(1, OddFeatures.cyclomatic(cycle)); assertEquals(0, OddFeatures.cyclomatic(path))
        assertEquals(1, OddFeatures.crossings(bow)); assertEquals(0, OddFeatures.crossings(cycle))
        assertEquals(1, OddFeatures.regions(bow)); assertEquals(1, OddFeatures.regions(cycle)); assertEquals(0, OddFeatures.regions(path))
        assertEquals(2, OddFeatures.components(two)); assertEquals(1, OddFeatures.components(path))
        val withDiagonals = graphFig(sq, listOf(0 to 1, 1 to 2, 2 to 3, 3 to 0, 0 to 2, 1 to 3))
        assertEquals(4, OddFeatures.regions(withDiagonals))
    }

    @Test fun circularOrderAndColourRelations() {
        fun ring(order: List<Int>, ph: Double) = OdFig(listOf(OddBuild.disc(Pt(0.0, 0.0), 0.3)) + order.mapIndexed { q, id ->
            OddBuild.marker(listOf(0, 1, 2, 4)[id % 4], 0.7, ph + 2 * PI * q / order.size, 0.12, id)
        })
        val o = listOf(0, 1, 2, 3, 4)
        val figs = listOf(ring(o, 0.0), ring(o.drop(2) + o.take(2), 1.1), ring(o.drop(4) + o.take(4), 2.0), ring(o.reversed(), 0.3))
        assertEquals(3, OddFeatures.byId["ringOrder"]!!.isolates(figs))
        assertEquals(-1, OddFeatures.byId["ringOrderMirror"]!!.isolates(figs))
        fun beads(c: List<Int>) = OdFig(c.mapIndexed { q, k -> OddBuild.dot(Pt(0.7 * Math.cos(2 * PI * q / c.size), 0.7 * Math.sin(2 * PI * q / c.size)), 0.1, k, ROLE_MARK) })
        val opp = listOf(beads(listOf(0, 1, 2, 0, 1, 2)), beads(listOf(3, 4, 5, 3, 4, 5)), beads(listOf(1, 1, 2, 1, 1, 2)), beads(listOf(0, 1, 2, 1, 0, 2)))
        assertEquals(3, OddFeatures.byId["oppositeEqual"]!!.isolates(opp))
    }

    // ---- ambiguity validator -----------------------------------------------------------------------------------------------------

    private fun draft(figs: List<OdFig>, feature: String) = OddDraft(figs, OddRule("x"), feature, CAT_CONTOUR, 0, FOCUS_MAIN)

    @Test fun validatorRejectsAlternativeRuleThatPicksAnotherFigure() {
        val irregular = OdFig(listOf(poly(reg(6, 0.9).mapIndexed { i, p -> if (i == 0) Pt(p.x * 0.7, p.y * 0.7) else p })))
        val figs = listOf(regular(3), regular(6), regular(6, 0.2), irregular)
        // "equilateral" singles out figure 3, but the corner count singles out figure 0
        val (_, why) = OddGenerator.check(figs, 3, draft(figs, "equilateral"))
        assertTrue(why.toString(), why!!.startsWith("alternative rule"))
    }

    @Test fun validatorRejectsDecorativeGiveaways() {
        val figs = listOf(regular(5), regular(5, 0.3), regular(5, 0.6), regular(6)).mapIndexed { i, f -> f.withLook(hue = if (i == 3) 1 else 0) }
        val why = OddGenerator.check(figs, 3, draft(figs, "corners")).second
        assertTrue(why.toString(), why!!.contains("decorative"))
    }

    @Test fun validatorRejectsWrongIntendedFeature() {
        val figs = listOf(regular(4), regular(6), regular(5), regular(8))
        assertTrue(OddGenerator.check(figs, 3, draft(figs, "cornersEven")).second!!.contains("does not single out"))
    }

    @Test fun validatorAcceptsCleanTask() {
        val figs = listOf(regular(4), regular(8), regular(10), regular(5)).mapIndexed { i, f -> f.withLook(hue = i % 2) }
        assertNull(OddGenerator.check(figs, 3, draft(figs, "cornersEven")).second)
    }

    // ---- hints, explanation, state -------------------------------------------------------------------------------------------------

    @Test fun hintsGetMoreSpecificAndNeverRevealTheAnswer() {
        var g = OddGame.start(tasks[12])
        assertNull(g.lastHint)
        g = g.hint(); assertEquals(1, g.lastHint!!.level); assertNull(g.lastHint!!.group); assertNull(g.lastHint!!.focus)
        g = g.hint(); assertNotNull(g.lastHint!!.group); assertNull(g.lastHint!!.focus)
        g = g.hint(); assertNotNull(g.lastHint!!.focus)
        val before = g.hintsUsed
        val over = g.hint()
        assertEquals(before, over.hintsUsed); assertEquals(HintDenial.LIMIT, over.denial)
        assertFalse(over.solved); assertTrue(over.wrong.isEmpty())
    }

    @Test fun deniedHintIsNotSpent() {
        val deny = object : HintPermit { override fun allow(request: HintRequest) = false }
        val g = OddGame.start(tasks[0]).hint(deny)
        assertEquals(0, g.hintsUsed); assertEquals(HintDenial.NOT_PERMITTED, g.denial)
    }

    @Test fun choosingAndRestart() {
        val t = tasks[3]
        var g = OddGame.start(t).hint()
        val wrongPick = (0..3).first { it != t.answer }
        g = g.choose(wrongPick)!!
        assertNull(g.choose(wrongPick)); assertFalse(g.solved)
        g = g.restart(); assertTrue(g.wrong.isEmpty()); assertEquals(1, g.hintsUsed)
        g = g.choose(t.answer)!!
        assertTrue(g.solved); assertNull(g.choose(0)); assertEquals(HintDenial.SOLVED, g.hint().denial)
    }

    @Test fun saveAndRestore() {
        val t = tasks[7]
        val g = OddGame.start(t).hint().hint().choose((0..3).first { it != t.answer })!!
        val r = OddGame.restore(t, g.encode())!!
        assertEquals(g.encode(), r.encode()); assertEquals(2, r.hintsUsed)
        assertNull(OddGame.restore(t, "od0|${t.id}|0|0|"))
        assertNull(OddGame.restore(t, "od1|OTHER|0|0|"))
        assertNull(OddGame.restore(t, "od1|${t.id}|9|0|"))
        assertNull(OddGame.restore(t, "od1|${t.id}|0|0|${t.answer}"))
        assertNull(OddGame.restore(t, null))
    }

    @Test fun explanationComesFromTheModel() {
        for (t in tasks) assertEquals(t.rule, OddGame.start(t).explanation())
        val holes = tasks.first { it.rule.kind == "holes" }.rule
        assertEquals(2, holes.a); assertEquals(0, holes.b)
        val rep = OddDebug.report(tasks[0])
        assertTrue(rep.contains("seed=") && rep.contains("alt-rule check") && rep.contains("difficulty est="))
    }

    @Test fun everyRuleHasExplanationInAllSevenLanguages() {
        val res = File("src/main/res")
        if (!res.exists()) return
        for (dir in listOf("values", "values-uk", "values-ru", "values-it", "values-es", "values-de", "values-fr")) {
            val xml = File(res, "$dir/strings.xml").readText()
            for (k in OddKinds.ruleKinds) assertTrue("$dir odd_x_$k", xml.contains("name=\"odd_x_$k\""))
            for (k in listOf("vtm_odd_v2", "odd_q", "odd_h1", "odd_h3", "odd_pattern")) assertTrue("$dir $k", xml.contains("name=\"$k\""))
        }
    }

    // ---- performance -----------------------------------------------------------------------------------------------------------------

    @Test fun generationIsFastAndCancellable() {
        val t0 = System.nanoTime()
        for (s in OddCatalog.specs) OddGenerator.generate(s)
        assertTrue("catalog generation ${(System.nanoTime() - t0) / 1_000_000} ms", (System.nanoTime() - t0) / 1_000_000 < 8_000)
        val b = SearchBudget(10_000, 1_000)
        b.cancel()
        assertNull(OddGenerator.generate(OddCatalog.specs[0], b))
        assertNull(OddGenerator.generate(OddCatalog.specs[0], SearchBudget(0, 1_000)))
    }

    @Test fun nextServesVariety() {
        val seen = ArrayList<String>()
        repeat(5) { OddCatalog.next(3, seen)?.let { seen += it.id } }
        assertEquals(5, seen.toSet().size)
        val kinds = seen.map { OddCatalog.spec(it)!!.kind }
        assertTrue(kinds.zipWithNext().all { it.first != it.second })
    }
}
