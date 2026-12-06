package com.akynex.logicmix.domain.wordlogic.mech

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.engine.*
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/**
 * Ancient Cipher (№49). The key is a legend `glyph -> symbol`, partly revealed; the player deduces the missing entries
 * from clues (known words, anchors, order, sums), not by frequency analysis (that is the Cryptograms mechanic).
 * Glyph alphabets are invented, never presented as a real historical script. [Glyph.vector] is a compact vector
 * description (a shape id or an SVG-like path) that the UI draws; no bitmaps.
 */
data class Glyph(val id: Int, val vector: String)

sealed interface CipherClue {
    /** The glyph sequence reads as these symbols (a Rosetta-style sample). */
    data class KnownWord(val glyphs: List<Int>, val symbols: List<String>) : CipherClue
    data class Anchor(val glyph: Int, val symbol: String) : CipherClue

    /** The symbol of [lower] comes before the symbol of [higher] in the puzzle's symbol order. */
    data class Order(val lower: Int, val higher: Int) : CipherClue

    /** Numeric symbols only: the symbols of these glyphs add up to [total]. */
    data class Sum(val glyphs: List<Int>, val total: Int) : CipherClue
}

data class AncientCipherPuzzle(
    override val id: String,
    override val language: ContentLanguage?,
    override val difficulty: Int,
    val glyphs: List<Glyph>,
    /** Allowed answer symbols in their natural order (letters, digits or abstract tokens). */
    val symbols: List<String>,
    /** The complete key; hidden from the player except for [revealed]. */
    val legend: Map<Int, String>,
    val revealed: Set<Int>,
    val clues: List<CipherClue>,
    val message: List<Int>,
    /** Accepted decoded messages; empty means "exactly the message decoded with [legend]". */
    val answers: Set<String> = emptySet(),
    val source: ContentSource? = null,
    override val review: ReviewStatus = ReviewStatus.AUTO_VALIDATED,
) : WordPuzzle {
    override val type get() = MechanicType.ANCIENT_CIPHER

    fun decode(assignment: Map<Int, String>): String? =
        message.map { assignment[it] ?: return null }.joinToString("")

    fun acceptedAnswers(): Set<String> = if (answers.isNotEmpty()) answers else setOfNotNull(decode(legend))

    override fun canonical(includeId: Boolean): String = Enc.canon(
        if (includeId) id else null, language?.tag, type.code,
        glyphs.joinToString(",") { "${it.id}:${it.vector}" }, symbols.joinToString(","),
        legend.toSortedMap().entries.joinToString(",") { "${it.key}=${it.value}" }, revealed.sorted().joinToString(","),
        clues.joinToString(";") { clueText(it) }, message.joinToString(","), answers.sorted().joinToString(","),
    )

    override fun problems(): List<String> {
        val out = mutableListOf<String>()
        val ids = glyphs.map { it.id }
        if (difficulty !in 1..5) out += "difficulty must be 1..5"
        if (ids.size != ids.toSet().size) out += "duplicate glyph ids"
        if (glyphs.any { it.vector.isBlank() }) out += "glyph without a vector description"
        if (symbols.size != symbols.toSet().size) out += "duplicate symbols"
        if (legend.keys != ids.toSet()) out += "legend must cover exactly the glyphs"
        if (legend.values.toSet().size != legend.size) out += "legend is not one-to-one"
        if (!symbols.containsAll(legend.values)) out += "legend uses a symbol that is not allowed"
        if (!ids.containsAll(revealed)) out += "revealed glyph does not exist"
        if (message.isEmpty() || !ids.containsAll(message)) out += "message must be non-empty and use known glyphs"
        if (clues.any { c -> glyphsOf(c).any { it !in ids } }) out += "clue refers to an unknown glyph"
        if (out.isEmpty()) {
            val bad = clues.filter { satisfied(it, legend, symbols) == false }
            if (bad.isNotEmpty()) out += "legend contradicts ${bad.size} clue(s)"
            if (decode(legend) == null) out += "message cannot be decoded"
            if (answers.isNotEmpty() && decode(legend) !in answers) out += "the legend's reading is not among the answers"
        }
        return out
    }

    companion object {
        fun clueText(c: CipherClue): String = when (c) {
            is CipherClue.KnownWord -> "W${c.glyphs}>${c.symbols}"
            is CipherClue.Anchor -> "A${c.glyph}=${c.symbol}"
            is CipherClue.Order -> "O${c.lower}<${c.higher}"
            is CipherClue.Sum -> "S${c.glyphs}=${c.total}"
        }

        fun glyphsOf(c: CipherClue): List<Int> = when (c) {
            is CipherClue.KnownWord -> c.glyphs
            is CipherClue.Anchor -> listOf(c.glyph)
            is CipherClue.Order -> listOf(c.lower, c.higher)
            is CipherClue.Sum -> c.glyphs
        }

        /** false = violated by the (possibly partial) assignment, true = satisfied, null = cannot be decided yet. */
        fun satisfied(c: CipherClue, a: Map<Int, String>, symbols: List<String>): Boolean? = when (c) {
            is CipherClue.Anchor -> a[c.glyph]?.let { it == c.symbol }
            is CipherClue.KnownWord -> {
                val known = c.glyphs.indices.filter { a[c.glyphs[it]] != null }
                when {
                    known.any { a[c.glyphs[it]] != c.symbols[it] } -> false
                    known.size == c.glyphs.size -> true
                    else -> null
                }
            }
            is CipherClue.Order -> {
                val lo = a[c.lower]?.let { symbols.indexOf(it) }
                val hi = a[c.higher]?.let { symbols.indexOf(it) }
                if (lo == null || hi == null) null else lo < hi
            }
            is CipherClue.Sum -> {
                val values = c.glyphs.map { g -> a[g]?.toIntOrNull() }
                val sum = values.filterNotNull().sum()
                when {
                    values.any { it == null } -> if (sum > c.total) false else null
                    else -> sum == c.total
                }
            }
        }
    }
}

