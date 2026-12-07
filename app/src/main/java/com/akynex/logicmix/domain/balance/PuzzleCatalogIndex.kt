package com.akynex.logicmix.domain.balance

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.content.GameCategory
import com.akynex.logicmix.domain.crossword.CrosswordPacks
import com.akynex.logicmix.domain.game.nummech.NumMechanic
import com.akynex.logicmix.domain.game.numlogic.NumberLogicCatalog
import com.akynex.logicmix.domain.game.numlogic.NumberLogicItem
import com.akynex.logicmix.domain.matchstick.MatchLevels
import com.akynex.logicmix.domain.sudoku.SudokuDifficulty
import com.akynex.logicmix.domain.visual.VisualPacks
import com.akynex.logicmix.domain.visual.geo.VisualCareer
import com.akynex.logicmix.domain.visual.place.InteractiveFamily
import com.akynex.logicmix.domain.visual.place.VisualMix
import com.akynex.logicmix.domain.wordlogic.WordLogicPacks
import com.akynex.logicmix.domain.wordsearch.WordSearchLevels

/**
 * Строит единый индекс заданий по существующим каталогам, ничего в них не меняя: id остаются прежними,
 * нативная сложность переносится на шкалу D1–D5 через [MechanicClassification]. Тяжёлые генераторы
 * не вызываются: используются только id и таблицы схем. Новые механики Word Logic (Stage 4B.3) не индексируются.
 */
object PuzzleCatalogIndex {
    /** Сколько заданий Sudoku каждой сложности доступно для подбора (детерминированные seed). */
    const val SUDOKU_PER_DIFFICULTY = 40

    fun numberMechanicKey(m: NumMechanic): String = when (m) {
        NumMechanic.WATER_JUGS -> "num.water_jugs"
        NumMechanic.BALANCE_SCALES -> "num.balance"
        NumMechanic.COUNTERFEIT -> "num.counterfeit"
        NumMechanic.HOURGLASSES -> "num.hourglass"
        NumMechanic.BRIDGE_TORCH -> "num.bridge_torch"
        NumMechanic.HASHI -> "num.hashi"
        NumMechanic.MAGIC_SQUARE -> "num.magic_square"
        NumMechanic.PYRAMID -> "num.pyramid"
        NumMechanic.KAKURO -> "num.kakuro"
        NumMechanic.CRYPTARITHM -> "num.cryptarithm"
        NumMechanic.NUMBER_MAZE -> "num.maze"
    }

    private fun ref(id: String, c: GameCategory, mech: String, native: Int, langs: Set<String>? = null): PuzzleRef {
        val p = requireNotNull(MechanicClassification.profile(mech)) { "no profile for $mech" }
        return PuzzleRef(id, c, mech, p.unify(native), langs, native)
    }

    val numberLogic: List<PuzzleRef> by lazy {
        NumberLogicCatalog.items.map {
            when (it) {
                is NumberLogicItem.Classic -> ref(it.id, GameCategory.NUMBER_SEQUENCE, "num.sequence", it.difficulty)
                is NumberLogicItem.Mech -> ref(it.id, GameCategory.NUMBER_SEQUENCE, numberMechanicKey(it.entry.mechanic), it.difficulty)
            }
        }
    }

    val matchsticks: List<PuzzleRef> by lazy {
        val n = MatchLevels.total
        (0 until n).map { pos ->
            val id = MatchLevels.levelId(pos)
            val mech = when {
                id.startsWith("matchfig-") -> "match.figure"
                id.startsWith("matchstick-") -> "match.equation"
                else -> {
                    val k = id.removePrefix("matchshape-").toInt()
                    if (k > com.akynex.logicmix.domain.matchstick.ShapeLibrary.TASKS.size) "match.roman" else "match.shape"
                }
            }
            ref(id, GameCategory.MATCHSTICK, mech, 1 + pos * 4 / (n - 1))
        }
    }

