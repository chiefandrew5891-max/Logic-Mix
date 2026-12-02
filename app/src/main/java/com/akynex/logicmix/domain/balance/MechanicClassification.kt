package com.akynex.logicmix.domain.balance

import com.akynex.logicmix.domain.content.GameCategory

/**
 * Профиль механики. Сложность механики (диапазон [minD]..[maxD] и порог освоения [mastery]) оценивается отдельно от
 * сложности конкретного задания: нативная сложность задания 1..[nativeMax] линейно переносится в этот диапазон.
 * Идентификаторы и правила заданий не меняются: переклассификация живёт только в этой таблице.
 *
 * @param mastery порог освоения 1..5 (насколько трудно впервые понять механику новичку).
 * @param minLevel минимальный уровень Career (и прогрессии Arcade) для первого появления механики.
 * @param ready false — игровой интерфейс не готов, механика в подбор не попадает.
 */
data class MechanicProfile(
    val key: String,
    val category: GameCategory,
    val minD: Int,
    val maxD: Int,
    val nativeMax: Int,
    val mastery: Int,
    val minLevel: Int,
    val ready: Boolean = true,
) {
    init {
        require(minD in 1..5 && maxD in minD..5 && nativeMax >= 1)
    }

    /** Нативная сложность → единая шкала D1..D5. */
    fun unify(native: Int): Int {
        if (minD == maxD || nativeMax == 1) return minD
        val n = native.coerceIn(1, nativeMax)
        return minD + Math.round((n - 1).toDouble() * (maxD - minD) / (nativeMax - 1)).toInt()
    }
}

object MechanicClassification {
    private fun m(key: String, c: GameCategory, minD: Int, maxD: Int, nativeMax: Int, mastery: Int, minLevel: Int, ready: Boolean = true) =
        MechanicProfile(key, c, minD, maxD, nativeMax, mastery, minLevel, ready)

    private val NUM = GameCategory.NUMBER_SEQUENCE
    private val MATCH = GameCategory.MATCHSTICK
    private val VIS = GameCategory.VISUAL_LOGIC
    private val WORD = GameCategory.WORD_LOGIC

    val profiles: List<MechanicProfile> = listOf(
        // Number Logic: диапазоны из утверждённых ориентиров Stage 4P
        m("num.sequence", NUM, 1, 2, 5, 1, 1),
        m("num.water_jugs", NUM, 1, 4, 5, 2, 4),
        m("num.pyramid", NUM, 1, 3, 5, 2, 6),
        m("num.balance", NUM, 1, 4, 5, 2, 8),
        m("num.counterfeit", NUM, 2, 4, 5, 3, 21),
        m("num.maze", NUM, 2, 4, 5, 3, 22),
        m("num.hourglass", NUM, 2, 4, 5, 3, 23),
        m("num.magic_square", NUM, 2, 4, 5, 3, 24),
        m("num.bridge_torch", NUM, 3, 5, 5, 4, 41),
        m("num.hashi", NUM, 4, 5, 5, 5, 51),
        m("num.kakuro", NUM, 4, 5, 5, 5, 51),
        m("num.cryptarithm", NUM, 4, 5, 5, 5, 61),
        // Matchsticks
        m("match.equation", MATCH, 1, 3, 5, 1, 1),
        m("match.figure", MATCH, 1, 4, 5, 2, 3),
        m("match.shape", MATCH, 2, 4, 5, 3, 15),
        m("match.roman", MATCH, 2, 4, 5, 3, 18),
        // Visual Logic
        m("visual.choice", VIS, 1, 3, 5, 1, 1),
        m("visual.geo", VIS, 1, 4, 5, 2, 5),
        m("visual.place", VIS, 1, 4, 5, 3, 10),
        m("visual.slide", VIS, 2, 5, 5, 4, 25),
        m("visual.cube_net", VIS, 2, 4, 5, 3, 25),
        // Слова
        m("crossword.mini", GameCategory.MINI_CROSSWORD, 1, 4, 5, 2, 5),
        m("wordsearch.classic", GameCategory.WORD_SEARCH, 1, 3, 4, 1, 2),
        m("word.classic", WORD, 1, 3, 5, 2, 8),
        // Sudoku: easy=D2 … expert=D5
        m("sudoku.classic", GameCategory.SUDOKU, 2, 5, 4, 4, 25),
        // Word Logic Stage 4B.3: данные готовы, интерфейсов нет — НЕАКТИВНЫ до Stage 4C/4D
        m("word.ancient_cipher", WORD, 2, 5, 5, 4, 30, ready = false),
        m("word.ladder", WORD, 1, 5, 5, 3, 20, ready = false),
        m("word.rebus", WORD, 1, 5, 5, 3, 20, ready = false),
        m("word.cryptogram", WORD, 2, 5, 5, 4, 30, ready = false),
        m("word.proverb", WORD, 1, 5, 5, 2, 15, ready = false),
        m("word.semantic", WORD, 1, 5, 5, 3, 15, ready = false),
    )

    private val byKey = profiles.associateBy { it.key }
    fun profile(key: String): MechanicProfile? = byKey[key]
    fun readyKeys(): Set<String> = profiles.filter { it.ready }.map { it.key }.toSet()
}
