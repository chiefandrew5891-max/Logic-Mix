package com.akynex.logicmix.domain.wordlogic.mech

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.engine.*
import com.akynex.logicmix.domain.wordlogic.text.TextMode
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/** A verified proverb. Only expressions with a named source and license may be used; nothing is generated. */
data class ProverbEntry(val text: String, val meaning: String, val source: ContentSource)

/** The task shapes of Proverbs (№59). Each is checked formally; whether the expression is genuine is a content review. */
sealed interface ProverbTask {
    /** One word of the proverb is hidden; [options] contains the answer plus distractors. */
    data class FillBlank(val maskedIndex: Int, val options: List<String>) : ProverbTask
    /** Words of the proverb in scrambled order; [shuffled] must be a permutation of its words. */
    data class OrderWords(val shuffled: List<String>) : ProverbTask
    /** Two halves given separately; the player matches them to other proverbs' halves. [others] are further entries. */
    data class MatchHalves(val others: List<ProverbEntry>) : ProverbTask
    /** The meaning is shown; the player picks the proverb that expresses it among [options]. */
    data class ByMeaning(val options: List<String>) : ProverbTask
}

data class ProverbPuzzle(
    override val id: String,
    override val language: ContentLanguage,
    override val difficulty: Int,
    val entry: ProverbEntry,
    val task: ProverbTask,
    /** Other wordings of the same proverb that count as correct. */
    val variants: Set<String> = emptySet(),
    val lenientYo: Boolean = false,
    override val review: ReviewStatus = ReviewStatus.NEEDS_REVIEW,
) : WordPuzzle {
    override val type get() = MechanicType.PROVERBS
    val mode get() = if (lenientYo) TextMode.LENIENT_YO else TextMode.EXACT
    fun words(text: String = entry.text) = TextRules.tokens(text, language)
    fun n(s: String) = TextRules.normalize(s, language, mode)

    override fun canonical(includeId: Boolean) = Enc.canon(
        if (includeId) id else null, language.tag, type.code, n(entry.text), n(entry.meaning), task.toString(),
        variants.map { n(it) }.sorted().joinToString(","), lenientYo,
    )

    override fun problems(): List<String> {
        val out = mutableListOf<String>()
        if (difficulty !in 1..5) out += "difficulty must be 1..5"
        if (entry.text.isBlank() || entry.meaning.isBlank()) out += "text and meaning are required"
        if (entry.source.name.isBlank() || entry.source.license.isBlank()) out += "source and license are required"
        val w = words()
        if (w.size < 3) out += "proverb is too short"
        when (val t = task) {
            is ProverbTask.FillBlank -> {
                if (t.maskedIndex !in w.indices) out += "masked index is out of range"
                else {
                    val answer = n(w[t.maskedIndex])
                    val opts = t.options.map { n(it) }
                    if (answer !in opts) out += "the answer is missing from options"
                    if (opts.size != opts.toSet().size) out += "duplicate options"
                    if (opts.size < 3) out += "at least 3 options"
                    // A distractor must not produce another accepted wording.
                    val accepted = (variants + entry.text).map { n(it) }.toSet()
                    for (o in opts) if (o != answer) {
                        val rebuilt = w.mapIndexed { i, x -> if (i == t.maskedIndex) o else x }.joinToString(" ") { n(it) }
                        if (rebuilt in accepted.map { v -> words(v).joinToString(" ") { n(it) } }) out += "distractor '$o' recreates a valid wording"
                    }
                }
            }
            is ProverbTask.OrderWords -> {
                if (t.shuffled.map { n(it) }.sorted() != w.map { n(it) }.sorted()) out += "shuffled words must be a permutation of the proverb"
                if (t.shuffled.map { n(it) } == w.map { n(it) }) out += "shuffle equals the answer"
            }
            is ProverbTask.MatchHalves -> {
                if (t.others.isEmpty()) out += "need other entries"
                if (t.others.any { n(it.text) == n(entry.text) }) out += "duplicate entry among others"
                if (w.size < 4) out += "proverb is too short to be split"
            }
            is ProverbTask.ByMeaning -> {
                val opts = t.options.map { n(it) }
                if (n(entry.text) !in opts) out += "the answer is missing from options"
                if (opts.size != opts.toSet().size) out += "duplicate options"
                if (opts.size < 3) out += "at least 3 options"
            }
        }
        return out
    }
}

