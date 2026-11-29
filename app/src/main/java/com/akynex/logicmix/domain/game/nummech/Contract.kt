package com.akynex.logicmix.domain.game.nummech

/** Number Logic expansion: механики 01, 05, 06, 28 и др. Чистый Kotlin, без Android. */
enum class NumMechanic(val code: String) {
    WATER_JUGS("wj"), BALANCE_SCALES("bs"), COUNTERFEIT("cc"), HOURGLASSES("hg"),
    BRIDGE_TORCH("bt"), HASHI("hw"), MAGIC_SQUARE("ms"), PYRAMID("py"),
    KAKURO("kk"), CRYPTARITHM("ca"), NUMBER_MAZE("mz")
}

const val NUM_MECH_FORMAT_VERSION = 1

interface PuzzleDefinition {
    val mechanic: NumMechanic
    val difficulty: Int
    val seed: Long
    val formatVersion: Int get() = NUM_MECH_FORMAT_VERSION
    /** Ключ для отсева дубликатов каталога (по умолчанию — всё, кроме seed). */
    val dedupKey: String get() = toString().replace(Regex("seed=-?\\d+"), "")
}

/** Общий контракт игровой сессии: неизменяемое состояние + действие -> новое состояние. */
interface PuzzleGame<A, G : PuzzleGame<A, G>> {
    val solved: Boolean
    val moves: Int
    fun apply(action: A): G?
    fun undo(): G
    fun reset(): G
    fun hint(): A?
    fun encode(): String
}

/** Детерминированный генератор: один seed -> один и тот же уровень. */
fun interface PuzzleGenerator<D : PuzzleDefinition> { fun generate(difficulty: Int, seed: Long): D? }

/** Лимит ресурсов тяжёлых решателей. */
class SearchBudget(val maxStates: Int = 200_000, val deadlineMs: Long = 2_000) {
    private val start = System.nanoTime()
    var visited = 0; private set
    fun tick(): Boolean {
        visited++
        return visited <= maxStates && (System.nanoTime() - start) / 1_000_000 <= deadlineMs
    }
}
