package com.akynex.logicmix.domain.wordlogic.dict

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.content.ContentLanguage.*
import com.akynex.logicmix.domain.wordlogic.engine.ContentSource
import com.akynex.logicmix.domain.wordlogic.pack.PackVerifier
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/**
 * Which words a puzzle level may use. Band 1 = very common ... 5 = rare. Low levels use common words; high levels get
 * harder through deeper logic, not only through rare words, so level 4 and 5 share the same vocabulary ceiling.
 * A word without a frequency band is never invented a band: it is allowed from level 3 on only.
 */
object LevelPolicy {
    fun maxBand(level: Int): Int = when (level.coerceIn(1, 5)) { 1 -> 2; 2 -> 3; 3 -> 4; else -> 5 }
    fun allows(e: DictEntry, level: Int): Boolean =
        !e.excluded && (e.frequencyBand?.let { it <= maxBand(level) } ?: (level >= 3))
}

/** Result of checking one word against a [ContentFilter]. */
enum class FilterVerdict { OK, BLOCKED }

/**
 * Per-language exclusion list. Matching is by *whole normalized word* only, never by substring, so "class" or
 * "Scunthorpe" are not removed because they contain a blocked fragment. Lists are data, versioned and replaceable.
 */
class ContentFilter(val language: ContentLanguage, blocked: Collection<String>, val version: String = "seed-1") {
    private val blockedSet = blocked.map { TextRules.normalize(it, language) }.toSet()
    val size: Int get() = blockedSet.size
    fun check(word: String): FilterVerdict = if (TextRules.normalize(word, language) in blockedSet) FilterVerdict.BLOCKED else FilterVerdict.OK
}

/**
 * Tiny seed lists that prove the mechanism. They are NOT a complete moderation list; each must be extended and
 * reviewed by a native speaker before a production catalog is built (Stage 4B.3).
 */
object SeedBlocklists {
    private val words: Map<ContentLanguage, List<String>> = mapOf(
        EN to listOf("shit", "fuck", "bitch", "bastard"),
        UK to listOf("сука", "срака", "хрін"),
        RU to listOf("блядь", "сука", "хер"),
        IT to listOf("cazzo", "merda", "puttana"),
        ES to listOf("mierda", "joder", "puta"),
        DE to listOf("scheiße", "arsch", "fotze"),
        FR to listOf("merde", "putain", "salope"),
        ZH_CN to listOf("他妈的", "傻逼"),
    )

    fun filter(language: ContentLanguage) = ContentFilter(language, words.getValue(language))
}

/** Detects typos, random sequences and non-words that must not reach a puzzle. Returns reason codes; empty = fine. */
object DictQuality {
    private val vowels: Map<ContentLanguage, Set<String>> = mapOf(
        EN to "aeiouy", UK to "аеєиіїоуюя", RU to "аеёиоуыэюя", IT to "aeiouàèéìíîòóùú",
        ES to "aeiouáéíóúü", DE to "aeiouäöüy", FR to "aeiouyàâéèêëîïôœùûüÿæ",
    ).mapValues { (_, v) -> v.map { it.toString() }.toSet() }

    fun problems(word: String, language: ContentLanguage): List<String> {
        val out = mutableListOf<String>()
        val units = TextRules.units(word, language)
        if (units.isEmpty()) return listOf("EMPTY")
        if (!TextRules.isPlainWord(word, language)) out += "NOT_PLAIN_WORD"
        val max = if (language == ZH_CN) 4 else 15
        if (units.size < (if (language == ZH_CN) 1 else 2)) out += "TOO_SHORT"
        if (units.size > max) out += "TOO_LONG"
        if ((2 until units.size).any { units[it] == units[it - 1] && units[it] == units[it - 2] }) out += "REPEATED_RUN"
        val v = vowels[language]
        if (v != null && units.size >= 4 && units.none { it in v }) out += "NO_VOWEL"
        return out
    }
}

/** Compact processed-dictionary text format (UTF-8, tab separated); the unit stored in the APK or delivered later. */
object DictFile {
    const val FORMAT = "logicmix-dict"
    const val SCHEMA = 1
    private const val MAX_CHARS = 5_000_000

    data class Load(val language: ContentLanguage?, val version: String, val source: SourceInfo?, val entries: List<DictEntry>, val problems: List<String>) {
        val ok: Boolean get() = problems.isEmpty() && language != null
        fun toDictionary(): InMemoryWordDictionary? = language?.takeIf { ok }?.let { InMemoryWordDictionary(it, entries, version) }
    }

