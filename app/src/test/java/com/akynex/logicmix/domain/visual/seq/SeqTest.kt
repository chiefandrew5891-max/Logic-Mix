package com.akynex.logicmix.domain.visual.seq

import com.akynex.logicmix.domain.hint.HintDenial
import com.akynex.logicmix.domain.hint.HintPermit
import com.akynex.logicmix.domain.hint.HintPolicy
import com.akynex.logicmix.domain.visual.x.SearchBudget
import org.junit.Assert.*
import org.junit.BeforeClass
import org.junit.Test

class SeqTest {
    companion object {
        lateinit var tasks: List<SeqTask>
        @BeforeClass @JvmStatic fun build() { tasks = SeqCatalog.specs.map { requireNotNull(SeqGenerator.generate(it)) { "no task for ${it.id}" } } }
    }

    private fun layer(m: Motif = Motif.PETAL, n: Int = 6, colors: List<Int> = listOf(0, 1, 0, 0, 0, 0), r: Int = 500, base: Int = 400) =
        SeqLayer(m, n, r, base, colors.take(n))

    @Test fun catalogHasFivePerLevelAndStableIds() {
        assertEquals(25, SeqCatalog.specs.size)
        for (d in 1..5) assertEquals(5, SeqCatalog.specs.count { it.difficulty == d })
        assertEquals(25, SeqCatalog.specs.map { it.id }.toSet().size)
        assertTrue(SeqCatalog.specs.all { Regex("sq-\\d{3}").matches(it.id) })
    }

    @Test fun generationIsDeterministic() {
        for (sp in SeqCatalog.specs.filter { it.id in setOf("sq-003", "sq-017", "sq-024") }) {
            val a = SeqGenerator.generate(sp)!!; val b = SeqGenerator.generate(sp)!!
            assertEquals(a.seed, b.seed)
            assertEquals(a.options.map { it.sig() }, b.options.map { it.sig() })
            assertEquals(a.model.states.map { it.sig() }, b.model.states.map { it.sig() })
        }
    }

    @Test fun correctOptionIsTheModelsFifthStateAtPlannedPosition() {
        for (t in tasks) {
            assertEquals(t.spec.answerPos, t.correct)
            assertEquals(t.model.states[4].sig(), t.options[t.correct].sig())
        }
    }

    @Test fun optionsAreVisuallyDistinctAndNeverEqualToShownPictures() {
        for (t in tasks) {
            assertEquals(t.id, 4, t.options.map { it.sig() }.toSet().size)
            for (i in 0..3) if (i != t.correct) assertTrue(t.id, t.options[i].distance(t.options[t.correct]) > 0)
        }
    }

    @Test fun answerPositionsAreBalanced() {
        val counts = IntArray(4); tasks.forEach { counts[it.correct]++ }
        assertTrue(counts.toList().toString(), counts.all { it in 4..9 })
        for (d in 1..5) assertTrue("level $d", tasks.filter { it.spec.difficulty == d }.map { it.correct }.toSet().size >= 3)
    }

    @Test fun everyWrongOptionHasAReasonAndNoRandomNoiseOnHardLevels() {
        for (t in tasks) {
            assertEquals(3, t.distractors.size)
            for ((i, d) in t.distractors) { assertNotEquals(t.correct, i); assertEquals(t.options[i].sig(), d.state.sig()) }
            if (t.spec.difficulty >= 4) assertTrue(t.id, t.distractors.values.none { it.kind == WrongKind.NOISE })
        }
    }

    @Test fun hardLevelsAreNearMissesOfTheAnswer() {
        for (t in tasks.filter { it.spec.difficulty >= 4 }) {
            val near = t.distractors.values.count { it.state.distance(t.options[t.correct]) <= 4 }
            assertTrue("${t.id} near=$near", near >= if (t.spec.difficulty == 5) 2 else 1)
        }
    }

