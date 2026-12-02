package com.akynex.logicmix.domain.wordlogic.mech

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.dict.WordDictionary
import com.akynex.logicmix.domain.wordlogic.engine.*
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/**
 * Word Ladder (№56): turn [start] into [end] changing exactly one letter per step; every step must be a dictionary word.
 * Not available for zh-CN in the first version (see MechanicPolicy). Diacritics are significant (`ё` ≠ `е`, `ß` ≠ `ss`).
 */
data class WordLadderPuzzle(
    override val id: String,
    override val language: ContentLanguage,
    override val difficulty: Int,
    val start: String,
    val end: String,
    /** Length of the shortest route in steps; verified against the dictionary by [LadderValidator]. */
    val minSteps: Int,
    /** When true only a route of exactly [minSteps] steps wins; otherwise any valid route does. */
    val requireMinimal: Boolean = false,
    /** Hard limit of steps, only when the task itself says so; null = no limit. */
    val maxSteps: Int? = null,
    val dictionaryVersion: String = "",
    override val review: ReviewStatus = ReviewStatus.AUTO_VALIDATED,
) : WordPuzzle {
    override val type get() = MechanicType.WORD_LADDER
    override fun canonical(includeId: Boolean) =
        Enc.canon(if (includeId) id else null, language.tag, type.code, start, end, minSteps, requireMinimal, maxSteps, dictionaryVersion)

    override fun problems(): List<String> {
        val out = mutableListOf<String>()
        if (difficulty !in 1..5) out += "difficulty must be 1..5"
        if (language == ContentLanguage.ZH_CN) out += "word ladders are not available for zh-CN"
        else {
            if (!TextRules.isPlainWord(start, language) || !TextRules.isPlainWord(end, language)) out += "start and end must be plain words"
            else {
                val n = TextRules.length(start, language)
                if (TextRules.length(end, language) != n) out += "start and end must have the same length"
                if (n !in 3..6) out += "word length must be 3..6"
                if (TextRules.same(start, end, language)) out += "start equals end"
            }
        }
        if (minSteps < 2) out += "minSteps must be at least 2"
        if (maxSteps != null && maxSteps < minSteps) out += "maxSteps is below minSteps"
        return out
    }
}

data class LadderState(val chain: List<String>)

sealed interface LadderAction {
    data class Append(val word: String) : LadderAction
    data object RemoveLast : LadderAction
}

/** [dictionaries] resolves the dictionary of a language; a missing dictionary rejects every step instead of guessing. */
class WordLadderMechanic(private val dictionaries: (ContentLanguage) -> WordDictionary?) :
    WordMechanic<WordLadderPuzzle, LadderState, LadderAction> {
    override val type = MechanicType.WORD_LADDER

    override fun initial(p: WordLadderPuzzle) = LadderState(listOf(norm(p, p.start)))

    private fun norm(p: WordLadderPuzzle, w: String) = TextRules.normalize(w, p.language)

    override fun apply(p: WordLadderPuzzle, s: LadderState, a: LadderAction): Outcome<LadderState> = when (a) {
        LadderAction.RemoveLast ->
            if (s.chain.size <= 1) Outcome.Rejected("NOTHING_TO_REMOVE") else Outcome.Applied(LadderState(s.chain.dropLast(1)))
        is LadderAction.Append -> append(p, s, a.word)
    }

    private fun append(p: WordLadderPuzzle, s: LadderState, raw: String): Outcome<LadderState> {
        val word = norm(p, raw)
        val dict = dictionaries(p.language) ?: return Outcome.Rejected("NO_DICTIONARY")
        val last = TextRules.units(s.chain.last(), p.language)
        val units = TextRules.units(word, p.language)
        if (s.chain.last() == norm(p, p.end)) return Outcome.Rejected("ALREADY_AT_END")
        if (p.maxSteps != null && s.chain.size - 1 >= p.maxSteps) return Outcome.Rejected("STEP_LIMIT")
        if (units.size != last.size) return Outcome.Rejected("WRONG_LENGTH")
        if (word in s.chain) return Outcome.Rejected(if (word == s.chain.last()) "SAME_WORD" else "ALREADY_USED")
        val diff = units.indices.count { units[it] != last[it] }
        if (diff != 1) return Outcome.Rejected("MORE_THAN_ONE_LETTER")
        if (!dict.contains(word)) return Outcome.Rejected("NOT_IN_DICT")
        return Outcome.Applied(LadderState(s.chain + word))
    }

    override fun isSolved(p: WordLadderPuzzle, s: LadderState): Boolean =
        s.chain.last() == norm(p, p.end) && (!p.requireMinimal || s.chain.size - 1 == p.minSteps)

    override fun hint(p: WordLadderPuzzle, s: LadderState, level: Int): Hint {
        val dict = dictionaries(p.language)
        val end = norm(p, p.end)
        val cur = s.chain.last()
        return when (level) {
            1 -> Hint(1, hintKey(type, 1))
            2 -> {
                val a = TextRules.units(cur, p.language); val b = TextRules.units(end, p.language)
                val pos = a.indices.firstOrNull { a[it] != b[it] }
                Hint(2, hintKey(type, 2), listOfNotNull(pos?.plus(1)?.toString()))
            }
            else -> {
                val next = dict?.let { LadderSolver.nextStep(it, cur, end, s.chain.toSet()) }
                if (next != null) Hint(3, hintKey(type, 3), listOf(next)) else Hint(3, hintKey(type, 3) + ".back")
            }
        }
    }

    override fun encode(s: LadderState) = Enc.packList(s.chain)

    /** Restores by replaying every step through the rules, so a stale or tampered save cannot create an illegal chain. */
    override fun decode(p: WordLadderPuzzle, raw: String?): LadderState {
        var state = initial(p)
        val words = raw?.let { Enc.unpackList(it) } ?: return state
        for (w in words.drop(1)) state = (apply(p, state, LadderAction.Append(w)) as? Outcome.Applied)?.state ?: break
        return state
    }
}

