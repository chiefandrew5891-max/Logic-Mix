package com.akynex.logicmix.domain.wordlogic.gen

import com.akynex.logicmix.domain.wordlogic.engine.WordPuzzle
import com.akynex.logicmix.domain.wordlogic.mech.*
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/**
 * Prevents duplicate and near-duplicate puzzles inside one catalog. The check is by meaning of the content, not by id:
 * two puzzles with different ids but the same ladder endpoints, cryptogram text, rebus answer or word set collide.
 * Heuristic limits: cipher structure is compared by symbols/answer/clue kinds, not by every possible glyph renaming.
 */
class DuplicateGuard(private val maxEndpointUses: Int = 2, private val maxTasksPerProverb: Int = 2) {
    data class Verdict(val duplicate: Boolean, val reason: String? = null) {
        companion object { val OK = Verdict(false) }
    }

    private val ids = HashSet<String>()
    private val keys = HashSet<String>()
    private val endpointUses = HashMap<String, Int>()
    private val proverbTasks = HashMap<String, MutableSet<String>>()

    private fun key(p: WordPuzzle): String {
        val lang = p.language?.tag ?: "uni"
        return when (p) {
            is WordLadderPuzzle -> listOf(TextRules.normalize(p.start, p.language), TextRules.normalize(p.end, p.language)).sorted().joinToString("|", "lad|$lang|")
            is CryptogramPuzzle -> "cry|$lang|" + TextRules.normalize(p.plaintext, p.language)
            is RebusPuzzle -> "reb|$lang|" + p.answers.map { TextRules.normalize(it, p.language) }.sorted().joinToString(",")
            is ProverbPuzzle -> "prv|$lang|" + TextRules.normalize(p.entry.text, p.language) + "|" + p.task::class.simpleName
            is SemanticPuzzle -> "sem|$lang|" + p.normWords.sorted().joinToString(",")
            is AncientCipherPuzzle -> "ac|$lang|${p.symbols.joinToString("")}|${p.acceptedAnswers().sorted()}|${p.revealed.size}|${p.clues.map { it::class.simpleName.orEmpty() }.sorted()}"
            else -> p.contentKey()
        }
    }

    /** Checks without registering. */
    fun check(p: WordPuzzle): Verdict {
        if (p.id in ids) return Verdict(true, "DUPLICATE_ID")
        if (key(p) in keys) return Verdict(true, "DUPLICATE_CONTENT")
        if (p is WordLadderPuzzle) {
            val lang = p.language
            for (w in listOf(p.start, p.end)) if ((endpointUses[lang.tag + w] ?: 0) >= maxEndpointUses) return Verdict(true, "OVERUSED_ENDPOINT:$w")
        }
        if (p is ProverbPuzzle && (proverbTasks[p.language.tag + TextRules.normalize(p.entry.text, p.language)]?.size ?: 0) >= maxTasksPerProverb) return Verdict(true, "TOO_MANY_TASKS_FOR_PROVERB")
        return Verdict.OK
    }

    /** Registers the puzzle when it is not a duplicate; returns the verdict. */
    fun admit(p: WordPuzzle): Verdict {
        val v = check(p)
        if (v.duplicate) return v
        ids += p.id; keys += key(p)
        if (p is WordLadderPuzzle) for (w in listOf(p.start, p.end)) endpointUses.merge(p.language.tag + w, 1, Int::plus)
        if (p is ProverbPuzzle) proverbTasks.getOrPut(p.language.tag + TextRules.normalize(p.entry.text, p.language)) { HashSet() } += p.task::class.simpleName.orEmpty()
        return Verdict.OK
    }
}
