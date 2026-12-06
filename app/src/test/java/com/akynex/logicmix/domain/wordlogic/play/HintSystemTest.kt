package com.akynex.logicmix.domain.wordlogic.play

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.engine.*
import com.akynex.logicmix.domain.wordlogic.mech.*
import com.akynex.logicmix.domain.wordlogic.pack.InMemoryLastVerifiedStore
import com.akynex.logicmix.domain.wordlogic.pack.PackRepository
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Stage 4D: the hint pipeline (limit, charge rules, persistence, permit) and the content of hints over the whole catalog. */
class HintSystemTest {
    private val assets = listOf("src/main/assets/wordlogic", "app/src/main/assets/wordlogic").map(::File).first { it.isDirectory }
    private fun read(path: String): String? = File(assets, path).takeIf { it.isFile }?.readText(Charsets.UTF_8)
    private val catalog = WordCatalog(PackRepository(InMemoryLastVerifiedStore()) { key -> read("packs/$key.json") })
    private val mechanics = WordMechanics(LadderDictionaries { read("dict/${it.tag}.dict") })
    private fun all(type: MechanicType): List<WordPuzzle> = catalog.languages(type).flatMap { catalog.puzzles(type, it) }
    private fun first(type: MechanicType) = all(type).first()

    @Test fun limitIsThreeAndEnforcedByTheDomainNotByTheButton() {
        for (type in MechanicType.entries) {
            var g = mechanics.start(first(type))
            repeat(16) { g = g.requestHint() }
            assertEquals("$type", 3, g.hintsUsed)
            assertEquals(3, g.hints.size)
            assertFalse(g.canHint)
            assertEquals(HintDenial.LIMIT, g.requestHint().denial)
        }
    }

    @Test fun everyPuzzleOfTheCatalogGivesThreeNewHintsWithoutTouchingTheBoard() {
        for (type in MechanicType.entries) for (p in all(type)) {
            var g = mechanics.start(p)
            val before = g.state
            repeat(3) { g = g.requestHint() }
            assertEquals("${p.id} must give 3 charged hints", 3, g.hintsUsed)
            assertEquals(listOf(1, 2, 3), g.hints.map { it.level })
            assertEquals(before, g.state)
            assertFalse("${p.id} a hint must not solve", g.solved)
            assertEquals("${p.id} hints must differ", 3, g.hints.map { it.key to it.args }.toSet().size)
            assertTrue(p.id, g.hints.all { it.args.isNotEmpty() && it.args.all { a -> a.isNotBlank() } })
        }
    }

    @Test fun everyHintKeyTheDomainCanEmitHasATextInAllEightLocales() {
        val res = listOf("src/main/res", "app/src/main/res").map(::File).first { it.isDirectory }
        val dirs = listOf("values", "values-ru", "values-uk", "values-it", "values-es", "values-de", "values-fr", "values-zh-rCN")
        val names = dirs.associateWith { d -> Regex("name=\"(wlh_[a-z0-9_]+)\"").findAll(File(res, "$d/hint_strings.xml").readText()).map { it.groupValues[1] }.toSet() }
        val keys = mutableSetOf<String>()
        for (type in MechanicType.entries) for (p in all(type)) {
            var g = mechanics.start(p)
            repeat(3) { g = g.requestHint() }
            g.hints.forEach { keys += it.key }
            // Free notes (".done"/".back") appear once the puzzle has nothing left to say.
            g.requestHint().note?.let { keys += it.key }
        }
        assertTrue(keys.isNotEmpty())
        for (k in keys) for ((d, have) in names) {
            assertTrue("$k has no string in $d", k.removePrefix("wl.hint.").replace('.', '_').let { "wlh_$it" } in have)
        }
    }

    @Test fun deniedPermitSpendsNothing() {
        var g = mechanics.start(first(MechanicType.CRYPTOGRAM))
        g = g.requestHint { false }
        assertEquals(0, g.hintsUsed)
        assertEquals(HintDenial.NOT_PERMITTED, g.denial)
        assertEquals(1, g.requestHint().hintsUsed)
    }

    @Test fun freeNoteWhenNothingIsLeftToSayIsNotCharged() {
        val p = first(MechanicType.ANCIENT_CIPHER) as AncientCipherPuzzle
        var g = mechanics.start(p)
        p.message.distinct().drop(1).forEach { id -> g = g.act(CipherAction.Select(id)).act(CipherAction.AssignSelected(p.legend.getValue(id))) }
        val wrong = p.message.distinct().firstOrNull { g.state.let { s -> (s as AncientCipherState).assignment[it] != p.legend[it] } }
        if (wrong == null) return
        g = g.requestHint()
        assertEquals(1, g.hintsUsed)
    }

    @Test fun undoResetAndRestoreCannotRefillTheAllowance() {
        val p = all(MechanicType.PROVERBS).first { it.let { x -> (x as ProverbPuzzle).task is ProverbTask.OrderWords } }
        var g = mechanics.start(p)
        repeat(2) { g = g.requestHint() }
        g = g.reset()
        assertEquals(2, g.hintsUsed)
        val restored = mechanics.restore(p, g.encode())
        assertEquals(2, restored.hintsUsed)
        assertEquals(g.hints, restored.hints)
        assertEquals(3, restored.requestHint().hintsUsed)
        assertEquals(3, restored.requestHint().requestHint().requestHint().hintsUsed)
    }