    val visual: List<PuzzleRef> by lazy {
        val out = ArrayList<PuzzleRef>()
        for (i in 0 until VisualMix.total) {
            val id = VisualMix.levelId(i) ?: continue
            when {
                id.startsWith("vi-") -> {
                    val ordinal = id.removePrefix("vi-").toInt() - 1
                    val mech = when (VisualMix.interactiveFamilyAt(ordinal)) {
                        InteractiveFamily.RUSH_HOUR, InteractiveFamily.KLOTSKI -> "visual.slide"
                        InteractiveFamily.CUBE_NET -> "visual.cube_net"
                        else -> "visual.place"
                    }
                    out += ref(id, GameCategory.VISUAL_LOGIC, mech, VisualMix.difficultyOf(ordinal))
                }
                id.startsWith("vg-") -> {
                    val g = id.removePrefix("vg-").toInt() - 1
                    out += ref(id, GameCategory.VISUAL_LOGIC, "visual.geo", VisualCareer.difficultyAt(g))
                }
                else -> {
                    val p = VisualPacks.all.first { it.id == id }
                    out += ref(id, GameCategory.VISUAL_LOGIC, "visual.choice", p.difficulty)
                }
            }
        }
        out
    }

    val crosswords: List<PuzzleRef> by lazy {
        CrosswordPacks.all().map { ref(it.id, GameCategory.MINI_CROSSWORD, "crossword.mini", it.difficulty, setOf(it.language.tag)) }
    }

    val wordSearch: List<PuzzleRef> by lazy {
        val langs = CrosswordPacks.supported.map { it }
        langs.flatMap { l ->
            (0 until WordSearchLevels.count).map { i ->
                ref(WordSearchLevels.levelId(l, i), GameCategory.WORD_SEARCH, "wordsearch.classic", WordSearchLevels.spec(i).difficulty, setOf(l.tag))
            }
        }
    }

    val sudoku: List<PuzzleRef> by lazy {
        SudokuDifficulty.entries.flatMap { d ->
            (1..SUDOKU_PER_DIFFICULTY).map { n ->
                ref("sudoku-${d.name.lowercase()}-${SUDOKU_SEED_BASE + n}", GameCategory.SUDOKU, "sudoku.classic", d.ordinal + 1)
            }
        }
    }
    const val SUDOKU_SEED_BASE = 4_200L

    /** Только 20 исходных заданий: новые механики Stage 4B.3 остаются неактивными. */
    val wordLogicClassic: List<PuzzleRef> by lazy {
        WordLogicPacks.all().map { ref(it.id, GameCategory.WORD_LOGIC, "word.classic", it.difficulty, setOf(it.language.tag)) }
    }

    private fun wordMechanic(type: com.akynex.logicmix.domain.wordlogic.engine.MechanicType) = when (type) {
        com.akynex.logicmix.domain.wordlogic.engine.MechanicType.ANCIENT_CIPHER -> "word.ancient_cipher"
        com.akynex.logicmix.domain.wordlogic.engine.MechanicType.WORD_LADDER -> "word.ladder"
        com.akynex.logicmix.domain.wordlogic.engine.MechanicType.REBUS -> "word.rebus"
        com.akynex.logicmix.domain.wordlogic.engine.MechanicType.CRYPTOGRAM -> "word.cryptogram"
        com.akynex.logicmix.domain.wordlogic.engine.MechanicType.PROVERBS -> "word.proverb"
        com.akynex.logicmix.domain.wordlogic.engine.MechanicType.SEMANTIC_GROUPING -> "word.semantic"
    }

    /** Задания шести новых механик Word Logic (пул уже отфильтрован по играбельности). Универсальные Ancient Cipher — без языка. */
    fun wordLogicNew(puzzles: List<com.akynex.logicmix.domain.wordlogic.engine.WordPuzzle>): List<PuzzleRef> =
        puzzles.map { ref(it.id, GameCategory.WORD_LOGIC, wordMechanic(it.type), it.difficulty, it.language?.let { l -> setOf(l.tag) }) }

    val all: List<PuzzleRef> by lazy { numberLogic + matchsticks + visual + crosswords + wordSearch + sudoku + wordLogicClassic }

    @Volatile private var forLang: Pair<String, List<PuzzleRef>>? = null

    /**
     * Universal refs plus the refs of one language; only the last language is kept. The selection engine ignores refs of
     * other languages anyway, so the result of a selection is the same, but the working list is about 7x smaller for the
     * language-specific part and nothing of other languages is held by the caller.
     */
    fun forLanguage(tag: String): List<PuzzleRef> {
        forLang?.takeIf { it.first == tag }?.let { return it.second }
        val list = all.filter { it.languages == null || tag in it.languages }
        forLang = tag to list
        return list
    }
}
