package com.akynex.logicmix.domain.balance

import com.akynex.logicmix.domain.content.GameCategory
import kotlin.random.Random

/**
 * Запись единого индекса заданий. [difficulty] — уже единая шкала D1..D5; [languages] null означает универсальное
 * (языконезависимое) задание. Идентификатор — стабильный id задания категории; сама сложность в нём не закодирована.
 */
data class PuzzleRef(
    val id: String,
    val category: GameCategory,
    val mechanic: String,
    val difficulty: Int,
    val languages: Set<String>? = null,
    /** Прежняя (нативная) сложность категории — только для аудита; в подборе не используется. */
    val native: Int = 0,
)

/** История подбора: хранится вместе с прогрессом, содержит только стабильные id и имена. */
data class SelectionHistory(
    val recentIds: List<String> = emptyList(),
    val recentCategories: List<GameCategory> = emptyList(),
    val recentMechanics: List<String> = emptyList(),
    /** id → порядковый номер последнего решения (для повторов «с самого давнего»). */
    val solvedOrder: Map<String, Long> = emptyMap(),
    val seenMechanics: Set<String> = emptySet(),
    val categoryMisses: Map<GameCategory, Int> = emptyMap(),
    val counter: Long = 0,
    /** Сложность последнего выданного задания (0 — нет): ограничивает скачок вверх. */
    val lastDifficulty: Int = 0,
) {
    val solvedIds: Set<String> get() = solvedOrder.keys

    /** Задание выдано игроку. */
    fun served(ref: PuzzleRef, selectable: Set<GameCategory>): SelectionHistory = copy(
        recentIds = (recentIds + ref.id).takeLast(BalanceConfig.RECENT_ID_WINDOW),
        recentCategories = (recentCategories + ref.category).takeLast(BalanceConfig.RECENT_CATEGORY_WINDOW),
        recentMechanics = (recentMechanics + ref.mechanic).takeLast(4),
        seenMechanics = seenMechanics + ref.mechanic,
        categoryMisses = selectable.associateWith { if (it == ref.category) 0 else (categoryMisses[it] ?: 0) + 1 },
        lastDifficulty = ref.difficulty,
    )

    /** Задание решено (награда за него выдаётся один раз по id — это решает общий реестр XP, не история). */
    fun solved(id: String): SelectionHistory = copy(solvedOrder = solvedOrder + (id to counter + 1), counter = counter + 1)

    /** Укорачивает историю перед записью: решённые «из реестра» (порядок 0) восстанавливаются из ProgressRepository. */
    fun compact(): SelectionHistory = copy(
        solvedOrder = solvedOrder.entries.filter { it.value > 0 }.sortedByDescending { it.value }
            .take(BalanceConfig.HISTORY_SOLVED_KEEP).associate { it.key to it.value },
    )

    /** Добавляет решённые ранее id (старые сохранения, другие режимы) как «давно решённые». */
    fun withSolved(ids: Set<String>): SelectionHistory =
        copy(solvedOrder = ids.associateWith { 0L } + solvedOrder)

    fun encode(): String = listOf(
        "h2", recentIds.joinToString(","), recentCategories.joinToString(",") { it.name }, recentMechanics.joinToString(","),
        solvedOrder.entries.joinToString(",") { "${it.key}:${it.value}" }, seenMechanics.joinToString(","),
        categoryMisses.entries.joinToString(",") { "${it.key.name}:${it.value}" }, counter, lastDifficulty,
    ).joinToString("|")

    companion object {
        fun decode(text: String?): SelectionHistory = runCatching {
            val f = text!!.split("|")
            require((f.size == 8 && f[0] == "h1") || (f.size == 9 && f[0] == "h2"))
            fun list(s: String) = s.split(",").filter { it.isNotEmpty() }
            fun cat(n: String) = GameCategory.entries.first { it.name == n }
            SelectionHistory(
                list(f[1]), list(f[2]).map(::cat), list(f[3]),
                list(f[4]).associate { p -> p.substringBeforeLast(':') to p.substringAfterLast(':').toLong() },
                list(f[5]).toSet(),
                list(f[6]).associate { p -> cat(p.substringBefore(':')) to p.substringAfter(':').toInt() },
                f[7].toLong(), f.getOrNull(8)?.toInt() ?: 0,
            )
        }.getOrDefault(SelectionHistory())
    }
}