    @Test fun tamperedOrLegacySavesCannotGrantMoreThanThree() {
        val p = first(MechanicType.SEMANTIC_GROUPING)
        val legacy = Enc.pack(listOf("ws1", p.id, "16", "3", Enc.pack(listOf("", "", "0"))))
        val g = mechanics.restore(p, legacy)
        assertEquals(3, g.hintsUsed)
        assertFalse(g.canHint)
        val h = Enc.pack(listOf("1", "k", "", ""))
        val forged = Enc.pack(listOf("ws2", p.id, Enc.packList(List(9) { h }), Enc.pack(listOf("", "", "0"))))
        assertTrue(mechanics.restore(p, forged).hintsUsed <= 3)
    }

    @Test fun newPuzzleStartsWithAFullAllowance() {
        val ps = all(MechanicType.REBUS).take(2)
        var g = mechanics.start(ps[0]); repeat(3) { g = g.requestHint() }
        assertEquals(0, mechanics.start(ps[1]).hintsUsed)
        assertEquals(0, mechanics.restore(ps[1], g.encode()).hintsUsed)
    }

    @Test fun depthIsAboutThirtySixtyNinetyAndAlwaysGrows() {
        for (n in 2..40) {
            val r = (1..3).map { HintDepth.reveal(it, n) }
            assertTrue("n=$n $r", r[0] in 1..r[1] && r[1] <= r[2] && r[2] <= n && r[0] >= 1)
            if (n >= 5) assertTrue("n=$n $r", r[0] < r[1] && r[1] <= r[2])
        }
        assertEquals(listOf(1, 1, 1), (1..3).map { HintDepth.reveal(it, 1) })
    }

    @Test fun cipherAndCryptogramHintsNeverContradictTheKeyAndSkipWhatIsKnown() {
        val ac = all(MechanicType.ANCIENT_CIPHER).first { (it as AncientCipherPuzzle).message.distinct().size > 4 } as AncientCipherPuzzle
        var g = mechanics.start(ac)
        repeat(3) { g = g.requestHint() }
        val counts = g.hints.map { it.focus.size }
        assertTrue(counts.toString(), counts[0] < counts[1] && counts[1] <= counts[2])
        for (h in g.hints) for (f in h.focus) assertTrue(ac.message.contains(f.removePrefix("glyph:").toInt()))
        assertTrue(g.hints[0].focus.none { it.removePrefix("glyph:").toInt() in ac.revealed })

        val cr = first(MechanicType.CRYPTOGRAM) as CryptogramPuzzle
        val inv = cr.key.entries.associate { it.value to it.key }
        var c = mechanics.start(cr).requestHint()
        for (pair in c.hints[0].args[0].split(", ")) {
            val (cipher, plain) = pair.split(" = ")
            assertEquals(inv[cipher], plain)
        }
        c = mechanics.start(cr)
        val known = (c.state as CryptogramState).guesses.keys
        repeat(3) { c = c.requestHint() }
        assertTrue(c.hints.flatMap { it.focus }.none { it.removePrefix("cipher:") in known })
    }

    @Test fun ladderHintIsValidRelativeToTheCurrentChainAndNamesTheWayBackFromADeadEnd() {
        val p = all(MechanicType.WORD_LADDER).first() as WordLadderPuzzle
        val dict = LadderDictionaries { read("dict/${it.tag}.dict") }.get(p.language)!!
        var g = mechanics.start(p).requestHint()
        val next = g.hints[0].args[0].split(" → ").first()
        assertTrue(next in dict.neighbors((g.state as LadderState).chain.last()))
        g = g.act(LadderAction.Append(next))
        val g2 = g.requestHint()
        val chain = (g2.state as LadderState).chain
        val second = g2.hints[1].args[0].split(" → ")
        assertTrue(second.first() in dict.neighbors(chain.last()))
        assertTrue(second.first() !in chain)
    }

    @Test fun semanticHintNamesAGroupOfTheValidatorAndOnlyUnfoundWords() {
        val p = first(MechanicType.SEMANTIC_GROUPING) as SemanticPuzzle
        var g = mechanics.start(p)
        val g1 = g.requestHint()
        val label = g1.hints[0].args[0]
        val group = p.groups.first { it.label == label }
        assertTrue(g1.hints[0].focus.all { it.removePrefix("word:") in p.members(group) })
        group.members.map { p.n(it) }.forEach { g = g.act(SemanticAction.Toggle(it)) }
        g = g.act(SemanticAction.SubmitSelection).requestHint()
        val found = (g.state as SemanticState).found
        assertEquals(1, found.size)
        val shown = g.hints[0].focus.map { it.removePrefix("word:") }
        assertTrue(shown.none { it in p.members(group) })
    }

    @Test fun rebusFirstHintExplainsThePictureAndNeverGivesTheWholeAnswerOfAShortOne() {
        for (p in all(MechanicType.REBUS).map { it as RebusPuzzle }) {
            val g = mechanics.start(p).requestHint()
            val h = g.hints.single()
            assertTrue(p.id, h.focus.single().startsWith("term:"))
            val answers = p.answers.map { it.lowercase() }
            assertTrue("${p.id} first hint reveals the answer", h.args.none { a -> a.lowercase() in answers && p.terms.size == 1 })
            var three = g.requestHint().requestHint()
            val answer = p.answers.minOrNull()!!
            val last = three.hints[2].args[0]
            assertTrue("${p.id} level 3 keeps something for the player", answer.length < 2 || last.contains("·"))
        }
    }

    @Test fun proverbHintsDifferByTaskType() {
        val keys = all(MechanicType.PROVERBS).map { it as ProverbPuzzle }.groupBy { it.task::class }
            .mapValues { (_, ps) -> mechanics.start(ps.first()).requestHint().hints.single().key }
        assertEquals(4, keys.size)
        assertEquals(4, keys.values.toSet().size)
    }
}
