package com.akynex.logicmix.domain.balance

import com.akynex.logicmix.core.locale.AppLanguage
import com.akynex.logicmix.domain.arcade.ArcadeEngine
import com.akynex.logicmix.domain.arcade.ArcadeRun
import com.akynex.logicmix.domain.arcade.ArcadeStats
import com.akynex.logicmix.domain.arcade.StageReport
import com.akynex.logicmix.domain.content.CategoryAvailability
import com.akynex.logicmix.domain.content.GameCategory
import com.akynex.logicmix.domain.content.GameCategory.*
import org.junit.Assert.*
import org.junit.Test

/**
 * Проверяет фактическую цепочку, которую выполняют экраны: выбор → открытие экрана категории (slot/pin) → решение →
 * запись в историю → следующий выбор. Android-слой (PuzzleAssignments) лишь хранит DirectorState и вызывает эти функции.
 */
class DirectorIntegrationTest {
    private val refs = PuzzleCatalogIndex.all
    private fun avail(lang: AppLanguage = AppLanguage.ENGLISH) = CategoryAvailability.arcadeAvailable(lang)

    private class App(var lang: AppLanguage, var level: Int, var cats: Set<GameCategory>) {
        var state = DirectorState()
        val solved = mutableSetOf<String>()
        var xp = 0
        var xpEvents = 0
        fun ctx(weights: Map<GameCategory, Int> = emptyMap()) = SelectionContext(level, lang.tag!!, CategoryAvailability.arcadeAvailable(lang), solved, weights)

        /** Career: экран входа → экран категории (читает слот) → решение. */
        fun careerStep(weights: Map<GameCategory, Int> = emptyMap()): SelectionResult.Picked? {
            val (s1, r) = PuzzleDirector.career(state, ctx(weights), cats)
            state = s1
            val p = r as? SelectionResult.Picked ?: return null
            val (s2, screen) = PuzzleDirector.forCategory(state, p.ref.category, ctx(weights))
            state = s2
            assertEquals("экран категории обязан открыть то же задание", p.ref.id, (screen as SelectionResult.Picked).ref.id)
            solve(p.ref.id)
            return p
        }

        fun solve(id: String) {
            if (solved.add(id)) { xp += 10; xpEvents++ }
            state = PuzzleDirector.solved(state, id, level)
        }
    }

    @Test fun careerFirstTwentyLevelsAreEasyAndGentle() {
        for (level in 1..20) {
            val app = App(AppLanguage.ENGLISH, level, avail())
            repeat(40) {
                val p = app.careerStep() ?: return@repeat
                assertTrue("lvl $level ${p.ref.id}", p.ref.difficulty <= if (level <= 10) 1 else 2)
                val prof = MechanicClassification.profile(p.ref.mechanic)!!
                assertTrue("порог ${p.ref.mechanic} на уровне $level", prof.minLevel <= level)
                assertTrue(p.ref.category in avail())
            }
        }
    }

    @Test fun careerMixesCategoriesAndHighLevelsOccasionallyEasy() {
        val app = App(AppLanguage.ENGLISH, 85, avail())
        val picks = (1..200).mapNotNull { app.careerStep() }
        assertTrue(picks.map { it.ref.category }.distinct().size >= 4)
        assertTrue(picks.any { it.ref.difficulty <= 3 })
        assertTrue(picks.any { it.ref.difficulty >= 4 })
        assertTrue(picks.zipWithNext().count { (a, b) -> a.ref.category == b.ref.category } < picks.size / 2)
    }

    @Test fun unfinishedCareerPuzzleSurvivesRestartAndContinue() {
        val app = App(AppLanguage.ENGLISH, 5, avail())
        val (s, r) = PuzzleDirector.career(app.state, app.ctx(), app.cats)
        val first = (r as SelectionResult.Picked).ref.id
        // перезапуск: состояние сериализуется
        val restored = DirectorState.decode(s.encode())
        repeat(5) { // многократное «Продолжить» не меняет задание
            val (s2, again) = PuzzleDirector.career(restored, app.ctx(), app.cats)
            assertEquals(first, (again as SelectionResult.Picked).ref.id)
            assertEquals(restored.career.slot, s2.career.slot)
        }
    }

    @Test fun solvedPuzzleIsNeverPaidTwiceAndCareerMovesOn() {
        val app = App(AppLanguage.ENGLISH, 3, avail())
        val p = app.careerStep()!!
        val xp = app.xp
        app.solve(p.ref.id) // повторное событие победы / рекомпозиция
        assertEquals(xp, app.xp)
        assertEquals(1, app.xpEvents)
        val next = app.careerStep()!!
        assertNotEquals(p.ref.id, next.ref.id)
    }

    @Test fun legacyOrExternalSolveClosesSlotWithoutReplacingUnsolved() {
        val app = App(AppLanguage.ENGLISH, 4, avail())
        val id = (PuzzleDirector.career(app.state, app.ctx(), app.cats).also { app.state = it.first }.second as SelectionResult.Picked).ref.id
        app.solved += id // решено старым путём
        val (_, r) = PuzzleDirector.career(app.state, app.ctx(), app.cats)
        assertNotEquals(id, (r as SelectionResult.Picked).ref.id)
    }

