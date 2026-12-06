package com.akynex.logicmix.domain.wordlogic.mech

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.engine.*
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/** A candidate group: [id] is stable, [label] is the hidden feature revealed after the group is found (human-readable, per language). */
data class SemanticGroup(val id: String, val label: String, val members: Set<String>)

/**
 * Semantic Grouping (№60). Every word belongs to exactly one group of a declared solution. [solutions] lists every
 * accepted partition (as group ids); more than one is allowed only when the alternative is justified by the label.
 * [groups] may contain extra "decoy" groups that fit some words but belong to no solution.
 */
data class SemanticPuzzle(
    override val id: String,
    override val language: ContentLanguage,
    override val difficulty: Int,
    val words: List<String>,
    val groups: List<SemanticGroup>,
    val solutions: List<Set<String>>,
    val source: ContentSource? = null,
    override val review: ReviewStatus = ReviewStatus.NEEDS_REVIEW,
) : WordPuzzle {
    override val type get() = MechanicType.SEMANTIC_GROUPING
    fun n(s: String) = TextRules.normalize(s, language)
    val normWords get() = words.map { n(it) }
    fun members(g: SemanticGroup) = g.members.map { n(it) }.toSet()

    override fun canonical(includeId: Boolean) = Enc.canon(
        if (includeId) id else null, language.tag, type.code, normWords.sorted().joinToString(","),
        groups.sortedBy { it.id }.joinToString(";") { g -> g.id + ":" + members(g).sorted().joinToString(",") },
        solutions.map { it.sorted().joinToString(",") }.sorted().joinToString(";"),
    )

    override fun problems(): List<String> {
        val out = mutableListOf<String>()
        if (difficulty !in 1..5) out += "difficulty must be 1..5"
        val nw = normWords
        if (nw.size != nw.toSet().size) out += "duplicate words"
        if (nw.size < 6) out += "at least 6 words"
        if (groups.map { it.id }.let { it.size != it.toSet().size }) out += "duplicate group ids"
        if (groups.any { it.label.isBlank() }) out += "every group needs a label"
        if (groups.any { g -> !nw.containsAll(members(g)) }) out += "a group contains a word that is not on the board"
        if (solutions.isEmpty()) out += "no declared solution"
        val byId = groups.associateBy { it.id }
        for (sol in solutions) {
            if (sol.any { it !in byId }) { out += "solution refers to a missing group"; continue }
            val cover = sol.flatMap { members(byId.getValue(it)) }
            if (cover.sorted() != nw.sorted()) out += "a declared solution is not an exact partition of the words"
        }
        if (solutions.map { it.sorted() }.let { it.size != it.toSet().size }) out += "duplicate solutions"
        if (out.isEmpty()) {
            val found = SemanticSolver.exactCovers(this)
            val declared = solutions.map { it.toSet() }.toSet()
            val undeclared = found.filter { it !in declared }
            if (undeclared.isNotEmpty()) out += "${undeclared.size} undeclared alternative partition(s) among the groups"
        }
        if (source == null || source.name.isBlank()) out += "source (author) is required"
        return out
    }

    /** True when some word fits several groups: legal, but the labels must justify it, so a person must look. */
    fun hasOverlap(): Boolean = normWords.any { w -> groups.count { w in members(it) } > 1 }
}

object SemanticSolver {
    /** Every set of groups that partitions the words exactly. Separates real alternatives from author oversights. */
    fun exactCovers(p: SemanticPuzzle, cap: Int = 64): Set<Set<String>> {
        val all = p.normWords.toSet()
        val result = LinkedHashSet<Set<String>>()
        fun go(left: Set<String>, chosen: Set<String>) {
            if (result.size >= cap) return
            if (left.isEmpty()) { result += chosen; return }
            val w = left.minOrNull()!!
            for (g in p.groups) if (g.id !in chosen) {
                val m = p.members(g)
                if (w in m && left.containsAll(m)) go(left - m, chosen + g.id)
            }
        }
        go(all, emptySet())
        return result
    }
}

data class SemanticState(val selected: Set<String> = emptySet(), val found: List<String> = emptyList(), val mistakes: Int = 0)

sealed interface SemanticAction {
    data class Toggle(val word: String) : SemanticAction
    data object SubmitSelection : SemanticAction
    data object ClearSelection : SemanticAction
}

