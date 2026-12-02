package com.akynex.logicmix.domain.wordlogic.gen

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.dict.DictEntry
import com.akynex.logicmix.domain.wordlogic.dict.WordDictionary
import com.akynex.logicmix.domain.wordlogic.engine.ContentSource
import com.akynex.logicmix.domain.wordlogic.engine.MechanicType
import com.akynex.logicmix.domain.wordlogic.engine.PuzzleId
import com.akynex.logicmix.domain.wordlogic.mech.CryptogramCodec
import com.akynex.logicmix.domain.wordlogic.mech.CryptogramPuzzle
import com.akynex.logicmix.domain.wordlogic.mech.CryptogramSolver
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/** A vetted short text a cryptogram may be built from. The text must be a real, attributable saying, never invented. */
data class CryptoText(val text: String, val source: ContentSource)

/** Frequency and word-pattern analysis: the two tools a player (and the hint system) use against a substitution cipher. */
object CryptogramAnalysis {
    /** Letter counts of the cipher text, most frequent first (ties broken alphabetically for determinism). */
    fun frequencies(p: CryptogramPuzzle): List<Pair<String, Int>> =
        CryptogramCodec.splitUnits(p.cipherText).filter { it in p.alphabet }.groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).map { it.key to it.value }

    /** Canonical repetition pattern: "hello" and "pizza"-like words map to the same list for the same repeat structure. */
    fun pattern(units: List<String>): List<Int> {
        val seen = LinkedHashMap<String, Int>()
        return units.map { seen.getOrPut(it) { seen.size } }
    }

    /** Dictionary words that fit the cipher word's repetition pattern (the "pattern word" technique). */
    fun candidates(dict: WordDictionary, cipherWord: List<String>): List<DictEntry> {
        val pat = pattern(cipherWord)
        return dict.ofLength(cipherWord.size).filter { pattern(TextRules.units(it.normalized, dict.language)) == pat }
    }
}

/**
 * Cryptogram generator (№58). The text comes from a vetted list; the key is a seeded derangement of the used letters.
 * Letters are revealed only as far as needed for the solver to find exactly one reading within the dictionary
 * (sufficiency check), then the measured difficulty must equal the requested level. Having the source text proves
 * nothing about solvability, which is why every puzzle passes through [CryptogramSolver].
 */
object CryptogramGenerator {
    /** A cryptogram with every letter given is not a puzzle: at least this many letters stay hidden. */
    const val MIN_UNKNOWN = 2

    /** Score from unresolved letters, text length and vocabulary rarity; higher = harder. */
    fun rate(unknownLetters: Int, length: Int, avgBand: Double): Int {
        val score = unknownLetters * 4 + length * 0.5 + avgBand * 2
        return when {
            score < 20 -> 1
            score < 35 -> 2
            score < 50 -> 3
            score < 65 -> 4
            else -> 5
        }
    }

    fun generate(
        dict: WordDictionary,
        texts: List<CryptoText>,
        level: Int,
        seed: Long,
        number: Int,
        guard: DuplicateGuard? = null,
        budget: Budget = Budget(maxNodes = 300_000, timeLimitMs = 3_000),
    ): Generated<CryptogramPuzzle> {
        val lang = dict.language
        var attempts = 0
        val rnd = DetRandom(Seeds.derive(seed, level, lang.tag))
        for (t in rnd.shuffled(texts)) {
            if (budget.exhausted) return Generated.Failed("BUDGET_EXHAUSTED", attempts)
            attempts++
            val plain = CryptogramCodec.normalizeText(t.text, lang)
            val words = plain.split(" ").filter { it.isNotEmpty() }
            if (words.any { dict.entry(it.trim('\'')) == null && !dict.contains(it) }) continue
            val alphabet = CryptogramCodec.splitUnits(plain).filter { TextRules.isLetter(it, lang) }.distinct().sorted()
            if (alphabet.size < 4) continue
            val key = CryptogramCodec.makeKey(alphabet, Seeds.derive(seed, number, plain))
            val order = rnd.shuffled(alphabet.map { key.getValue(it) })
            val bands = words.map { dict.entry(it)?.frequencyBand ?: 3 }.average()
            val length = TextRules.length(plain, lang)

            fun puzzle(given: Int) = CryptogramPuzzle(
                PuzzleId.format(MechanicType.CRYPTOGRAM, lang, number), lang, level, t.text, alphabet, key, order.take(given).toSet(), source = t.source,
            )
            fun unique(given: Int): Boolean {
                val r = CryptogramSolver.solve(puzzle(given), dict, limit = 2, maxNodes = 100_000, timeLimitMs = 1_500)
                return r.complete && r.readings.size == 1
            }
            val minGiven = (0..alphabet.size).firstOrNull { unique(it) } ?: continue
            val given = (alphabet.size - MIN_UNKNOWN downTo minGiven).firstOrNull { rate(alphabet.size - it, length, bands) == level } ?: continue
            val p = puzzle(given)
            if (p.problems().isNotEmpty()) continue
            if (guard != null && guard.check(p).duplicate) continue
            guard?.admit(p)
            return Generated.Ok(p, attempts)
        }
        return Generated.Failed("NO_TEXT_FOR_LEVEL", attempts)
    }
}
