package com.akynex.logicmix.domain.wordlogic.catalog

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.content.ContentLanguage.ZH_CN
import com.akynex.logicmix.domain.wordlogic.dict.DictEntry
import com.akynex.logicmix.domain.wordlogic.dict.DictQuality
import com.akynex.logicmix.domain.wordlogic.dict.InMemoryWordDictionary
import com.akynex.logicmix.domain.wordlogic.dict.SeedBlocklists
import com.akynex.logicmix.domain.wordlogic.dict.SourceInfo
import com.akynex.logicmix.domain.wordlogic.dict.WordDictionary
import com.akynex.logicmix.domain.wordlogic.dict.FilterVerdict
import com.akynex.logicmix.domain.wordlogic.engine.ContentSource
import com.akynex.logicmix.domain.wordlogic.gen.CryptoText
import com.akynex.logicmix.domain.wordlogic.gen.Lexicon
import com.akynex.logicmix.domain.wordlogic.mech.ProverbEntry
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/**
 * Authored source data of one language (`wordlogic-data/<tag>.txt`, never shipped in the APK; only the generated packs are).
 * Sections: `[words]` lines "band word word ...", `[nouns]` drawable nouns, `[lex]` "category: w w w", `[assoc]` "name: w w w",
 * `[proverbs]` "text | meaning", optional `[crypto]` one text per line (default: the proverbs).
 */
class LanguageData(
    val language: ContentLanguage,
    val dictionary: WordDictionary,
    val nouns: List<String>,
    val lexicon: Lexicon,
    val proverbs: List<ProverbEntry>,
    val crypto: List<CryptoText>,
    val rejectedWords: List<String>,
)

object LanguageDataParser {
    val ORIGINAL = ContentSource("AKYneX studio original", "ORIGINAL")
    val TRADITIONAL = ContentSource("Traditional saying (AKYneX studio explanation)", "PUBLIC-DOMAIN")
    val dictSource = SourceInfo("akynex-original", "ORIGINAL", "catalog-1")
    const val DICT_VERSION = "catalog-1"

    fun parse(lang: ContentLanguage, text: String): LanguageData {
        val sections = HashMap<String, MutableList<String>>()
        var cur = ""
        for (raw in text.lines()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            if (line.startsWith("[") && line.endsWith("]")) { cur = line.drop(1).dropLast(1); continue }
            sections.getOrPut(cur) { ArrayList() } += line
        }
        fun sec(n: String) = sections[n].orEmpty()
        val entries = LinkedHashMap<String, DictEntry>()
        val rejected = ArrayList<String>()
        val filter = SeedBlocklists.filter(lang)
        fun add(word: String, band: Int, cats: Set<String> = emptySet()) {
            val w = word.trim().trim('\'')
            if (w.isEmpty()) return
            val problems = DictQuality.problems(w, lang).filter { it != "TOO_SHORT" }
            if (problems.isNotEmpty()) { rejected += "$w:$problems"; return }
            val key = TextRules.normalize(w, lang)
            val old = entries[key]
            val blocked = filter.check(w) == FilterVerdict.BLOCKED
            entries[key] = if (old == null) DictEntry(w, lang, band, categories = cats, source = dictSource, excluded = blocked)
            else old.copy(frequencyBand = minOf(old.frequencyBand ?: band, band), categories = old.categories + cats)
        }
        for (l in sec("words")) {
            val parts = l.split(Regex("\\s+"))
            val band = parts[0].toInt()
            parts.drop(1).forEach { add(it, band) }
        }
        val nouns = sec("nouns").flatMap { it.split(Regex("\\s+")) }.filter { it.isNotBlank() }.distinct()
        nouns.forEach { add(it, 2) }
        fun group(name: String) = sec(name).associate { l -> l.substringBefore(":").trim() to l.substringAfter(":").trim().split(Regex("\\s+")).distinct() }
        val cats = group("lex")
        cats.forEach { (c, ws) -> ws.forEach { add(it, 2, setOf(c)) } }
        val proverbs = sec("proverbs").map { l ->
            ProverbEntry(l.substringBefore("|").trim(), l.substringAfter("|").trim(), TRADITIONAL)
        }
        proverbs.forEach { p -> TextRules.tokens(p.text, lang).forEach { add(it, 3) } }
        sec("crypto").forEach { l -> TextRules.tokens(l, lang).forEach { add(it, 3) } }
        val extra = sec("crypto").map { CryptoText(it, ORIGINAL) }
        val crypto = if (lang == ZH_CN) {
            val four = proverbs.map { it.text }.filter { it.length == 4 }
            four.indices.flatMap { i -> listOf(3, 7, 11).map { k -> CryptoText(four[i] + " " + four[(i + k) % four.size], TRADITIONAL) } }
        } else proverbs.map { CryptoText(it.text, TRADITIONAL) }
        val allCrypto = crypto + extra
        val dict = InMemoryWordDictionary(lang, entries.values.toList(), DICT_VERSION)
        return LanguageData(lang, dict, nouns, Lexicon(cats, group("assoc")), proverbs, allCrypto, rejected)
    }
}