data class SelectionRequest(
    val mode: SelectionMode,
    /** Уровень Career или уровень прогрессии Arcade. */
    val level: Int,
    val categories: Set<GameCategory>,
    val weights: Map<GameCategory, Int> = emptyMap(),
    /** Тег языка контента (en, uk, ru, it, es, de, fr, zh-CN). */
    val language: String,
    /** Категории, доступные в текущем языке (CategoryAvailability.arcadeAvailable / available). */
    val available: Set<GameCategory>,
    val history: SelectionHistory = SelectionHistory(),
    /** Пользовательский сдвиг сложности −1..+1; ниже [BalanceConfig.USER_SHIFT_MIN_LEVEL] игнорируется. */
    val userShift: Int = 0,
    /** Готовая цель сложности (этап Arcade уже знает свою); null — цель определяется по уровню. */
    val targetOverride: Int? = null,
)

sealed interface SelectionResult {
    data class Picked(
        val ref: PuzzleRef,
        val target: Int,
        val firstEncounter: Boolean,
        val repeat: Boolean,
        val history: SelectionHistory,
    ) : SelectionResult

    /** Нет выбранных и доступных категорий — пустую сессию не запускаем, нужно локализованное сообщение. */
    data object NoCategories : SelectionResult

    /** Категории есть, но в допустимом диапазоне сложности нет ни одного задания. */
    data object NoContent : SelectionResult
}

/**
 * Единый подбор для Career и Arcade. Сначала формируется допустимый пул, затем взвешенный случайный выбор.
 * Не зависит от Android; с одним seed даёт одинаковые результаты. Будущие категории подключаются данными:
 * достаточно добавить [PuzzleRef] и [MechanicProfile], код подбора не меняется.
 */
object PuzzleSelectionEngine {

    fun targetDifficulty(req: SelectionRequest, rnd: Random): Int = targetDifficulty(req.level, req.userShift, rnd)

    /** Целевая сложность по уровню прогрессии (Career или Arcade) без пула заданий. */
    fun targetDifficulty(level: Int, userShift: Int, rnd: Random): Int {
        val dist = BalanceConfig.careerDistribution(level)
        var roll = rnd.nextDouble()
        var d = 5
        for (i in 0 until 5) {
            roll -= dist[i]
            if (roll < 0) { d = i + 1; break }
        }
        val top = (0 until 5).last { dist[it] > 0 } + 1
        if (userShift != 0 && level >= BalanceConfig.USER_SHIFT_MIN_LEVEL) {
            d = (d + userShift.coerceIn(-1, 1)).coerceIn(1, minOf(5, top + 1))
        }
        if (level >= BalanceConfig.RELIEF_FROM_LEVEL && rnd.nextDouble() < BalanceConfig.RELIEF_CHANCE) {
            d = (d - 1 - rnd.nextInt(2)).coerceAtLeast(1)
        }
        return d.coerceIn(1, 5)
    }

