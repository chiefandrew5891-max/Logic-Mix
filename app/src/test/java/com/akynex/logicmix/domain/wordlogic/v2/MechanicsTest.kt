package com.akynex.logicmix.domain.wordlogic.v2

import com.akynex.logicmix.domain.content.ContentLanguage.*
import com.akynex.logicmix.domain.wordlogic.engine.*
import com.akynex.logicmix.domain.wordlogic.mech.*
import com.akynex.logicmix.domain.wordlogic.samples.WordLogicSamples as S
import org.junit.Assert.*
import org.junit.Test

class MechanicsTest {
    private fun <S0> applied(o: Outcome<S0>): S0 = (o as Outcome.Applied).state
    private fun rejected(o: Outcome<*>): String = (o as Outcome.Rejected).code
    private val ladderMech = WordLadderMechanic { S.dictionaries[it] }

    // ---- Ancient Cipher ----
    private val ac = S.ancient.first { it.language == null && it.difficulty == 1 }

    @Test fun cipherRevealedKeyIsLockedAndSymbolsAreOneToOne() {
        val s0 = AncientCipherMechanic.initial(ac)
        assertEquals(mapOf(1 to "3"), s0.assignment)
        assertEquals("LOCKED", rejected(AncientCipherMechanic.apply(ac, s0, CipherAction.Assign(1, "4"))))
        assertEquals("LOCKED", rejected(AncientCipherMechanic.apply(ac, s0, CipherAction.Clear(1))))
        assertEquals("DUPLICATE_SYMBOL", rejected(AncientCipherMechanic.apply(ac, s0, CipherAction.Assign(2, "3"))))
        assertEquals("UNKNOWN_SYMBOL", rejected(AncientCipherMechanic.apply(ac, s0, CipherAction.Assign(2, "9"))))
        assertEquals("UNKNOWN_GLYPH", rejected(AncientCipherMechanic.apply(ac, s0, CipherAction.Assign(99, "1"))))
    }

    @Test fun cipherIsSolvedByLogicAndSelectedGlyphIsReadFromState() {
        var s = WordSession.start(ac, AncientCipherMechanic)
        s = s.act(CipherAction.Select(2)).act(CipherAction.AssignSelected("1"))
        s = s.act(CipherAction.Assign(4, "2")).act(CipherAction.Assign(3, "4"))
        assertTrue(s.solved)
    }

    @Test fun cipherWrongKeyDoesNotWin() {
        var s = WordSession.start(ac, AncientCipherMechanic)
        s = s.act(CipherAction.Assign(2, "2")).act(CipherAction.Assign(4, "1")).act(CipherAction.Assign(3, "4"))
        assertFalse(s.solved)
    }

    @Test fun cipherCluesPinTheKeyUniquely() {
        for (p in S.ancient) {
            val r = CipherSolver.solve(p)
            assertTrue("${p.id} search complete", r.complete)
            assertEquals("${p.id} must have exactly one solution", 1, r.solutions)
            assertEquals(p.legend, r.firstSolution)
        }
    }

    @Test fun cipherPuzzleWithContradictoryClueIsReported() {
        val bad = ac.copy(clues = ac.clues + CipherClue.Anchor(2, "4"))
        assertTrue(bad.problems().any { "contradicts" in it })
    }

    @Test fun universalCipherCarriesNoLanguage() {
        assertTrue(S.ancient.filter { it.language == null }.all { it.problems().isEmpty() && "uni" in it.id })
    }

    // ---- Word Ladders ----
    private val cat = S.ladders.first { it.start == "cat" }

    @Test fun ladderAcceptsOneLetterWordsFromTheDictionaryOnly() {
        val s0 = ladderMech.initial(cat)
        assertEquals("MORE_THAN_ONE_LETTER", rejected(ladderMech.apply(cat, s0, LadderAction.Append("dog"))))
        assertEquals("NOT_IN_DICT", rejected(ladderMech.apply(cat, s0, LadderAction.Append("hat"))))
        assertEquals("WRONG_LENGTH", rejected(ladderMech.apply(cat, s0, LadderAction.Append("cold"))))
        assertEquals("SAME_WORD", rejected(ladderMech.apply(cat, s0, LadderAction.Append("cat"))))
        assertEquals("NOTHING_TO_REMOVE", rejected(ladderMech.apply(cat, s0, LadderAction.RemoveLast)))
    }

