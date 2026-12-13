package com.akynex.logicmix.domain.visual.comp

import com.akynex.logicmix.domain.visual.x.SearchBudget

/**
 * The first Composition catalog: 20 specs, 4 per level. A spec names the expression template and the shape pool; the generator places the
 * operands deterministically and every answer is computed by the geometry engine, never hand-drawn. Template syntax: see [CompExpr.parse].
 */
object CompCatalog {
    private fun sp(n: Int, d: Int, template: String, pool: String) = CompSpec("cp-%03d".format(n), d, template, pool.split(','), 3000L + n * 7919L)

    val specs: List<CompSpec> = listOf(
        sp(1, 1, "A|B", "circle,square"),
        sp(2, 1, "A\\B", "rhombus,circle"),
        sp(3, 1, "A&B", "hexagon,rect"),
        sp(4, 1, "A^B", "triangle,ellipse"),

        sp(5, 2, "A|B", "leaf,drop"),
        sp(6, 2, "A\\B", "crescent,blob"),
        sp(7, 2, "A&B", "flower5,heart"),
        sp(8, 2, "A^B", "star5,leaf"),

        sp(9, 3, "(A|B)&C", "ring,circle,star6"),
        sp(10, 3, "(A\\B)^C", "frame,star5,ellipse"),
        sp(11, 3, "(A&B)|C", "target,heart,rhombus"),
        sp(12, 3, "(A^B)&C", "ring,hexagon,blob"),

        sp(13, 4, "(A|Bm)&Cr", "leaf,arrow,drop"),
        sp(14, 4, "(A\\Br)\\C", "ell,leaf,crescent"),
        sp(15, 4, "((A&B)^Cl)|D", "arrow,blob,bolt,ell"),
        sp(16, 4, "(Am^B)|Cr", "crescent,bolt,moon2"),

        sp(17, 5, "(Ar|B)^(C&Dm)", "star5,leaf,circle,moon2"),
        sp(18, 5, "(A\\Bm)\\(C^D)", "ring,arrow,drop,hexagon"),
        sp(19, 5, "(A&Br)|(C^Dl)", "flower5,ell,crescent,circle"),
        sp(20, 5, "(Am^B)|(C&Dr)", "target,bolt,leaf,heart"),
    )

    private const val CACHE = 6
    private val cache = object : LinkedHashMap<String, CompTask>(16, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, CompTask>?) = size > CACHE
    }

    fun spec(id: String): CompSpec? = specs.firstOrNull { it.id.equals(id.trim(), true) }

    /** Builds (or returns the cached) task; heavy, so call off the main thread. Null if the budget ran out. */
    fun task(spec: CompSpec, budget: SearchBudget? = null): CompTask? {
        synchronized(cache) { cache[spec.id]?.let { return it } }
        val t = (if (budget == null) CompGenerator.generate(spec) else CompGenerator.generate(spec, budget)) ?: return null
        synchronized(cache) { cache[spec.id] = t }
        return t
    }
}
