package com.akynex.logicmix.domain.game.nummech

/** Запись каталога: стабильный id, механика, сложность 1–5 и seed детерминированного генератора. */
data class NumMechEntry(val id: String, val mechanic: NumMechanic, val difficulty: Int, val seed: Long)

object NumMechCatalog {
    /** Количество новых заданий по механикам. */
    val PLAN = linkedMapOf(
        NumMechanic.WATER_JUGS to 30, NumMechanic.BALANCE_SCALES to 30, NumMechanic.COUNTERFEIT to 25,
        NumMechanic.HOURGLASSES to 20, NumMechanic.BRIDGE_TORCH to 25, NumMechanic.HASHI to 30,
        NumMechanic.MAGIC_SQUARE to 25, NumMechanic.PYRAMID to 25, NumMechanic.KAKURO to 30,
        NumMechanic.CRYPTARITHM to 25, NumMechanic.NUMBER_MAZE to 30,
    )

    val entries: List<NumMechEntry> get() = NUM_MECH_ENTRIES
    fun byId(id: String) = entries.firstOrNull { it.id == id }

    /** Воссоздаёт задание по записи (детерминированно). */
    fun define(e: NumMechEntry): PuzzleDefinition? = generator(e.mechanic).generate(e.difficulty, e.seed)

    fun generator(m: NumMechanic): PuzzleGenerator<out PuzzleDefinition> = when (m) {
        NumMechanic.WATER_JUGS -> WaterJugsGenerator
        NumMechanic.BALANCE_SCALES -> BalanceScalesGenerator
        NumMechanic.COUNTERFEIT -> CounterfeitGenerator
        NumMechanic.HOURGLASSES -> HourglassGenerator
        NumMechanic.BRIDGE_TORCH -> BridgeGenerator
        NumMechanic.HASHI -> HashiGenerator
        NumMechanic.MAGIC_SQUARE -> MagicGenerator
        NumMechanic.PYRAMID -> PyramidGenerator
        NumMechanic.KAKURO -> KakuroGenerator
        NumMechanic.CRYPTARITHM -> CryptGenerator
        NumMechanic.NUMBER_MAZE -> MazeGenerator
    }
}
