package com.akynex.logicmix.domain.wordlogic.play

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.engine.MechanicType
import com.akynex.logicmix.domain.wordlogic.engine.WordPuzzle
import com.akynex.logicmix.domain.wordlogic.mech.*
import com.akynex.logicmix.domain.wordlogic.pack.InMemoryLastVerifiedStore
import com.akynex.logicmix.domain.wordlogic.pack.PackRepository
import com.akynex.logicmix.feature.wordlogic.rebus.RebusArt
import com.akynex.logicmix.feature.wordlogic.rebus.RebusVectorCatalog
import com.akynex.logicmix.feature.wordlogic.rebus.RebusVectorParser
import com.akynex.logicmix.feature.wordlogic.rebus.RebusPlayable
import com.akynex.logicmix.feature.wordlogic.rebus.RebusRenderModel
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * Stage 4C: what the game UI relies on, driven through the same action objects the boards send. These tests do not
 * replace Compose UI tests (the Android toolchain is not available in this environment); they prove that the action
 * layer under every board changes the domain state and reaches the win condition for the whole shipped catalog.
 */
class WordPlayTest {
    private val assets = listOf("src/main/assets/wordlogic", "app/src/main/assets/wordlogic").map(::File).first { it.isDirectory }
    private fun read(path: String): String? = File(assets, path).takeIf { it.isFile }?.readText(Charsets.UTF_8)
    private val catalog = WordCatalog(PackRepository(InMemoryLastVerifiedStore()) { key -> read("packs/$key.json") })
    private val dictionaries = LadderDictionaries { read("dict/${it.tag}.dict") }
    private val mechanics = WordMechanics(dictionaries)

    private fun all(type: MechanicType): List<WordPuzzle> = catalog.languages(type).flatMap { catalog.puzzles(type, it) }

    @Test fun catalogCountsMatchStage4B3() {
        val counts = MechanicType.entries.associateWith { all(it).size }
        assertEquals(mapOf(
            MechanicType.ANCIENT_CIPHER to 310, MechanicType.WORD_LADDER to 340, MechanicType.REBUS to 229,
            MechanicType.CRYPTOGRAM to 286, MechanicType.PROVERBS to 399, MechanicType.SEMANTIC_GROUPING to 400,
        ), counts)
    }

    @Test fun chineseHasNoLaddersAndNoCryptogramsAndNoEnglishFallback() {
        assertFalse(catalog.isAvailable(MechanicType.WORD_LADDER, ContentLanguage.ZH_CN))
        assertFalse(catalog.isAvailable(MechanicType.CRYPTOGRAM, ContentLanguage.ZH_CN))
        assertTrue(catalog.puzzles(MechanicType.CRYPTOGRAM, ContentLanguage.ZH_CN).isEmpty())
        assertFalse(catalog.languages(MechanicType.CRYPTOGRAM).contains(ContentLanguage.ZH_CN))
        assertTrue(catalog.isAvailable(MechanicType.ANCIENT_CIPHER, null))
        assertTrue(catalog.isAvailable(MechanicType.PROVERBS, ContentLanguage.ZH_CN))
    }

    @Test fun everyPuzzleOpensByItsStableId() {
        MechanicType.entries.flatMap(::all).forEach { assertEquals(it.id, catalog.find(it.id)?.id) }
        assertNull(catalog.find("nonsense"))
    }

    @Test fun everyPlayableRebusUsesAnExistingVectorPicture() {
        val rebus = all(MechanicType.REBUS)
        rebus.filter { RebusPlayable.allows(it) }.forEach { p ->
            RebusRenderModel.concepts(p as RebusPuzzle).forEach { c -> assertTrue(p.id, c != null && RebusVectorCatalog.entries[c]?.restriction == null) }
        }
        assertTrue("puzzles without a licensed picture stay out of the pool", rebus.any { !RebusPlayable.allows(it) })
        assertTrue(RebusArt.unsupported.isNotEmpty())
        RebusVectorCatalog.entries.values.forEach { e ->
            val f = java.io.File("src/main/assets/wordlogic/rebus/" + e.file + ".json")
            assertTrue(e.file, f.isFile)
            assertTrue(e.file, RebusVectorParser.parse(f.readText()).elements.isNotEmpty())
        }
        rebus.filter { RebusPlayable.allows(it) }.forEach { p ->
            val cells = RebusRenderModel.rows(p as RebusPuzzle).flatten()
            assertTrue(p.id, cells.isNotEmpty())
            assertTrue(p.id, cells.all { it.concept != null || it.literal != null })
        }
    }

