package com.akynex.logicmix.domain.visual.odd

import com.akynex.logicmix.domain.visual.x.SearchBudget

/** The first Odd One Out catalog: 25 hand-picked specs (5 per level). Graphic kind, logical variant and look are independent columns. */
object OddCatalog {
    private fun sp(n: Int, d: Int, kind: String, v: Int, style: Int, col: Int, vary: Int, n1: Int, n2: Int, hard: Int, pos: Int) =
        OddSpec("od-%03d".format(n), d, kind, v, style, col, vary, n1, n2, hard, 2000L + n * 7919L, pos)

    private const val T = VARY_TURN
    private const val S = VARY_SIZE

    val specs: List<OddSpec> = listOf(
        sp(1, 1, "curve", 0, 0, 0, 0, 0, 0, 0, 2),
        sp(2, 1, "sides", 0, 1, 0, 0, 0, 0, 0, 0),
        sp(3, 1, "petals", 0, 3, 1, 0, 0, 0, 0, 3),
        sp(4, 1, "holes", 0, 2, 0, 0, 2, 0, 0, 1),
        sp(5, 1, "graph", 0, 0, 0, 0, 0, 0, 0, 3),

        sp(6, 2, "parallel", 0, 0, 1, 0, 0, 0, 0, 1),
        sp(7, 2, "convex", 1, 1, 0, 0, 0, 0, 0, 2),
        sp(8, 2, "congruent", 0, 2, 0, 0, 0, 0, 0, 0),
        sp(9, 2, "symmetry", 0, 3, 0, 0, 3, 4, 0, 3),
        sp(10, 2, "nest", 0, 0, 1, 0, 0, 1, 0, 2),

        sp(11, 3, "sides", 1, 0, 0, 0, 0, 0, 0, 1),
        sp(12, 3, "mirror", 0, 1, 0, 0, 0, 0, 0, 0),
        sp(13, 3, "ring_order", 0, 0, 0, 0, 5, 0, 0, 3),
        sp(14, 3, "symmetry", 1, 3, 1, 0, 0, 0, 0, 2),
        sp(15, 3, "graph", 1, 1, 0, 0, 2, 3, 0, 1),

        sp(16, 4, "holes", 0, 2, 1, T or S, 3, 4, 2, 0),
        sp(17, 4, "ring_color", 0, 0, 0, T or S, 6, 0, 0, 3),
        sp(18, 4, "petals", 1, 3, 1, T, 0, 0, 0, 1),
        sp(19, 4, "sides", 2, 1, 0, 0, 0, 0, 1, 2),
        sp(20, 4, "ring_order", 1, 0, 0, 0, 6, 0, 0, 0),

        sp(21, 5, "symmetry", 2, 2, 0, 0, 5, 0, 1, 3),
        sp(22, 5, "ring_color", 2, 0, 0, T or S, 6, 0, 0, 1),
        sp(23, 5, "graph", 2, 0, 2, T or S, 2, 3, 0, 0),
        sp(24, 5, "ring_color", 1, 3, 0, T or S, 7, 0, 0, 2),
        sp(25, 5, "graph", 3, 1, 0, T or S, 1, 2, 0, 3),
    )

    private const val CACHE = 6
    private val cache = object : LinkedHashMap<String, OddTask>(16, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, OddTask>?) = size > CACHE
    }

    fun spec(id: String): OddSpec? = specs.firstOrNull { it.id.equals(id.trim(), true) }

    /** Builds (or returns the cached) task; heavy, so call off the main thread. Null if the budget ran out. */
    fun task(spec: OddSpec, budget: SearchBudget? = null): OddTask? {
        synchronized(cache) { cache[spec.id]?.let { return it } }
        val t = (if (budget == null) OddGenerator.generate(spec) else OddGenerator.generate(spec, budget)) ?: return null
        synchronized(cache) { cache[spec.id] = t }
        return t
    }

    /** Serving order: prefer a task whose logical kind and answer position differ from the last two served; always yields something. */
    fun next(level: Int, recent: List<String>): OddSpec? {
        val pool = specs.filter { level == 0 || it.difficulty == level }
        if (pool.isEmpty()) return null
        val last = recent.takeLast(2).mapNotNull { spec(it) }
        val fresh = pool.filter { it.id !in recent }.ifEmpty { pool }
        return fresh.firstOrNull { c -> last.none { it.kind == c.kind || it.answerPos == c.answerPos } }
            ?: fresh.firstOrNull { c -> last.none { it.kind == c.kind } } ?: fresh.first()
    }
}
