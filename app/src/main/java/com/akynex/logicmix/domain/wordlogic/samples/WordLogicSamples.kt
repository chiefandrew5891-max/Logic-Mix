package com.akynex.logicmix.domain.wordlogic.samples

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.content.ContentLanguage.*
import com.akynex.logicmix.domain.wordlogic.dict.DictEntry
import com.akynex.logicmix.domain.wordlogic.dict.InMemoryWordDictionary
import com.akynex.logicmix.domain.wordlogic.dict.WordDictionary
import com.akynex.logicmix.domain.wordlogic.engine.*
import com.akynex.logicmix.domain.wordlogic.mech.*
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/**
 * Small representative sets used by tests and the future debug catalog. They are NOT the production catalog and are
 * never served in Career or Arcade (see [WordLogicRollout]). Rebus, proverb and grouping samples are marked
 * NEEDS_REVIEW: code verifies their form, only a native speaker can verify their language.
 */
object WordLogicSamples {
    private val original = ContentSource("AKYneX studio original", "ORIGINAL")
    private val traditional = ContentSource("Traditional proverb", "PUBLIC-DOMAIN")

    private fun id(t: MechanicType, l: ContentLanguage?, n: Int) = PuzzleId.format(t, l, n)

    // ---------------- Ancient Cipher ----------------
    private fun g(n: Int) = (1..n).map { Glyph(it, "shape-$it") }

    private fun order(id: String, lang: ContentLanguage?, diff: Int, text: String, symbols: List<String>, glyphOf: Map<String, Int>, source: ContentSource? = original): AncientCipherPuzzle {
        // Clues: the sorted order of the letters is given as a chain, so the key follows by logic alone.
        val legend = glyphOf.entries.associate { it.value to it.key }
        val chain = symbols.zipWithNext { a, b -> CipherClue.Order(glyphOf.getValue(a), glyphOf.getValue(b)) }
        return AncientCipherPuzzle(id, lang, diff, g(symbols.size), symbols, legend, emptySet(), chain, text.map { glyphOf.getValue(it.toString()) }, source = source)
    }

    val ancient: List<AncientCipherPuzzle> by lazy {
        val t = MechanicType.ANCIENT_CIPHER
        listOf(
            AncientCipherPuzzle(id(t, null, 1), null, 1, g(4), listOf("1", "2", "3", "4"), mapOf(1 to "3", 2 to "1", 3 to "4", 4 to "2"), setOf(1),
                listOf(CipherClue.Order(2, 4), CipherClue.Order(4, 1), CipherClue.Order(1, 3)), listOf(2, 4, 1, 3), source = original),
            AncientCipherPuzzle(id(t, null, 2), null, 2, g(4), listOf("1", "2", "3", "4"), mapOf(1 to "2", 2 to "4", 3 to "1", 4 to "3"), emptySet(),
                listOf(CipherClue.Anchor(3, "1"), CipherClue.Sum(listOf(1, 3), 3), CipherClue.Sum(listOf(2, 3), 5), CipherClue.Sum(listOf(1, 4), 5)), listOf(3, 1, 2, 4), source = original),
            AncientCipherPuzzle(id(t, null, 3), null, 4, g(6), listOf("1", "2", "3", "4", "5", "6"), mapOf(1 to "4", 2 to "6", 3 to "1", 4 to "3", 5 to "5", 6 to "2"), setOf(3),
                listOf(CipherClue.Sum(listOf(1, 6), 6), CipherClue.Sum(listOf(2, 3), 7), CipherClue.Sum(listOf(4, 5), 8), CipherClue.Order(4, 5), CipherClue.Order(6, 4)),
                listOf(1, 2, 3, 4, 5, 6), source = original),
            AncientCipherPuzzle(id(t, EN, 1), EN, 3, g(5), listOf("a", "e", "l", "p", "t"), mapOf(1 to "p", 2 to "l", 3 to "a", 4 to "t", 5 to "e"), setOf(1),
                listOf(CipherClue.KnownWord(listOf(4, 3, 2, 5), listOf("t", "a", "l", "e"))), listOf(1, 2, 3, 4, 5), setOf("plate"), original),
            order(id(t, IT, 1), IT, 2, "luna", listOf("a", "l", "n", "u"), mapOf("l" to 1, "u" to 2, "n" to 3, "a" to 4)),
            order(id(t, ES, 1), ES, 1, "sol", listOf("l", "o", "s"), mapOf("s" to 1, "o" to 2, "l" to 3)),
            order(id(t, DE, 1), DE, 2, "haus", listOf("a", "h", "s", "u"), mapOf("h" to 1, "a" to 2, "u" to 3, "s" to 4)),
            order(id(t, FR, 1), FR, 2, "lune", listOf("e", "l", "n", "u"), mapOf("l" to 1, "u" to 2, "n" to 3, "e" to 4)),
            order(id(t, UK, 1), UK, 1, "сон", listOf("н", "о", "с"), mapOf("с" to 1, "о" to 2, "н" to 3)),
            order(id(t, RU, 1), RU, 1, "лес", listOf("е", "л", "с"), mapOf("л" to 1, "е" to 2, "с" to 3)),
        )
    }