    /** Solves a puzzle the way a player would: only through actions. Returns the final game. */
    private fun solve(p: WordPuzzle): WordGame {
        var g = mechanics.start(p)
        fun send(a: Any) { g = g.act(a) }
        when (p) {
            is AncientCipherPuzzle -> p.glyphs.filter { it.id !in p.revealed }.forEach { gl ->
                send(CipherAction.Select(gl.id)); send(CipherAction.AssignSelected(p.legend.getValue(gl.id)))
            }
            is WordLadderPuzzle -> {
                val d = dictionaries.get(p.language)!!
                LadderSolver.shortestPath(d, p.start, p.end)!!.drop(1).forEach { send(LadderAction.Append(it)) }
            }
            is RebusPuzzle -> { send(RebusAction.SetInput(p.answers.first())); send(RebusAction.Submit) }
            is CryptogramPuzzle -> p.key.forEach { (plain, cipher) -> if (cipher !in p.givens) send(CryptogramAction.Guess(cipher, plain)) }
            is ProverbPuzzle -> when (val t = p.task) {
                is ProverbTask.FillBlank -> send(ProverbAction.Choose(p.words()[t.maskedIndex]))
                is ProverbTask.OrderWords -> p.words().forEach { send(ProverbAction.Place(it)) }
                is ProverbTask.MatchHalves -> ProverbLayout.pairs(p, t).forEach { send(ProverbAction.Match(it.left, it.right)) }
                is ProverbTask.ByMeaning -> send(ProverbAction.Choose(p.entry.text))
            }
            is SemanticPuzzle -> p.solutions.first().forEach { id ->
                val members = p.members(p.groups.first { it.id == id })
                p.words.filter { p.n(it) in members }.forEach { send(SemanticAction.Toggle(it)) }
                send(SemanticAction.SubmitSelection)
            }
        }
        return g
    }

    @Test fun everyCatalogPuzzleIsSolvableThroughBoardActionsInEveryLanguage() {
        val unsolved = MechanicType.entries.flatMap(::all).filter { RebusPlayable.allows(it) && ProverbPlayable.allows(it) }.filter { !solve(it).solved }.map { it.id }
        assertEquals(emptyList<String>(), unsolved)
    }

    @Test fun solvedStateSurvivesSaveAndRestartAndIsRecomputed() {
        listOf(MechanicType.ANCIENT_CIPHER, MechanicType.CRYPTOGRAM, MechanicType.PROVERBS, MechanicType.SEMANTIC_GROUPING, MechanicType.WORD_LADDER).forEach { type ->
            // Single-choice proverb tasks keep no intermediate state (they finish in one tap), so use a multi-step one.
            val p = all(type).first { it.difficulty >= 2 && (it !is ProverbPuzzle || it.task is ProverbTask.OrderWords) }
            val g = solve(p)
            assertTrue(p.id, g.solved)
            val restored = mechanics.restore(p, g.encode())
            assertEquals(p.id, g.encode(), restored.encode())
            assertTrue(p.id, restored.solved)
        }
    }

    @Test fun partialProgressRestoresAndUndoResetWork() {
        val p = all(MechanicType.CRYPTOGRAM).first { it.language == ContentLanguage.EN }  as CryptogramPuzzle
        val (plain, cipher) = p.key.entries.first { it.value !in p.givens }.let { it.key to it.value }
        var g = mechanics.start(p).act(CryptogramAction.Guess(cipher, plain))
        assertEquals(plain, (g.state as CryptogramState).guesses[cipher])
        val restored = mechanics.restore(p, g.encode())
        assertEquals(plain, (restored.state as CryptogramState).guesses[cipher])
        assertTrue(g.canUndo)
        g = g.undo()
        assertNull((g.state as CryptogramState).guesses[cipher])
        g = g.act(CryptogramAction.Guess(cipher, plain)).reset()
        assertNull((g.state as CryptogramState).guesses[cipher])
    }

