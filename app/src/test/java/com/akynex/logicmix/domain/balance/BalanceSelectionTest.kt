package com.akynex.logicmix.domain.balance

import com.akynex.logicmix.domain.arcade.ArcadeEngine
import com.akynex.logicmix.domain.content.GameCategory
import com.akynex.logicmix.domain.content.GameCategory.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class BalanceSelectionTest {
    private val catalog = PuzzleCatalogIndex.all
    private val allCats = GameCategory.arcade.toSet()
    private val en = "en"

    private fun req(level: Int, cats: Set<GameCategory> = allCats, lang: String = en, avail: Set<GameCategory> = allCats, h: SelectionHistory = SelectionHistory(), w: Map<GameCategory, Int> = emptyMap(), mode: SelectionMode = SelectionMode.CAREER, shift: Int = 0) =
        SelectionRequest(mode, level, cats, w, lang, avail, h, shift)

    /** Выдаёт n заданий подряд, каждое «решается»; возвращает выбранные. */
    private fun run(n: Int, first: SelectionRequest, seed: Long, cat: List<PuzzleRef> = catalog): List<SelectionResult.Picked> {
        val rnd = Random(seed)
        var h = first.history
        val out = ArrayList<SelectionResult.Picked>()
        repeat(n) {
            val r = PuzzleSelectionEngine.select(first.copy(history = h), cat, rnd)
            if (r !is SelectionResult.Picked) return out
            out += r
            h = r.history.solved(r.ref.id)
        }
        return out
    }

    @Test fun catalogIsConsistent() {
        assertEquals(408, PuzzleCatalogIndex.numberLogic.size)
        assertEquals(catalog.size, catalog.map { it.id }.distinct().size)
        for (r in catalog) {
            val p = MechanicClassification.profile(r.mechanic)!!
            assertTrue(r.id, r.difficulty in p.minD..p.maxD)
        }
        assertTrue(catalog.none { MechanicClassification.profile(it.mechanic)!!.ready.not() })
    }

    @Test fun approvedRangesAreRespected() {
        fun range(k: String) = MechanicClassification.profile(k)!!.let { it.minD..it.maxD }
        assertEquals(1..2, range("num.sequence")); assertEquals(1..4, range("num.water_jugs")); assertEquals(1..3, range("num.pyramid"))
        assertEquals(1..4, range("num.balance")); assertEquals(2..4, range("num.counterfeit")); assertEquals(2..4, range("num.maze"))
        assertEquals(2..4, range("num.hourglass")); assertEquals(2..4, range("num.magic_square")); assertEquals(3..5, range("num.bridge_torch"))
        assertEquals(4..5, range("num.hashi")); assertEquals(4..5, range("num.kakuro")); assertEquals(4..5, range("num.cryptarithm"))
    }

    @Test fun careerTableMatchesSpecAndIsProtectedForBeginners() {
        for (l in 1..10) assertArrayEquals(doubleArrayOf(1.0, 0.0, 0.0, 0.0, 0.0), BalanceConfig.careerDistribution(l), 1e-9)
        for (l in 11..20) { val d = BalanceConfig.careerDistribution(l); assertEquals(0.8, d[0], 1e-9); assertEquals(0.2, d[1], 1e-9) }
        assertEquals(0.5, BalanceConfig.careerDistribution(25)[0], 1e-9)
        assertEquals(0.40, BalanceConfig.careerDistribution(95)[4], 1e-9)
        for (l in 1..120) assertEquals(1.0, BalanceConfig.careerDistribution(l).sum(), 1e-9)
    }

    @Test fun difficultyShareChangesGraduallyWithoutJumps() {
        for (l in 11..99) {
            val a = BalanceConfig.careerDistribution(l); val b = BalanceConfig.careerDistribution(l + 1)
            val dist = a.indices.sumOf { Math.abs(a[it] - b[it]) } / 2
            assertTrue("level $l jump $dist", dist <= 0.12)
        }
        val avg = (1..99).map { l -> BalanceConfig.careerDistribution(l).withIndex().sumOf { (i, p) -> (i + 1) * p } }
        for (i in 1 until avg.size) assertTrue("avg drop at ${i + 1}", avg[i] >= avg[i - 1] - 1e-9)
    }

    @Test fun firstTwentyLevelsNeverGetHardPuzzles() {
        for (level in 1..20) {
            val picks = run(150, req(level), 100L + level)
            assertTrue(picks.isNotEmpty())
            val max = picks.maxOf { it.ref.difficulty }
            assertTrue("level $level max D$max", max <= if (level <= 10) 1 else 2)
            assertTrue(picks.none { MechanicClassification.profile(it.ref.mechanic)!!.mastery >= 4 })
        }
    }

    @Test fun userDifficultyShiftCannotBreakBeginnerProtection() {
        for (level in 1..20) for (shift in listOf(-1, 1)) {
            val picks = run(80, req(level, shift = shift), 7L + level)
            assertTrue(picks.maxOf { it.ref.difficulty } <= (if (level <= 10) 1 else 2))
        }
    }

    @Test fun hardMechanicsOnlyAppearAfterTheirMinimumLevel() {
        for (level in listOf(5, 20, 30, 40, 50, 60, 70)) {
            run(200, req(level), level.toLong()).forEach {
                val p = MechanicClassification.profile(it.ref.mechanic)!!
                assertTrue("${p.key} at $level", p.minLevel <= level)
            }
        }
        assertTrue(run(300, req(95), 3).any { it.ref.mechanic == "num.kakuro" || it.ref.mechanic == "num.hashi" })
    }

    @Test fun firstEncounterUsesTheMostAccessiblePuzzleOfTheMechanic() {
        val firsts = (1..40).flatMap { s -> run(60, req(70), s.toLong()).filter { it.firstEncounter } }
        assertTrue(firsts.isNotEmpty())
        for (f in firsts) {
            val easiest = catalog.filter { it.mechanic == f.ref.mechanic }.minOf { it.difficulty }
            assertEquals(f.ref.mechanic, easiest, f.ref.difficulty)
        }
    }

    @Test fun arcadeUsesOnlySelectedCategories() {
        for (sel in listOf(setOf(MATCHSTICK), setOf(MATCHSTICK, MINI_CROSSWORD), setOf(MATCHSTICK, MINI_CROSSWORD, SUDOKU, VISUAL_LOGIC, WORD_SEARCH), allCats)) {
            val picks = run(300, req(60, sel, mode = SelectionMode.ARCADE), sel.size.toLong())
            assertEquals(300, picks.size)
            assertTrue(picks.all { it.ref.category in sel })
            assertEquals(sel, picks.map { it.ref.category }.toSet())
        }
    }

    @Test fun emptySelectionOrUnavailableCategoriesGiveNoSession() {
        assertEquals(SelectionResult.NoCategories, PuzzleSelectionEngine.select(req(5, emptySet()), catalog, Random(1)))
        assertEquals(SelectionResult.NoCategories, PuzzleSelectionEngine.select(req(5, setOf(MINI_CROSSWORD), "zh-CN", avail = allCats - MINI_CROSSWORD), catalog, Random(1)))
        assertEquals(SelectionResult.NoCategories, PuzzleSelectionEngine.select(req(5, setOf(MECHANIC_LOGIC, LOGIC_QUEST)), catalog, Random(1)))
    }

    @Test fun missingLanguagePackIsNeverReplacedByEnglish() {
        val zh = run(200, req(60, lang = "zh-CN", avail = allCats - setOf(MINI_CROSSWORD, WORD_SEARCH)), 1)
        assertTrue(zh.none { it.ref.category == WORD_LOGIC || it.ref.category == MINI_CROSSWORD || it.ref.category == WORD_SEARCH })
        assertEquals(SelectionResult.NoContent, PuzzleSelectionEngine.select(req(10, setOf(WORD_LOGIC), "zh-CN"), catalog, Random(1)))
        val it = run(200, req(20, lang = "it"), 2)
        assertTrue(it.none { p -> p.ref.category == WORD_LOGIC })
        assertTrue(it.all { p -> p.ref.languages?.contains("it") != false })
    }

    @Test fun inactiveWordLogicMechanicsAreNeverSelected() {
        val fake = catalog + MechanicClassification.profiles.filter { !it.ready }.mapIndexed { i, p -> PuzzleRef("fake-$i", p.category, p.key, 1, null) }
        val picks = run(400, req(99), 5, fake)
        assertTrue(picks.none { it.ref.id.startsWith("fake-") })
    }

    @Test fun recentPuzzlesAreNotRepeatedWhileThePoolIsLargeEnough() {
        val picks = run(120, req(30), 11)
        val ids = picks.map { it.ref.id }
        for (i in ids.indices) assertFalse("repeat at $i", ids.subList(maxOf(0, i - 30), i).contains(ids[i]))
    }

    @Test fun categoryIsRarelyRepeatedInARow() {
        val cats = run(1000, req(30), 13).map { it.ref.category }
        val sameRun = (1 until cats.size).count { cats[it] == cats[it - 1] }
        assertTrue("same-in-a-row $sameRun", sameRun < 150)
    }

    @Test fun exhaustedPoolRepeatsOldestFirstWithoutRaisingDifficulty() {
        val small = catalog.filter { it.category == SUDOKU && it.difficulty == 2 }.take(5) + catalog.filter { it.category == SUDOKU && it.difficulty == 4 }.take(3)
        val picks = run(30, req(25, setOf(SUDOKU)), 1, small)
        assertEquals(30, picks.size)
        assertTrue(picks.any { it.repeat })
        val repeats = picks.filter { it.repeat }
        assertTrue(picks.all { it.ref.difficulty <= 3 }) // D4 вне диапазона уровня 25 и не используется для заполнения пула
        assertTrue(repeats.isNotEmpty())
        // каждое повторное задание — наиболее давно решённое среди допустимых той же сложности
        val seen = LinkedHashMap<String, Int>()
        picks.forEachIndexed { i, p ->
            if (p.repeat) {
                val sameD = seen.filterKeys { id -> small.first { it.id == id }.difficulty == p.ref.difficulty }
                assertEquals(sameD.values.min(), seen[p.ref.id])
            }
            seen[p.ref.id] = i
        }
    }

    @Test fun noContentIsReportedWhenNothingFitsTheRange() {
        val hardOnly = catalog.filter { it.mechanic == "num.kakuro" }
        assertEquals(SelectionResult.NoContent, PuzzleSelectionEngine.select(req(15, setOf(NUMBER_SEQUENCE)), hardOnly, Random(1)))
    }

    @Test fun weightsAreHonoured() {
        val picks = run(2000, req(60, setOf(MATCHSTICK, SUDOKU), w = mapOf(MATCHSTICK to 80, SUDOKU to 20)), 21)
        val m = picks.count { it.ref.category == MATCHSTICK }.toDouble() / picks.size
        assertTrue("matchstick share $m", m in 0.62..0.9)
    }

    @Test fun noSelectedCategoryIsStarved() {
        val cats = run(1500, req(70, w = mapOf(NUMBER_SEQUENCE to 100, WORD_LOGIC to 1, SUDOKU to 1)), 4).map { it.ref.category }
        for (c in setOf(NUMBER_SEQUENCE, WORD_LOGIC, SUDOKU, MATCHSTICK)) {
            var gap = 0; var max = 0
            for (x in cats) { if (x == c) gap = 0 else { gap++; max = maxOf(max, gap) } }
            assertTrue("$c gap $max", max < 120)
        }
    }

    @Test fun languageChangeRecomputesPoolAndKeepsProgress() {
        val ru = run(60, req(15, lang = "ru"), 1)
        val h = ru.last().history.solved(ru.last().ref.id)
        val de = run(60, req(15, lang = "de", h = h), 2)
        assertTrue(de.all { it.ref.languages?.contains("de") != false })
        assertTrue(ru.any { it.ref.languages?.contains("ru") == true })
        assertTrue(de.first().history.solvedIds.containsAll(h.solvedIds))
    }

    @Test fun continueDoesNotReplaceTheUnfinishedPuzzleAndSurvivesRestart() {
        val (s1, r1) = CareerPlanner.continueOrNext(CareerState(), allCats, emptyMap(), en, allCats, 0, catalog)
        val first = (r1 as SelectionResult.Picked).ref
        val restored = CareerState.decode(s1.encode())
        assertEquals(s1, restored)
        repeat(5) {
            val (s, r) = CareerPlanner.continueOrNext(restored, allCats, emptyMap(), en, allCats, 0, catalog)
            assertEquals(first.id, (r as SelectionResult.Picked).ref.id); assertEquals(restored, s)
        }
        // язык, где задание недоступно, слот заменяет
        val wl = first.copy(id = "wl-ru-01", category = WORD_LOGIC, languages = setOf("ru"))
        val st = s1.copy(slot = CareerSlot(wl.id, WORD_LOGIC, "word.classic", 1))
        val (_, r2) = CareerPlanner.continueOrNext(st, allCats, emptyMap(), "en", allCats, 0, catalog)
        assertNotEquals("wl-ru-01", (r2 as SelectionResult.Picked).ref.id)
    }

    @Test fun solvedIsIdempotentAndProgressIsNotReset() {
        val (s1, r1) = CareerPlanner.continueOrNext(CareerState(level = 7), allCats, emptyMap(), en, allCats, 0, catalog)
        val id = (r1 as SelectionResult.Picked).ref.id
        val s2 = CareerPlanner.solved(s1, id, 8)
        val s3 = CareerPlanner.solved(s2, id, 9)
        assertEquals(s2, s3)
        assertEquals(8, s3.level)
        assertTrue(id in s3.history.solvedIds)
        assertEquals(s3.history, SelectionHistory.decode(s3.history.encode()))
        assertEquals(CareerState(), CareerState.decode("broken"))
    }

    @Test fun arcadeProgressionIsIndependentRestoresAndNeverEnds() {
        val run = ArcadeEngine.start(listOf(MATCHSTICK, SUDOKU), 5L)!!
        assertEquals(1, run.progressionLevel())
        assertEquals(1, run.current.difficulty)
        assertEquals(run.current, run.copy().current) // детерминированно: пересоздание не меняет этап
        val far = run.copy(solved = 3000)
        assertTrue(far.progressionLevel() > 99)
        assertTrue(far.current.difficulty in 1..5)
        val avg = (0..2000).map { run.copy(solved = 3000, stage = it).current.difficulty }.average()
        assertTrue(avg > 3.0)
        assertEquals(1, run.copy(solved = 20).stageDifficulty())
        assertTrue((0..200).all { run.copy(solved = 20, stage = it).stageDifficulty() == 1 })
    }

    @Test fun statisticalSimulation() {
        val rnd = Random(2024)
        val ops = 12_000
        val byLevelBand = sortedMapOf<Int, IntArray>()
        val byCategory = sortedMapOf<String, Int>()
        val modes = listOf(allCats, setOf(MATCHSTICK), setOf(MATCHSTICK, MINI_CROSSWORD), setOf(NUMBER_SEQUENCE, SUDOKU, VISUAL_LOGIC, WORD_SEARCH, WORD_LOGIC))
        var done = 0
        var h = SelectionHistory()
        var jumpsOver2 = 0
        var last = 0
        while (done < ops) {
            val level = 1 + rnd.nextInt(99)
            val cats = modes[rnd.nextInt(modes.size)]
            val mode = if (rnd.nextBoolean()) SelectionMode.CAREER else SelectionMode.ARCADE
            val r = PuzzleSelectionEngine.select(req(level, cats, mode = mode, h = h), catalog, rnd) as SelectionResult.Picked
            h = r.history.solved(r.ref.id)
            if (done % 200 == 0) h = SelectionHistory()
            assertTrue(r.ref.category in cats)
            if (level <= 20) assertTrue(r.ref.difficulty <= 2)
            byLevelBand.getOrPut(level / 10 * 10) { IntArray(5) }[r.ref.difficulty - 1]++
            byCategory.merge(r.ref.category.name, 1, Int::plus)
            if (r.ref.difficulty - last > 2 && mode == SelectionMode.CAREER) jumpsOver2++
            last = r.ref.difficulty
            done++
        }
        println("SIM ops=$done")
        byLevelBand.forEach { (b, a) -> println("SIM level ${b}s: " + a.indices.joinToString { "D${it + 1}=%.1f%%".format(100.0 * a[it] / a.sum()) }) }
        println("SIM categories: $byCategory")
        assertEquals(ops, done)
    }

    @Test fun careerSequenceHasNoSharpJumps() {
        // Один непрерывный забег 1..99: средняя сложность по уровням растёт плавно, а скачки >2 ступеней отсутствуют внутри уровня.
        var h = SelectionHistory(); val rnd = Random(77)
        var prevAvg = 1.0; var worst = 0.0; val avgs = ArrayList<Double>()
        var maxStep = 0; var prev = 1
        for (level in 1..99) {
            val ds = (0 until 12).map {
                val r = PuzzleSelectionEngine.select(req(level, h = h), catalog, rnd) as SelectionResult.Picked
                h = r.history.solved(r.ref.id); r.ref.difficulty
            }
            val avg = ds.average()
            avgs += avg
            if (level >= 5) { val w = avgs.takeLast(5).average(); worst = maxOf(worst, Math.abs(w - prevAvg)); prevAvg = w }
            for (d in ds) { maxStep = maxOf(maxStep, d - prev); prev = d }
            if (level % 10 == 0) println("SIM career L$level avgD=%.2f".format(avg))
        }
        println("SIM worst avg step=%.2f, max single rise=%d".format(worst, maxStep))
        assertTrue("avg step $worst", worst < 0.4)
        assertTrue("rise $maxStep", maxStep <= BalanceConfig.MAX_STEP_UP)
    }
}