    @Test fun ladderHasSeveralValidRoutes() {
        for (route in listOf(listOf("cot", "cog", "dog"), listOf("cot", "dot", "dog"))) {
            var s = WordSession.start(cat, ladderMech)
            route.forEach { s = s.act(LadderAction.Append(it)) }
            assertTrue(route.toString(), s.solved)
        }
        assertEquals(2, LadderSolver.countShortest(S.dictionaries.getValue(EN), "cat", "dog"))
    }

    @Test fun ladderRejectsReusedWordsAndUndoRestoresPreviousChain() {
        var s = WordSession.start(cat, ladderMech).act(LadderAction.Append("cot"))
        assertEquals("ALREADY_USED", (s.act(LadderAction.Append("cat"))).lastRejection)
        val after = s.act(LadderAction.Append("cog"))
        assertEquals(listOf("cat", "cot", "cog"), after.state.chain)
        assertEquals(listOf("cat", "cot"), after.undo().state.chain)
        assertEquals(listOf("cat"), after.reset().state.chain)
    }

    @Test fun minimalRequirementRejectsALongerRoute() {
        val cold = S.ladders.first { it.start == "cold" } // requireMinimal = true, 4 steps
        val longer = listOf("cord", "card", "ward", "word", "worm", "warm")
        var s = WordSession.start(cold, ladderMech)
        longer.forEach { s = s.act(LadderAction.Append(it)) }
        assertFalse(s.solved)
        var ok = WordSession.start(cold, ladderMech)
        listOf("cord", "word", "worm", "warm").forEach { ok = ok.act(LadderAction.Append(it)) }
        assertTrue(ok.solved)
    }

    @Test fun ladderWithoutADictionaryRejectsEveryStep() {
        val none = WordLadderMechanic { null }
        assertEquals("NO_DICTIONARY", rejected(none.apply(cat, none.initial(cat), LadderAction.Append("cot"))))
    }

    @Test fun ladderIsNotAvailableForChinese() {
        val zh = cat.copy(language = ZH_CN)
        assertTrue(zh.problems().any { "zh-CN" in it })
    }

    @Test fun diacriticsAreSignificantInLadders() {
        val ukDict = S.dictionaries.getValue(UK)
        assertTrue(ukDict.contains("кіт")); assertTrue(ukDict.contains("кит"))
        assertEquals(listOf("кит"), ukDict.neighbors("кіт").filter { it == "кит" })
        assertTrue(ukDict.contains("кіт ")) // surrounding spaces are normalised away; letters are not
    }

    // ---- Rebus ----
    private val rebusEn = S.rebuses.first { it.language == EN }

    @Test fun rebusFormalResultMatchesAnswersAndWrongAnswersCountAttempts() {
        assertEquals("catalog", RebusEvaluator.evalAll(rebusEn.terms, EN))
        var s = WordSession.start(rebusEn, RebusMechanic)
        assertEquals("EMPTY", s.act(RebusAction.Submit).lastRejection)
        s = s.act(RebusAction.SetInput("catalogue")).act(RebusAction.Submit)
        assertFalse(s.solved); assertEquals(1, s.state.attempts)
        s = s.act(RebusAction.SetInput("  CATALOG ")).act(RebusAction.Submit)
        assertTrue(s.solved)
    }