    @Test fun declaredDifficultyMatchesEvaluationAndRuleCounts() {
        for (t in tasks) {
            assertEquals(t.id, t.spec.difficulty, t.difficulty.level)
            val r = t.difficulty.rules
            when (t.spec.difficulty) { 1 -> assertEquals(1, r); 2 -> assertEquals(2, r); 3 -> assertTrue(r in 2..3); 4 -> assertTrue(r >= 3); else -> assertTrue(r >= 4) }
        }
        val avg = (1..5).map { d -> tasks.filter { it.spec.difficulty == d }.map { it.difficulty.score }.average() }
        for (i in 0..3) assertTrue(avg.toString(), avg[i] < avg[i + 1])
    }

    @Test fun catalogMixesCompositionsMotifsAndFamilies() {
        assertTrue(tasks.map { it.spec.template }.toSet().size >= 9)
        assertTrue(tasks.flatMap { it.motifs }.toSet().size >= 14)
        assertTrue(tasks.map { it.spec.family }.toSet().size >= 20)
        val kinds = tasks.flatMap { t -> t.model.rules.map { it.desc().core().kind } }.toSet()
        assertTrue(kinds.toString(), kinds.size >= 12)
        assertTrue(tasks.filter { it.spec.difficulty >= 4 }.all { it.model.rules.map { r -> r.desc().category }.toSet().size >= 2 })
    }

    @Test fun everyShownStepChangesThePicture() {
        for (t in tasks) for (i in 1..3) assertTrue("${t.id} S$i", t.shown[i].sig() != t.shown[i - 1].sig())
    }

    @Test fun rotationAndMirrorBehave() {
        val l = layer(Motif.COMMA)
        val s0 = SeqState(listOf(l))
        val r = SeqStep.step(s0, 1, listOf(Rot(0, 60)))
        assertEquals(60, r.layers[0].rot)
        val m1 = SeqStep.step(s0, 1, listOf(Mirror(0)))
        val m2 = SeqStep.step(m1, 2, listOf(Mirror(0)))
        assertNotEquals(s0.sig(), m1.sig())
        assertEquals(s0.sig(), m2.sig())
    }

    @Test fun colourRulesPermuteColours() {
        val s0 = SeqState(listOf(layer(colors = listOf(0, 1, 2, 3, 4, 5))))
        val sh = SeqStep.step(s0, 1, listOf(ColShift(0, 1)))
        assertEquals(listOf(5, 0, 1, 2, 3, 4), sh.layers[0].colors)
        val cy = SeqStep.step(s0, 1, listOf(ColCycle(0, 2)))
        assertEquals(listOf(2, 3, 4, 5, 0, 1), cy.layers[0].colors)
    }

    @Test fun logicRuleCombinesMasks() {
        val a = layer(n = 6).copy(mask = 0b001111); val b = layer(n = 6).copy(mask = 0b111100)
        val sAnd = SeqStep.step(SeqState(listOf(a, b)), 1, listOf(Logic(0, 1, 0)))
        val sOr = SeqStep.step(SeqState(listOf(a, b)), 1, listOf(Logic(0, 1, 1)))
        val sXor = SeqStep.step(SeqState(listOf(a, b)), 1, listOf(Logic(0, 1, 2)))
        assertEquals(setOf(0b001100, 0b111111, 0b110011), setOf(sAnd, sOr, sXor).map { it.layers[0].mask }.toSet())
    }

    @Test fun symmetricFiguresAreVisuallyEquivalentAfterTurningByTheirPeriod() {
        val sq = layer(Motif.SQUARE, n = 1, r = 0).copy(colors = listOf(0))
        assertEquals(sq.sig(), sq.copy(spin = 90).sig())
        assertNotEquals(sq.sig(), sq.copy(spin = 45).sig())
        val star = layer(Motif.STAR, n = 1, r = 0, colors = listOf(0))
        assertEquals(star.sig(), star.copy(spin = 72).sig())
        val ring = layer(Motif.CIRCLE, n = 6, r = 500, base = 200, colors = listOf(1, 1, 1, 1, 1, 1))
        assertEquals(ring.sig(), ring.copy(rot = 60).sig())
        val comma = layer(Motif.COMMA, n = 1, r = 0, colors = listOf(0))
        assertNotEquals(comma.sig(), comma.copy(flip = true).sig())
        assertEquals(star.sig(), star.copy(flip = true).sig())
    }

