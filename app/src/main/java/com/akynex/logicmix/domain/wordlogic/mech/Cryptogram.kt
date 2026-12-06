package com.akynex.logicmix.domain.wordlogic.mech

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.dict.WordDictionary
import com.akynex.logicmix.domain.wordlogic.engine.*
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/**
 * Cryptogram (№58): a verified text is encrypted with a one-to-one letter substitution; the player recovers it from
 * word structure and letter patterns. Unlike Ancient Cipher there is no legend: only the cipher text (and a few
 * revealed letters) is given. [alphabet] lists the letters that are substituted; every other character is kept.
 */
data class CryptogramPuzzle(
    override val id: String,
    override val language: ContentLanguage,
    override val difficulty: Int,
    val plaintext: String,
    val alphabet: List<String>,
    /** plain letter -> cipher letter; a permutation of [alphabet]. */
    val key: Map<String, String>,
    /** Cipher letters revealed at the start (easier levels). */
    val givens: Set<String> = emptySet(),
    /** Other readings that are valid within the rules and dictionary; [plaintext] is always accepted. */
    val alternatives: Set<String> = emptySet(),
    val source: ContentSource? = null,
    override val review: ReviewStatus = ReviewStatus.AUTO_VALIDATED,
) : WordPuzzle {
    override val type get() = MechanicType.CRYPTOGRAM

    private val plainText get() = CryptogramCodec.normalizeText(plaintext, language)
    val cipherText: String get() = CryptogramCodec.encrypt(plainText, key)
    fun accepted(): Set<String> = (alternatives.map { CryptogramCodec.normalizeText(it, language) } + plainText).toSet()

    override fun canonical(includeId: Boolean) = Enc.canon(
        if (includeId) id else null, language.tag, type.code, plainText, alphabet.joinToString(","),
        key.toSortedMap().entries.joinToString(",") { "${it.key}${it.value}" }, givens.sorted().joinToString(","),
        accepted().sorted().joinToString(","),
    )

    override fun problems(): List<String> {
        val out = mutableListOf<String>()
        if (difficulty !in 1..5) out += "difficulty must be 1..5"
        if (alphabet.size != alphabet.toSet().size) out += "duplicate alphabet letters"
        if (key.keys != alphabet.toSet() || key.values.toSet() != alphabet.toSet()) out += "key must be a permutation of the alphabet"
        if (alphabet.any { it.isEmpty() }) out += "empty alphabet letter"
        val text = plainText
        val letters = CryptogramCodec.lettersOf(text, alphabet)
        if (letters.size < 6) out += "text is too short"
        if (text.any { it.isDigit() }) out += "digits are not supported"
        if (CryptogramCodec.unitsOf(text, language).any { it.isNotBlank() && it !in alphabet && TextRules.isLetter(it, language) }) out += "text contains letters outside the alphabet"
        if (key.any { it.key == it.value }) out += "key has a fixed point (a letter that encrypts to itself)"
        if (!givens.all { it in alphabet }) out += "given is not a cipher letter"
        if (source == null || source.name.isBlank()) out += "source is required: only verified texts are allowed"
        return out
    }
}

object CryptogramCodec {
    fun normalizeText(s: String, lang: ContentLanguage): String = TextRules.normalize(s, lang)

    fun unitsOf(text: String, lang: ContentLanguage): List<String> =
        if (lang == ContentLanguage.ZH_CN) TextRules.units(text, lang) else TextRules.units(text.replace(" ", ""), lang)

    fun lettersOf(text: String, alphabet: List<String>): List<String> = splitUnits(text).filter { it in alphabet }

    /** Text split into units *including* spaces and punctuation, so the layout is preserved. */
    fun splitUnits(text: String): List<String> {
        val bi = java.text.BreakIterator.getCharacterInstance(java.util.Locale.ROOT)
        bi.setText(text)
        val out = ArrayList<String>()
        var st = bi.first(); var en = bi.next()
        while (en != java.text.BreakIterator.DONE) { out += text.substring(st, en); st = en; en = bi.next() }
        return out
    }

    fun encrypt(text: String, key: Map<String, String>): String = splitUnits(text).joinToString("") { key[it] ?: it }