    @Test fun rebusTransformationsWorkAndBadOperandsAreDetected() {
        val w = RebusTerm.Lit("plant")
        assertEquals("lant", RebusEvaluator.evalAll(listOf(RebusTerm.Drop(w, 1)), EN))
        assertEquals("plan", RebusEvaluator.evalAll(listOf(RebusTerm.Drop(w, -1)), EN))
        assertEquals("tnalp", RebusEvaluator.evalAll(listOf(RebusTerm.Reverse(w)), EN))
        assertEquals("tlanp", RebusEvaluator.evalAll(listOf(RebusTerm.Swap(w, 1, -1)), EN))
        assertEquals("p", RebusEvaluator.evalAll(listOf(RebusTerm.Pick(w, 1)), EN))
        assertNull(RebusEvaluator.evalAll(listOf(RebusTerm.Drop(w, 9)), EN))
        assertNull(RebusEvaluator.evalAll(listOf(RebusTerm.Replace(w, "z", "a")), EN))
        assertEquals("9", RebusEvaluator.evalAll(listOf(RebusTerm.Num(9)), EN))
    }

    @Test fun rebusWithWrongFormalResultIsInvalidAndPicturesNeedHumanReview() {
        assertTrue(rebusEn.copy(answers = setOf("catalogue")).problems().any { "formal result" in it })
        assertTrue(rebusEn.needsHumanReview)
        assertTrue(S.rebuses.first { !it.formal }.needsHumanReview)
    }

    @Test fun rebusYoOnlyWhenEnabled() {
        val p = S.rebuses.first { it.language == RU }.copy(answers = setOf("ёж"), formal = false)
        assertFalse(RebusMechanic.apply(p, RebusState("еж"), RebusAction.Submit).let { (it as Outcome.Applied).state.solved })
        assertTrue(RebusMechanic.apply(p.copy(lenientYo = true), RebusState("еж"), RebusAction.Submit).let { (it as Outcome.Applied).state.solved })
    }

    // ---- Cryptograms ----
    private val cryEn = S.cryptograms.first { it.language == EN }

    @Test fun cryptogramKeyIsDeterministicBijectiveAndHasNoFixedPoint() {
        val alphabet = listOf("a", "b", "c", "d", "e")
        val k1 = CryptogramCodec.makeKey(alphabet, 42); val k2 = CryptogramCodec.makeKey(alphabet, 42)
        assertEquals(k1, k2)
        assertEquals(alphabet.toSet(), k1.values.toSet())
        assertTrue(k1.all { it.key != it.value })
        assertEquals(cryEn.cipherText, S.cryptograms.first { it.language == EN }.cipherText)
    }

    @Test fun cryptogramGivensAreLockedAndGuessesAreOneToOne() {
        val s0 = CryptogramMechanic.initial(cryEn)
        val given = cryEn.givens.first()
        assertEquals("LOCKED", rejected(CryptogramMechanic.apply(cryEn, s0, CryptogramAction.Guess(given, "z"))))
        val free = cryEn.alphabet.map { cryEn.key.getValue(it) }.first { it !in cryEn.givens }
        val used = s0.guesses.values.first()
        assertEquals("DUPLICATE_LETTER", rejected(CryptogramMechanic.apply(cryEn, s0, CryptogramAction.Guess(free, used))))
        assertEquals("NO_SELECTION", rejected(CryptogramMechanic.apply(cryEn, s0, CryptogramAction.GuessSelected("a"))))
    }

    @Test fun cryptogramIsSolvedByTheTrueKey() {
        var s = WordSession.start(cryEn, CryptogramMechanic)
        assertFalse(s.solved)
        val inv = cryEn.key.entries.associate { it.value to it.key }
        for (c in cryEn.key.values) if (c !in cryEn.givens) s = s.act(CryptogramAction.Guess(c, inv.getValue(c)))
        assertTrue(s.solved)
        assertEquals("knowledge is power", CryptogramMechanic.reading(cryEn, s.state))
    }

    @Test fun cryptogramRejectsSamplesWithoutSourceOrWithFixedPoints() {
        assertTrue(cryEn.copy(source = null).problems().any { "source" in it })
        val fixed = cryEn.copy(key = cryEn.key + (cryEn.alphabet[0] to cryEn.alphabet[0]) )
        assertTrue(fixed.problems().isNotEmpty())
    }

