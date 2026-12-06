package com.akynex.logicmix.feature.wordlogic.rebus

import com.akynex.logicmix.domain.wordlogic.mech.RebusPuzzle
import com.akynex.logicmix.domain.wordlogic.mech.RebusTerm
import com.akynex.logicmix.domain.wordlogic.engine.WordPuzzle
import com.akynex.logicmix.domain.wordlogic.play.PlayableFilter

/** What the rebus board draws for one term: an optional picture or literal, plus language-independent operation badges. */
data class RebusCell(
    /** Concept id of the vector drawing, or null when the term is not a picture. */
    val concept: String?,
    /** Literal text (letters, a number) shown instead of a picture. */
    val literal: String?,
    val badges: List<RebusBadge>,
    /** Index of the term in the puzzle, so a hint ("term:2") can mark exactly this cell. */
    val term: Int = -1,
)

/** An operation applied to the term; rendered as a compact symbol, explained by the instruction legend. */
sealed interface RebusBadge {
    data class Pick(val index: Int) : RebusBadge
    data class Drop(val index: Int) : RebusBadge
    data object Reverse : RebusBadge
    data class Add(val text: String, val atEnd: Boolean) : RebusBadge
    data class Replace(val from: String, val to: String) : RebusBadge
    data class Swap(val i: Int, val j: Int) : RebusBadge
}

/** Pure mapping of a puzzle to drawable rows; unit-tested without Android. */
object RebusRenderModel {
    /** Rows of cells in the order the author arranged them (a single row when the puzzle has no layout). */
    fun rows(p: RebusPuzzle): List<List<RebusCell>> {
        val cells = p.terms.mapIndexed { i, t -> cell(p, t).copy(term = i) }
        return if (p.rows.isEmpty()) listOf(cells) else p.rows.map { r -> r.map { cells[it] } }
    }

    /** Badge kinds that occur in the puzzle, used to show only the relevant legend lines. */
    fun legend(p: RebusPuzzle): Set<String> = rows(p).flatten().flatMap { it.badges }.map { it::class.simpleName.orEmpty() }.toSet()

    /** Concept of every picture of the puzzle; null elements mean "cannot be drawn". */
    fun concepts(p: RebusPuzzle): List<String?> = p.terms.flatMap { pictures(it) }.map { RebusArt.conceptOf(p.language, it) }

    /** Number of puzzles that use each concept (a concept counts once per puzzle), ignoring use restrictions. */
    fun usage(puzzles: List<RebusPuzzle>): Map<String, Int> =
        puzzles.flatMap { p -> p.terms.flatMap { pictures(it) }.mapNotNull { RebusArt.rawConceptOf(p.language, it) }.distinct() }
            .groupingBy { it }.eachCount()

    fun drawable(p: RebusPuzzle) = concepts(p).all { it != null }

    private fun pictures(t: RebusTerm): List<String> = when (t) {
        is RebusTerm.Pic -> listOf(t.pictureId)
        is RebusTerm.Drop -> pictures(t.src)
        is RebusTerm.Pick -> pictures(t.src)
        is RebusTerm.Replace -> pictures(t.src)
        is RebusTerm.Reverse -> pictures(t.src)
        is RebusTerm.Add -> pictures(t.src)
        is RebusTerm.Swap -> pictures(t.src)
        else -> emptyList()
    }

    private fun cell(p: RebusPuzzle, t: RebusTerm): RebusCell {
        val badges = ArrayList<RebusBadge>()
        var cur = t
        while (true) {
            when (val c = cur) {
                is RebusTerm.Pick -> { badges += RebusBadge.Pick(c.index); cur = c.src }
                is RebusTerm.Drop -> { badges += RebusBadge.Drop(c.index); cur = c.src }
                is RebusTerm.Reverse -> { badges += RebusBadge.Reverse; cur = c.src }
                is RebusTerm.Add -> { badges += RebusBadge.Add(c.text, c.atEnd); cur = c.src }
                is RebusTerm.Replace -> { badges += RebusBadge.Replace(c.from, c.to); cur = c.src }
                is RebusTerm.Swap -> { badges += RebusBadge.Swap(c.i, c.j); cur = c.src }
                is RebusTerm.Pic -> return RebusCell(RebusArt.conceptOf(p.language, c.pictureId), null, badges.reversed())
                is RebusTerm.Lit -> return RebusCell(null, c.text, badges.reversed())
                is RebusTerm.Num -> return RebusCell(null, c.value.toString(), badges.reversed())
            }
        }
    }
}

/** Rebuses whose pictures cannot be drawn recognisably are kept out of the active pool (see WORD_LOGIC_REBUS_RENDERER.md). */
val RebusPlayable = PlayableFilter { p: WordPuzzle -> p !is RebusPuzzle || RebusRenderModel.drawable(p) }
