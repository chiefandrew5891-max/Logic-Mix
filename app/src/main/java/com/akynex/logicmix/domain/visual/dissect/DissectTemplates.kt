package com.akynex.logicmix.domain.visual.dissect

/** A convex sheet the generator may cut. */
class TSource(val family: String, val pts: IntArray, val divs: Int, val minLevel: Int)

object DissectTemplates {
    val sources = listOf(
        TSource("house", intArrayOf(0, 0, 4, 0, 4, 2, 2, 4, 0, 2), 4, 3),
        TSource("pentagon", intArrayOf(0, 0, 6, 0, 8, 3, 3, 6, -1, 3), 3, 4),
        TSource("hexagon", intArrayOf(2, 0, 6, 0, 8, 3, 6, 6, 2, 6, 0, 3), 4, 4),
        TSource("kite", intArrayOf(0, 0, 4, -2, 8, 0, 4, 6), 4, 4),
        TSource("trapezoid", intArrayOf(0, 0, 8, 0, 6, 4, 2, 4), 4, 3),
    )
}

/**
 * First test catalog: 15 recipes, three per difficulty. Debug-only until the owner approves the mechanic.
 * D1-D3 are classic hand-made dissections (verified by the exact solver); D4-D5 are generated from fixed seeds (solvable by construction).
 */
object DissectCatalog {
    private fun c(vararg v: Int) = v

    val specs: List<DissectSpec> = listOf(
        DissectSpec("vd-001", 1, "parallelogram-square", c(0, 0, 3, 0, 4, 3, 1, 3), 1, listOf(0), listOf(c(1, 0, 1, 3)), listOf(c(1, 0, 4, 0, 4, 3, 1, 3))),
        DissectSpec("vd-002", 1, "rectangle-L", c(0, 0, 6, 0, 6, 2, 0, 2), 1, listOf(0), listOf(c(4, 0, 4, 2)), listOf(c(0, 0, 2, 0, 2, 2, 0, 2), c(0, 2, 4, 2, 4, 4, 0, 4))),
        DissectSpec("vd-003", 1, "rectangle-parallelogram", c(0, 0, 4, 0, 4, 3, 0, 3), 1, listOf(0), listOf(c(4, 0, 0, 3)), listOf(c(0, 0, 4, 0, 0, 3), c(-4, 3, 0, 3, 0, 0))),
        DissectSpec("vd-004", 2, "trapezoid-parallelogram", c(0, 0, 6, 0, 4, 2, 2, 2), 1, listOf(0, 4), listOf(c(1, 1, 5, 1)), listOf(c(0, 0, 8, 0, 9, 1, 1, 1))),
        DissectSpec("vd-005", 2, "triangle-rectangle", c(0, 0, 8, 0, 0, 6), 1, listOf(0, 4), listOf(c(0, 3, 4, 3)), listOf(c(0, 0, 8, 0, 8, 3, 0, 3))),
        DissectSpec("vd-006", 2, "triangle-parallelogram", c(0, 0, 4, 0, 2, 4), 1, listOf(0, 4), listOf(c(1, 2, 3, 2)), listOf(c(0, 0, 4, 0, 5, 2, 1, 2))),
        DissectSpec("vd-007", 3, "rectangle-triangle", c(0, 0, 4, 0, 4, 2, 0, 2), 1, listOf(0, 2, 4, 6), listOf(c(0, 0, 1, 2), c(4, 0, 3, 2)), listOf(c(0, 0, 4, 0, 2, 4))),
        DissectSpec("vd-008", 3, "trapezoid-rectangle", c(0, 0, 6, 0, 4, 4, 2, 4), 1, listOf(0, 2, 4, 6), listOf(c(1, 2, 5, 2), c(1, 0, 1, 2)), listOf(c(0, 0, 8, 0, 8, 2, 0, 2))),
        DissectSpec("vd-009", 3, "house-rectangle", c(0, 0, 4, 0, 4, 2, 2, 4, 0, 2), 1, listOf(0, 2, 4, 6), listOf(c(0, 2, 4, 2), c(2, 2, 2, 4)), listOf(c(0, 0, 6, 0, 6, 2, 0, 2))),
        DissectSpec("vd-010", 4, "pentagon-composite", c(0, 0, 6, 0, 8, 3, 3, 6, -1, 3), 1, listOf(0, 2, 4, 6), seed = 401, cutCount = 2),
        DissectSpec("vd-011", 4, "hexagon-composite", c(2, 0, 6, 0, 8, 3, 6, 6, 2, 6, 0, 3), 1, listOf(0, 2, 4, 6), seed = 402, cutCount = 2),
        DissectSpec("vd-012", 4, "kite-composite", c(0, 0, 4, -2, 8, 0, 4, 6), 2, listOf(0, 2, 4, 6), seed = 403, cutCount = 3),
        DissectSpec("vd-013", 5, "pentagon-composite", c(0, 0, 6, 0, 8, 3, 3, 6, -1, 3), 2, listOf(0, 2, 4, 6), seed = 501, cutCount = 3),
        DissectSpec("vd-014", 5, "hexagon-composite", c(2, 0, 6, 0, 8, 3, 6, 6, 2, 6, 0, 3), 2, listOf(0, 2, 4, 6), seed = 502, cutCount = 3),
        DissectSpec("vd-015", 5, "kite-composite", c(0, 0, 4, -2, 8, 0, 4, 6), 2, listOf(0, 2, 4, 6), seed = 503, cutCount = 4),
    )

    private val cache = object : LinkedHashMap<String, DissectPuzzle>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DissectPuzzle>) = size > 4
    }

    /** Builds (or returns the cached) puzzle; the cache is bounded to a few entries. Call off the main thread. */
    @Synchronized
    fun puzzle(index: Int): DissectPuzzle? {
        val spec = specs.getOrNull(index) ?: return null
        cache[spec.id]?.let { return it }
        return DissectGen.build(spec)?.also { cache[spec.id] = it }
    }
}