data class AncientCipherState(val assignment: Map<Int, String>, val selected: Int? = null)

sealed interface CipherAction {
    data class Select(val glyph: Int?) : CipherAction
    data class Assign(val glyph: Int, val symbol: String) : CipherAction

    /** Uses the glyph that is *currently selected in the state*, so a symbol pad needs no captured glyph. */
    data class AssignSelected(val symbol: String) : CipherAction
    data class Clear(val glyph: Int) : CipherAction
}

object AncientCipherMechanic : WordMechanic<AncientCipherPuzzle, AncientCipherState, CipherAction> {
    override val type = MechanicType.ANCIENT_CIPHER

    override fun initial(p: AncientCipherPuzzle) =
        AncientCipherState(p.revealed.associateWith { p.legend.getValue(it) })

    override fun apply(p: AncientCipherPuzzle, s: AncientCipherState, a: CipherAction): Outcome<AncientCipherState> = when (a) {
        is CipherAction.Select -> when {
            a.glyph != null && p.glyphs.none { it.id == a.glyph } -> Outcome.Rejected("UNKNOWN_GLYPH")
            else -> Outcome.Applied(s.copy(selected = a.glyph))
        }
        is CipherAction.Assign -> assign(p, s, a.glyph, a.symbol)
        is CipherAction.AssignSelected -> s.selected?.let { assign(p, s, it, a.symbol) } ?: Outcome.Rejected("NO_SELECTION")
        is CipherAction.Clear -> when {
            a.glyph in p.revealed -> Outcome.Rejected("LOCKED")
            a.glyph !in s.assignment -> Outcome.Rejected("NOT_ASSIGNED")
            else -> Outcome.Applied(s.copy(assignment = s.assignment - a.glyph))
        }
    }

    private fun assign(p: AncientCipherPuzzle, s: AncientCipherState, glyph: Int, symbol: String): Outcome<AncientCipherState> = when {
        p.glyphs.none { it.id == glyph } -> Outcome.Rejected("UNKNOWN_GLYPH")
        glyph in p.revealed -> Outcome.Rejected("LOCKED")
        symbol !in p.symbols -> Outcome.Rejected("UNKNOWN_SYMBOL")
        s.assignment.any { it.key != glyph && it.value == symbol } -> Outcome.Rejected("DUPLICATE_SYMBOL")
        else -> Outcome.Applied(s.copy(assignment = s.assignment + (glyph to symbol)))
    }