    @Test fun directEntryPinsPuzzleAndChangesAfterSolve() {
        val app = App(AppLanguage.ENGLISH, 1, avail())
        val (s1, a) = PuzzleDirector.forCategory(app.state, MATCHSTICK, app.ctx())
        val (_, b) = PuzzleDirector.forCategory(s1, MATCHSTICK, app.ctx())
        assertEquals((a as SelectionResult.Picked).ref.id, (b as SelectionResult.Picked).ref.id)
        app.state = s1; app.solve(a.ref.id)
        val (_, c) = PuzzleDirector.forCategory(app.state, MATCHSTICK, app.ctx())
        assertNotEquals(a.ref.id, (c as SelectionResult.Picked).ref.id)
    }

    // ---- Arcade ----

    private class ArcadeApp(val lang: AppLanguage, cats: List<GameCategory>, seed: Long) {
        var run: ArcadeRun = ArcadeEngine.start(cats, seed)!!
        var state = DirectorState()
        val solved = mutableSetOf<String>()
        var stats = ArcadeStats()
        val seen = mutableListOf<Pair<com.akynex.logicmix.domain.arcade.ArcadeStage, PuzzleRef>>()
        fun ctx() = SelectionContext(1, lang.tag!!, CategoryAvailability.arcadeAvailable(lang), solved)

        fun step(): SelectionResult {
            val stage = run.current
            val (s, r) = PuzzleDirector.arcade(state, stage, ctx())
            state = s
            if (r !is SelectionResult.Picked) return r
            // пересоздание экрана этапа даёт то же задание
            val (s2, r2) = PuzzleDirector.arcade(state, stage, ctx())
            assertEquals(r.ref.id, (r2 as SelectionResult.Picked).ref.id)
            state = s2
            seen += stage to r.ref
            solved += r.ref.id
            state = PuzzleDirector.arcadeSolved(state, r.ref.id)
            val res = ArcadeEngine.complete(run, stats, StageReport(stage.category, 0, 0, 1000, null))
            stats = res.stats
            run = ArcadeEngine.advance(res.run)
            return r
        }
    }

    private fun arcadeRun(cats: List<GameCategory>, n: Int, lang: AppLanguage = AppLanguage.ENGLISH, seed: Long = 11): ArcadeApp {
        val a = ArcadeApp(lang, cats, seed)
        repeat(n) { if (a.step() !is SelectionResult.Picked) return a }
        return a
    }

    @Test fun arcadeOnlyAndExactlySelectedCategories() {
        for (cats in listOf(listOf(MATCHSTICK), listOf(MATCHSTICK, MINI_CROSSWORD), listOf(MATCHSTICK, MINI_CROSSWORD, VISUAL_LOGIC, NUMBER_SEQUENCE, WORD_SEARCH))) {
            val a = arcadeRun(cats, 60)
            assertEquals(60, a.seen.size)
            assertTrue(a.seen.all { it.second.category in cats })
            assertEquals(cats.toSet(), a.seen.map { it.second.category }.toSet())
        }
        val all = arcadeRun(avail().toList(), 140)
        assertEquals(avail(), all.seen.map { it.second.category }.toSet())
    }

    @Test fun arcadeUsesStageDifficultyAndStartsEasy() {
        val a = arcadeRun(listOf(MATCHSTICK, MINI_CROSSWORD), 20)
        assertTrue(a.seen.take(10).all { it.second.difficulty == 1 })
        assertTrue(a.seen.all { (st, ref) -> ref.difficulty <= maxOf(st.difficulty, 1) })
    }

    @Test fun arcadeSudokuOnlyStartsFromEasiestAvailable() {
        val a = arcadeRun(listOf(SUDOKU), 30)
        assertEquals(30, a.seen.size)
        val easiest = refs.filter { it.category == SUDOKU }.minOf { it.difficulty }
        assertEquals(easiest, a.seen.first().second.difficulty)
        assertTrue(a.seen.all { it.second.category == SUDOKU })
        assertTrue(a.seen.take(5).all { it.second.difficulty == easiest })
    }

    @Test fun arcadeNeverSelectsInactiveWordLogicMechanics() {
        val a = arcadeRun(listOf(WORD_LOGIC, MATCHSTICK), 80, AppLanguage.RUSSIAN)
        assertTrue(a.seen.all { MechanicClassification.profile(it.second.mechanic)!!.ready })
    }

    @Test fun languageLimitsAreHonoured() {
        val zh = avail(AppLanguage.CHINESE_SIMPLIFIED)
        assertFalse(WORD_SEARCH in zh && refs.none { it.category == WORD_SEARCH && it.languages?.contains("zh-CN") != false })
        val a = arcadeRun(zh.toList(), 60, AppLanguage.CHINESE_SIMPLIFIED)
        assertTrue(a.seen.all { (it.second.languages == null || "zh-CN" in it.second.languages!!) })
        // смена языка пересчитывает пул, решённое не теряется
        val app = App(AppLanguage.RUSSIAN, 30, avail(AppLanguage.RUSSIAN))
        repeat(15) { app.careerStep() }
        val before = app.solved.toSet()
        app.lang = AppLanguage.GERMAN
        app.cats = avail(AppLanguage.GERMAN)
        repeat(15) {
            val p = app.careerStep() ?: return@repeat
            assertTrue(p.ref.languages == null || "de" in p.ref.languages!!)
        }
        assertTrue(app.solved.containsAll(before))
    }

