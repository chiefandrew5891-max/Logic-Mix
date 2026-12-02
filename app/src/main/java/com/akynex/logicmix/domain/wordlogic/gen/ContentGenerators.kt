package com.akynex.logicmix.domain.wordlogic.gen

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.dict.WordDictionary
import com.akynex.logicmix.domain.wordlogic.engine.ContentSource
import com.akynex.logicmix.domain.wordlogic.engine.MechanicType
import com.akynex.logicmix.domain.wordlogic.engine.PuzzleId
import com.akynex.logicmix.domain.wordlogic.engine.ReviewStatus
import com.akynex.logicmix.domain.wordlogic.mech.*
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/**
 * Rebus (№57) builder for the formal part only: a dictionary word is transformed by letter operations and the
 * result must be a dictionary word. The evaluator proves the arithmetic; whether the picture clue is funny or fair
 * is not checkable, so every result is NEEDS_REVIEW. Letter operations are not defined for zh-CN (authored there).
 */
object RebusBuilder {
    private val AUTHOR = ContentSource("AKYneX studio (formal rebus builder)", "ORIGINAL")

    fun generate(dict: WordDictionary, level: Int, seed: Long, number: Int, guard: DuplicateGuard? = null): Generated<RebusPuzzle> {
        val lang = dict.language
        if (lang == ContentLanguage.ZH_CN) return Generated.Failed("UNSUPPORTED_LANGUAGE", 0)
        val rnd = DetRandom(Seeds.derive(seed, level, lang.tag))
        val letters = dict.upToBand(5).flatMap { TextRules.units(it.normalized, lang) }.distinct().sorted()
        var attempts = 0
        for (e in rnd.shuffled(dict.forLevel(level).filter { it.length in 4..7 })) {
            attempts++
            val src = RebusTerm.Lit(e.normalized)
            val last = src.text.length
            val ops: List<RebusTerm> = when (level) {
                1 -> listOf(RebusTerm.Drop(src, -1)) + letters.map { RebusTerm.Add(src, it, true) }
                2 -> listOf(RebusTerm.Drop(src, 1), RebusTerm.Reverse(src)) + letters.map { RebusTerm.Add(src, it, false) }
                3 -> (2..last).map { RebusTerm.Swap(src, 1, it) } + letters.flatMap { f -> TextRules.units(e.normalized, lang).distinct().filter { it != f }.map { t -> RebusTerm.Replace(src, t, f) } }
                4 -> (1 until last).flatMap { i -> (i + 1..last).map { j -> RebusTerm.Swap(src, i, j) } }
                else -> listOf(RebusTerm.Drop(RebusTerm.Reverse(src), -1), RebusTerm.Drop(RebusTerm.Reverse(src), 1)) + letters.map { RebusTerm.Add(RebusTerm.Reverse(src), it, true) }
            }
            val hit = ops.firstNotNullOfOrNull { op ->
                RebusEvaluator.evalAll(listOf(op), lang)?.takeIf { it != e.normalized && dict.contains(it) }?.let { op to it }
            } ?: continue
            val (op, result) = hit
            val p = RebusPuzzle(
                PuzzleId.format(MechanicType.REBUS, lang, number), lang, level, listOf(op), emptyList(), setOf(result),
                "${e.normalized}: " + describe(op), formal = true, source = AUTHOR, review = ReviewStatus.NEEDS_REVIEW,
            )
            if (p.problems().isNotEmpty()) continue
            if (guard != null && guard.check(p).duplicate) continue
            guard?.admit(p)
            return Generated.Ok(p, attempts)
        }
        return Generated.Failed("NO_WORD_FOR_LEVEL", attempts)
    }

    private fun describe(t: RebusTerm): String = when (t) {
        is RebusTerm.Lit -> t.text
        is RebusTerm.Drop -> "drop letter ${t.index} of (${describe(t.src)})"
        is RebusTerm.Reverse -> "reverse (${describe(t.src)})"
        is RebusTerm.Swap -> "swap letters ${t.i} and ${t.j} of (${describe(t.src)})"
        is RebusTerm.Add -> "add '${t.text}' at the ${if (t.atEnd) "end" else "start"} of (${describe(t.src)})"
        is RebusTerm.Replace -> "replace '${t.from}' by '${t.to}' in (${describe(t.src)})"
        else -> t.toString()
    }
}

