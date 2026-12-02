package com.akynex.logicmix.domain.wordlogic.text

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.content.ContentLanguage.*
import java.text.BreakIterator
import java.text.Normalizer
import java.util.Locale

/**
 * How strictly two spellings are compared (approved Q6 rules).
 * - [EXACT] (strict mode): letters, diacritics, ligatures and alphabet differences all matter; `ñ`, `ä`, `é`, `ґ`, `ß`,
 *   `œ`, `æ` stay distinct from `n`, `a`, `e`, `г`, `ss`, `oe`, `ae`. Ladders, cryptograms and letter ciphers always use it.
 * - [LENIENT_YO]: EXACT plus Russian `ё` = `е`. Kept for ru puzzles whose rules allow only that.
 * - [FLEXIBLE] (flexible mode): typed free-text answers may omit accents/umlauts and use `ss`, `oe`, `ae`. It is a
 *   folding for *matching only*; [FlexibleMatcher] rejects it when the folded form is a different known word (año/ano).
 */
enum class TextMode { EXACT, LENIENT_YO, FLEXIBLE }

/**
 * Language-aware text rules shared by every Word Logic mechanic (pure Kotlin/JVM, no Android types).
 * A "unit" is one user-perceived letter (grapheme cluster after NFC) or one Han character; word length is counted in units.
 */
object TextRules {
    private val alphabets: Map<ContentLanguage, Set<String>> = mapOf(
        EN to letters("abcdefghijklmnopqrstuvwxyz"),
        UK to letters("абвгґдеєжзиіїйклмнопрстуфхцчшщьюя"),
        RU to letters("абвгдеёжзийклмнопрстуфхцчшщъыьэюя"),
        IT to letters("abcdefghijklmnopqrstuvwxyzàèéìíîòóùú"),
        ES to letters("abcdefghijklmnopqrstuvwxyzáéíóúüñ"),
        DE to letters("abcdefghijklmnopqrstuvwxyzäöüß"),
        FR to letters("abcdefghijklmnopqrstuvwxyzàâæçéèêëîïôœùûüÿ"),
    )

    private fun letters(s: String): Set<String> = s.codePoints().toArray().map { String(Character.toChars(it)) }.toSet()

    /** Lowercase letters of the language's alphabet; empty for zh-CN, whose letters are Han characters (see [isLetter]). */
    fun alphabet(language: ContentLanguage): List<String> = alphabets[language]?.toList() ?: emptyList()

    fun normalize(text: String, language: ContentLanguage, mode: TextMode = TextMode.EXACT): String {
        var s = Normalizer.normalize(text, Normalizer.Form.NFC)
        s = s.map { c ->
            when (c) {
                '\u2019', '\u02BC', '\u2018', '\u00B4', '`' -> '\''
                '\u2010', '\u2011', '\u2012', '\u2013' -> '-'
                else -> c
            }
        }.joinToString("")
        s = s.lowercase(Locale.ROOT) // ROOT: no Turkish dotted-i rules; ß stays ß (its uppercase "SS" would change the length)
        if (mode == TextMode.LENIENT_YO && language == RU) s = s.replace('ё', 'е')
        if (mode == TextMode.FLEXIBLE) s = fold(s, language)
        return s.trim().replace(Regex("\\s+"), " ")
    }

    /** Strips accents and expands ligatures for flexible matching. Han text is never folded. */
    fun fold(text: String, language: ContentLanguage): String {
        if (language == ZH_CN) return text
        val expanded = text.replace("ß", "ss").replace("æ", "ae").replace("œ", "oe")
        val decomposed = Normalizer.normalize(expanded, Normalizer.Form.NFD).replace(Regex("\\p{Mn}"), "")
        return Normalizer.normalize(decomposed, Normalizer.Form.NFC)
    }

    /** User-perceived units of the normalized text, spaces excluded. */
    fun units(text: String, language: ContentLanguage): List<String> {
        val s = normalize(text, language).replace(" ", "")
        if (s.isEmpty()) return emptyList()
        if (language == ZH_CN) return s.codePoints().toArray().map { String(Character.toChars(it)) }
        val it = BreakIterator.getCharacterInstance(Locale.ROOT)
        it.setText(s)
        val out = ArrayList<String>()
        var start = it.first()
        var end = it.next()
        while (end != BreakIterator.DONE) { out += s.substring(start, end); start = end; end = it.next() }
        return out
    }

    fun length(text: String, language: ContentLanguage): Int = units(text, language).size

    fun isLetter(unit: String, language: ContentLanguage): Boolean {
        if (language == ZH_CN) {
            return unit.isNotEmpty() && unit.codePointCount(0, unit.length) == 1 &&
                Character.UnicodeScript.of(unit.codePointAt(0)) == Character.UnicodeScript.HAN
        }
        return unit in alphabets.getValue(language)
    }

    /** True for a word made only of the language's letters: no digits, spaces, hyphens or apostrophes. */
    fun isPlainWord(text: String, language: ContentLanguage): Boolean {
        if (text.any { it.isWhitespace() }) return false
        val u = units(text, language)
        return u.isNotEmpty() && u.all { isLetter(it, language) }
    }

    /** Display form of a unit: uppercase, except `ß`, whose capital form would change the word length. */
    fun display(unit: String): String = if (unit == "ß") unit else unit.uppercase(Locale.ROOT)

    /** Words of a phrase: whitespace-separated, but one token per Han character for zh-CN idioms. */
    fun tokens(text: String, language: ContentLanguage): List<String> =
        if (language == ZH_CN) units(text, language) else normalize(text, language).split(" ").filter { it.isNotEmpty() }

    /** The single comparison every mechanic uses for typed or stored answers. */
    fun same(a: String, b: String, language: ContentLanguage, mode: TextMode = TextMode.EXACT): Boolean =
        normalize(a, language, mode) == normalize(b, language, mode)
}

/**
 * Flexible answer matching (Q6): an exact match always wins; a folded match (missing accents, `ss` for `ß`, ...) is
 * accepted only when the typed text is not itself another word. [rivals] are other dictionary words of the language
 * that are not accepted answers; if the typed text equals one of them it is rejected (`ano` is not `año`, `Bar` is not `Bär`).
 */
object FlexibleMatcher {
    fun accepts(input: String, accepted: Collection<String>, language: ContentLanguage, rivals: Collection<String> = emptyList()): Boolean {
        val typed = TextRules.normalize(input, language)
        if (typed.isEmpty()) return false
        val exact = accepted.map { TextRules.normalize(it, language) }
        if (typed in exact) return true
        if (language == ZH_CN) return false
        val folded = TextRules.fold(typed, language)
        if (exact.none { TextRules.fold(it, language) == folded }) return false
        val others = rivals.map { TextRules.normalize(it, language) }.filter { it !in exact }
        return typed !in others
    }
}
