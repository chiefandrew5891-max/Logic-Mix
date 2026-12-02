package com.akynex.logicmix.domain.wordlogic.mech

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.engine.*
import com.akynex.logicmix.domain.wordlogic.text.TextMode
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/**
 * One building block of a rebus. Formal transformations of letters ([Drop], [Replace], [Reverse], [Add], [Pick], [Swap])
 * are evaluated automatically; what a picture shows ([Pic.word]) and why the puzzle is fun can only be judged by a person.
 * Indices are 1-based letter positions; negative indices count from the end (-1 = last letter).
 */
sealed interface RebusTerm {
    data class Lit(val text: String) : RebusTerm

    /** A picture drawn as vector art; [word] is what it shows in this language, [pictureId] names the vector drawing. */
    data class Pic(val word: String, val pictureId: String) : RebusTerm
    data class Num(val value: Int) : RebusTerm
    data class Drop(val src: RebusTerm, val index: Int) : RebusTerm
    data class Replace(val src: RebusTerm, val from: String, val to: String) : RebusTerm
    data class Reverse(val src: RebusTerm) : RebusTerm
    data class Add(val src: RebusTerm, val text: String, val atEnd: Boolean) : RebusTerm
    data class Pick(val src: RebusTerm, val index: Int) : RebusTerm
    data class Swap(val src: RebusTerm, val i: Int, val j: Int) : RebusTerm
}

object RebusEvaluator {
    /** Units of the term's value, or null when an operation does not fit (index out of range, missing letter). */
    fun eval(t: RebusTerm, lang: ContentLanguage): List<String>? = when (t) {
        is RebusTerm.Lit -> TextRules.units(t.text, lang)
        is RebusTerm.Pic -> TextRules.units(t.word, lang)
        is RebusTerm.Num -> TextRules.units(t.value.toString(), lang)
        is RebusTerm.Drop -> eval(t.src, lang)?.let { u -> pos(t.index, u.size)?.let { i -> u.filterIndexed { k, _ -> k != i } } }
        is RebusTerm.Pick -> eval(t.src, lang)?.let { u -> pos(t.index, u.size)?.let { listOf(u[it]) } }
        is RebusTerm.Replace -> eval(t.src, lang)?.let { u ->
            val from = TextRules.normalize(t.from, lang)
            if (from !in u) null else u.map { if (it == from) TextRules.normalize(t.to, lang) else it }
        }
        is RebusTerm.Reverse -> eval(t.src, lang)?.reversed()
        is RebusTerm.Add -> eval(t.src, lang)?.let { u ->
            val extra = TextRules.units(t.text, lang)
            if (t.atEnd) u + extra else extra + u
        }
        is RebusTerm.Swap -> eval(t.src, lang)?.let { u ->
            val a = pos(t.i, u.size); val b = pos(t.j, u.size)
            if (a == null || b == null) null else u.toMutableList().also { val x = it[a]; it[a] = it[b]; it[b] = x }
        }
    }

    private fun pos(index: Int, size: Int): Int? {
        val i = if (index > 0) index - 1 else if (index < 0) size + index else return null
        return i.takeIf { it in 0 until size }
    }

    fun evalAll(terms: List<RebusTerm>, lang: ContentLanguage): String? =
        terms.map { eval(it, lang) ?: return null }.flatten().joinToString("")

    fun hasPicture(t: RebusTerm): Boolean = when (t) {
        is RebusTerm.Pic -> true
        is RebusTerm.Drop -> hasPicture(t.src)
        is RebusTerm.Pick -> hasPicture(t.src)
        is RebusTerm.Replace -> hasPicture(t.src)
        is RebusTerm.Reverse -> hasPicture(t.src)
        is RebusTerm.Add -> hasPicture(t.src)
        is RebusTerm.Swap -> hasPicture(t.src)
        else -> false
    }

    fun describe(t: RebusTerm): String = when (t) {
        is RebusTerm.Lit -> "L(${t.text})"
        is RebusTerm.Pic -> "P(${t.word},${t.pictureId})"
        is RebusTerm.Num -> "N(${t.value})"
        is RebusTerm.Drop -> "D(${describe(t.src)},${t.index})"
        is RebusTerm.Pick -> "K(${describe(t.src)},${t.index})"
        is RebusTerm.Replace -> "R(${describe(t.src)},${t.from},${t.to})"
        is RebusTerm.Reverse -> "V(${describe(t.src)})"
        is RebusTerm.Add -> "A(${describe(t.src)},${t.text},${t.atEnd})"
        is RebusTerm.Swap -> "S(${describe(t.src)},${t.i},${t.j})"
    }
}

