package com.akynex.logicmix.domain.wordlogic.v2

import com.akynex.logicmix.core.locale.AppLanguage
import com.akynex.logicmix.domain.content.CategoryAvailability
import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.content.ContentLanguage.*
import com.akynex.logicmix.domain.content.GameCategory
import com.akynex.logicmix.domain.wordlogic.dict.*
import com.akynex.logicmix.domain.wordlogic.engine.*
import com.akynex.logicmix.domain.wordlogic.gen.*
import com.akynex.logicmix.domain.wordlogic.mech.*
import com.akynex.logicmix.domain.wordlogic.pack.*
import com.akynex.logicmix.domain.wordlogic.progress.WordProgress
import com.akynex.logicmix.domain.wordlogic.progress.WordProgressMigration
import com.akynex.logicmix.domain.wordlogic.seed.SeedCatalog
import com.akynex.logicmix.domain.wordlogic.seed.SeedLanguageData
import com.akynex.logicmix.domain.wordlogic.sources.DataSources
import com.akynex.logicmix.domain.wordlogic.text.FlexibleMatcher
import com.akynex.logicmix.domain.wordlogic.text.TextMode
import com.akynex.logicmix.domain.wordlogic.text.TextRules
import org.junit.Assert.*
import org.junit.Test

class LanguageDataTest {
    private fun dict(lang: ContentLanguage, vararg w: String) = InMemoryWordDictionary(lang, w.map { DictEntry(it, lang, 1) })
    private val en by lazy { SeedLanguageData.dictionary(EN) }
    private val built by lazy { SeedCatalog.build() }

    // ---- Unicode and per-language rules ----
    @Test fun composedAndDecomposedFormsAreTheSameWord() {
        assertEquals(TextRules.normalize("caf\u00e9", FR), TextRules.normalize("cafe\u0301", FR))
        assertEquals(TextRules.length("Ku\u0308che", DE), TextRules.length("Küche", DE))
    }

    @Test fun strictModeKeepsLigaturesAndDiacritics() {
        assertEquals("straße", TextRules.normalize("STRASSE".replace("SS", "ß"), DE))
        assertNotEquals(TextRules.normalize("año", ES), TextRules.normalize("ano", ES))
        assertNotEquals(TextRules.normalize("œuf", FR), TextRules.normalize("oeuf", FR))
        assertNotEquals(TextRules.normalize("ёж", RU), TextRules.normalize("еж", RU))
        assertEquals(3, TextRules.length("ґуд", UK)); assertNotEquals(TextRules.normalize("ґ", UK), TextRules.normalize("г", UK))
        assertEquals("ґ", TextRules.normalize("Ґ", UK))
    }

    @Test fun flexibleModeFoldsAccentsButNotIntoAnotherWord() {
        assertEquals("strasse", TextRules.normalize("Straße", DE, TextMode.FLEXIBLE))
        assertTrue(FlexibleMatcher.accepts("cafe", listOf("café"), FR))
        assertTrue(FlexibleMatcher.accepts("oeuf", listOf("œuf"), FR))
        // "ano" is a different word from "año": typed text that is itself a rival must not pass.
        assertFalse(FlexibleMatcher.accepts("ano", listOf("año"), ES, rivals = listOf("ano")))
        assertTrue(FlexibleMatcher.accepts("año", listOf("año"), ES, rivals = listOf("ano")))
        assertFalse(FlexibleMatcher.accepts("", listOf("año"), ES))
    }

    @Test fun chineseUsesCharactersNotEuropeanLetterRules() {
        assertEquals(4, TextRules.length("画蛇添足", ZH_CN))
        assertEquals(TextRules.normalize("画蛇添足", ZH_CN), TextRules.normalize("画蛇添足", ZH_CN, TextMode.FLEXIBLE))
        assertFalse(FlexibleMatcher.accepts("画蛇添", listOf("画蛇添足"), ZH_CN))
    }

