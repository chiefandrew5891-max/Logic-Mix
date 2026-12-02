package com.akynex.logicmix.domain.wordlogic.gen

import com.akynex.logicmix.domain.wordlogic.dict.DictEntry
import com.akynex.logicmix.domain.wordlogic.dict.LevelPolicy
import com.akynex.logicmix.domain.wordlogic.dict.WordDictionary
import com.akynex.logicmix.domain.wordlogic.engine.MechanicPolicy
import com.akynex.logicmix.domain.wordlogic.engine.MechanicType
import com.akynex.logicmix.domain.wordlogic.engine.PuzzleId
import com.akynex.logicmix.domain.wordlogic.engine.ReviewStatus
import com.akynex.logicmix.domain.wordlogic.mech.LadderSolver
import com.akynex.logicmix.domain.wordlogic.mech.WordLadderPuzzle
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/**
 * Procedural Word Ladder generator: BFS over the word graph (neighbours come from wildcard buckets, never a scan of the
 * whole dictionary). Fully procedural content: the only human input is the dictionary, so quality = dictionary quality.
 *
 * Difficulty is *measured*, not requested: see [rate]. The generator keeps only candidates whose measured rating equals
 * the requested level, so a level means the same thing in every language.
 */
object LadderGenerator {
    const val MAX_STEPS = 14

    /** Score = route length, word length, vocabulary rarity and branching (more alternatives = more ways to go wrong). */
    fun rate(steps: Int, wordLength: Int, avgBand: Double, avgBranching: Double): Int {
        val score = 10 * steps + 4 * (wordLength - 3) + 3 * avgBand + 2 * avgBranching
        return when {
            score < 35 -> 1
            score < 50 -> 2
            score < 65 -> 3
            score < 85 -> 4
            else -> 5
        }
    }

    private class Graph(val dict: WordDictionary, val allowed: Map<String, DictEntry>) {
        fun neighbors(w: String) = dict.neighbors(w).filter { it in allowed }
    }

    /** Generates one ladder of [level] for the dictionary's language, or reports why it could not. */
    fun generate(
        dict: WordDictionary,
        level: Int,
        seed: Long,
        number: Int,
        guard: DuplicateGuard? = null,
        maxStartTries: Int = 60,
        budget: Budget = Budget(),
    ): Generated<WordLadderPuzzle> {
        val lang = dict.language
        if (!MechanicPolicy.allows(MechanicType.WORD_LADDER, lang)) return Generated.Failed("UNSUPPORTED_LANGUAGE", 0)
        val allowed = dict.forLevel(level).filter { TextRules.length(it.normalized, lang) in 3..6 }.associateBy { it.normalized }
        if (allowed.size < 3) return Generated.Failed("DICTIONARY_TOO_SMALL", 0)
        val graph = Graph(dict, allowed)
        val rnd = DetRandom(seed)
        val starts = rnd.shuffled(allowed.keys.sorted())
        var attempts = 0
        for (start in starts.take(maxStartTries)) {
            if (budget.exhausted) return Generated.Failed("BUDGET_EXHAUSTED", attempts)
            attempts++
            val parent = HashMap<String, String?>().apply { put(start, null) }
            val dist = HashMap<String, Int>().apply { put(start, 0) }
            val queue = ArrayDeque<String>().apply { add(start) }
            while (queue.isNotEmpty() && budget.tick()) {
                val cur = queue.removeFirst()
                val d = dist.getValue(cur)
                if (d >= MAX_STEPS) continue
                for (n in graph.neighbors(cur)) if (n !in dist) { dist[n] = d + 1; parent[n] = cur; queue.add(n) }
            }
            val ends = rnd.shuffled(dist.filter { it.value >= 2 }.keys.sorted())
            for (end in ends) {
                val route = generateSequence(end) { parent[it] }.toList().reversed()
                val steps = route.size - 1
                val bands = route.map { allowed.getValue(it).frequencyBand ?: 3 }
                val branching = route.map { (graph.neighbors(it).size - 1).coerceAtLeast(0) }
                if (rate(steps, TextRules.length(start, lang), bands.average(), branching.average()) != level) continue
                // The player may use any dictionary word, so the stored minimum must hold for the full dictionary.
                if (LadderSolver.shortestPath(dict, start, end)?.let { it.size - 1 } != steps) continue
                val id = PuzzleId.format(MechanicType.WORD_LADDER, lang, number)
                val p = WordLadderPuzzle(id, lang, level, start, end, steps, dictionaryVersion = dict.version, review = ReviewStatus.AUTO_VALIDATED)
                if (guard != null && guard.check(p).duplicate) continue
                if (LadderSolver.countShortest(dict, start, end, cap = 1_000) > 200) continue // a swamp of equivalent routes is not a puzzle
                guard?.admit(p)
                return Generated.Ok(p, attempts)
            }
        }
        return Generated.Failed("NO_CANDIDATE_FOR_LEVEL", attempts)
    }
}