    // ---------------- Word Ladders (zh-CN intentionally absent) ----------------
    private fun dict(lang: ContentLanguage, vararg words: String) = InMemoryWordDictionary(lang, words.map { DictEntry(it, lang) })

    /** Tiny per-language dictionaries: enough for the sample ladders and for solver tests; not a real word list. */
    val dictionaries: Map<ContentLanguage, WordDictionary> by lazy {
        mapOf(
            EN to dict(EN, "cold", "cord", "card", "ward", "warm", "word", "worm", "cat", "cot", "cog", "dog", "dot", "bat", "bag", "dig"),
            UK to dict(UK, "ніч", "піч", "піт", "кіт", "кит", "кут"),
            RU to dict(RU, "мак", "рак", "рок", "рот", "лак", "лот"),
            IT to dict(IT, "casa", "cosa", "cola", "colo", "rosa"),
            ES to dict(ES, "mesa", "misa", "mira", "mora", "mano"),
            DE to dict(DE, "hund", "hand", "land", "sand", "wand"),
            FR to dict(FR, "pain", "main", "vain", "vais", "bain"),
        )
    }

    val ladders: List<WordLadderPuzzle> by lazy {
        val t = MechanicType.WORD_LADDER
        fun l(lang: ContentLanguage, n: Int, d: Int, a: String, b: String, steps: Int, minimal: Boolean = false) =
            WordLadderPuzzle(id(t, lang, n), lang, d, a, b, steps, minimal, null, "sample-1")
        listOf(
            l(EN, 1, 1, "cat", "dog", 3), l(EN, 2, 3, "cold", "warm", 4, minimal = true), l(UK, 1, 2, "ніч", "піт", 2),
            l(RU, 1, 2, "мак", "рот", 3), l(IT, 1, 2, "casa", "colo", 3), l(ES, 1, 3, "mesa", "mora", 3),
            l(DE, 1, 2, "hund", "sand", 2), l(FR, 1, 2, "pain", "vais", 2),
        )
    }

    // ---------------- Rebus ----------------
    val rebuses: List<RebusPuzzle> by lazy {
        val t = MechanicType.REBUS
        fun r(lang: ContentLanguage, n: Int, d: Int, terms: List<RebusTerm>, answer: String, why: String, formal: Boolean = true) =
            RebusPuzzle(id(t, lang, n), lang, d, terms, emptyList(), setOf(answer), why, formal, source = original)
        listOf(
            r(EN, 1, 2, listOf(RebusTerm.Pic("cat", "cat"), RebusTerm.Lit("alog")), "catalog", "A picture of a cat followed by the letters \"alog\"."),
            r(UK, 1, 2, listOf(RebusTerm.Replace(RebusTerm.Pic("кіт", "cat"), "і", "и")), "кит", "У слові «кіт» літеру «і» замінено на «и»."),
            r(RU, 1, 2, listOf(RebusTerm.Reverse(RebusTerm.Pic("кот", "cat"))), "ток", "Слово «кот», прочитанное наоборот."),
            r(IT, 1, 2, listOf(RebusTerm.Replace(RebusTerm.Pic("pane", "bread"), "p", "c")), "cane", "Nella parola «pane» la «p» diventa «c»."),
            r(ES, 1, 2, listOf(RebusTerm.Replace(RebusTerm.Pic("gato", "cat"), "g", "p")), "pato", "En «gato» la «g» se cambia por «p»."),
            r(DE, 1, 2, listOf(RebusTerm.Replace(RebusTerm.Pic("maus", "mouse"), "m", "h")), "haus", "Im Wort «Maus» wird das «M» durch «H» ersetzt."),
            r(FR, 1, 2, listOf(RebusTerm.Replace(RebusTerm.Pic("pain", "bread"), "p", "m")), "main", "Dans «pain», la lettre «p» devient «m»."),
            r(ZH_CN, 1, 2, listOf(RebusTerm.Lit("大"), RebusTerm.Pic("学", "school")), "大学", "「大」加上「学」组成「大学」。"),
            r(ZH_CN, 2, 3, listOf(RebusTerm.Pic("木", "tree"), RebusTerm.Pic("木", "tree")), "林", "两棵树并排，表示「林」（树林）。", formal = false),
        )
    }