    @Test fun noCategoriesAndNoContentDoNotTouchProgress() {
        val app = App(AppLanguage.ENGLISH, 10, emptySet())
        val (s, r) = PuzzleDirector.career(app.state, app.ctx(), emptySet())
        assertEquals(SelectionResult.NoCategories, r)
        assertNull(s.career.slot)
        assertEquals(0, app.xp)
        val none = SelectionContext(10, "en", avail(), emptySet(), catalog = emptyList())
        val (_, r2) = PuzzleDirector.career(DirectorState(), none, avail())
        assertEquals(SelectionResult.NoContent, r2)
        val a = ArcadeApp(AppLanguage.ENGLISH, listOf(MATCHSTICK), 3)
        val (_, r3) = PuzzleDirector.arcade(a.state, a.run.current, none)
        assertEquals(SelectionResult.NoContent, r3)
    }

    @Test fun exhaustedPoolRepeatsOldestFirstWithoutRaisingDifficulty() {
        val total = refs.count { it.category == MATCHSTICK && it.difficulty == 1 }
        val a = arcadeRun(listOf(MATCHSTICK), 60)
        assertEquals(60, a.seen.size)
        val firstWave = a.seen.take(minOf(total, 60)).map { it.second.id }
        assertEquals("до исчерпания повторов нет", firstWave.size, firstWave.distinct().size)
    }

    @Test fun arcadePacingIsSlow() {
        val a = arcadeRun(listOf(MATCHSTICK, NUMBER_SEQUENCE, VISUAL_LOGIC, MINI_CROSSWORD), 30)
        // после 30 решённых заданий нет ни D3, ни D4 (D2 допустим только редко)
        assertTrue(a.seen.all { it.second.difficulty <= 2 })
    }

    @Test fun directorStateSurvivesRestartInArcade() {
        val a = ArcadeApp(AppLanguage.ENGLISH, listOf(MATCHSTICK, MINI_CROSSWORD), 5)
        val stage = a.run.current
        val (s, r) = PuzzleDirector.arcade(a.state, stage, a.ctx())
        val restored = DirectorState.decode(s.encode())
        val (_, r2) = PuzzleDirector.arcade(restored, stage, a.ctx())
        assertEquals((r as SelectionResult.Picked).ref.id, (r2 as SelectionResult.Picked).ref.id)
    }

    @Test fun weightsReallyChangeCareerMix() {
        fun share(w: Map<GameCategory, Int>): Double {
            var hits = 0; var n = 0
            for (seed in 1..6) {
                val app = App(AppLanguage.ENGLISH, 40 + seed, avail())
                repeat(60) { app.careerStep(w)?.let { n++; if (it.ref.category == SUDOKU) hits++ } }
            }
            return hits.toDouble() / n
        }
        assertTrue(share(mapOf(SUDOKU to 25)) > share(emptyMap()))
    }

    @Test fun statisticalSimulationTenThousandPicks() {
        val rnd = java.util.Random(2024)
        var picks = 0
        val byDiff = IntArray(6)
        val byCat = HashMap<GameCategory, Int>()
        var maxJump = 0
        var seedN = 0
        while (picks < 10_000) {
            val lang = AppLanguage.entries.filter { it != AppLanguage.SYSTEM }[rnd.nextInt(8)]
            val level = 1 + rnd.nextInt(99)
            if (rnd.nextBoolean()) {
                val app = App(lang, level, CategoryAvailability.arcadeAvailable(lang))
                var prev = 0
                repeat(100) {
                    val p = app.careerStep() ?: return@repeat
                    picks++; byDiff[p.ref.difficulty]++; byCat.merge(p.ref.category, 1, Int::plus)
                    if (prev > 0) maxJump = maxOf(maxJump, p.ref.difficulty - prev)
                    prev = p.ref.difficulty
                    if (level <= 20) assertTrue(p.ref.difficulty <= 2)
                }
            } else {
                val av = CategoryAvailability.arcadeAvailable(lang).toList().shuffled(java.util.Random(rnd.nextLong()).let { kotlin.random.Random(it.nextLong()) })
                val cats = av.take(1 + rnd.nextInt(av.size))
                val a = arcadeRun(cats, 100, lang, ++seedN * 31L)
                a.seen.forEach { (_, ref) ->
                    picks++; byDiff[ref.difficulty]++; byCat.merge(ref.category, 1, Int::plus)
                    assertTrue(ref.category in cats)
                }
            }
        }
        println("SIM picks=$picks diff=${byDiff.toList()} cats=$byCat maxJump=$maxJump")
        assertTrue(byDiff[1] > 0 && byDiff[2] > 0)
    }
}
