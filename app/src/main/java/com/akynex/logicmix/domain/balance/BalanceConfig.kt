package com.akynex.logicmix.domain.balance

/** Единая шкала сложности для всех категорий (с точки зрения обычного неподготовленного игрока). */
enum class Difficulty(val level: Int) {
    D1(1), D2(2), D3(3), D4(4), D5(5);

    companion object {
        fun of(level: Int): Difficulty = entries[(level.coerceIn(1, 5)) - 1]
    }
}

/** Режим подбора. */
enum class SelectionMode { CAREER, ARCADE }

/**
 * Все коэффициенты балансировки в одном месте. Игровая логика читает только этот объект, поэтому
 * сложность настраивается без переписывания алгоритмов.
 */
object BalanceConfig {
    const val CAREER_MIN_LEVEL = 1
    const val CAREER_MAX_LEVEL = 99

    /** Первые уровни Career, где разрешена только лёгкая часть шкалы (защита новичков). */
    const val BEGINNER_LEVELS = 20
    const val D1_ONLY_LEVELS = 10

    /** Пользовательская настройка сложности блокируется с этого уровня (существующее правило, не меняется). */
    const val USER_DIFFICULTY_LOCK_LEVEL = 10

    /** Распределение D1..D5 в процентах. Строки: центры десятков уровней, 25, 35, … 95. */
    private val blocks: List<Pair<Int, IntArray>> = listOf(
        5 to intArrayOf(100, 0, 0, 0, 0),
        15 to intArrayOf(80, 20, 0, 0, 0),
        25 to intArrayOf(50, 45, 5, 0, 0),
        35 to intArrayOf(25, 55, 20, 0, 0),
        45 to intArrayOf(15, 35, 45, 5, 0),
        55 to intArrayOf(10, 25, 45, 20, 0),
        65 to intArrayOf(5, 15, 40, 35, 5),
        75 to intArrayOf(5, 10, 30, 40, 15),
        85 to intArrayOf(0, 10, 25, 40, 25),
        95 to intArrayOf(0, 5, 15, 40, 40),
    )

    /**
     * Вероятности D1..D5 (сумма 1.0) для уровня Career. Уровни 1–20 берутся строго из таблицы,
     * дальше идёт линейная интерполяция между центрами десятков, начиная с последнего уровня «защищённой» зоны.
     * Для уровней выше 95 используется последняя строка.
     */
    fun careerDistribution(level: Int): DoubleArray {
        val l = level.coerceAtLeast(1)
        if (l <= D1_ONLY_LEVELS) return norm(blocks[0].second)
        if (l <= BEGINNER_LEVELS) return norm(blocks[1].second)
        val start = BEGINNER_LEVELS to blocks[1].second
        val points = listOf(start) + blocks.drop(2)
        if (l >= points.last().first) return norm(points.last().second)
        val i = points.indexOfLast { it.first <= l }
        val (x0, a) = points[i]
        val (x1, b) = points[i + 1]
        val t = (l - x0).toDouble() / (x1 - x0)
        return norm(DoubleArray(5) { k -> a[k] + (b[k] - a[k]) * t })
    }

    private fun norm(v: IntArray) = norm(DoubleArray(5) { v[it].toDouble() })
    private fun norm(v: DoubleArray): DoubleArray {
        val s = v.sum()
        return DoubleArray(5) { v[it] / s }
    }

    /** Доля «облегчённых» заданий для снижения утомляемости: цель опускается на 1–2 уровня сложности. */
    const val RELIEF_FROM_LEVEL = 41
    const val RELIEF_CHANCE = 0.12

    /** Не-Career: Arcade. Каждые [ARCADE_SOLVES_PER_LEVEL] решённых заданий прогрессия Arcade растёт на 1. */
    const val ARCADE_SOLVES_PER_LEVEL = 4

    /** Стартовый уровень прогрессии Arcade по пользовательской настройке: -1 лёгкая, 0 стандартная, +1 сложная. */
    fun arcadeStartLevel(userShift: Int): Int = when {
        userShift < 0 -> 1
        userShift == 0 -> 1
        else -> 11
    }

    fun arcadeLevel(solved: Int, startLevel: Int = 1): Int = startLevel + solved / ARCADE_SOLVES_PER_LEVEL

    /** Пользовательский сдвиг сложности (−1..+1) применяется только выше защищённой зоны. */
    const val USER_SHIFT_MIN_LEVEL = 21

    // Подбор
    const val RECENT_ID_WINDOW = 40
    const val RECENT_CATEGORY_WINDOW = 3
    const val SAME_CATEGORY_PENALTY = 0.30
    const val RECENT_CATEGORY_PENALTY = 0.60
    const val RECENT_MECHANIC_PENALTY = 0.35
    const val STARVATION_BOOST_PER_MISS = 0.35
    const val STARVATION_BOOST_CAP = 4.0
    /** Максимальный рост сложности между двумя подряд выданными заданиями. */
    const val MAX_STEP_UP = 2
    /** Категория без свежих заданий получает повторы, если её не выбирали столько подборов. */
    const val STARVATION_REPEAT_MISSES = 15
    /** Категория, которую не выбирали столько подборов, выбирается принудительно. */
    const val STARVATION_FORCE_MISSES = 60
    const val MIN_WEIGHT = 1
    const val DEFAULT_WEIGHT = 10
    const val MAX_WEIGHT = 100
    /** Вес категории, которую игрок отметил как предпочитаемую (других настроек весов в приложении нет). */
    const val PREFERRED_WEIGHT = 25
    /** Сколько последних решений с порядковым номером хранится в истории (остальные решённые учитываются из реестра XP). */
    const val HISTORY_SOLVED_KEEP = 300
}
