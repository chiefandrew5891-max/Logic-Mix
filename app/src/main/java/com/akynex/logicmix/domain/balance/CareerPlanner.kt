package com.akynex.logicmix.domain.balance

import com.akynex.logicmix.domain.content.GameCategory
import kotlin.random.Random

/** Текущее незавершённое задание Career (только стабильные данные, без игрового состояния). */
data class CareerSlot(val id: String, val category: GameCategory, val mechanic: String, val difficulty: Int,
    /** Контролируемый повтор уже решённого задания: «уже решено» для него не означает «слот закрыт». */
    val repeat: Boolean = false)

/**
 * Состояние смешанного Career: уровень, текущий слот и история подбора. Хранится текстом (как ArcadeCodec),
 * поэтому не зависит от Android и безопасно восстанавливается после перезапуска.
 */
data class CareerState(val level: Int = 1, val slot: CareerSlot? = null, val history: SelectionHistory = SelectionHistory()) {
    fun encode(): String {
        val s = slot?.let { "${it.id}:${it.category.name}:${it.mechanic}:${it.difficulty}${if (it.repeat) ":r" else ""}" }.orEmpty()
        return "c1|$level|$s|${history.encode()}"
    }

    companion object {
        fun decode(text: String?): CareerState = runCatching {
            val f = text!!.split("|", limit = 4)
            require(f.size == 4 && f[0] == "c1")
            val slot = f[2].takeIf { it.isNotEmpty() }?.split(":")?.let {
                CareerSlot(it[0], GameCategory.valueOf(it[1]), it[2], it[3].toInt(), it.getOrNull(4) == "r")
            }
            CareerState(f[1].toInt().coerceIn(BalanceConfig.CAREER_MIN_LEVEL, BalanceConfig.CAREER_MAX_LEVEL), slot, SelectionHistory.decode(f[3]))
        }.getOrDefault(CareerState())
    }
}

object CareerPlanner {
    /**
     * «Начать»/«Продолжить»: незавершённое задание возвращается без изменений, иначе подбирается новое.
     * Сид зависит от уровня и счётчика истории, поэтому повторный вызов до решения даёт тот же результат.
     */
    fun continueOrNext(
        state: CareerState, categories: Set<GameCategory>, weights: Map<GameCategory, Int>, language: String,
        available: Set<GameCategory>, userShift: Int, catalog: List<PuzzleRef>,
    ): Pair<CareerState, SelectionResult> {
        state.slot?.let { s ->
            val ref = catalog.firstOrNull { it.id == s.id }
            if (ref != null && ref.category in available && (ref.languages == null || language in ref.languages)) return state to SelectionResult.Picked(ref, s.difficulty, false, false, state.history)
        }
        val req = SelectionRequest(
            SelectionMode.CAREER, state.level, categories, weights, language, available, state.history,
            userShift,
        )
        val result = PuzzleSelectionEngine.select(req, catalog, Random(state.level * 1_000_003L + state.history.counter * 31 + state.history.recentIds.size))
        return if (result is SelectionResult.Picked) {
            state.copy(slot = CareerSlot(result.ref.id, result.ref.category, result.ref.mechanic, result.ref.difficulty, result.repeat), history = result.history) to result
        } else state to result
    }

    /** Задание решено: слот очищается, история запоминает решение. Уровень Career/XP здесь не меняются — это зона Progression. */
    fun solved(state: CareerState, id: String, newLevel: Int = state.level): CareerState =
        if (state.slot?.id != id) state
        else state.copy(slot = null, history = state.history.solved(id), level = newLevel.coerceIn(BalanceConfig.CAREER_MIN_LEVEL, BalanceConfig.CAREER_MAX_LEVEL))
}