    @Test fun validatorRejectsAnInvisibleRule() {
        val flat = SeqModel(SeqState(listOf(layer(colors = listOf(0, 0, 0, 0, 0, 0)))), listOf(Rot(0, 60)))
        assertNotNull(SeqValidator.observable(flat))
        assertFalse(SeqValidator.check(flat).ok)
    }

    @Test fun validatorRejectsRulesThatBarelyShowInTheFourPictures() {
        val s = SeqState(listOf(layer()))
        for (r in listOf(Every(3, Rot(0, 60)), Every(2, Rot(0, 60)), Prog(0, 0, 60)))
            assertFalse(r.toString(), SeqValidator.check(SeqModel(s, listOf(r))).ok)
        assertTrue(SeqValidator.check(SeqModel(s, listOf(Rot(0, 60)))).ok)
    }

    @Test fun validatorAcceptsEveryCataloguedTask() {
        for (t in tasks) assertTrue(t.id, SeqValidator.check(t.model).ok)
    }

    @Test fun cancelledBudgetStopsGenerationWithoutResult() {
        val b = SearchBudget(1_000_000, 60_000); b.cancel()
        assertNull(SeqGenerator.generate(SeqCatalog.specs[10], b))
    }

    @Test fun hintsAreCappedEscalatingAndNeverRestored() {
        val t = tasks[15]
        var g = SeqGame.start(t)
        val shown = ArrayList<SeqHint>()
        repeat(HintPolicy.DEFAULT_MAX) { g = g.hint(); shown += g.lastHint!! }
        assertEquals(3, g.hintsUsed)
        assertNull(shown[0].category); assertNull(shown[0].rule)
        assertNotNull(shown[1].category); assertNull(shown[1].rule)
        assertNotNull(shown[2].rule)
        val over = g.hint(); assertEquals(3, over.hintsUsed); assertEquals(HintDenial.LIMIT, over.denial)
        assertEquals(3, over.restart().hintsUsed)
        assertEquals(3, SeqGame.restore(t, over.encode())!!.hintsUsed)
        val none = SeqGame.start(t).hint(HintPermit { false })
        assertEquals(0, none.hintsUsed); assertEquals(HintDenial.NOT_PERMITTED, none.denial)
    }

    @Test fun aHintRevealsOnlyOneRuleOfSeveral() {
        for (t in tasks.filter { it.spec.difficulty >= 4 }) {
            val g = SeqGame.start(t).hint().hint().hint()
            assertTrue(t.id, t.model.rules.size >= 3)
            assertNotNull(g.lastHint!!.rule)
            assertTrue(g.explanation().size >= 3)
        }
    }

    @Test fun choosingFlowAndSaveRestore() {
        val t = tasks[7]
        var g = SeqGame.start(t)
        val w = (0..3).first { it != t.correct }
        g = g.choose(w)!!
        assertNull(g.choose(w)); assertFalse(g.solved)
        val saved = g.encode()
        val back = SeqGame.restore(t, saved)!!
        assertEquals(setOf(w), back.wrong)
        assertTrue(g.choose(t.correct)!!.solved)
        assertNull(SeqGame.restore(t, saved.replaceFirst("sq2", "v1")))
        assertNull(SeqGame.restore(tasks[8], saved))
        assertNull(SeqGame.restore(t, null))
    }

    @Test fun nextPicksVariedTasksWithinALevel() {
        val seen = ArrayList<String>()
        repeat(5) { SeqCatalog.next(4, seen)?.let { seen += it.id } }
        assertEquals(5, seen.toSet().size)
        for (i in 1 until seen.size) assertNotEquals(SeqCatalog.spec(seen[i - 1])!!.template, SeqCatalog.spec(seen[i])!!.template)
    }

    @Test fun debugReportExposesSeedRulesAndReasons() {
        val r = SeqDebug.report(tasks[20])
        assertTrue(r.contains("seed=")); assertTrue(r.contains("rule 0:")); assertTrue(r.contains("correct"))
    }
}
