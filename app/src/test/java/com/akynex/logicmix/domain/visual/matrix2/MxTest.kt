package com.akynex.logicmix.domain.visual.matrix2

import com.akynex.logicmix.domain.hint.HintDenial
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MxTest {
    private val tasks get() = MxCatalog.tasks

    @Test fun fiftyUniqueTasksTenPerLevel() {
        assertEquals(50, tasks.size)
        assertEquals(50, tasks.map { it.id }.toSet().size)
        assertEquals(50, tasks.map { it.fingerprint() }.toSet().size)
        for (level in 1..5) assertEquals(10, tasks.count { it.level == level })
        assertEquals(listOf(4, 5, 6, 8, 10), (1..5).map { l -> tasks.first { it.level == l }.options.size })
        assertEquals(setOf(2, 3), tasks.map { it.n }.toSet())
    }

    @Test fun everyTaskPassesTheIndependentValidatorWithOneRightOption() {
        for (t in tasks) assertEquals(t.id, emptyList<String>(), MxValidator.problems(t))
    }

    @Test fun allSixFamiliesAndAtLeastFifteenPatternTypesAreUsedOrAvailable() {
        assertEquals(6, tasks.map { it.family }.toSet().size)
        assertEquals(6, MxCatalog.demos.map { it.family }.toSet().size)
        assertTrue(MxPattern.entries.size >= 15)
        assertTrue("used ${tasks.flatMap { it.rules }.toSet().size}", tasks.flatMap { it.rules }.toSet().size >= 15)
    }

    @Test fun generationIsDeterministic() {
        val a = MxGenerator.generate(3, MxFamily.M2_RINGS, 77, "x")
        val b = MxGenerator.generate(3, MxFamily.M2_RINGS, 77, "x")
        assertEquals(a?.fingerprint(), b?.fingerprint()); assertEquals(a?.options, b?.options)
    }

    @Test fun validatorRejectsABrokenTask() {
        val t = tasks.first { it.level == 3 }
        val wrongAnswer = (t.options.indices - t.answer).first()
        val bad = MxTask(t.id, t.level, t.family, t.n, t.grid, t.rules, t.options, wrongAnswer, t.seed)
        assertTrue(MxValidator.problems(bad).isNotEmpty())
        val dup = MxTask(t.id, t.level, t.family, t.n, t.grid, t.rules, t.options.dropLast(1) + t.options[0], t.answer, t.seed)
        assertTrue(MxValidator.problems(dup).isNotEmpty())
    }

    @Test fun twoAttemptsThenLossAndNoThirdTry() {
        val t = tasks.first { it.level == 2 }
        val wrong = t.options.indices.filter { it != t.answer }
        var g = MxGame.start(t)
        g = g.choose(wrong[0])!!
        assertEquals(1, g.attemptsLeft)
        assertNull("same wrong option twice", g.choose(wrong[0]))
        g = g.choose(wrong[1])!!
        assertTrue(g.lost); assertEquals(0.0, g.rewardFactor, 0.0)
        assertNull(g.choose(t.answer)); assertEquals(0, g.restart().attemptsLeft)
    }

    @Test fun secondTryRewardsLessAndFirstTryRewardsFully() {
        val t = tasks.first { it.level == 1 }
        assertEquals(1.0, MxGame.start(t).choose(t.answer)!!.rewardFactor, 0.0)
        val w = t.options.indices.first { it != t.answer }
        assertEquals(MxGame.SECOND_TRY_REWARD, MxGame.start(t).choose(w)!!.choose(t.answer)!!.rewardFactor, 0.0)
    }

    @Test fun threeHintsThenDeniedAndHintsNeverNameTheOption() {
        val t = tasks.first { it.level == 5 }
        var g = MxGame.start(t)
        repeat(3) { g = g.hint() }
        assertEquals(3, g.hintsUsed)
        val over = g.hint(); assertEquals(3, over.hintsUsed); assertEquals(HintDenial.LIMIT, over.denial)
        assertEquals(t.rules.size, g.lastHint!!.attrs.size); assertNotNull(g.lastHint!!.kinds)
    }

    @Test fun lostGameSurvivesEncodeRestoreAndReplacementIsFresh() {
        val t = tasks.first { it.level == 4 }
        val w = t.options.indices.filter { it != t.answer }
        val g = MxGame.start(t).hint().choose(w[0])!!.choose(w[1])!!
        val back = MxGame.restore(t, g.encode())!!
        assertTrue(back.lost); assertEquals(1, back.hintsUsed)
        val next = MxCatalog.replacement(t.level, setOf(t.id))
        assertEquals(t.level, next.level); assertTrue(next.id != t.id)
        val far = MxCatalog.replacement(t.level, tasks.filter { it.level == 4 }.map { it.id }.toSet())
        assertEquals(emptyList<String>(), MxValidator.problems(far)); assertEquals(4, far.level)
    }

    @Test fun threeHundredFiftyLocalizedRepresentations() {
        val all = MxText.all(tasks)
        assertEquals(350, all.size)
        assertTrue(all.all { it.title.isNotBlank() && it.prompt.isNotBlank() && it.hints.size == 3 && it.hints.all { h -> h.isNotBlank() } })
        assertEquals(7, all.map { it.prompt }.toSet().size)
    }
}