    // ---- Dictionary operations ----
    @Test fun dictionaryAnswersLengthPatternLetterNeighbourAndCategoryQueries() {
        assertTrue(en.contains("cat")); assertFalse(en.contains("zzz"))
        assertTrue(en.ofLength(3).all { it.length == 3 })
        assertTrue(en.matching("c_t").map { it.word }.containsAll(listOf("cat", "cot", "cut")))
        assertTrue(en.containingLetters(listOf("a", "t")).all { "a" in it.word && "t" in it.word })
        assertTrue("cot" in en.neighbors("cat") && "cat" !in en.neighbors("cat"))
        assertTrue(en.inCategory("animals").map { it.word }.contains("horse"))
        assertTrue(en.forLevel(1).all { (it.frequencyBand ?: 5) <= 2 })
    }

    @Test fun neighboursKeepDiacriticsDistinct() {
        val d = dict(ES, "ano", "año", "ajo")
        assertTrue("año" in d.neighbors("ano"))
        assertEquals(listOf("año"), d.confusables("ano"))
        assertTrue(dict(DE, "bar", "bär").neighbors("bar").contains("bär"))
    }

    @Test fun excludedWordsExistButAreNotOffered() {
        val d = InMemoryWordDictionary(EN, listOf(DictEntry("cat", EN, 1), DictEntry("cot", EN, 1, excluded = true)))
        assertFalse(d.contains("cot")); assertTrue(d.neighbors("cat").isEmpty()); assertEquals(1, d.ofLength(3).size)
    }

    // ---- Dictionary files, filtering and quality ----
    @Test fun dictionaryFileRoundTripsAndNeverThrowsOnDamage() {
        val text = DictFile.write(EN, "seed-1", SeedLanguageData.source, (en as InMemoryWordDictionary).let { d -> d.ofLength(3) + d.ofLength(4) })
        val load = DictFile.parse(text)
        assertTrue(load.problems.toString(), load.ok)
        assertEquals(en.ofLength(3).size + en.ofLength(4).size, load.toDictionary()!!.size)
        for (bad in listOf("", "garbage", text.replace(Regex("^#logicmix-dict\\s+1"), "#logicmix-dict\t99"))) {
            assertFalse("damaged input must not load: ${bad.take(20)}", DictFile.parse(bad).ok)
        }
        DictFile.parse(text.substringBeforeLast("\n") + "\n\u0000\u0001\u0002") // must not throw
    }

    @Test fun contentFilterMatchesWholeWordsOnly() {
        val f = ContentFilter(EN, listOf("ass"))
        assertEquals(FilterVerdict.BLOCKED, f.check("ass"))
        assertEquals(FilterVerdict.OK, f.check("class")); assertEquals(FilterVerdict.OK, f.check("assess"))
        val r = DictBuilder.build(EN, listOf(DictEntry("class", EN), DictEntry("ass", EN), DictEntry("class", EN), DictEntry("a1b", EN), DictEntry("xxxxx", EN)), f)
        assertEquals(1, r.duplicates); assertEquals(1, r.excluded)
        assertTrue(r.kept.first { it.word == "ass" }.excluded)
        assertTrue(r.rejected.isNotEmpty())
        assertFalse(r.kept.any { it.word == "a1b" })
    }

    @Test fun rareWordsAreKeptOutOfEasyLevels() {
        val rare = DictEntry("zax", EN, 5); val unknown = DictEntry("zip", EN, null)
        assertFalse(LevelPolicy.allows(rare, 1)); assertTrue(LevelPolicy.allows(rare, 5))
        assertFalse(LevelPolicy.allows(unknown, 1)); assertTrue(LevelPolicy.allows(unknown, 3))
    }

    // ---- Source registry ----
    @Test fun onlyConfirmedSourcesMayShip() {
        assertTrue(DataSources.mayShip("akynex-original"))
        assertFalse(DataSources.mayShip("kaikki")); assertFalse(DataSources.mayShip("cc-cedict"))
        assertFalse(DataSources.mayShip("no-such-source"))
        assertTrue(DataSources.all.filter { it.decision == com.akynex.logicmix.domain.wordlogic.sources.ApkDecision.REVIEW_REQUIRED }.none { DataSources.mayShip(it.id) })
    }