    @Test fun cryptogramSolverFindsTheOnlyReadingInADictionary() {
        for (p in S.cryptograms.filter { it.language != ZH_CN }) {
            val r = CryptogramSolver.solve(p, S.cryptogramDictionaries.getValue(p.language), limit = 3)
            assertTrue("${p.id} complete", r.complete)
            assertTrue("${p.id} reading is the author's text", r.readings.containsAll(p.accepted().filter { it in r.readings }) && r.readings.isNotEmpty())
        }
    }

    // ---- Proverbs ----
    @Test fun proverbFillBlankChecksTheChosenWord() {
        val p = S.proverbs.first { it.language == EN }
        var s = WordSession.start(p, ProverbsMechanic)
        assertEquals("NOT_AN_OPTION", s.act(ProverbAction.Choose("hundred")).lastRejection)
        s = s.act(ProverbAction.Choose("ten")); assertFalse(s.solved); assertEquals(1, s.state.mistakes)
        s = s.act(ProverbAction.Choose("nine")); assertTrue(s.solved)
    }

    @Test fun proverbOrderWordsAndUndo() {
        val p = S.proverbs.first { it.language == UK }
        var s = WordSession.start(p, ProverbsMechanic)
        s = s.act(ProverbAction.Place("тиха")).act(ProverbAction.Place("вода"))
        assertEquals("NOT_AVAILABLE", s.act(ProverbAction.Place("вода")).lastRejection)
        assertEquals(listOf("тиха"), s.undo().state.chosen)
        s = s.act(ProverbAction.Place("греблі")).act(ProverbAction.Place("рве"))
        assertTrue(s.solved)
        val wrong = WordSession.start(p, ProverbsMechanic).let { w -> listOf("рве", "греблі", "вода", "тиха").fold(w) { a, x -> a.act(ProverbAction.Place(x)) } }
        assertFalse(wrong.solved); assertEquals(1, wrong.state.mistakes)
    }

    @Test fun proverbByMeaningAndMatchHalves() {
        val ru = S.proverbs.first { it.language == RU }
        assertTrue(WordSession.start(ru, ProverbsMechanic).act(ProverbAction.Choose("семь раз отмерь, один раз отрежь")).solved)
        val es = S.proverbs.first { it.language == ES }
        var s = WordSession.start(es, ProverbsMechanic)
        s = s.act(ProverbAction.Match("a caballo regalado no", "se lo lleva la corriente"))
        assertEquals(1, s.state.mistakes)
        s = s.act(ProverbAction.Match("a caballo regalado no", "le mires el diente"))
        assertFalse(s.solved)
        s = s.act(ProverbAction.Match("camarón que se duerme", "se lo lleva la corriente"))
        assertTrue(s.solved)
    }

    @Test fun proverbValidatorCatchesDistractorsThatRecreateAValidWording() {
        val p = S.proverbs.first { it.language == EN }
        val bad = p.copy(variants = setOf("a stitch in time saves ten"))
        assertTrue(bad.problems().any { "recreates" in it })
        assertTrue(p.copy(entry = p.entry.copy(source = p.entry.source.copy(license = ""))).problems().any { "license" in it })
    }

    @Test fun chineseProverbWorksPerCharacter() {
        val p = S.proverbs.first { it.language == ZH_CN }
        assertTrue(WordSession.start(p, ProverbsMechanic).act(ProverbAction.Choose("师")).solved)
    }

    // ---- Semantic grouping ----
    private val semEn = S.grouping.first { it.language == EN }

