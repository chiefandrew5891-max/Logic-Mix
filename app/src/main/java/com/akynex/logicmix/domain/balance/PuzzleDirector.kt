package com.akynex.logicmix.domain.balance

import com.akynex.logicmix.domain.arcade.ArcadeStage
import com.akynex.logicmix.domain.content.GameCategory
import kotlin.random.Random

/** Всё, что подбору нужно знать о текущем состоянии приложения; собирается Android-слоем из реальных источников. */
data class SelectionContext(
    val careerLevel: Int,
    val language: String,
    /** Категории, доступные в языке (CategoryAvailability.arcadeAvailable) — без Coming Soon и казуальных. */
    val available: Set<GameCategory>,
    /** Все решённые id из ProgressRepository. */
    val solved: Set<String>,
    val weights: Map<GameCategory, Int> = emptyMap(),
    val userShift: Int = 0,
    val catalog: List<PuzzleRef> = PuzzleCatalogIndex.all,
)

/** Персистентное состояние подбора: Career, история Arcade и закреплённые за экранами задания. */
data class DirectorState(
    val career: CareerState = CareerState(),
    val arcadeHistory: SelectionHistory = SelectionHistory(),
    /** Задание, открытое прямым входом в категорию (вне смешанного Career), по категориям. */
    val standalone: Map<GameCategory, String> = emptyMap(),
    /** Закреплённые задания этапов Arcade (stage.id → id): пересоздание экрана не меняет задание. */
    val arcadeSlots: Map<String, String> = emptyMap(),
) {
    fun encode(): String = listOf(
        "d1", career.encode(), arcadeHistory.encode(),
        standalone.entries.joinToString(",") { "${it.key.name}=${it.value}" },
        arcadeSlots.entries.joinToString(",") { "${it.key}=${it.value}" },
    ).joinToString("\n")

    companion object {
        fun decode(text: String?): DirectorState = runCatching {
            val f = text!!.split("\n")
            require(f.size == 5 && f[0] == "d1")
            fun pairs(s: String) = s.split(",").filter { it.contains('=') }.associate { it.substringBefore('=') to it.substringAfter('=') }
            DirectorState(
                CareerState.decode(f[1]), SelectionHistory.decode(f[2]),
                pairs(f[3]).mapKeys { GameCategory.valueOf(it.key) }, pairs(f[4]),
            )
        }.getOrDefault(DirectorState())
    }
}

/**
 * Чистая логика «кто выбирает задание» для всех пользовательских путей: смешанный Career, прямой вход в категорию и
 * этапы Arcade. Единственный алгоритм выбора — [PuzzleSelectionEngine]; здесь только состояние и закрепление результата.
 */
object PuzzleDirector {

    private fun valid(ref: PuzzleRef?, ctx: SelectionContext, allowed: Set<GameCategory>) =
        ref != null && ref.category in allowed && ref.category in ctx.available &&
            (ref.languages == null || ctx.language in ref.languages) && MechanicClassification.profile(ref.mechanic)?.ready == true

    /** «Начать игру» / «Продолжить» / следующее после решения: смешанный Career. Незавершённое задание не заменяется. */
    fun career(state: DirectorState, ctx: SelectionContext, categories: Set<GameCategory> = ctx.available): Pair<DirectorState, SelectionResult> {
        var career = state.career.copy(level = ctx.careerLevel.coerceIn(BalanceConfig.CAREER_MIN_LEVEL, BalanceConfig.CAREER_MAX_LEVEL))
        // Слот, решённый вне Career (старый путь, другая сессия), закрывается без повторной награды.
        career.slot?.takeIf { !it.repeat && it.id in ctx.solved }?.let { career = CareerPlanner.solved(career, it.id, career.level) }
        career = career.copy(history = career.history.withSolved(ctx.solved))
        val (next, result) = CareerPlanner.continueOrNext(career, categories, ctx.weights, ctx.language, ctx.available, ctx.userShift, ctx.catalog)
        return state.copy(career = next.copy(history = next.history.compact())) to result
    }