    fun select(req: SelectionRequest, catalog: List<PuzzleRef>, rnd: Random): SelectionResult {
        val cats = req.categories.intersect(req.available).filter { it.isPlayable }.toSet()
        if (cats.isEmpty()) return SelectionResult.NoCategories

        val langOk = catalog.filter { r ->
            r.category in cats && (r.languages == null || req.language in r.languages) &&
                MechanicClassification.profile(r.mechanic)?.ready == true
        }
        val dist = BalanceConfig.careerDistribution(req.level)
        val top = (0 until 5).last { dist[it] > 0 } + 1
        val normal = langOk.filter { r -> MechanicClassification.profile(r.mechanic)!!.minLevel <= req.level }
        // Осознанный выбор категории в Arcade: если на этом уровне у неё нет подходящих заданий (нет D1 или рано по
        // порогу освоения), она начинается с самых простых своих заданий вместо пустого результата. Career не затрагивается.
        val entry = if (req.mode != SelectionMode.ARCADE) emptyList() else cats.flatMap { c ->
            val own = langOk.filter { it.category == c }
            if (own.isEmpty() || normal.any { it.category == c && it.difficulty <= top }) emptyList()
            else own.minOf { it.difficulty }.let { d -> own.filter { it.difficulty == d } }
        }
        val originals = (normal + entry).associateBy { it.id }
        // Вступительные задания в подборе считаются лёгкими (не выше текущего потолка), сам PuzzleRef не меняется.
        val eligible = normal + entry.filter { it !in normal }.map { it.copy(difficulty = minOf(it.difficulty, top)) }
        if (eligible.isEmpty()) return SelectionResult.NoContent

        // Первое знакомство: у ещё не виденной механики доступны только самые простые её задания.
        val easiest = eligible.groupBy { it.mechanic }.mapValues { e -> e.value.minOf { it.difficulty } }
        val seen = req.history.seenMechanics
        val pool = eligible.filter { it.mechanic in seen || it.difficulty == easiest.getValue(it.mechanic) }

        var target = req.targetOverride?.coerceIn(1, 5) ?: targetDifficulty(req, rnd)
        val last = req.history.lastDifficulty
        if (last > 0) target = minOf(target, last + BalanceConfig.MAX_STEP_UP)
        val recent = req.history.recentIds.toSet()
        val solved = req.history.solvedIds
        // Сначала цель и более лёгкие, затем более сложные, но только внутри допустимого диапазона уровня.
        val order = (target downTo 1) + ((target + 1)..top)
        val starved = req.history.categoryMisses.filterValues { it >= BalanceConfig.STARVATION_REPEAT_MISSES }.keys

        for (d in order) {
            val fresh = pool.filter { it.difficulty == d && it.id !in solved && it.id !in recent }
            val starvedAgain = pool.filter { it.difficulty == d && it.category in starved && it.id in solved && it.id !in recent }
            val c = fresh + starvedAgain
            if (c.isNotEmpty()) return pick(c, req, cats, target, rnd).original(originals)
        }
        for (d in order) {
            val again = pool.filter { it.difficulty == d && (it.id in solved || it.id in recent) }
            if (again.isNotEmpty()) return pick(again, req, cats, target, rnd).original(originals)
        }
        return SelectionResult.NoContent
    }

    private fun SelectionResult.original(originals: Map<String, PuzzleRef>): SelectionResult =
        if (this is SelectionResult.Picked) copy(ref = originals[ref.id] ?: ref) else this

    private fun pick(
        candidates: List<PuzzleRef>, req: SelectionRequest, cats: Set<GameCategory>, target: Int, rnd: Random,
    ): SelectionResult {
        val h = req.history
        val forced = candidates.map { it.category }.distinct().filter { (h.categoryMisses[it] ?: 0) >= BalanceConfig.STARVATION_FORCE_MISSES }
        val byCategory = candidates.filter { forced.isEmpty() || it.category in forced }.groupBy { it.category }
        val last = h.recentCategories.lastOrNull()
        val weights = byCategory.keys.map { c ->
            val base = (req.weights[c] ?: BalanceConfig.DEFAULT_WEIGHT).coerceIn(BalanceConfig.MIN_WEIGHT, BalanceConfig.MAX_WEIGHT).toDouble()
            val boost = (1.0 + (h.categoryMisses[c] ?: 0) * BalanceConfig.STARVATION_BOOST_PER_MISS).coerceAtMost(BalanceConfig.STARVATION_BOOST_CAP)
            val repeatPenalty = when {
                byCategory.size == 1 -> 1.0
                c == last -> BalanceConfig.SAME_CATEGORY_PENALTY
                c in h.recentCategories -> BalanceConfig.RECENT_CATEGORY_PENALTY
                else -> 1.0
            }
            base * boost * repeatPenalty
        }
        val category = byCategory.keys.toList()[weighted(weights, rnd)]
        val inCategory = byCategory.getValue(category)

        val mechanics = inCategory.map { it.mechanic }.distinct()
        val mech = mechanics[weighted(mechanics.map { if (it in h.recentMechanics) BalanceConfig.RECENT_MECHANIC_PENALTY else 1.0 }, rnd)]
        val ofMechanic = inCategory.filter { it.mechanic == mech }

        val unsolved = ofMechanic.filter { it.id !in h.solvedIds && it.id !in h.recentIds }
        val ref = if (unsolved.isNotEmpty()) unsolved[rnd.nextInt(unsolved.size)]
        else ofMechanic.minWith(compareBy({ h.solvedOrder[it.id] ?: -1L }, { it.id }))
        val repeat = unsolved.isEmpty()
        val first = ref.mechanic !in h.seenMechanics
        return SelectionResult.Picked(ref, target, first, repeat, h.served(ref, cats))
    }

    private fun weighted(w: List<Double>, rnd: Random): Int {
        var roll = rnd.nextDouble() * w.sum()
        for (i in w.indices) {
            roll -= w[i]
            if (roll < 0) return i
        }
        return w.lastIndex
    }
}
