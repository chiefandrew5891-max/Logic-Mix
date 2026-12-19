package com.akynex.logicmix.domain.mechanical.gear

/** Verified seed tasks for Test Mode (five per level) plus the safe local fallback. Seeds are frozen with generatorVersion 2; D3-D5 include very wide size spreads. */
object GearCatalog {
    val seeds: Map<Int, List<Long>> = mapOf(
        1 to listOf(1L, 2L, 3L, 4L, 5L),
        2 to listOf(1L, 2L, 3L, 4L, 5L),
        3 to listOf(4L, 54L, 1L, 2L, 3L),
        4 to listOf(198L, 107L, 2L, 1L, 3L),
        5 to listOf(255L, 373L, 1L, 2L, 3L),
    )

    fun task(difficulty: Int, index: Int): GearTask =
        GearGenerator.build(difficulty, seeds.getValue(difficulty)[index])
            ?: error("curated gear task D$difficulty/$index failed; generatorVersion changed?")

    fun all(): List<GearTask> = (1..5).flatMap { d -> (0 until 5).map { task(d, it) } }

    fun fallback(difficulty: Int, seed: Long): GearTask = task(difficulty, Math.floorMod(seed, 5L).toInt())
}