object SemanticMechanic : WordMechanic<SemanticPuzzle, SemanticState, SemanticAction> {
    override val type = MechanicType.SEMANTIC_GROUPING
    override fun initial(p: SemanticPuzzle) = SemanticState()

    private fun foundWords(p: SemanticPuzzle, s: SemanticState) =
        s.found.flatMap { id -> p.groups.first { it.id == id }.let { p.members(it) } }.toSet()

    override fun apply(p: SemanticPuzzle, s: SemanticState, a: SemanticAction): Outcome<SemanticState> = when (a) {
        is SemanticAction.Toggle -> {
            val w = p.n(a.word)
            when {
                w !in p.normWords -> Outcome.Rejected("UNKNOWN_WORD")
                w in foundWords(p, s) -> Outcome.Rejected("ALREADY_FOUND")
                w in s.selected -> Outcome.Applied(s.copy(selected = s.selected - w))
                s.selected.size >= p.words.size - foundWords(p, s).size -> Outcome.Rejected("TOO_MANY")
                else -> Outcome.Applied(s.copy(selected = s.selected + w))
            }
        }
        SemanticAction.ClearSelection -> if (s.selected.isEmpty()) Outcome.Rejected("NOTHING_SELECTED") else Outcome.Applied(s.copy(selected = emptySet()))
        SemanticAction.SubmitSelection -> {
            if (s.selected.size < 2) Outcome.Rejected("TOO_FEW")
            else {
                // The group is accepted only if some declared solution contains it together with everything found so far.
                val hit = p.groups.firstOrNull { g -> p.members(g) == s.selected && g.id !in s.found &&
                    p.solutions.any { sol -> g.id in sol && sol.containsAll(s.found) } }
                if (hit != null) Outcome.Applied(s.copy(selected = emptySet(), found = s.found + hit.id))
                else Outcome.Applied(s.copy(selected = emptySet(), mistakes = s.mistakes + 1))
            }
        }
    }

    override fun isSolved(p: SemanticPuzzle, s: SemanticState) = p.solutions.any { it == s.found.toSet() }

    /**
     * The group to work on next: among declared solutions that agree with the groups already found, prefer the group that
     * contains the player's current selection. Level 1/2/3 name the shared feature and show about 30/60/90% of its words.
     */
    override fun hint(p: SemanticPuzzle, s: SemanticState, level: Int): Hint? {
        val found = foundWords(p, s)
        val candidates = p.solutions.filter { it.containsAll(s.found) }.flatMap { sol -> sol.filter { it !in s.found } }.distinct()
            .mapNotNull { id -> p.groups.firstOrNull { it.id == id } }
        if (candidates.isEmpty()) return null
        val g = candidates.firstOrNull { c -> s.selected.isNotEmpty() && p.members(c).containsAll(s.selected) } ?: candidates.first()
        val open = p.members(g).filter { it !in found }.sorted()
        val shown = open.take(HintDepth.reveal(level, open.size))
        return Hint(level, hintKey(type, level), listOf(g.label, shown.joinToString(", ")), shown.map { "word:$it" })
    }

    override fun encode(s: SemanticState) = Enc.pack(listOf(Enc.packList(s.selected.sorted()), Enc.packList(s.found), s.mistakes.toString()))

    /** Found groups are replayed through the rules in order; unknown or inconsistent ids are dropped. */
    override fun decode(p: SemanticPuzzle, raw: String?): SemanticState {
        val parts = raw?.let { Enc.unpack(it) }?.takeIf { it.size == 3 } ?: return initial(p)
        var st = initial(p)
        for (id in Enc.unpackList(parts[1])) {
            val g = p.groups.firstOrNull { it.id == id } ?: continue
            for (w in p.members(g)) st = (apply(p, st, SemanticAction.Toggle(w)) as? Outcome.Applied)?.state ?: st
            val before = st.found.size
            st = (apply(p, st, SemanticAction.SubmitSelection) as? Outcome.Applied)?.state ?: st
            if (st.found.size == before) st = st.copy(selected = emptySet(), mistakes = 0)
        }
        val sel = Enc.unpackList(parts[0]).map { p.n(it) }.filter { it in p.normWords && it !in foundWords(p, st) }.toSet()
        return st.copy(selected = sel, mistakes = parts[2].toIntOrNull()?.coerceAtLeast(0) ?: 0)
    }
}