data class ProverbState(
    val chosen: List<String> = emptyList(),
    val matched: Set<String> = emptySet(),
    val mistakes: Int = 0,
    val solved: Boolean = false,
)

sealed interface ProverbAction {
    data class Choose(val value: String) : ProverbAction
    data class Place(val word: String) : ProverbAction
    data object RemoveLast : ProverbAction
    data class Match(val left: String, val right: String) : ProverbAction
}

object ProverbsMechanic : WordMechanic<ProverbPuzzle, ProverbState, ProverbAction> {
    override val type = MechanicType.PROVERBS
    override fun initial(p: ProverbPuzzle) = ProverbState()

    private fun accepted(p: ProverbPuzzle) = (p.variants + p.entry.text).map { p.words(it).joinToString(" ") { w -> p.n(w) } }.toSet()
    fun halves(p: ProverbPuzzle, e: ProverbEntry): Pair<String, String> {
        val w = p.words(e.text); val cut = w.size / 2
        return w.take(cut).joinToString(" ") to w.drop(cut).joinToString(" ")
    }

    override fun apply(p: ProverbPuzzle, s: ProverbState, a: ProverbAction): Outcome<ProverbState> {
        if (s.solved) return Outcome.Rejected("ALREADY_SOLVED")
        val t = p.task
        return when (a) {
            is ProverbAction.Choose -> when (t) {
                is ProverbTask.FillBlank -> {
                    if (t.options.none { p.n(it) == p.n(a.value) }) return Outcome.Rejected("NOT_AN_OPTION")
                    val ok = p.n(a.value) == p.n(p.words()[t.maskedIndex]) ||
                        accepted(p).any { it == p.words().mapIndexed { i, x -> if (i == t.maskedIndex) a.value else x }.joinToString(" ") { w -> p.n(w) } }
                    Outcome.Applied(if (ok) s.copy(chosen = listOf(a.value), solved = true) else s.copy(mistakes = s.mistakes + 1))
                }
                is ProverbTask.ByMeaning -> {
                    if (t.options.none { p.n(it) == p.n(a.value) }) return Outcome.Rejected("NOT_AN_OPTION")
                    val ok = p.n(a.value) == p.n(p.entry.text) || p.words(a.value).joinToString(" ") { p.n(it) } in accepted(p)
                    Outcome.Applied(if (ok) s.copy(chosen = listOf(a.value), solved = true) else s.copy(mistakes = s.mistakes + 1))
                }
                else -> Outcome.Rejected("WRONG_ACTION")
            }
            is ProverbAction.Place -> if (t !is ProverbTask.OrderWords) Outcome.Rejected("WRONG_ACTION") else {
                val remaining = t.shuffled.map { p.n(it) }.toMutableList()
                s.chosen.forEach { remaining.remove(p.n(it)) }
                if (p.n(a.word) !in remaining) return Outcome.Rejected("NOT_AVAILABLE")
                val next = s.chosen + t.shuffled.first { p.n(it) == p.n(a.word) }
                val solved = next.size == t.shuffled.size && next.joinToString(" ") { p.n(it) } in accepted(p)
                Outcome.Applied(s.copy(chosen = next, solved = solved, mistakes = s.mistakes + if (next.size == t.shuffled.size && !solved) 1 else 0))
            }
            ProverbAction.RemoveLast -> if (s.chosen.isEmpty() || t !is ProverbTask.OrderWords) Outcome.Rejected("NOTHING_TO_REMOVE") else Outcome.Applied(s.copy(chosen = s.chosen.dropLast(1)))
            is ProverbAction.Match -> if (t !is ProverbTask.MatchHalves) Outcome.Rejected("WRONG_ACTION") else {
                val all = listOf(p.entry) + t.others
                val pairs = all.map { halves(p, it) }
                val l = pairs.firstOrNull { p.n(it.first) == p.n(a.left) } ?: return Outcome.Rejected("UNKNOWN_HALF")
                if (pairs.none { p.n(it.second) == p.n(a.right) }) return Outcome.Rejected("UNKNOWN_HALF")
                if (l.first in s.matched) return Outcome.Rejected("ALREADY_MATCHED")
                if (p.n(l.second) == p.n(a.right)) {
                    val m = s.matched + l.first
                    Outcome.Applied(s.copy(matched = m, solved = m.size == pairs.size))
                } else Outcome.Applied(s.copy(mistakes = s.mistakes + 1))
            }
        }
    }