    @Test fun ladderAcceptsAlternativeRoutesAndExplainsRefusals() {
        val p = all(MechanicType.WORD_LADDER).first { it.language == ContentLanguage.EN } as WordLadderPuzzle
        var g = mechanics.start(p)
        g = g.act(LadderAction.Append(p.start))
        assertEquals("SAME_WORD", g.lastRejection)
        g = mechanics.start(p).act(LadderAction.Append("zzzzz".take(p.start.length)))
        assertNotNull(g.lastRejection)
        assertEquals(1, (g.state as LadderState).chain.size)
    }

    @Test fun hintsDoNotSolveChangeTheBoardOrChargeWhenUseless() {
        val p = all(MechanicType.SEMANTIC_GROUPING).first { it.language == ContentLanguage.EN }
        var g = mechanics.start(p)
        val before = g.state
        repeat(3) { g = g.requestHint() }
        assertEquals(before, g.state)
        assertFalse(g.solved)
        assertEquals(3, g.hintsUsed)
        g = g.act(SemanticAction.Toggle(p.let { (it as SemanticPuzzle).words.first() }))
        assertEquals("issued hints stay in the card after the board changes", 3, g.hints.size)

        val ac = all(MechanicType.ANCIENT_CIPHER).first()
        val solved = solve(ac)
        var h = solved
        repeat(3) { h = h.requestHint() }
        assertEquals(solved.state, h.state)
    }

    @Test fun cipherWrongLevel3ThenDoneHintIsFree() {
        val p = all(MechanicType.ANCIENT_CIPHER).first() as AncientCipherPuzzle
        var g = mechanics.start(p)
        p.glyphs.filter { it.id !in p.revealed }.forEach { gl -> g = g.act(CipherAction.Select(gl.id)).act(CipherAction.AssignSelected(p.legend.getValue(gl.id))) }
        val used = g.hintsUsed
        g = g.requestHint()
        assertEquals(used, g.hintsUsed)
    }

    @Test fun debugSinkAwardsNothingAndWinIsReportedOnce() {
        var xp = -1
        suspend { NoReward.solved("x", 0, 0, 3) }.startCoroutine(Continuation(EmptyCoroutineContext) { xp = it.getOrThrow() })
        assertEquals(0, xp)
        val once = WinOnce()
        assertTrue(once.first("a"))
        assertFalse(once.first("a"))
        assertTrue(once.first("b"))
    }

    @Test fun cryptogramLayoutNeverSplitsAWordAndKeepsAccentsTogether() {
        all(MechanicType.CRYPTOGRAM).map { it as CryptogramPuzzle }.forEach { p ->
            val words = CryptoLayout.words(p)
            val joined = words.joinToString(" ") { w -> w.joinToString("") { it.unit } }
            assertEquals(p.id, p.cipherText.trim().split(Regex("\\s+")).joinToString(" "), joined)
        }
    }

    @Test fun semanticLayoutHidesFoundWordsFromThePool() {
        val p = all(MechanicType.SEMANTIC_GROUPING).first() as SemanticPuzzle
        val g = solve(p)
        val s = g.state as SemanticState
        assertTrue(SemanticLayout.remaining(p, s).isEmpty())
        assertEquals(p.solutions.first().size, SemanticLayout.found(p, s).size)
    }

    @Test fun glyphGeometryParsesShippedGlyphs() {
        val glyphs = all(MechanicType.ANCIENT_CIPHER).flatMap { (it as AncientCipherPuzzle).glyphs }
        glyphs.forEach { GlyphGeometry.parse(it.vector).let { shape -> assertTrue(shape.strokes.isNotEmpty() || shape.dots.isNotEmpty()) } }
    }
}

class ProverbPlayableCountTest {
    @Test fun noMatchHalvesPuzzleCollides() {
        val assets = listOf("src/main/assets/wordlogic", "app/src/main/assets/wordlogic").map(::File).first { it.isDirectory }
        val cat = WordCatalog(PackRepository(InMemoryLastVerifiedStore()) { k -> File(assets, "packs/$k.json").takeIf { it.isFile }?.readText() })
        val bad = cat.languages(MechanicType.PROVERBS).flatMap { cat.puzzles(MechanicType.PROVERBS, it) }.filter { !ProverbPlayable.allows(it) }
        assertEquals("prv-es-0041 was fixed in Stage 4D", emptyList<String>(), bad.map { it.id })
    }
}

