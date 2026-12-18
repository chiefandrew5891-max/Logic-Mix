package com.akynex.logicmix.domain.help

import com.akynex.logicmix.domain.game.NumFamily
import com.akynex.logicmix.domain.game.nummech.NumMechanic
import com.akynex.logicmix.domain.matchstick.ShapeKind as MatchShapeKind
import com.akynex.logicmix.domain.visual.geo.GeoFamily
import com.akynex.logicmix.domain.visual.place.InteractiveFamily
import com.akynex.logicmix.domain.wordlogic.WordLogicType
import com.akynex.logicmix.domain.wordlogic.engine.MechanicType

/**
 * The single source of instruction content: one [HelpTopic] per mechanic, independent of the game mode that hosts it.
 * A new mechanic is added by writing its topic in a content file, listing it in [topics] and mapping it in [HelpTopics].
 */
object HelpRegistry {
    val topics: List<HelpTopic> by lazy {
        HelpContentNumbers.topics + HelpContentWords.topics + HelpContentVisual.topics + HelpContentMechanical.topics
    }

    private val byId: Map<String, HelpTopic> by lazy { topics.associateBy { it.id } }

    fun get(id: String): HelpTopic? = byId[id]
}

/** Stable topic ids for every mechanic the app can host. */
object HelpTopics {
    fun numFamily(f: NumFamily) = "num.${f.key}"
    fun numMech(m: NumMechanic) = "nm.${m.code}"
    fun wordLegacy(t: WordLogicType) = "wl.${t.name.lowercase()}"
    fun wordMech(t: MechanicType) = "wlm.${t.code}"

    fun matchEquations() = "match.equations"
    fun matchFigures() = "match.figures"
    fun matchShape(k: MatchShapeKind) = if (k == MatchShapeKind.ROMAN) "match.roman" else "match.shapes"

    const val CROSSWORD = "crossword"
    const val WORDSEARCH = "wordsearch"
    const val SUDOKU = "sudoku"
    const val ORB = "orb_lines"
    const val TWO_DOTS = "two_dots"
    const val VISUAL_CLASSIC = "visual.classic"
    const val KEYHOLE_V3 = "visual.keyhole_v3"
    const val MATRIX_V2 = "visual.matrix_v2"
    const val MECHANICAL_CATEGORY = "mechanical.category"

    fun geo(f: GeoFamily) = when (f) {
        GeoFamily.MATRIX -> MATRIX_V2
        GeoFamily.KEYHOLE -> "visual.keyhole"
        GeoFamily.FRAGMENT -> "visual.fragment"
        GeoFamily.SPATIAL -> "visual.spatial"
        GeoFamily.PAPER_FOLD -> "visual.paper_fold"
        GeoFamily.CUBE_NET -> "visual.cube_net"
        GeoFamily.COMPOSE -> "visual.composition"
        GeoFamily.ODD_ONE -> "visual.odd_one_out"
        GeoFamily.SEQUENCE -> "visual.sequence"
    }

    fun interactive(f: InteractiveFamily) = when (f) {
        InteractiveFamily.POLYOMINO -> "visual.polyomino"
        InteractiveFamily.DISSECTION -> "visual.dissection"
        InteractiveFamily.MOSAIC -> "visual.mosaic"
        InteractiveFamily.HEX -> "visual.hex"
        InteractiveFamily.PARADOX -> "visual.paradox"
        InteractiveFamily.RUSH_HOUR -> "visual.rush_hour"
        InteractiveFamily.KLOTSKI -> "visual.klotski"
        InteractiveFamily.CUBE_NET -> "visual.cube_net"
    }
}