    override fun isSolved(p: ProverbPuzzle, s: ProverbState) = s.solved

    /** Hints follow the task type; each level adds information that depends on the current state (the correct prefix, unmatched pairs). */
    override fun hint(p: ProverbPuzzle, s: ProverbState, level: Int): Hint? = when (val t = p.task) {
        is ProverbTask.FillBlank -> {
            val answer = p.words()[t.maskedIndex]
            val units = TextRules.units(answer, p.language)
            val wrong = t.options.filter { p.n(it) != p.n(answer) }.sorted()
            when (level) {
                1 -> Hint(1, "wl.hint.prv.f1", listOf(p.entry.meaning, units.size.toString()), listOf("blank"))
                2 -> eliminate(level, "wl.hint.prv.f2", wrong, maxOf(1, wrong.size / 2), units.take(1).joinToString(""))
                else -> eliminate(level, "wl.hint.prv.f3", wrong, maxOf(1, wrong.size - 1), units.take(2).joinToString(""))
            }
        }
        is ProverbTask.ByMeaning -> {
            val words = p.words()
            val wrong = t.options.filter { p.n(it) != p.n(p.entry.text) }.sorted()
            when (level) {
                1 -> Hint(1, "wl.hint.prv.b1", listOf(words.first()))
                2 -> eliminate(level, "wl.hint.prv.b2", wrong, maxOf(1, wrong.size / 2), words.take(2).joinToString(" "))
                else -> eliminate(level, "wl.hint.prv.b3", wrong, maxOf(1, wrong.size - 1), words.take(3).joinToString(" "))
            }
        }
        is ProverbTask.OrderWords -> {
            val orders = (p.variants + p.entry.text).map { p.words(it) }
            val chosen = s.chosen.map { p.n(it) }
            fun prefix(o: List<String>) = chosen.indices.takeWhile { it < o.size && p.n(o[it]) == chosen[it] }.size
            val best = orders.maxByOrNull { prefix(it) } ?: p.words()
            val ok = prefix(best)
            if (chosen.size > ok) Hint(level, infoKey(type, "back"), listOf(ok.toString()))
            else {
                val rest = best.drop(ok)
                val shown = rest.take(HintDepth.reveal(level, rest.size))
                if (shown.isEmpty()) null else Hint(level, "wl.hint.prv.o$level", listOf(shown.joinToString(" "), (ok + 1).toString()), shown.map { "word:$it" })
            }
        }
        is ProverbTask.MatchHalves -> {
            val pairs = (listOf(p.entry) + t.others).map { halves(p, it) }.filter { it.first !in s.matched }
            val shown = pairs.take(HintDepth.reveal(level, pairs.size))
            if (shown.isEmpty()) null
            else Hint(level, "wl.hint.prv.m$level", listOf(shown.joinToString("; ") { "${it.first} … ${it.second}" }), shown.flatMap { listOf("left:${it.first}", "right:${it.second}") })
        }
    }

    private fun eliminate(level: Int, key: String, wrong: List<String>, count: Int, start: String): Hint? {
        val out = wrong.take(count)
        return if (out.isEmpty()) null else Hint(level, key, listOf(out.joinToString(", "), start), out.map { "option:$it" })
    }

    override fun encode(s: ProverbState) = Enc.pack(listOf(Enc.packList(s.chosen), Enc.packList(s.matched.sorted()), s.mistakes.toString()))

    /** Replays saved choices through the rules; `solved` is recomputed, never read from storage. */
    override fun decode(p: ProverbPuzzle, raw: String?): ProverbState {
        val parts = raw?.let { Enc.unpack(it) }?.takeIf { it.size == 3 } ?: return initial(p)
        var st = initial(p)
        when (p.task) {
            is ProverbTask.OrderWords -> for (w in Enc.unpackList(parts[0])) st = (apply(p, st, ProverbAction.Place(w)) as? Outcome.Applied)?.state ?: break
            is ProverbTask.MatchHalves -> {
                val pairs = (listOf(p.entry) + p.task.others).map { halves(p, it) }
                for (l in Enc.unpackList(parts[1])) pairs.firstOrNull { it.first == l }?.let { st = (apply(p, st, ProverbAction.Match(it.first, it.second)) as? Outcome.Applied)?.state ?: st }
            }
            else -> {}
        }
        return st.copy(mistakes = parts[2].toIntOrNull()?.coerceAtLeast(0) ?: 0)
    }
}
