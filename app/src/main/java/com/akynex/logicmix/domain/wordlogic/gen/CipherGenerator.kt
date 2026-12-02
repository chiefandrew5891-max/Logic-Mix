package com.akynex.logicmix.domain.wordlogic.gen

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.dict.WordDictionary
import com.akynex.logicmix.domain.wordlogic.engine.ContentSource
import com.akynex.logicmix.domain.wordlogic.engine.MechanicPolicy
import com.akynex.logicmix.domain.wordlogic.engine.MechanicType
import com.akynex.logicmix.domain.wordlogic.engine.PuzzleId
import com.akynex.logicmix.domain.wordlogic.mech.*
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/** What a logical solver can deduce, used both to prove solvability and to rate difficulty objectively. */
data class CipherAnalysis(
    val unknown: Int,
    /** Rounds of constraint propagation until nothing more is deduced. */
    val rounds: Int,
    /** True when propagation alone fixes every glyph (no guessing needed). */
    val deductive: Boolean,
    val uniqueSolution: Boolean,
    val solutionCount: Int,
    val sumClues: Int,
    val knownWordClues: Int,
)

/**
 * Ancient Cipher generator (№49). Universal puzzles are language-independent (numeric symbols, invented glyph shapes);
 * language puzzles hide the letters of a dictionary word behind glyphs. Clue sets are grown until the solver proves a
 * single solution, then pruned so no clue is redundant. Glyph shapes are compact stroke paths, never bitmaps, and are
 * invented: they must not be presented as a real historical script.
 */
object CipherGenerator {
    private val original = ContentSource("AKYneX studio original", "ORIGINAL")

    private val unknownByLevel = intArrayOf(2, 3, 4, 5, 7)
    private val symbolsByLevel = intArrayOf(4, 5, 6, 7, 8)
    private val maxAnchors = intArrayOf(2, 1, 1, 0, 0)

    fun analyze(p: AncientCipherPuzzle, maxNodes: Int = 200_000): CipherAnalysis {
        val unknownGlyphs = p.glyphs.map { it.id }.filter { it !in p.revealed }
        val domains = HashMap<Int, MutableSet<String>>()
        val fixed = LinkedHashMap<Int, String>().apply { p.revealed.forEach { put(it, p.legend.getValue(it)) } }
        for (g in unknownGlyphs) domains[g] = p.symbols.filter { it !in fixed.values }.toMutableSet()
        var rounds = 0
        var changed = true
        while (changed && domains.isNotEmpty()) {
            changed = false
            for ((g, dom) in domains.entries.toList()) {
                if (g in fixed) continue
                val taken = fixed.values.toSet()
                val before = dom.size
                dom.removeAll { c -> c in taken || p.clues.any { AncientCipherPuzzle.satisfied(it, fixed + (g to c), p.symbols) == false } }
                if (dom.size == 1) fixed[g] = dom.first()
                if (dom.size != before) changed = true
            }
            // A symbol that only one open glyph can still take belongs to that glyph.
            for (c in p.symbols) {
                if (c in fixed.values) continue
                val holders = domains.filter { (g, d) -> g !in fixed && c in d }.keys
                if (holders.size == 1) { fixed[holders.first()] = c; domains.getValue(holders.first()).retainAll(setOf(c)); changed = true }
            }
            if (changed) rounds++
            if (fixed.size == p.glyphs.size) break
        }
        val res = CipherSolver.solve(p, limit = 2, maxNodes = maxNodes)
        return CipherAnalysis(
            unknownGlyphs.size, rounds, fixed.size == p.glyphs.size, res.solutions == 1 && res.complete, res.solutions,
            p.clues.count { it is CipherClue.Sum }, p.clues.count { it is CipherClue.KnownWord },
        )
    }

    /** Objective rating: unknown correspondences, deduction depth, search need and clue complexity. */
    fun rate(a: CipherAnalysis): Int {
        val score = a.unknown * 10 + a.rounds * 8 + (if (a.deductive) 0 else 15) + a.sumClues * 3 + a.knownWordClues * 2
        return when {
            score < 32 -> 1
            score < 50 -> 2
            score < 70 -> 3
            score < 90 -> 4
            else -> 5
        }
    }

    private fun forgeGlyphs(rnd: DetRandom, n: Int): List<Glyph> {
        val seen = HashSet<String>()
        val out = ArrayList<Glyph>()
        while (out.size < n) {
            val pts = (0 until 3 + rnd.nextInt(2)).map { "${rnd.nextInt(4)},${rnd.nextInt(4)}" }
            val v = "M" + pts.joinToString("L") + if (rnd.nextInt(3) == 0) "D${rnd.nextInt(4)},${rnd.nextInt(4)}" else ""
            if (pts.zipWithNext().any { it.first == it.second }) continue
            if (seen.add(v)) out += Glyph(out.size + 1, v)
        }
        return out
    }

    private fun clueCandidates(legend: Map<Int, String>, symbols: List<String>, revealed: Set<Int>, numeric: Boolean, level: Int, rnd: DetRandom, extra: List<CipherClue>): List<CipherClue> {
        val ids = legend.keys.toList()
        val pool = ArrayList<CipherClue>()
        for (g in ids.filter { it !in revealed }) pool += CipherClue.Anchor(g, legend.getValue(g))
        for (a in ids) for (b in ids) if (a != b && symbols.indexOf(legend.getValue(a)) < symbols.indexOf(legend.getValue(b))) pool += CipherClue.Order(a, b)
        if (numeric) {
            for (a in ids) for (b in ids) if (a < b) pool += CipherClue.Sum(listOf(a, b), legend.getValue(a).toInt() + legend.getValue(b).toInt())
            if (ids.size >= 5) for (a in ids) for (b in ids) for (c in ids) if (a < b && b < c) pool += CipherClue.Sum(listOf(a, b, c), listOf(a, b, c).sumOf { legend.getValue(it).toInt() })
        }
        pool += extra
        // Low levels lean on direct clues; high levels on sums and chained orders.
        val shuffled = rnd.shuffled(pool)
        return if (level <= 2) shuffled.sortedBy { if (it is CipherClue.Anchor) 0 else 1 } else shuffled.sortedBy { if (it is CipherClue.Anchor) 2 else if (it is CipherClue.Sum) 0 else 1 }
    }