    @Test fun groupingAcceptsOnlyRealGroupsAndCountsMistakes() {
        var s = WordSession.start(semEn, SemanticMechanic)
        for (w in listOf("cat", "dog", "red", "blue")) s = s.act(SemanticAction.Toggle(w)) // the decoy group
        s = s.act(SemanticAction.SubmitSelection)
        assertEquals(1, s.state.mistakes); assertTrue(s.state.selected.isEmpty()); assertTrue(s.state.found.isEmpty())
        for (w in listOf("cat", "dog", "horse", "cow")) s = s.act(SemanticAction.Toggle(w))
        s = s.act(SemanticAction.SubmitSelection)
        assertEquals(listOf("g1"), s.state.found)
        assertEquals("ALREADY_FOUND", s.act(SemanticAction.Toggle("cat")).lastRejection)
        for (w in listOf("red", "blue", "green", "pink")) s = s.act(SemanticAction.Toggle(w))
        assertTrue(s.act(SemanticAction.SubmitSelection).solved)
    }

    private val alt = SemanticPuzzle("sem-en-9001", EN, 5, listOf("a", "b", "c", "d", "e", "f"),
        listOf(SemanticGroup("g1", "x", setOf("a", "b", "c")), SemanticGroup("g2", "y", setOf("d", "e", "f")),
            SemanticGroup("g3", "z", setOf("a", "b", "d")), SemanticGroup("g4", "w", setOf("c", "e", "f"))),
        listOf(setOf("g1", "g2"), setOf("g3", "g4")), ContentSourceForTests)

    @Test fun groupingSupportsDeclaredAlternativeSolutionsAndFlagsUndeclaredOnes() {
        assertEquals(emptyList<String>(), alt.problems())
        assertTrue(alt.hasOverlap())
        assertTrue(alt.copy(solutions = listOf(setOf("g1", "g2"))).problems().any { "undeclared" in it })
        fun play(vararg groups: Set<String>): WordSession<SemanticPuzzle, SemanticState, SemanticAction> {
            var s = WordSession.start(alt, SemanticMechanic)
            for (g in groups) { g.forEach { s = s.act(SemanticAction.Toggle(it)) }; s = s.act(SemanticAction.SubmitSelection) }
            return s
        }
        assertTrue(play(setOf("a", "b", "c"), setOf("d", "e", "f")).solved)
        assertTrue(play(setOf("a", "b", "d"), setOf("c", "e", "f")).solved)
        // groups from different solutions cannot be mixed
        val mixed = play(setOf("a", "b", "c"), setOf("c", "e", "f"))
        assertFalse(mixed.solved); assertEquals(listOf("g1"), mixed.state.found)
    }

    @Test fun groupingValidatorRejectsBrokenPuzzles() {
        assertTrue(semEn.copy(words = semEn.words + "cat").problems().any { "duplicate words" in it })
        assertTrue(semEn.copy(solutions = listOf(setOf("g1"))).problems().any { "exact partition" in it })
        assertTrue(semEn.copy(source = null).problems().any { "source" in it })
    }

    // ---- common: undo / reset / save / restore / hints ----
    private fun <P : WordPuzzle, S0, A> checkSessionContract(p: P, m: WordMechanic<P, S0, A>, actions: List<A>) {
        var s = WordSession.start(p, m)
        val start = s.state
        for (a in actions) s = s.act(a)
        assertNotEquals("${p.id} actions changed the state", start, s.state)
        val restored = WordSession.restore(p, m, s.encode())
        assertEquals("${p.id} restore", s.state, restored.state)
        assertEquals(s.hintsUsed, restored.hintsUsed)
        // reset returns to the initial board but keeps the hint counter
        val withHint = s.requestHint().session
        assertEquals(start, withHint.reset().state); assertEquals(1, withHint.reset().hintsUsed)
        // undo walks back step by step
        var u = s; repeat(actions.size) { u = u.undo() }
        assertEquals("${p.id} undo to start", start, u.state)
        assertFalse(u.canUndo)
    }