    /** Задание решено в Career (или нет): слот очищается, история запоминает решение. */
    fun solved(state: DirectorState, id: String, newLevel: Int): DirectorState {
        var c = CareerPlanner.solved(state.career, id, newLevel)
        // A direct-entry (standalone) solve must also advance the history, otherwise the seeded pick never changes and repeats.
        if (state.career.slot?.id != id) c = c.copy(history = c.history.solved(id))
        return state.copy(
            career = c.copy(history = c.history.compact()),
            standalone = state.standalone.filterValues { it != id },
        )
    }

    /**
     * Экран категории: если Career сейчас ведёт именно в неё — слот Career; иначе (прямой вход) подбор внутри одной
     * категории через тот же движок, с закреплением незавершённого задания.
     */
    fun forCategory(state: DirectorState, category: GameCategory, ctx: SelectionContext): Pair<DirectorState, SelectionResult> {
        val slot = state.career.slot
        if (slot != null && slot.category == category && (slot.repeat || slot.id !in ctx.solved)) {
            val ref = ctx.catalog.firstOrNull { it.id == slot.id }
            if (valid(ref, ctx, setOf(category))) return state to SelectionResult.Picked(ref!!, slot.difficulty, false, false, state.career.history)
        }
        state.standalone[category]?.let { id ->
            val ref = ctx.catalog.firstOrNull { it.id == id }
            if (valid(ref, ctx, setOf(category))) return state to SelectionResult.Picked(ref!!, ref!!.difficulty, false, false, state.career.history)
        }
        val h = state.career.history.withSolved(ctx.solved)
        val req = SelectionRequest(SelectionMode.ARCADE, ctx.careerLevel, setOf(category), ctx.weights, ctx.language, ctx.available, h, ctx.userShift)
        val result = PuzzleSelectionEngine.select(req, ctx.catalog, Random(ctx.careerLevel * 7919L + h.counter * 17 + h.recentIds.size))
        return if (result is SelectionResult.Picked) {
            state.copy(
                career = state.career.copy(history = result.history.compact()),
                standalone = state.standalone + (category to result.ref.id),
            ) to result
        } else state to result
    }

    /** Задание этапа Arcade: категория уже определена ротацией, сложность — независимой прогрессией Arcade. */
    fun arcade(state: DirectorState, stage: ArcadeStage, ctx: SelectionContext): Pair<DirectorState, SelectionResult> {
        state.arcadeSlots[stage.id]?.let { id ->
            val ref = ctx.catalog.firstOrNull { it.id == id }
            if (valid(ref, ctx, setOf(stage.category))) return state to SelectionResult.Picked(ref!!, stage.difficulty, false, false, state.arcadeHistory)
        }
        val base = if (stage.number == 1) SelectionHistory() else state.arcadeHistory
        val h = base.withSolved(ctx.solved)
        val req = SelectionRequest(
            SelectionMode.ARCADE, stage.level, setOf(stage.category), emptyMap(), ctx.language, ctx.available, h,
            ctx.userShift, targetOverride = stage.difficulty.takeIf { it > 0 },
        )
        val result = PuzzleSelectionEngine.select(req, ctx.catalog, Random(stage.seed))
        return if (result is SelectionResult.Picked) {
            state.copy(
                arcadeHistory = result.history.compact(),
                arcadeSlots = (state.arcadeSlots + (stage.id to result.ref.id)).entries.toList().takeLast(6).associate { it.key to it.value },
            ) to result
        } else state to result
    }

    /** Решённое в Arcade задание попадает в историю (повторы «с самого давнего»). */
    fun arcadeSolved(state: DirectorState, id: String): DirectorState =
        state.copy(arcadeHistory = state.arcadeHistory.solved(id).compact(), standalone = state.standalone.filterValues { it != id })
}