    override fun isSolved(p: AncientCipherPuzzle, s: AncientCipherState): Boolean {
        val text = p.decode(s.assignment) ?: return false
        return p.acceptedAnswers().any { it == text || (p.language != null && TextRules.same(it, text, p.language!!)) }
    }

    /**
     * Glyphs of the message that the player has not got right yet (missing or wrong), most constrained (used by clues) first.
     * Level 1/2/3 reveal the key of about 30/60/90% of them, cumulatively, highlighting exactly those signs.
     */
    override fun hint(p: AncientCipherPuzzle, s: AncientCipherState, level: Int): Hint? {
        val open = p.message.distinct().filter { s.assignment[it] != p.legend[it] }
        if (open.isEmpty()) return Hint(level, infoKey(type, "done"))
        val byClue = open.sortedBy { g -> if (p.clues.any { g in AncientCipherPuzzle.glyphsOf(it) }) 0 else 1 }
        val shown = byClue.take(HintDepth.reveal(level, open.size)).toSet()
        val inMessageOrder = p.message.distinct().filter { it in shown }
        return Hint(
            level, hintKey(type, level),
            listOf(inMessageOrder.joinToString(", ") { p.legend.getValue(it) }),
            inMessageOrder.map { "glyph:$it" },
        )
    }

    override fun encode(s: AncientCipherState) =
        Enc.pack(listOf(Enc.packMap(s.assignment.mapKeys { it.key.toString() }), s.selected?.toString() ?: ""))

    override fun decode(p: AncientCipherPuzzle, raw: String?): AncientCipherState {
        val base = initial(p)
        val parts = raw?.let { Enc.unpack(it) }?.takeIf { it.size == 2 } ?: return base
        val ids = p.glyphs.map { it.id }.toSet()
        val used = HashSet<String>(base.assignment.values)
        val restored = LinkedHashMap(base.assignment)
        for ((k, v) in Enc.unpackMap(parts[0])) {
            val g = k.toIntOrNull() ?: continue
            if (g in ids && g !in p.revealed && v in p.symbols && used.add(v)) restored[g] = v
        }
        return AncientCipherState(restored, parts[1].toIntOrNull()?.takeIf { it in ids })
    }
}

/** Depth-first search over the missing legend entries. Used to prove that the clues fix the key uniquely. */
object CipherSolver {
    data class Result(val solutions: Int, val complete: Boolean, val firstSolution: Map<Int, String>?)

    fun solve(p: AncientCipherPuzzle, limit: Int = 2, maxNodes: Int = 200_000): Result {
        val start = LinkedHashMap<Int, String>()
        p.revealed.forEach { start[it] = p.legend.getValue(it) }
        for (c in p.clues) when (c) {
            is CipherClue.Anchor -> if (!put(start, c.glyph, c.symbol)) return Result(0, true, null)
            is CipherClue.KnownWord -> c.glyphs.forEachIndexed { i, g -> if (!put(start, g, c.symbols[i])) return Result(0, true, null) }
            else -> {}
        }
        val order = p.glyphs.map { it.id }.filter { it !in start }
        var nodes = 0
        var found = 0
        var first: Map<Int, String>? = null
        var aborted = false
        fun ok(a: Map<Int, String>) = p.clues.none { AncientCipherPuzzle.satisfied(it, a, p.symbols) == false }
        fun go(i: Int, a: MutableMap<Int, String>) {
            if (aborted || found >= limit) return
            if (i == order.size) { if (ok(a)) { found++; if (first == null) first = LinkedHashMap(a) }; return }
            val g = order[i]
            for (sym in p.symbols) {
                if (a.containsValue(sym)) continue
                if (++nodes > maxNodes) { aborted = true; return }
                a[g] = sym
                if (ok(a)) go(i + 1, a)
                a.remove(g)
            }
        }
        if (ok(start) && start.values.toSet().size == start.size) go(0, start)
        return Result(found, !aborted, first)
    }

    private fun put(m: MutableMap<Int, String>, g: Int, s: String): Boolean {
        val cur = m[g]
        if (cur != null) return cur == s
        if (m.containsValue(s)) return false
        m[g] = s
        return true
    }
}