    fun write(language: ContentLanguage, version: String, source: SourceInfo, entries: Collection<DictEntry>): String {
        val sb = StringBuilder()
        sb.append("#$FORMAT\t$SCHEMA\n#lang\t${language.tag}\n#version\t$version\n")
        sb.append("#source\t${source.name}\t${source.license.orEmpty()}\t${source.version.orEmpty()}\n")
        for (e in entries.sortedBy { it.normalized }) {
            sb.append(e.word).append('\t').append(e.frequencyBand ?: "").append('\t').append(e.partOfSpeech.orEmpty()).append('\t')
                .append(e.categories.sorted().joinToString(";")).append('\t').append(e.variants.sorted().joinToString(";")).append('\t')
                .append(if (e.excluded) "x" else "").append('\n')
        }
        return sb.toString()
    }

    /** Never throws: any damage is reported in [Load.problems] and the entries read so far are returned. */
    fun parse(text: String): Load {
        val problems = mutableListOf<String>()
        if (text.length > MAX_CHARS) return Load(null, "", null, emptyList(), listOf("TOO_LARGE"))
        var language: ContentLanguage? = null
        var version = ""
        var source: SourceInfo? = null
        var schemaOk = false
        val raw = mutableListOf<List<String>>()
        for ((i, line) in text.lineSequence().withIndex()) {
            if (line.isBlank()) continue
            val f = line.split('\t')
            if (line.startsWith("#")) {
                when (f[0]) {
                    "#$FORMAT" -> if (f.getOrNull(1)?.toIntOrNull() == SCHEMA) schemaOk = true else problems += "INCOMPATIBLE_SCHEMA:${f.getOrNull(1)}"
                    "#lang" -> language = ContentLanguage.entries.firstOrNull { it.tag == f.getOrNull(1) } ?: run { problems += "UNKNOWN_LANGUAGE:${f.getOrNull(1)}"; null }
                    "#version" -> version = f.getOrNull(1).orEmpty()
                    "#source" -> source = SourceInfo(f.getOrNull(1).orEmpty(), f.getOrNull(2)?.ifEmpty { null }, f.getOrNull(3)?.ifEmpty { null })
                }
            } else raw += listOf((i + 1).toString()) + f
        }
        if (!schemaOk && problems.none { it.startsWith("INCOMPATIBLE") }) problems += "MISSING_HEADER"
        if (language == null && problems.none { it.startsWith("UNKNOWN_LANGUAGE") }) problems += "MISSING_LANGUAGE"
        val src = source
        if (src == null) problems += "LICENSE_MISSING" else PackVerifier.licenseProblem(ContentSource(src.name, src.license.orEmpty()))?.let { problems += it.code }
        val lang = language
        val entries = ArrayList<DictEntry>()
        if (lang != null) for (r in raw) {
            val f = r.drop(1)
            val band = f.getOrNull(1)?.takeIf { it.isNotEmpty() }?.let { b -> b.toIntOrNull()?.takeIf { it in 1..5 } ?: run { problems += "BAD_BAND@${r[0]}"; null } }
            if (f[0].isBlank()) { problems += "EMPTY_WORD@${r[0]}"; continue }
            entries += DictEntry(
                f[0], lang, band, f.getOrNull(2)?.ifEmpty { null },
                f.getOrNull(3).orEmpty().split(';').filter { it.isNotEmpty() }.toSet(),
                f.getOrNull(4).orEmpty().split(';').filter { it.isNotEmpty() }.toSet(),
                src, f.getOrNull(5) == "x",
            )
        }
        return Load(lang, version, src, entries, problems)
    }
}

/** Outcome of building a dictionary from raw candidate words. */
data class BuildReport(val kept: List<DictEntry>, val rejected: Map<String, Int>, val duplicates: Int, val excluded: Int)

/**
 * Turns raw candidates into game-ready entries: drops duplicates and junk (typos, random sequences, non-words),
 * keeps blocked words as `excluded` so they remain valid-but-unplayable, and records why each word was dropped.
 */
object DictBuilder {
    fun build(language: ContentLanguage, candidates: Collection<DictEntry>, filter: ContentFilter = SeedBlocklists.filter(language)): BuildReport {
        val seen = HashSet<String>()
        val kept = ArrayList<DictEntry>()
        val rejected = HashMap<String, Int>()
        var duplicates = 0
        var excluded = 0
        for (c in candidates) {
            val key = TextRules.normalize(c.word, language)
            if (!seen.add(key)) { duplicates++; continue }
            val reasons = DictQuality.problems(c.word, language)
            if (reasons.isNotEmpty()) { reasons.forEach { rejected.merge(it, 1, Int::plus) }; continue }
            if (filter.check(c.word) == FilterVerdict.BLOCKED) { excluded++; kept += c.copy(excluded = true); continue }
            kept += c
        }
        return BuildReport(kept, rejected, duplicates, excluded)
    }
}