/** Breadth-first search over the one-letter-difference graph; neighbours come from wildcard buckets, no full scans. */
object LadderSolver {
    /** Shortest route including both ends, or null when the end is unreachable. Deterministic (neighbours sorted). */
    fun shortestPath(d: WordDictionary, start: String, end: String, maxNodes: Int = 200_000): List<String>? {
        val lang = d.language
        val s = TextRules.normalize(start, lang); val e = TextRules.normalize(end, lang)
        if (s == e) return listOf(s)
        val prev = HashMap<String, String?>()
        prev[s] = null
        val queue = ArrayDeque<String>().apply { add(s) }
        while (queue.isNotEmpty() && prev.size <= maxNodes) {
            val cur = queue.removeFirst()
            for (n in d.neighbors(cur)) {
                if (n in prev) continue
                prev[n] = cur
                if (n == e) return generateSequence(e) { prev[it] }.toList().reversed()
                queue.add(n)
            }
        }
        return null
    }

    /** Number of distinct shortest routes (capped), for the "several correct solutions" requirement. */
    fun countShortest(d: WordDictionary, start: String, end: String, cap: Long = 10_000): Long {
        val lang = d.language
        val s = TextRules.normalize(start, lang); val e = TextRules.normalize(end, lang)
        val dist = HashMap<String, Int>().apply { put(s, 0) }
        val ways = HashMap<String, Long>().apply { put(s, 1) }
        val queue = ArrayDeque<String>().apply { add(s) }
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (dist[e] != null && dist.getValue(cur) >= dist.getValue(e)) break
            for (n in d.neighbors(cur)) {
                val nd = dist.getValue(cur) + 1
                when (dist[n]) {
                    null -> { dist[n] = nd; ways[n] = ways.getValue(cur); queue.add(n) }
                    nd -> ways[n] = minOf(cap, ways.getValue(n) + ways.getValue(cur))
                    else -> {}
                }
            }
        }
        return if (dist[e] == null) 0 else ways.getValue(e)
    }

    /** First word of a shortest route from [current] to [end] that avoids words already in the chain; null = dead end. */
    fun nextStep(d: WordDictionary, current: String, end: String, used: Set<String>): String? {
        val lang = d.language
        val e = TextRules.normalize(end, lang)
        val dist = HashMap<String, Int>().apply { put(e, 0) }
        val queue = ArrayDeque<String>().apply { add(e) }
        val cur = TextRules.normalize(current, lang)
        while (queue.isNotEmpty()) {
            val w = queue.removeFirst()
            if (w == cur) break
            for (n in d.neighbors(w)) if (n !in dist && (n !in used || n == cur)) { dist[n] = dist.getValue(w) + 1; queue.add(n) }
        }
        val here = dist[cur] ?: return null
        return d.neighbors(cur).filter { it !in used && dist[it] == here - 1 }.minOrNull()
    }
}

object LadderValidator {
    /** Checks the puzzle against its dictionary: ends exist, a route exists, and [WordLadderPuzzle.minSteps] is truly minimal. */
    fun validate(p: WordLadderPuzzle, d: WordDictionary): List<String> {
        val out = p.problems().toMutableList()
        if (d.language != p.language) return out + "dictionary language differs"
        if (!d.contains(p.start)) out += "start is not in the dictionary"
        if (!d.contains(p.end)) out += "end is not in the dictionary"
        if (out.isNotEmpty()) return out
        val path = LadderSolver.shortestPath(d, p.start, p.end)
        if (path == null) out += "end is unreachable"
        else if (path.size - 1 != p.minSteps) out += "minSteps is ${p.minSteps} but the shortest route has ${path.size - 1} steps"
        return out
    }
}