    // ---------------- Cryptograms ----------------
    private fun crypto(lang: ContentLanguage, n: Int, d: Int, text: String, seed: Long, givenCount: Int): CryptogramPuzzle {
        val plain = CryptogramCodec.normalizeText(text, lang)
        val alphabet = CryptogramCodec.splitUnits(plain).filter { TextRules.isLetter(it, lang) }.distinct().sorted()
        val key = CryptogramCodec.makeKey(alphabet, seed)
        val givens = alphabet.take(givenCount).map { key.getValue(it) }.toSet()
        return CryptogramPuzzle(id(MechanicType.CRYPTOGRAM, lang, n), lang, d, text, alphabet, key, givens, source = traditional)
    }

    val cryptograms: List<CryptogramPuzzle> by lazy {
        listOf(
            crypto(EN, 1, 2, "knowledge is power", 11, 3), crypto(UK, 1, 3, "тиха вода греблі рве", 12, 2),
            crypto(RU, 1, 3, "тише едешь дальше будешь", 13, 2), crypto(IT, 1, 2, "chi dorme non piglia pesci", 14, 3),
            crypto(ES, 1, 2, "al que madruga dios le ayuda", 15, 3), crypto(DE, 1, 4, "übung macht den meister", 16, 1),
            crypto(FR, 1, 4, "petit à petit l'oiseau fait son nid", 17, 1), crypto(ZH_CN, 1, 5, "千里之行始于足下", 18, 0),
        )
    }

    /** Dictionaries of the words used by the cryptogram samples (for solver tests; not a real word list). */
    val cryptogramDictionaries: Map<ContentLanguage, WordDictionary> by lazy {
        cryptograms.groupBy { it.language }.mapValues { (lang, list) ->
            if (lang == ZH_CN) dict(lang) else dict(lang, *list.flatMap { it.accepted().flatMap { s -> s.split(" ") } }.map { it.trim('\'') }.distinct().toTypedArray())
        }
    }

    // ---------------- Proverbs ----------------
    val proverbs: List<ProverbPuzzle> by lazy {
        val t = MechanicType.PROVERBS
        fun e(text: String, meaning: String) = ProverbEntry(text, meaning, traditional)
        listOf(
            ProverbPuzzle(id(t, EN, 1), EN, 1, e("a stitch in time saves nine", "Fixing a small problem early prevents a bigger one."), ProverbTask.FillBlank(5, listOf("nine", "ten", "five", "ninety"))),
            ProverbPuzzle(id(t, UK, 1), UK, 2, e("тиха вода греблі рве", "Спокійна на вигляд людина може виявитися небезпечною."), ProverbTask.OrderWords(listOf("греблі", "тиха", "рве", "вода"))),
            ProverbPuzzle(id(t, RU, 1), RU, 2, e("семь раз отмерь, один раз отрежь", "Прежде чем действовать, тщательно всё проверь."),
                ProverbTask.ByMeaning(listOf("тише едешь, дальше будешь", "семь раз отмерь, один раз отрежь", "лучше поздно, чем никогда", "не всё то золото, что блестит"))),
            ProverbPuzzle(id(t, IT, 1), IT, 3, e("chi dorme non piglia pesci", "Chi non si impegna non ottiene risultati."), ProverbTask.FillBlank(4, listOf("pesci", "uccelli", "topi", "gatti"))),
            ProverbPuzzle(id(t, ES, 1), ES, 4, e("a caballo regalado no le mires el diente", "No se debe criticar un regalo."),
                ProverbTask.MatchHalves(listOf(e("camarón que se duerme se lo lleva la corriente", "Quien se descuida pierde su oportunidad.")))),
            ProverbPuzzle(id(t, DE, 1), DE, 3, e("alles hat ein ende nur die wurst hat zwei", "Alles ist einmal vorbei."), ProverbTask.FillBlank(3, listOf("ende", "anfang", "ziel", "preis"))),
            ProverbPuzzle(id(t, FR, 1), FR, 3, e("qui sème le vent récolte la tempête", "Les actes imprudents ont de graves conséquences."), ProverbTask.OrderWords(listOf("récolte", "le", "la", "qui", "tempête", "vent", "sème"))),
            ProverbPuzzle(id(t, ZH_CN, 1), ZH_CN, 3, e("三人行必有我师", "与他人同行，总能从中学到东西。"), ProverbTask.FillBlank(6, listOf("师", "友", "书", "农"))),
        )
    }