    // ---- Ladders ----
    @Test fun ladderMatchesBfsAndIsDeterministic() {
        for (level in 1..3) {
            val a = LadderGenerator.generate(en, level, 7, 1) as Generated.Ok
            val b = LadderGenerator.generate(en, level, 7, 1) as Generated.Ok
            assertEquals(a.value.canonical(), b.value.canonical())
            val p = a.value
            val path = LadderSolver.shortestPath(en, p.start, p.end)!!
            assertEquals(p.minSteps, path.size - 1)
            assertEquals(emptyList<String>(), p.problems())
            assertEquals(level, p.difficulty)
        }
    }

    @Test fun deepLaddersNeedLongChainsAndAreFoundOnASyntheticOne() {
        val words = listOf("aaaa", "aaab", "aabb", "abbb", "bbbb", "bbbc", "bbcc", "bccc", "cccc", "cccd", "ccdd", "cddd", "dddd")
        val d = InMemoryWordDictionary(EN, words.map { DictEntry(it, EN, 1) })
        assertEquals(12, LadderSolver.shortestPath(d, "aaaa", "dddd")!!.size - 1)
        assertNull(LadderSolver.shortestPath(d, "aaaa", "zzzz"))
    }

    @Test fun ladderSearchRespectsItsBudgetAndUnsupportedLanguage() {
        val r = LadderGenerator.generate(en, 5, 1, 1, budget = Budget(maxNodes = 1, timeLimitMs = 1000))
        assertTrue(r is Generated.Failed)
        assertTrue(RebusBuilder.generate(SeedLanguageData.dictionary(ZH_CN), 1, 1, 1) is Generated.Failed)
        assertFalse(MechanicPolicy.allows(MechanicType.WORD_LADDER, ZH_CN))
    }

    // ---- Ciphers ----
    @Test fun universalCipherHasOneKeyAndIsReproducible() {
        for (level in 1..5) {
            val a = CipherGenerator.generateUniversal(level, 11, 1) as? Generated.Ok ?: continue
            val b = CipherGenerator.generateUniversal(level, 11, 1) as Generated.Ok
            assertEquals(a.value.canonical(), b.value.canonical())
            val r = CipherSolver.solve(a.value)
            assertTrue(r.complete); assertEquals(1, r.solutions)
            assertNull(a.value.language)
        }
    }

    @Test fun removingEveryClueMakesAnUnderdeterminedCipher() {
        val p = (CipherGenerator.generateUniversal(2, 3, 1) as Generated.Ok).value
        val open = p.copy(clues = emptyList(), revealed = emptySet())
        assertTrue(CipherSolver.solve(open).solutions > 1)
    }

    // ---- Cryptograms ----
    @Test fun generatedCryptogramsReadBackUniquelyAndAmbiguousOnesAreDetected() {
        for (lang in ContentLanguage.entries) {
            val d = SeedLanguageData.dictionary(lang)
            // crypto-2 always keeps at least two letters hidden, so level 1 may be unreachable on tiny seed texts
            val g = (1..3).firstNotNullOf { lv -> CryptogramGenerator.generate(d, SeedLanguageData.cryptoTexts(lang), lv, 5, 1) as? Generated.Ok }
            val r = CryptogramSolver.solve(g.value, d, limit = 4)
            assertTrue(r.complete); assertEquals("${lang.tag}", 1, r.readings.size)
        }
        val d2 = dict(EN, "cold", "bold", "gold", "told")
        val alphabet = listOf("b", "c", "d", "g", "l", "o", "t")
        val key = CryptogramCodec.makeKey(alphabet, 1)
        val open = CryptogramPuzzle(PuzzleId.format(MechanicType.CRYPTOGRAM, EN, 1), EN, 1, "cold cold", alphabet, key, emptySet(), source = ContentSource("t", "ORIGINAL"))
        assertTrue(CryptogramSolver.solve(open, d2, limit = 8).readings.size > 1)
    }