/**
 * Rebus (№57): authored per language, never machine-translated. [rows] arranges term indices spatially (each inner list
 * is one row; e.g. above/below/inside layouts); when empty the terms are shown in one row.
 */
data class RebusPuzzle(
    override val id: String,
    override val language: ContentLanguage,
    override val difficulty: Int,
    val terms: List<RebusTerm>,
    val rows: List<List<Int>> = emptyList(),
    val answers: Set<String>,
    val explanation: String,
    /** True when [terms] fully determine the answer, so [RebusEvaluator] can check it automatically. */
    val formal: Boolean = true,
    val lenientYo: Boolean = false,
    val source: ContentSource? = null,
    override val review: ReviewStatus = ReviewStatus.NEEDS_REVIEW,
) : WordPuzzle {
    override val type get() = MechanicType.REBUS
    val mode get() = if (lenientYo) TextMode.LENIENT_YO else TextMode.EXACT

    /** Pictures and the cleverness of the puzzle cannot be verified by code. */
    val needsHumanReview: Boolean get() = !formal || terms.any { RebusEvaluator.hasPicture(it) } || review != ReviewStatus.HUMAN_VERIFIED

    override fun canonical(includeId: Boolean) = Enc.canon(
        if (includeId) id else null, language.tag, type.code, terms.joinToString(";") { RebusEvaluator.describe(it) },
        rows.joinToString(";") { it.joinToString(",") }, answers.map { TextRules.normalize(it, language) }.sorted().joinToString(","), formal, lenientYo,
    )

    override fun problems(): List<String> {
        val out = mutableListOf<String>()
        if (difficulty !in 1..5) out += "difficulty must be 1..5"
        if (terms.isEmpty()) out += "no terms"
        if (answers.isEmpty() || answers.any { it.isBlank() }) out += "answers must be a non-empty set of non-blank words"
        if (explanation.isBlank()) out += "explanation is required"
        if (rows.flatten().any { it !in terms.indices }) out += "layout refers to a missing term"
        if (rows.isNotEmpty() && rows.flatten().sorted() != terms.indices.toList()) out += "layout must place every term exactly once"
        val evaluated = RebusEvaluator.evalAll(terms, language)
        if (evaluated == null) out += "a transformation does not fit its operand"
        else if (formal && answers.none { TextRules.same(it, evaluated, language, mode) }) out += "formal result '$evaluated' is not among the answers"
        return out
    }
}

data class RebusState(val input: String = "", val attempts: Int = 0, val solved: Boolean = false)

sealed interface RebusAction {
    data class SetInput(val text: String) : RebusAction
    data object Submit : RebusAction
}

object RebusMechanic : WordMechanic<RebusPuzzle, RebusState, RebusAction> {
    override val type = MechanicType.REBUS
    override fun initial(p: RebusPuzzle) = RebusState()

    override fun apply(p: RebusPuzzle, s: RebusState, a: RebusAction): Outcome<RebusState> = when (a) {
        is RebusAction.SetInput -> if (a.text.length > 64) Outcome.Rejected("TOO_LONG") else Outcome.Applied(s.copy(input = a.text))
        RebusAction.Submit -> when {
            s.input.isBlank() -> Outcome.Rejected("EMPTY")
            p.answers.any { TextRules.same(it, s.input, p.language, p.mode) } -> Outcome.Applied(s.copy(solved = true))
            else -> Outcome.Applied(s.copy(attempts = s.attempts + 1))
        }
    }

    override fun isSolved(p: RebusPuzzle, s: RebusState) = s.solved

    override fun hint(p: RebusPuzzle, s: RebusState, level: Int): Hint = when (level) {
        1 -> Hint(1, hintKey(type, 1))
        2 -> Hint(2, hintKey(type, 2), listOf(p.terms.size.toString()))
        else -> {
            val first = p.terms.firstNotNullOfOrNull { RebusEvaluator.eval(it, p.language) }?.joinToString("")
            Hint(3, hintKey(type, 3), listOfNotNull(first))
        }
    }

    override fun encode(s: RebusState) = Enc.pack(listOf(s.input, s.attempts.toString()))

    /** The solved flag is not stored: a restored input must be submitted again, so a tampered save cannot win. */
    override fun decode(p: RebusPuzzle, raw: String?): RebusState {
        val parts = raw?.let { Enc.unpack(it) }?.takeIf { it.size == 2 } ?: return initial(p)
        return RebusState(parts[0].take(64), parts[1].toIntOrNull()?.coerceAtLeast(0) ?: 0)
    }
}