    // ---------------- Semantic Grouping ----------------
    private fun sem(lang: ContentLanguage, n: Int, d: Int, groups: List<Pair<String, List<String>>>, decoys: List<Pair<String, List<String>>> = emptyList()): SemanticPuzzle {
        val real = groups.mapIndexed { i, (label, m) -> SemanticGroup("g${i + 1}", label, m.toSet()) }
        val dec = decoys.mapIndexed { i, (label, m) -> SemanticGroup("d${i + 1}", label, m.toSet()) }
        return SemanticPuzzle(id(MechanicType.SEMANTIC_GROUPING, lang, n), lang, d, groups.flatMap { it.second }, real + dec, listOf(real.map { it.id }.toSet()), original)
    }

    val grouping: List<SemanticPuzzle> by lazy {
        listOf(
            sem(EN, 1, 1, listOf("animals" to listOf("cat", "dog", "horse", "cow"), "colors" to listOf("red", "blue", "green", "pink")), listOf("pets and paint" to listOf("cat", "dog", "red", "blue"))),
            sem(UK, 1, 1, listOf("фрукти" to listOf("яблуко", "груша", "слива", "вишня"), "транспорт" to listOf("автобус", "трамвай", "потяг", "літак"))),
            sem(RU, 1, 2, listOf("профессии" to listOf("врач", "повар", "учитель", "пилот"), "инструменты" to listOf("молоток", "пила", "отвёртка", "дрель"))),
            sem(IT, 1, 2, listOf("frutta" to listOf("mela", "pera", "uva", "fico"), "colori" to listOf("rosso", "blu", "verde", "giallo"))),
            sem(ES, 1, 2, listOf("días" to listOf("lunes", "martes", "jueves", "sábado"), "meses" to listOf("enero", "marzo", "mayo", "junio"))),
            sem(DE, 1, 3, listOf("Tiere" to listOf("hund", "katze", "pferd"), "Farben" to listOf("rot", "blau", "grün"), "Möbel" to listOf("tisch", "stuhl", "schrank"))),
            sem(FR, 1, 3, listOf("fruits" to listOf("pomme", "poire", "fraise"), "jours" to listOf("lundi", "mardi", "jeudi"), "couleurs" to listOf("rouge", "bleu", "vert"))),
            sem(ZH_CN, 1, 1, listOf("水果" to listOf("苹果", "香蕉", "西瓜", "葡萄"), "动物" to listOf("猫", "狗", "马", "牛"))),
        )
    }

    fun all(): List<WordPuzzle> = ancient + ladders + rebuses + cryptograms + proverbs + grouping
}

/** Structure of the future debug catalog. Empty until [WordLogicRollout.DEBUG_CATALOG_ENABLED] is switched on with a UI. */
object WordLogicDebugCatalog {
    fun puzzles(enabled: Boolean = WordLogicRollout.DEBUG_CATALOG_ENABLED): List<WordPuzzle> = if (enabled) WordLogicSamples.all() else emptyList()
    fun byMechanic(enabled: Boolean = WordLogicRollout.DEBUG_CATALOG_ENABLED): Map<MechanicType, List<WordPuzzle>> = puzzles(enabled).groupBy { it.type }
}