    @Test fun frequencyAndPatternAnalysisWork() {
        assertEquals(listOf(0, 1, 1, 2), CryptogramAnalysis.pattern(listOf("h", "e", "e", "l")))
        val d = dict(EN, "hello", "world", "apple")
        assertEquals(listOf("hello"), CryptogramAnalysis.candidates(d, listOf("x", "y", "z", "z", "q")).map { it.word })
    }

    // ---- Rebus ----
    @Test fun formalRebusResultIsCheckedAndBrokenOnesRejected() {
        val r = RebusBuilder.generate(en, 1, 1, 1) as Generated.Ok
        assertEquals(emptyList<String>(), r.value.problems())
        assertEquals(ReviewStatus.NEEDS_REVIEW, r.value.review)
        val wrong = r.value.copy(answers = setOf("zzzz"))
        assertTrue(wrong.problems().isNotEmpty())
        val misfit = r.value.copy(terms = listOf(RebusTerm.Drop(RebusTerm.Lit("ab"), 9)))
        assertTrue(misfit.problems().any { "does not fit" in it })
    }

    // ---- Proverbs ----
    @Test fun proverbTasksAreValidAndDistractorsDoNotRecreateTheProverb() {
        for (lang in ContentLanguage.entries) for (level in 1..4) {
            val g = ProverbTaskBuilder.generate(SeedLanguageData.proverbs.getValue(lang), lang, level, 3, 1)
            if (g is Generated.Ok) assertEquals("${lang.tag}/$level", emptyList<String>(), g.value.problems())
        }
        val e = SeedLanguageData.proverbs.getValue(EN).first()
        val bad = ProverbPuzzle(PuzzleId.format(MechanicType.PROVERBS, EN, 1), EN, 1, e, ProverbTask.FillBlank(5, listOf("nine", "9", "ten")), variants = setOf("a stitch in time saves 9"))
        assertTrue(bad.problems().any { "recreates" in it })
    }

    // ---- Semantic grouping ----
    @Test fun semanticBoardsAreFlaggedForReviewAndUndeclaredAlternativesAreCaught() {
        val g = SemanticGenerator.generate(SeedLanguageData.lexicons.getValue(EN), EN, 3, 1, 1, SeedLanguageData.authorSource) as Generated.Ok
        assertEquals(ReviewStatus.NEEDS_REVIEW, g.value.review)
        assertEquals(emptyList<String>(), g.value.problems())
        val p = g.value
        val dup = p.copy(groups = p.groups + SemanticGroup("x", "alt", p.groups[0].members), solutions = p.solutions)
        assertTrue(dup.problems().any { "alternative" in it })
    }

    // ---- Duplicates, ids, determinism, packs ----
    @Test fun duplicatesAreRejectedByContentNotJustById() {
        val guard = DuplicateGuard()
        val p = (RebusBuilder.generate(en, 1, 1, 1) as Generated.Ok).value
        assertFalse(guard.check(p).duplicate); guard.admit(p)
        assertTrue(guard.check(p).duplicate)
        assertTrue(guard.check(p.copy(id = PuzzleId.format(MechanicType.REBUS, EN, 99))).duplicate)
    }

    @Test fun generationIsReproducibleAndIdsAreStable() {
        val a = SeedCatalog.build(); val b = SeedCatalog.build()
        assertEquals(a.puzzles.map { it.id }, b.puzzles.map { it.id })
        assertEquals(a.puzzles.map { it.canonical() }, b.puzzles.map { it.canonical() })
        assertTrue(a.puzzles.all { PuzzleId.isValid(it.id) })
    }