/** Stage 4C.1: the new mechanics are in the global selection pool, per language, without English fallback. */
class WordActivationTest {
    private val assets = listOf("src/main/assets/wordlogic", "app/src/main/assets/wordlogic").map(::File).first { it.isDirectory }
    private val catalog = WordCatalog(PackRepository(InMemoryLastVerifiedStore()) { key -> File(assets, "packs/$key.json").takeIf { it.isFile }?.readText() })
    private val refs: List<com.akynex.logicmix.domain.balance.PuzzleRef> by lazy {
        com.akynex.logicmix.domain.balance.PuzzleCatalogIndex.wordLogicNew(
            MechanicType.entries.flatMap { t -> catalog.languages(t).flatMap { l -> catalog.playable(t, l) { RebusPlayable.allows(it) && ProverbPlayable.allows(it) } } },
        )
    }

    @Test fun poolHasEveryActivePuzzleWithUniqueIds() {
        assertEquals(1880, refs.size)
        assertEquals(refs.size, refs.map { it.id }.toSet().size)
        assertTrue(refs.all { it.category == com.akynex.logicmix.domain.content.GameCategory.WORD_LOGIC && it.difficulty in 1..5 })
    }

    @Test fun everyMechanicIsServedInEveryLanguageThatHasIt() {
        for (lang in ContentLanguage.entries) {
            val served = servedMechanics(lang.tag)
            val expected = MechanicType.entries.filter { t -> catalog.languages(t).any { it == lang || it == null } }.map { "word." + keyOf(t = it) }.toSet()
            assertEquals("language ${lang.tag}", expected, served)
        }
    }

    @Test fun chineseNeverGetsLaddersOrCryptograms() {
        val zh = servedMechanics("zh-CN")
        assertFalse("word.ladder" in zh); assertFalse("word.cryptogram" in zh)
        assertTrue(refs.none { it.languages?.contains("zh-CN") == true && (it.mechanic == "word.ladder" || it.mechanic == "word.cryptogram") })
    }

    @Test fun wordLogicHasContentInEveryInterfaceLanguage() {
        for (l in com.akynex.logicmix.core.locale.AppLanguage.entries) {
            assertTrue("$l", com.akynex.logicmix.domain.content.CategoryAvailability.hasContent(com.akynex.logicmix.domain.content.GameCategory.WORD_LOGIC, l))
        }
    }

    private fun keyOf(t: MechanicType) = when (t) {
        MechanicType.ANCIENT_CIPHER -> "ancient_cipher"; MechanicType.WORD_LADDER -> "ladder"; MechanicType.REBUS -> "rebus"
        MechanicType.CRYPTOGRAM -> "cryptogram"; MechanicType.PROVERBS -> "proverb"; MechanicType.SEMANTIC_GROUPING -> "semantic"
    }

    /** Plays 400 consecutive Word Logic assignments at a high level and reports which mechanics the engine produced. */
    private fun servedMechanics(lang: String): Set<String> {
        val cat = com.akynex.logicmix.domain.content.GameCategory.WORD_LOGIC
        val pool = com.akynex.logicmix.domain.balance.PuzzleCatalogIndex.all + refs
        val first = com.akynex.logicmix.domain.balance.SelectionRequest(
            com.akynex.logicmix.domain.balance.SelectionMode.ARCADE, 80, setOf(cat), emptyMap(), lang, setOf(cat),
            com.akynex.logicmix.domain.balance.SelectionHistory(), 0,
        )
        val rnd = kotlin.random.Random(7)
        var h = first.history
        val out = HashSet<String>()
        repeat(400) {
            val r = com.akynex.logicmix.domain.balance.PuzzleSelectionEngine.select(first.copy(history = h), pool, rnd)
            if (r !is com.akynex.logicmix.domain.balance.SelectionResult.Picked) return out
            if (r.ref.mechanic != "word.classic") out += r.ref.mechanic
            h = r.history.solved(r.ref.id)
        }
        return out
    }
}