    fun decrypt(cipher: String, guesses: Map<String, String>, blank: String = "·"): String =
        splitUnits(cipher).joinToString("") { c -> if (c in guesses.keys) guesses.getValue(c) else if (c in guesses.values) c else c }

    /** Deterministic fixed-point-free permutation of [alphabet]; the same seed always gives the same key on every JVM/ART. */
    fun makeKey(alphabet: List<String>, seed: Long): Map<String, String> {
        require(alphabet.size >= 2)
        var x = seed xor 0x2545F4914F6CDD1DL
        fun next(): Long { x = x xor (x shl 13); x = x xor (x ushr 7); x = x xor (x shl 17); return x }
        val sorted = alphabet.sorted()
        repeat(1000) {
            val l = sorted.toMutableList()
            for (i in l.indices.reversed()) { val j = (Math.floorMod(next(), (i + 1).toLong())).toInt(); val t = l[i]; l[i] = l[j]; l[j] = t }
            if (sorted.indices.none { sorted[it] == l[it] }) return sorted.zip(l).toMap()
        }
        // Practically unreachable: rotate by one, which is always a derangement.
        return sorted.indices.associate { sorted[it] to sorted[(it + 1) % sorted.size] }
    }
}

data class CryptogramState(val guesses: Map<String, String>, val selected: String? = null)

sealed interface CryptogramAction {
    data class Select(val cipher: String?) : CryptogramAction
    data class Guess(val cipher: String, val plain: String) : CryptogramAction
    data class GuessSelected(val plain: String) : CryptogramAction
    data class Clear(val cipher: String) : CryptogramAction
}

object CryptogramMechanic : WordMechanic<CryptogramPuzzle, CryptogramState, CryptogramAction> {
    override val type = MechanicType.CRYPTOGRAM

    private fun inverse(p: CryptogramPuzzle) = p.key.entries.associate { it.value to it.key }

    override fun initial(p: CryptogramPuzzle): CryptogramState {
        val inv = inverse(p)
        return CryptogramState(p.givens.associateWith { inv.getValue(it) })
    }

    override fun apply(p: CryptogramPuzzle, s: CryptogramState, a: CryptogramAction): Outcome<CryptogramState> = when (a) {
        is CryptogramAction.Select -> if (a.cipher != null && a.cipher !in p.alphabet) Outcome.Rejected("UNKNOWN_CIPHER") else Outcome.Applied(s.copy(selected = a.cipher))
        is CryptogramAction.Guess -> guess(p, s, a.cipher, a.plain)
        is CryptogramAction.GuessSelected -> s.selected?.let { guess(p, s, it, a.plain) } ?: Outcome.Rejected("NO_SELECTION")
        is CryptogramAction.Clear -> when {
            a.cipher in p.givens -> Outcome.Rejected("LOCKED")
            a.cipher !in s.guesses -> Outcome.Rejected("NOT_GUESSED")
            else -> Outcome.Applied(s.copy(guesses = s.guesses - a.cipher))
        }
    }

    private fun guess(p: CryptogramPuzzle, s: CryptogramState, cipher: String, plain: String): Outcome<CryptogramState> = when {
        cipher !in p.alphabet -> Outcome.Rejected("UNKNOWN_CIPHER")
        cipher in p.givens -> Outcome.Rejected("LOCKED")
        plain !in p.alphabet -> Outcome.Rejected("UNKNOWN_LETTER")
        s.guesses.any { it.key != cipher && it.value == plain } -> Outcome.Rejected("DUPLICATE_LETTER") // substitution is one-to-one
        else -> Outcome.Applied(s.copy(guesses = s.guesses + (cipher to plain)))
    }

    /** The reading of the cipher text with the current guesses, or null while any cipher letter is still unguessed. */
    fun reading(p: CryptogramPuzzle, s: CryptogramState): String? {
        val units = CryptogramCodec.splitUnits(p.cipherText)
        val sb = StringBuilder()
        for (u in units) if (u in p.alphabet) sb.append(s.guesses[u] ?: return null) else sb.append(u)
        return sb.toString()
    }

    override fun isSolved(p: CryptogramPuzzle, s: CryptogramState): Boolean = reading(p, s)?.let { it in p.accepted() } == true