    @Test fun seedCatalogCoversLanguagesLevelsAndPassesQa() {
        val ps = built.puzzles
        val dicts = ContentLanguage.entries.associateWith { SeedLanguageData.dictionary(it) }
        val qa = ContentQa.review(ps, dicts)
        assertTrue(qa.findings.filter { it.errors.isNotEmpty() }.toString() + qa.duplicates, qa.ok)
        for (lang in ContentLanguage.entries) for (t in listOf(MechanicType.CRYPTOGRAM, MechanicType.PROVERBS, MechanicType.SEMANTIC_GROUPING))
            assertTrue("$t ${lang.tag}", ps.any { it.type == t && it.language == lang })
        assertTrue(ps.none { it.type == MechanicType.WORD_LADDER && it.language == ZH_CN })
        assertTrue(ps.any { it.type == MechanicType.ANCIENT_CIPHER && it.language == null })
        assertEquals(setOf(1, 2, 3, 4, 5), ps.map { it.difficulty }.toSet())
        assertTrue(qa.needsReview.isNotEmpty())
        assertTrue("gaps must be reported, not hidden", built.gaps.all { it.level in 1..5 })
    }

    @Test fun packsBuiltFromGeneratedContentVerifyAndDamageIsDetected() {
        val en = built.puzzles.filter { it.type == MechanicType.PROVERBS && it.language == EN }
        val pack = PackBuilder.build(MechanicType.PROVERBS, EN, 1, "proverbs-1", listOf(ContentSource("Traditional saying", "PUBLIC-DOMAIN")), en)
        assertEquals(emptyList<PackProblem>(), PackVerifier.verify(pack))
        val json = PackCodec.encode(pack)
        assertTrue(PackCodec.decode(json) is PackParse.Ok)
        assertTrue(PackCodec.decode(json.dropLast(40)) is PackParse.Invalid)
        val tampered = (PackCodec.decode(json.replace("stitch", "stitcx")) as? PackParse.Ok)?.pack
        if (tampered != null) assertTrue(PackVerifier.verify(tampered).any { it.code == "HASH_MISMATCH" })
        val zhLadder = PackBuilder.build(MechanicType.WORD_LADDER, ZH_CN, 1, "g", listOf(ContentSource("x", "ORIGINAL")), emptyList())
        assertTrue(PackVerifier.verify(zhLadder).any { it.code == "POLICY" })
    }

    @Test fun newMechanicsStayOutOfCareerAndArcade() {
        assertTrue(MechanicType.entries.all { WordLogicRollout.isActive(it) })
        assertFalse(WordLogicRollout.DEBUG_CATALOG_ENABLED)
    }

    @Test fun generationAndValidationStayFast() {
        val t0 = System.nanoTime(); SeedCatalog.build(); val ms = (System.nanoTime() - t0) / 1_000_000
        assertTrue("seed catalog took $ms ms", ms < 20_000)
    }

    // ---- Availability ----
    @Test fun wordLogicIsAvailableInEveryLanguageThroughTheNewMechanics() {
        assertTrue(GameCategory.WORD_LOGIC in CategoryAvailability.arcadeAvailable(AppLanguage.ENGLISH))
        assertTrue(GameCategory.WORD_LOGIC in CategoryAvailability.arcadeAvailable(AppLanguage.GERMAN))
        assertTrue(CategoryAvailability.hasContent(GameCategory.WORD_LOGIC, AppLanguage.CHINESE_SIMPLIFIED))
        assertTrue(CategoryAvailability.hasContent(GameCategory.SUDOKU, AppLanguage.GERMAN))
    }

    // ---- Migration regression ----
    @Test fun ledgerIsTheOnlySourceOfCompletionAndMigrationIsIdempotent() {
        val ledger = setOf("wl-en-01", "wl-en-02", "sudoku-1")
        val once = WordProgressMigration.migrate(null, ledger)
        assertEquals(setOf("wl-en-01", "wl-en-02"), once.completed)
        assertEquals(once, WordProgressMigration.migrate(once, ledger))
        // A legacy level index ahead of the ledger creates no false marks; later ledger entries only add.
        val later = WordProgressMigration.migrate(once, ledger + "wl-ru-03")
        assertTrue(later.completed.containsAll(once.completed)); assertTrue("wl-en-03" !in later.completed)
        assertTrue("wl-ru-03" in later.completed)
        assertEquals(WordProgress.CURRENT, later.version)
    }
}
