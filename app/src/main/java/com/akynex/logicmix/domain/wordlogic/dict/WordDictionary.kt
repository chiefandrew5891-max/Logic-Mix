package com.akynex.logicmix.domain.wordlogic.dict

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/** Where a word came from and under which terms; null fields mean the source does not provide that information. */
data class SourceInfo(val name: String, val license: String? = null, val version: String? = null)

/**
 * One dictionary word. Only [word] and [language] are mandatory: frequency, part of speech and categories are
 * stored when the source provides them and are never invented.
 */
data class DictEntry(
    val word: String,
    val language: ContentLanguage,
    /** 1 = very common ... 5 = rare; null when unknown. */
    val frequencyBand: Int? = null,
    val partOfSpeech: String? = null,
    val categories: Set<String> = emptySet(),
    val variants: Set<String> = emptySet(),
    val source: SourceInfo? = null,
    /** True for words that exist but must not be used in puzzles (offensive, obsolete, doubtful). */
    val excluded: Boolean = false,
) {
    val normalized: String = TextRules.normalize(word, language)
    val length: Int = TextRules.length(word, language)
}

/** Decides whether a typed word may be used as an answer or an intermediate step. */
fun interface WordAdmission {
    fun isAllowed(word: String): Boolean
}

/** Read-only dictionary of one language. Implementations may be in-memory, file-backed or server-delivered. */
interface WordDictionary : WordAdmission {
    val language: ContentLanguage
    val version: String

    /** Playable word: present and not excluded. Comparison keeps diacritics (see TextRules). */
    fun contains(word: String): Boolean
    override fun isAllowed(word: String): Boolean = contains(word)
    fun entry(word: String): DictEntry?
    fun ofLength(length: Int): List<DictEntry>

    /** Pattern with `_` as the single-letter wildcard, e.g. `c_t`. */
    fun matching(pattern: String): List<DictEntry>
    fun containingLetters(letters: Collection<String>): List<DictEntry>

    /** Words that differ from [word] in exactly one letter position. */
    fun neighbors(word: String): List<String>
    fun inCategory(category: String): List<DictEntry>
    fun upToBand(maxBand: Int): List<DictEntry>

    /** Playable words whose accent-folded form equals that of [word] but whose spelling differs (año/ano, Bär/bar). */
    fun confusables(word: String): List<String> = emptyList()

    /** Words usable in a puzzle of [level] 1..5: not excluded and common enough for the level (see [LevelPolicy]). */
    fun forLevel(level: Int): List<DictEntry> = emptyList()
    val size: Int
}

/**
 * Compact in-memory dictionary. Neighbours are found through wildcard buckets (`c_t`), so a lookup costs
 * O(word length) bucket reads instead of a scan of the whole dictionary.
 */
class InMemoryWordDictionary(
    override val language: ContentLanguage,
    entries: Collection<DictEntry>,
    override val version: String = "test-1",
) : WordDictionary {
    private val byWord = LinkedHashMap<String, DictEntry>()
    private val byLength = HashMap<Int, MutableList<DictEntry>>()
    private val buckets = HashMap<String, MutableList<String>>()
    private val byFold = HashMap<String, MutableList<String>>()

    init {
        for (e in entries) {
            require(e.language == language) { "entry ${e.word} is ${e.language}, dictionary is $language" }
            if (byWord.putIfAbsent(e.normalized, e) != null) continue // duplicates are ignored, first wins
            byLength.getOrPut(e.length) { ArrayList() } += e
            if (!e.excluded) byFold.getOrPut(TextRules.fold(e.normalized, language)) { ArrayList() } += e.normalized
            if (!e.excluded) {
                val u = TextRules.units(e.normalized, language)
                for (i in u.indices) buckets.getOrPut(key(u, i)) { ArrayList() } += e.normalized
            }
        }
    }

    override val size: Int get() = byWord.size

    private fun key(units: List<String>, wildcard: Int): String =
        units.mapIndexed { i, s -> if (i == wildcard) "_" else s }.joinToString("\u0001")

    override fun contains(word: String): Boolean = entry(word)?.excluded == false
    override fun entry(word: String): DictEntry? = byWord[TextRules.normalize(word, language)]
    override fun ofLength(length: Int): List<DictEntry> = byLength[length]?.filter { !it.excluded } ?: emptyList()

    override fun matching(pattern: String): List<DictEntry> {
        val p = TextRules.units(pattern, language)
        return ofLength(p.size).filter { e ->
            val u = TextRules.units(e.normalized, language)
            u.indices.all { p[it] == "_" || p[it] == u[it] }
        }
    }

    override fun containingLetters(letters: Collection<String>): List<DictEntry> {
        val need = letters.map { TextRules.normalize(it, language) }
        return byWord.values.filter { e -> !e.excluded && TextRules.units(e.normalized, language).let { u -> need.all { it in u } } }
    }

    override fun neighbors(word: String): List<String> {
        val u = TextRules.units(word, language)
        val self = u.joinToString("")
        val out = LinkedHashSet<String>()
        for (i in u.indices) buckets[key(u, i)]?.forEach { if (it != self) out += it }
        return out.sorted()
    }

    override fun inCategory(category: String): List<DictEntry> = byWord.values.filter { !it.excluded && category in it.categories }
    override fun upToBand(maxBand: Int): List<DictEntry> = byWord.values.filter { !it.excluded && (it.frequencyBand ?: 5) <= maxBand }

    override fun confusables(word: String): List<String> {
        val n = TextRules.normalize(word, language)
        return byFold[TextRules.fold(n, language)].orEmpty().filter { it != n }.sorted()
    }

    override fun forLevel(level: Int): List<DictEntry> = byWord.values.filter { LevelPolicy.allows(it, level) }
}