    /** Cipher letters not yet right, most frequent first (they unlock the most text); every occurrence of a shown letter is highlighted. */
    override fun hint(p: CryptogramPuzzle, s: CryptogramState, level: Int): Hint? {
        val inv = inverse(p)
        val counts = CryptogramCodec.splitUnits(p.cipherText).filter { it in p.alphabet }.groupingBy { it }.eachCount()
        val open = counts.keys.filter { s.guesses[it] != inv[it] }.sortedWith(compareByDescending<String> { counts.getValue(it) }.thenBy { it })
        if (open.isEmpty()) return Hint(level, infoKey(type, "done"))
        val shown = open.take(HintDepth.reveal(level, open.size))
        return Hint(level, hintKey(type, level), listOf(shown.joinToString(", ") { "$it = ${inv.getValue(it)}" }), shown.map { "cipher:$it" })
    }

    override fun encode(s: CryptogramState) = Enc.pack(listOf(Enc.packMap(s.guesses), s.selected ?: ""))

    override fun decode(p: CryptogramPuzzle, raw: String?): CryptogramState {
        val base = initial(p)
        val parts = raw?.let { Enc.unpack(it) }?.takeIf { it.size == 2 } ?: return base
        val restored = LinkedHashMap(base.guesses)
        val used = HashSet(base.guesses.values)
        for ((c, l) in Enc.unpackMap(parts[0])) if (c in p.alphabet && c !in p.givens && l in p.alphabet && used.add(l)) restored[c] = l
        return CryptogramState(restored, parts[1].takeIf { it in p.alphabet })
    }
}

/**
 * Budgeted backtracking solver: assigns dictionary words to cipher words under one consistent one-to-one mapping and
 * counts the distinct readings. Finding the author's text does not prove that it is the only reading; this does,
 * within the dictionary. Stops on [maxNodes] or [timeLimitMs] and reports `complete = false` instead of guessing.
 */
object CryptogramSolver {
    data class Result(val readings: Set<String>, val complete: Boolean)

    fun solve(p: CryptogramPuzzle, dict: WordDictionary, limit: Int = 2, maxNodes: Int = 200_000, timeLimitMs: Long = 2_000): Result {
        val lang = p.language
        val cipherWords = p.cipherText.split(" ").filter { it.isNotEmpty() }
        val unique = cipherWords.distinct().sortedByDescending { it.length }
        val inv = p.key.entries.associate { it.value to it.key }
        val given = p.givens.associateWith { inv.getValue(it) }
        val deadline = System.nanoTime() + timeLimitMs * 1_000_000
        var nodes = 0
        var aborted = false
        val readings = LinkedHashSet<String>()

        fun bind(map: MutableMap<String, String>, rev: MutableMap<String, String>, c: List<String>, w: List<String>, added: MutableList<String>): Boolean {
            for (i in c.indices) {
                val ex = map[c[i]]
                if (ex != null) { if (ex != w[i]) return false } else {
                    if (rev.containsKey(w[i])) return false
                    map[c[i]] = w[i]; rev[w[i]] = c[i]; added += c[i]
                }
            }
            return true
        }

        fun go(i: Int, map: MutableMap<String, String>, rev: MutableMap<String, String>) {
            if (aborted || readings.size >= limit) return
            if (i == unique.size) {
                readings += cipherWords.joinToString(" ") { cw -> CryptogramCodec.splitUnits(cw).joinToString("") { map.getValue(it) } }
                return
            }
            val cw = CryptogramCodec.splitUnits(unique[i])
            for (e in dict.ofLength(cw.size)) {
                if (++nodes > maxNodes || System.nanoTime() > deadline) { aborted = true; return }
                val w = TextRules.units(e.normalized, lang)
                val added = ArrayList<String>()
                if (bind(map, rev, cw, w, added)) go(i + 1, map, rev)
                for (c in added) { rev.remove(map.remove(c)) }
            }
        }

        val map = LinkedHashMap(given); val rev = LinkedHashMap<String, String>().also { r -> given.forEach { (c, l) -> r[l] = c } }
        go(0, map, rev)
        return Result(readings, !aborted)
    }
}
