package com.akynex.logicmix.domain.wordlogic.play

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.mech.CryptogramCodec
import com.akynex.logicmix.domain.wordlogic.mech.CryptogramPuzzle
import com.akynex.logicmix.domain.wordlogic.mech.ProverbEntry
import com.akynex.logicmix.domain.wordlogic.mech.ProverbPuzzle
import com.akynex.logicmix.domain.wordlogic.mech.ProverbTask
import com.akynex.logicmix.domain.wordlogic.mech.ProverbsMechanic
import com.akynex.logicmix.domain.wordlogic.mech.ProverbState
import com.akynex.logicmix.domain.wordlogic.mech.SemanticPuzzle
import com.akynex.logicmix.domain.wordlogic.mech.SemanticState
import com.akynex.logicmix.domain.wordlogic.mech.WordLadderPuzzle
import com.akynex.logicmix.domain.wordlogic.dict.WordDictionary
import com.akynex.logicmix.domain.wordlogic.text.TextRules

/** Pure, Android-free view models of the boards: every layout decision that can be tested without a device. */

/** A polyline glyph in the 4x4 grid of the Ancient Cipher packs ("M x,y L x,y ... D x,y"; D is a dot). */
class GlyphShape(val strokes: List<List<Pair<Float, Float>>>, val dots: List<Pair<Float, Float>>)

object GlyphGeometry {
    const val GRID = 3f
    private val token = Regex("([MLD])\\s*(-?\\d+(?:\\.\\d+)?)\\s*,\\s*(-?\\d+(?:\\.\\d+)?)")

    fun parse(vector: String): GlyphShape {
        val strokes = ArrayList<MutableList<Pair<Float, Float>>>()
        val dots = ArrayList<Pair<Float, Float>>()
        for (m in token.findAll(vector)) {
            val p = m.groupValues[2].toFloat() to m.groupValues[3].toFloat()
            when (m.groupValues[1]) {
                "M" -> strokes += mutableListOf(p)
                "L" -> if (strokes.isEmpty()) strokes += mutableListOf(p) else strokes.last() += p
                else -> dots += p
            }
        }
        // A "stroke" of one point is a dot.
        val lines = strokes.filter { it.size > 1 }
        return GlyphShape(lines, dots + strokes.filter { it.size == 1 }.map { it[0] })
    }
}

/** A letter of a cryptogram line: [cipher] is the encrypted unit; [isLetter] false = punctuation kept as is. */
data class CryptoUnit(val unit: String, val isLetter: Boolean)

object CryptoLayout {
    /** Words as groups of units; the board wraps whole groups, never splits one. Spaces only separate groups. */
    fun words(p: CryptogramPuzzle): List<List<CryptoUnit>> {
        val groups = ArrayList<MutableList<CryptoUnit>>()
        var cur = ArrayList<CryptoUnit>()
        for (u in CryptogramCodec.splitUnits(p.cipherText)) {
            if (u.isBlank()) { if (cur.isNotEmpty()) groups += cur; cur = ArrayList() } else cur += CryptoUnit(u, u in p.alphabet)
        }
        if (cur.isNotEmpty()) groups += cur
        return groups
    }

    /** Letters the player may place: the cipher alphabet, minus those already used by another cipher letter. */
    fun freeLetters(p: CryptogramPuzzle, guesses: Map<String, String>, forCipher: String?): List<String> =
        p.alphabet.sorted().let { all -> all.filter { l -> guesses.none { it.key != forCipher && it.value == l } } }
}

/** One word card of the "order the words" task; [used] cards are shown dimmed, in the answer line. */
data class ProverbTile(val index: Int, val word: String, val used: Boolean)

data class HalfPair(val left: String, val right: String)

object ProverbLayout {
    /** Tiles of an OrderWords task; a repeated word is consumed once per placement. */
    fun tiles(p: ProverbPuzzle, task: ProverbTask.OrderWords, state: ProverbState): List<ProverbTile> {
        val spent = BooleanArray(task.shuffled.size)
        for (w in state.chosen) {
            val i = task.shuffled.indices.firstOrNull { !spent[it] && p.n(task.shuffled[it]) == p.n(w) } ?: continue
            spent[i] = true
        }
        return task.shuffled.mapIndexed { i, w -> ProverbTile(i, w, spent[i]) }
    }

    /** All entries of a MatchHalves task as (left, right) pairs in the order the rules expect. */
    fun pairs(p: ProverbPuzzle, task: ProverbTask.MatchHalves): List<HalfPair> =
        (listOf(p.entry) + task.others).map { e: ProverbEntry -> ProverbsMechanic.halves(p, e).let { HalfPair(it.first, it.second) } }

    /** Deterministic order of a column so the right column does not mirror the left one (stable across restarts). */
    fun shuffled(p: ProverbPuzzle, items: List<String>, salt: Int): List<String> =
        items.sortedBy { (p.id + salt + p.n(it)).hashCode() }

    /** Words of a half for display: Chinese idioms are shown without the internal separators. */
    fun show(language: ContentLanguage, half: String): String = if (language == ContentLanguage.ZH_CN) half.replace(" ", "") else half
}

/** One accepted group of a semantic puzzle: [number] (1-based) is shown as a badge so colour is never the only cue. */
data class FoundGroup(val number: Int, val id: String, val label: String, val words: List<String>)

object SemanticLayout {
    fun found(p: SemanticPuzzle, s: SemanticState): List<FoundGroup> = s.found.mapIndexed { i, id ->
        val g = p.groups.first { it.id == id }
        val members = p.members(g)
        FoundGroup(i + 1, id, g.label, p.words.filter { p.n(it) in members })
    }

    /** Words still on the board, in a stable author-independent order. */
    fun remaining(p: SemanticPuzzle, s: SemanticState): List<String> {
        val done = found(p, s).flatMap { it.words }.toSet()
        return p.words.filter { it !in done }.sortedBy { (p.id + p.n(it)).hashCode() }
    }
}

object LadderKeys {
    /** Letters of the dictionary words of the right length that the language's standard keyboard rows lack (accents). */
    fun extraLetters(p: WordLadderPuzzle, dict: WordDictionary?, standard: Set<Char>): List<String> {
        val n = TextRules.length(p.start, p.language)
        val fromDict = dict?.ofLength(n)?.flatMap { TextRules.units(it.word, p.language) }.orEmpty()
        val fromPuzzle = TextRules.units(p.start, p.language) + TextRules.units(p.end, p.language)
        return (fromDict + fromPuzzle).map { TextRules.display(it) }.filter { u -> u.length != 1 || u[0] !in standard }.distinct().sorted()
    }

    fun replaceAt(units: List<String>, position: Int, letter: String): List<String> =
        units.toMutableList().also { if (position in it.indices) it[position] = letter }
}

/**
 * A "match the halves" proverb whose beginnings (or endings) repeat cannot be played: the rules track matches by the
 * left half, so "más vale | prevenir…" and "más vale | tarde…" collide. Such puzzles stay out of the playable pool
 * until the catalog is corrected (listed in WORD_LOGIC_UI_ARCHITECTURE.md).
 */
val ProverbPlayable = PlayableFilter { p ->
    val t = (p as? ProverbPuzzle)?.task as? ProverbTask.MatchHalves ?: return@PlayableFilter true
    val pairs = ProverbLayout.pairs(p, t)
    pairs.map { p.n(it.left) }.toSet().size == pairs.size && pairs.map { p.n(it.right) }.toSet().size == pairs.size
}