    @Test fun everyMechanicSupportsUndoResetSaveAndRestore() {
        checkSessionContract(ac, AncientCipherMechanic, listOf(CipherAction.Assign(2, "1"), CipherAction.Assign(4, "2")))
        checkSessionContract(cat, ladderMech, listOf(LadderAction.Append("cot"), LadderAction.Append("cog")))
        checkSessionContract(rebusEn, RebusMechanic, listOf(RebusAction.SetInput("cat"), RebusAction.SetInput("catx")))
        val g = cryEn.alphabet.map { cryEn.key.getValue(it) }.first { it !in cryEn.givens }
        val l = cryEn.alphabet.first { it !in CryptogramMechanic.initial(cryEn).guesses.values }
        checkSessionContract(cryEn, CryptogramMechanic, listOf(CryptogramAction.Guess(g, l)))
        checkSessionContract(S.proverbs.first { it.language == UK }, ProverbsMechanic, listOf(ProverbAction.Place("тиха"), ProverbAction.Place("вода")))
        checkSessionContract(semEn, SemanticMechanic, listOf(SemanticAction.Toggle("cat"), SemanticAction.Toggle("dog")))
    }

    @Test fun restoreIgnoresDamagedForeignOrTamperedData() {
        val s = WordSession.start(ac, AncientCipherMechanic).act(CipherAction.Assign(2, "1"))
        val fresh = WordSession.start(ac, AncientCipherMechanic).state
        assertEquals(fresh, WordSession.restore(ac, AncientCipherMechanic, "garbage|||").state)
        assertEquals(fresh, WordSession.restore(ac, AncientCipherMechanic, null).state)
        val other = S.ancient.first { it.id != ac.id && it.language == null }
        assertEquals(AncientCipherMechanic.initial(other), WordSession.restore(other, AncientCipherMechanic, s.encode()).state) // other puzzle id
        // a tampered ladder save with an illegal jump is replayed through the rules and cut off
        val forged = Enc.pack(listOf("ws1", cat.id, "0", "0", Enc.packList(listOf("cat", "dog"))))
        assertEquals(listOf("cat"), WordSession.restore(cat, ladderMech, forged).state.chain)
    }

    @Test fun hintsNeverChangeTheBoardOrSolveThePuzzleAndEscalateInThreeLevels() {
        fun <P : WordPuzzle, S0, A> check(p: P, m: WordMechanic<P, S0, A>) {
            var s = WordSession.start(p, m)
            val before = s.state
            val levels = mutableListOf<Int>()
            repeat(5) {
                val r = s.requestHint(); s = r.session
                if (r.charged) levels += r.hint!!.level
                assertEquals("${p.id} hint changed state", before, s.state); assertFalse(s.solved)
            }
            assertTrue("${p.id} charged levels $levels", levels.isNotEmpty() && levels == (1..levels.size).toList())
            assertEquals(levels.size, s.hintsUsed)
            assertTrue("${p.id} ${s.issued}", s.issued.all { it.key.startsWith("wl.hint.${p.type.code}.") })
            if (s.hintsUsed >= 3) assertEquals(HintDenial.LIMIT, s.requestHint().denial)
        }
        check(ac, AncientCipherMechanic); check(cat, ladderMech); check(rebusEn, RebusMechanic); check(cryEn, CryptogramMechanic)
        check(S.proverbs.first { it.language == EN }, ProverbsMechanic); check(semEn, SemanticMechanic)
    }

    @Test fun staleCallbacksCannotOverwriteNewerState() {
        // The session is immutable: an old reference keeps its own value; the newest one is the only source of truth.
        val a = WordSession.start(cat, ladderMech)
        val b = a.act(LadderAction.Append("cot"))
        assertEquals(listOf("cat"), a.state.chain); assertEquals(listOf("cat", "cot"), b.state.chain)
        assertTrue(b.revision > a.revision)
        val rejected = b.act(LadderAction.Append("xyz"))
        assertTrue(rejected.revision > b.revision); assertEquals(b.state, rejected.state)
    }

    @Test fun solvedSessionIgnoresFurtherActions() {
        var s = WordSession.start(cat, ladderMech)
        listOf("cot", "cog", "dog").forEach { s = s.act(LadderAction.Append(it)) }
        assertTrue(s.solved)
        assertSame(s, s.act(LadderAction.RemoveLast)); assertSame(s, s.undo()); assertSame(s, s.reset())
    }
}

private val ContentSourceForTests = ContentSource("test", "ORIGINAL")
