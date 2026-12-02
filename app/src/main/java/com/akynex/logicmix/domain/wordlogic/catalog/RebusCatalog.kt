package com.akynex.logicmix.domain.wordlogic.catalog

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.dict.WordDictionary
import com.akynex.logicmix.domain.wordlogic.engine.MechanicType
import com.akynex.logicmix.domain.wordlogic.engine.PuzzleId
import com.akynex.logicmix.domain.wordlogic.engine.ReviewStatus
import com.akynex.logicmix.domain.wordlogic.gen.*
import com.akynex.logicmix.domain.wordlogic.mech.RebusEvaluator
import com.akynex.logicmix.domain.wordlogic.mech.RebusPuzzle
import com.akynex.logicmix.domain.wordlogic.mech.RebusTerm
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/**
 * Structured rebuses: a target word is split into 2-3 pieces and each piece is produced by a picture (or a letter)
 * through a letter operation. The evaluator proves the arithmetic; picture fairness stays NEEDS_REVIEW and the pictures
 * themselves are only referenced by id (drawn in Stage 4C). Works for every language including zh-CN (characters are units).
 */
object RebusCatalog {
    private val AUTHOR = com.akynex.logicmix.domain.wordlogic.engine.ContentSource("AKYneX studio (structured rebus)", "ORIGINAL")

    private class Atom(val term: RebusTerm, val cost: Int, val base: String)
    private class Candidate(val terms: List<RebusTerm>, val score: Int, val target: String)

    /** Pieces a picture can give: whole word, first/last letter, word without first/last letter, reversed word. */
    private fun atoms(nouns: List<String>, lang: ContentLanguage): Map<String, List<Atom>> {
        val out = HashMap<String, MutableList<Atom>>()
        fun put(piece: List<String>, a: Atom) { if (piece.isNotEmpty()) out.getOrPut(piece.joinToString("")) { ArrayList() } += a }
        for (n in nouns) {
            val u = TextRules.units(n, lang)
            if (u.size < 2) continue
            val pic = RebusTerm.Pic(n, "pic:" + TextRules.normalize(n, lang))
            if (u.size >= 3) put(u, Atom(pic, 0, n))
            put(listOf(u.first()), Atom(RebusTerm.Pick(pic, 1), 1, n))
            put(listOf(u.last()), Atom(RebusTerm.Pick(pic, -1), 1, n))
            if (u.size >= 3) {
                put(u.drop(1), Atom(RebusTerm.Drop(pic, 1), 1, n))
                put(u.dropLast(1), Atom(RebusTerm.Drop(pic, -1), 1, n))
                put(u.reversed(), Atom(RebusTerm.Reverse(pic), 2, n))
            }
        }
        return out
    }

    private fun levelOf(score: Int) = (score - 1).coerceIn(1, 5)

    fun generate(dict: WordDictionary, nouns: List<String>, level: Int, seed: Long, number: Int, guard: DuplicateGuard?): Generated<RebusPuzzle> {
        val lang = dict.language
        val pieces = atoms(nouns, lang)
        val rnd = DetRandom(Seeds.derive(seed, level, lang.tag))
        val nounSet = nouns.map { TextRules.normalize(it, lang) }.toSet()
        val minLen = if (lang == ContentLanguage.ZH_CN) 2 else 4
        val maxLen = if (lang == ContentLanguage.ZH_CN) 4 else 9
        var attempts = 0
        val targets = dict.upToBand(if (level <= 2) 3 else 5).filter { it.length in minLen..maxLen }.map { it.normalized }.distinct().sorted()
        for (target in rnd.shuffled(targets)) {
            attempts++
            val u = TextRules.units(target, lang)
            val splits = (1 until u.size).flatMap { i -> listOf(listOf(i)) } + (1 until u.size - 1).flatMap { i -> (i + 1 until u.size).map { j -> listOf(i, j) } }
            for (cuts in rnd.shuffled(splits)) {
                val bounds = listOf(0) + cuts + u.size
                val parts = bounds.zipWithNext().map { (a, b) -> u.subList(a, b).joinToString("") }
                val options = parts.map { pieces[it].orEmpty().filter { a -> TextRules.normalize(a.base, lang) != target } }
                if (options.any { it.isEmpty() }) continue
                val chosen = options.map { rnd.pick(it) }
                if (chosen.map { it.base }.distinct().size != chosen.size) continue
                val score = chosen.sumOf { it.cost } + chosen.size - 1
                if (levelOf(score) != level) continue
                if (level == 1 && chosen.any { it.cost > 1 }) continue
                val terms = chosen.map { it.term }
                if (RebusEvaluator.evalAll(terms, lang) != target) continue
                val rows = if (lang != ContentLanguage.ZH_CN && terms.size == 2 && rnd.nextInt(4) == 0) listOf(listOf(0), listOf(1)) else emptyList()
                val p = RebusPuzzle(
                    PuzzleId.format(MechanicType.REBUS, lang, number), lang, level, terms, rows, setOf(target),
                    explain(terms, lang, target), formal = true, source = AUTHOR, review = ReviewStatus.NEEDS_REVIEW,
                )
                if (p.problems().isNotEmpty()) continue
                if (guard != null && guard.check(p).duplicate) continue
                guard?.admit(p)
                return Generated.Ok(p, attempts)
            }
        }
        return Generated.Failed("NO_REBUS_FOR_LEVEL", attempts)
    }

    private fun explain(terms: List<RebusTerm>, lang: ContentLanguage, target: String): String {
        val w = Words.of(lang)
        fun d(t: RebusTerm): String = when (t) {
            is RebusTerm.Pic -> t.word
            is RebusTerm.Pick -> "${d(t.src)}: ${if (t.index > 0) w.first else w.last}"
            is RebusTerm.Drop -> "${d(t.src)}: ${if (t.index > 0) w.noFirst else w.noLast}"
            is RebusTerm.Reverse -> "${d(t.src)}: ${w.reversed}"
            else -> t.toString()
        }
        return terms.joinToString(" + ") { d(it) } + " = " + target
    }

    private class Words(val first: String, val last: String, val noFirst: String, val noLast: String, val reversed: String) {
        companion object {
            fun of(l: ContentLanguage) = when (l) {
                ContentLanguage.EN -> Words("first letter", "last letter", "without the first letter", "without the last letter", "backwards")
                ContentLanguage.RU -> Words("первая буква", "последняя буква", "без первой буквы", "без последней буквы", "наоборот")
                ContentLanguage.UK -> Words("перша літера", "остання літера", "без першої літери", "без останньої літери", "навпаки")
                ContentLanguage.IT -> Words("prima lettera", "ultima lettera", "senza la prima lettera", "senza l'ultima lettera", "al contrario")
                ContentLanguage.ES -> Words("primera letra", "última letra", "sin la primera letra", "sin la última letra", "al revés")
                ContentLanguage.DE -> Words("erster Buchstabe", "letzter Buchstabe", "ohne den ersten Buchstaben", "ohne den letzten Buchstaben", "rückwärts")
                ContentLanguage.FR -> Words("première lettre", "dernière lettre", "sans la première lettre", "sans la dernière lettre", "à l'envers")
                ContentLanguage.ZH_CN -> Words("第一个字", "最后一个字", "去掉第一个字", "去掉最后一个字", "倒过来")
            }
        }
    }
}