    private fun assemble(
        id: String, language: ContentLanguage?, level: Int, symbols: List<String>, legend: Map<Int, String>, message: List<Int>,
        numeric: Boolean, rnd: DetRandom, extra: List<CipherClue>, budget: Budget,
    ): AncientCipherPuzzle? {
        val glyphs = forgeGlyphs(rnd, symbols.size)
        val unknownCount = unknownByLevel[level - 1].coerceAtMost(symbols.size)
        val ids = glyphs.map { it.id }
        val unknownIds = rnd.shuffled(ids).take(unknownCount).toSet()
        val revealed = ids.filter { it !in unknownIds }.toSet()
        fun make(clues: List<CipherClue>) = AncientCipherPuzzle(id, language, level, glyphs, symbols, legend, revealed, clues, message, source = original)
        val chosen = ArrayList<CipherClue>()
        var anchors = 0
        fun unique(clues: List<CipherClue>) = CipherSolver.solve(make(clues), limit = 2, maxNodes = 60_000).let { it.complete && it.solutions == 1 }
        var done = false
        for (c in clueCandidates(legend, symbols, revealed, numeric, level, rnd, extra)) {
            if (budget.exhausted) return null
            if (c is CipherClue.Anchor && anchors >= maxAnchors[level - 1]) continue
            chosen += c
            if (c is CipherClue.Anchor) anchors++
            if (unique(chosen)) { done = true; break }
        }
        if (!done) return null
        // Drop clues that are not needed for uniqueness.
        for (c in chosen.toList()) {
            val without = chosen - c
            val r = CipherSolver.solve(make(without), limit = 2, maxNodes = 60_000)
            if (r.complete && r.solutions == 1) chosen.remove(c)
        }
        return make(chosen)
    }

    /** One language-independent puzzle of [level]; `null` language, numeric symbols, no word knowledge required. */
    fun generateUniversal(level: Int, seed: Long, number: Int, budget: Budget = Budget(), maxAttempts: Int = 40): Generated<AncientCipherPuzzle> {
        require(level in 1..5)
        for (attempt in 1..maxAttempts) {
            val rnd = DetRandom(Seeds.derive(seed, level, attempt))
            val n = symbolsByLevel[level - 1]
            val symbols = (1..n).map { it.toString() }
            val perm = rnd.shuffled(symbols)
            val legend = (1..n).associateWith { perm[it - 1] }
            val message = rnd.shuffled((1..n).toList()).take(minOf(n, 4 + level))
            val p = assemble(PuzzleId.format(MechanicType.ANCIENT_CIPHER, null, number), null, level, symbols, legend, message, true, rnd, emptyList(), budget) ?: continue
            if (rate(analyze(p)) == level) return Generated.Ok(p, attempt)
        }
        return Generated.Failed("NO_CANDIDATE_FOR_LEVEL", maxAttempts)
    }

    /** A puzzle whose message is a dictionary word of [dict]'s language (the seven European languages only). */
    fun generateForLanguage(dict: WordDictionary, level: Int, seed: Long, number: Int, budget: Budget = Budget(), maxAttempts: Int = 40): Generated<AncientCipherPuzzle> {
        require(level in 1..5)
        val lang = dict.language
        if (!MechanicPolicy.allows(MechanicType.ANCIENT_CIPHER, lang)) return Generated.Failed("UNSUPPORTED_LANGUAGE", 0)
        val alphabet = TextRules.alphabet(lang)
        val wantLen = 3 + level.coerceAtMost(3)
        val pool = dict.forLevel(level).filter { e -> TextRules.isPlainWord(e.word, lang) && e.length in 3..wantLen + 1 && TextRules.units(e.normalized, lang).distinct().size >= 3 }
            .sortedBy { it.normalized }
        if (pool.isEmpty()) return Generated.Failed("DICTIONARY_TOO_SMALL", 0)
        for (attempt in 1..maxAttempts) {
            val rnd = DetRandom(Seeds.derive(seed, level, attempt, lang.tag))
            val word = rnd.pick(pool).normalized
            val units = TextRules.units(word, lang)
            val symbols = units.distinct().sortedBy { alphabet.indexOf(it) }
            val perm = rnd.shuffled((1..symbols.size).toList())
            val glyphOf = symbols.mapIndexed { i, s -> s to perm[i] }.toMap()
            val legend = glyphOf.entries.associate { it.value to it.key }
            val message = units.map { glyphOf.getValue(it) }
            val known = dict.forLevel(level).map { it.normalized }.filter { w -> w != word && TextRules.units(w, lang).let { u -> u.size >= 2 && u.all { it in glyphOf } } }.sorted()
            val extra = known.take(6).map { w -> val u = TextRules.units(w, lang); CipherClue.KnownWord(u.map { glyphOf.getValue(it) }, u) }
            val p = assemble(PuzzleId.format(MechanicType.ANCIENT_CIPHER, lang, number), lang, level, symbols, legend, message, false, rnd, extra, budget) ?: continue
            if (rate(analyze(p)) == level && p.problems().isEmpty()) return Generated.Ok(p, attempt)
        }
        return Generated.Failed("NO_CANDIDATE_FOR_LEVEL", maxAttempts)
    }
}
