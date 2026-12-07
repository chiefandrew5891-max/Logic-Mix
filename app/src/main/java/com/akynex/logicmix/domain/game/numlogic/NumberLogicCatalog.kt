package com.akynex.logicmix.domain.game.numlogic

import com.akynex.logicmix.domain.game.nummech.NumMechCatalog
import com.akynex.logicmix.domain.game.nummech.NumMechEntry
import com.akynex.logicmix.domain.game.nummech.NumMechanic

/** Элемент единого каталога Number Logic: старое задание-последовательность или задание новой механики. */
sealed interface NumberLogicItem {
    val id: String
    val difficulty: Int
    data class Classic(override val id: String, override val difficulty: Int, val careerIndex: Int) : NumberLogicItem
    data class Mech(val entry: NumMechEntry) : NumberLogicItem {
        override val id get() = entry.id
        override val difficulty get() = entry.difficulty
    }
}

/**
 * Единый порядок 113 + 295 заданий. Оба потока уже упорядочены по сложности; их доли сливаются пропорционально,
 * поэтому новые механики встречаются с первых уровней, а сложность растёт плавно. Идентификаторы не меняются,
 * прогресс хранится по id, так что перестановка порядка его не затрагивает.
 */
object NumberLogicCatalog {
    val items: List<NumberLogicItem> by lazy {
        val classic = (0 until NumberLogicCareer.total).map { i ->
            val (id, difficulty) = NumberLogicCareer.metaAt(i)!!
            NumberLogicItem.Classic(id, difficulty, i)
        }.sortedBy { it.difficulty } // стабильно: внутри уровня сохраняется прежний порядок
        val mech = NumMechCatalog.entries.map { NumberLogicItem.Mech(it) }
        val tagged = classic.mapIndexed { j, c -> Triple((j + 0.5) / classic.size, 0, c as NumberLogicItem) } +
            mech.mapIndexed { j, m -> Triple((j + 0.5) / mech.size, 1, m as NumberLogicItem) }
        tagged.sortedWith(compareBy({ it.first }, { it.second })).map { it.third }
    }
    val total get() = items.size

    /** Задания, которые можно показать игроку: механики без готового игрового поля остаются в каталоге, но в очередь не попадают. */
    fun playable(ready: Set<NumMechanic>): List<NumberLogicItem> =
        items.filter { it is NumberLogicItem.Classic || (it as NumberLogicItem.Mech).entry.mechanic in ready }

    private val index by lazy { items.withIndex().associate { it.value.id to it.index } }
    fun indexOf(id: String) = index[id] ?: -1
    fun itemAt(i: Int) = items.getOrNull(i)
    fun firstUnsolved(solved: Set<String>) = items.firstOrNull { it.id !in solved }

    /** Temporary visual-test order: 3 tasks (easiest, middle, hardest) of Water Jugs, Balance Scales, Counterfeit, Hourglasses, Bridge and Torch, Hashi, Number Maze, Magic Squares, Number Pyramids, Kakuro, Cryptarithms. */
    fun visualTestSequence(): List<NumberLogicItem> =
        listOf(NumMechanic.WATER_JUGS, NumMechanic.BALANCE_SCALES, NumMechanic.COUNTERFEIT, NumMechanic.HOURGLASSES, NumMechanic.BRIDGE_TORCH, NumMechanic.HASHI, NumMechanic.NUMBER_MAZE,
            NumMechanic.MAGIC_SQUARE, NumMechanic.PYRAMID, NumMechanic.KAKURO, NumMechanic.CRYPTARITHM).flatMap { m ->
            val of = items.filterIsInstance<NumberLogicItem.Mech>().filter { it.entry.mechanic == m }.sortedBy { it.difficulty }
            listOf(of.first(), of[of.size / 2], of.last())
        }
}