/** Real proverbs only. Distractors are real words from the same library, and every candidate puzzle is re-validated. */
object ProverbTaskBuilder {
    fun generate(library: List<ProverbEntry>, language: ContentLanguage, level: Int, seed: Long, number: Int, guard: DuplicateGuard? = null): Generated<ProverbPuzzle> {
        val rnd = DetRandom(Seeds.derive(seed, level, language.tag))
        val pool = library.flatMap { TextRules.tokens(it.text, language) }.distinct()
        val minLen = if (language == ContentLanguage.ZH_CN) 1 else 3
        var attempts = 0
        for (entry in rnd.shuffled(library)) {
            attempts++
            val words = TextRules.tokens(entry.text, language)
            val task: ProverbTask = when (level) {
                1, 5 -> {
                    val idx = words.indices.maxByOrNull { TextRules.length(words[it], language) } ?: continue
                    val answer = words[idx]
                    val wrong = rnd.shuffled(pool.filter { TextRules.normalize(it, language) != TextRules.normalize(answer, language) && TextRules.length(it, language) >= minLen && it !in words })
                        .take(if (level == 1) 2 else 3)
                    ProverbTask.FillBlank(idx, rnd.shuffled(wrong + answer))
                }
                2 -> {
                    val others = library.filter { TextRules.normalize(it.text, language) != TextRules.normalize(entry.text, language) && it.meaning != entry.meaning }
                    if (others.size < 2) continue
                    ProverbTask.ByMeaning(rnd.shuffled(rnd.shuffled(others).take(3).map { it.text } + entry.text))
                }
                3 -> ProverbTask.OrderWords(rnd.shuffled(words).let { if (it == words) it.reversed() else it })
                else -> ProverbTask.MatchHalves(library.filter { TextRules.normalize(it.text, language) != TextRules.normalize(entry.text, language) }.take(3))
            }
            val p = ProverbPuzzle(PuzzleId.format(MechanicType.PROVERBS, language, number), language, level, entry, task, review = ReviewStatus.NEEDS_REVIEW)
            if (p.problems().isNotEmpty()) continue
            if (guard != null && guard.check(p).duplicate) continue
            guard?.admit(p)
            return Generated.Ok(p, attempts)
        }
        return Generated.Failed("NO_ENTRY_FOR_LEVEL", attempts)
    }
}

/** A themed word list plus optional cross-category "associations" used as decoys on hard levels. */
data class Lexicon(val categories: Map<String, List<String>>, val associations: Map<String, List<String>> = emptyMap())

/** Semantic Grouping (№60). Tag checks cannot prove meaning is unambiguous, so output is always NEEDS_REVIEW. */
object SemanticGenerator {
    private val SHAPE = listOf(2 to 3, 3 to 3, 3 to 4, 4 to 4, 4 to 4) // groups x members per level

    fun generate(lex: Lexicon, language: ContentLanguage, level: Int, seed: Long, number: Int, source: ContentSource, guard: DuplicateGuard? = null): Generated<SemanticPuzzle> {
        val (groupsN, size) = SHAPE[level.coerceIn(1, 5) - 1]
        val rnd = DetRandom(Seeds.derive(seed, level, language.tag, number))
        var attempts = 0
        repeat(40) {
            attempts++
            val cats = rnd.shuffled(lex.categories.keys.toList()).take(groupsN)
            if (cats.size < groupsN) return Generated.Failed("NOT_ENOUGH_CATEGORIES", attempts)
            val members = cats.map { c -> rnd.shuffled(lex.categories.getValue(c)).take(size) }
            if (members.any { it.size < size }) return@repeat
            val groups = cats.mapIndexed { i, c -> SemanticGroup("g$i", c, members[i].toSet()) }.toMutableList()
            val words = rnd.shuffled(members.flatten())
            if (level >= 4) {
                val onBoard = words.map { TextRules.normalize(it, language) }.toSet()
                lex.associations.entries.firstOrNull { (_, ws) -> ws.size >= 2 && ws.all { TextRules.normalize(it, language) in onBoard } }
                    ?.let { groups += SemanticGroup("a0", it.key, it.value.toSet()) }
            }
            val p = SemanticPuzzle(
                PuzzleId.format(MechanicType.SEMANTIC_GROUPING, language, number), language, level, words, groups,
                listOf(cats.indices.map { "g$it" }.toSet()), source, ReviewStatus.NEEDS_REVIEW,
            )
            if (p.problems().isNotEmpty()) return@repeat
            if (guard != null && guard.check(p).duplicate) return@repeat
            guard?.admit(p)
            return Generated.Ok(p, attempts)
        }
        return Generated.Failed("NO_VALID_BOARD", attempts)
    }
}
