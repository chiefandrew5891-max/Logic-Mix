package com.akynex.logicmix.domain.visual.seq

import com.akynex.logicmix.domain.visual.x.SearchBudget

/**
 * The Sequence test catalog: 25 recipes, five per difficulty. Specs hold no pictures; a task is built (deterministically) only when it is opened
 * and kept in a small bounded cache. New compositions and rules are added here as data, without touching the core.
 */
object SeqCatalog {
    private fun s(k: SK, l: Int, w: Wrap = Wrap.NONE, arg: Int = 0, other: Int = -1) = Slot(k, l, w, arg, other)
    private fun sp(n: Int, d: Int, tpl: String, fam: String, pos: Int, vararg slots: Slot) =
        SeqSpec("sq-%03d".format(n), d, tpl, 1000L + n * 7919L, slots.toList(), pos, fam)

    val specs: List<SeqSpec> = listOf(
        sp(1, 1, "bloom", "spin", 2, s(SK.ROT, 0)),
        sp(2, 1, "orbit", "color", 0, s(SK.CSHIFT, 0)),
        sp(3, 1, "solo", "spin", 3, s(SK.ROT, 0)),
        sp(4, 1, "sectors", "color", 1, s(SK.CCYCLE, 0)),
        sp(5, 1, "wreath", "presence", 0, s(SK.GROW, 0)),

        sp(6, 2, "prism", "spin+color", 3, s(SK.ROT, 0), s(SK.CCYCLE, 2)),
        sp(7, 2, "pinwheel", "mirror+color", 1, s(SK.MIRROR, 0), s(SK.CSHIFT, 1)),
        sp(8, 2, "bloom", "spin+fill", 2, s(SK.ROT, 1), s(SK.INVERT, 2)),
        sp(9, 2, "orbit", "presence+shape", 0, s(SK.MSHIFT, 0), s(SK.MORPH, 2)),
        sp(10, 2, "starburst", "size+spin", 3, s(SK.SCALE, 0), s(SK.SPIN, 1)),

        sp(11, 3, "bloom", "counter-rotation+color", 1, s(SK.ROT, 0), s(SK.ROT, 1), s(SK.CCYCLE, 2)),
        sp(12, 3, "sectors", "color+spin+size", 2, s(SK.CSHIFT, 0), s(SK.ROT, 0), s(SK.SCALE, 1)),
        sp(13, 3, "gear", "alt-angle+shape", 0, s(SK.ALTROT, 0), s(SK.MORPH, 1)),
        sp(14, 3, "garden", "progressive+swap", 3, s(SK.PROG, 0), s(SK.CSWAP, 1)),
        sp(15, 3, "prism", "periodic-mirror+spin", 1, s(SK.MIRROR, 0, Wrap.EVERY2), s(SK.SPIN, 1)),

        sp(16, 4, "bloom", "spin+local-spin+periodic-fill", 2, s(SK.ROT, 0), s(SK.SPIN, 1), s(SK.INVERT, 2, Wrap.EVERY2)),
        sp(17, 4, "orbit", "conditional", 0, s(SK.INVERT, 2), s(SK.ROT, 1, Wrap.COND, 2), s(SK.CSHIFT, 0)),
        sp(18, 4, "wreath", "mask-logic", 3, s(SK.MSHIFT, 1), s(SK.XOR, 0, other = 1), s(SK.ROT, 0)),
        sp(19, 4, "starburst", "progressive+mirror+color", 1, s(SK.PROG, 0), s(SK.MIRROR, 1), s(SK.CCYCLE, 2)),
        sp(20, 4, "gear", "alternating-rules", 2, s(SK.ROT, 0, Wrap.ALT), s(SK.CSHIFT, 0), s(SK.ROT, 1), s(SK.SCALE, 2)),

        sp(21, 5, "bloom", "interlocked", 3, s(SK.ROT, 0), s(SK.ROT, 1), s(SK.CCYCLE, 2, Wrap.COND, 0), s(SK.INVERT, 1, Wrap.EVERY2)),
        sp(22, 5, "orbit", "independent-cycles", 1, s(SK.ROT, 1), s(SK.CSHIFT, 0), s(SK.MORPH, 1, Wrap.EVERY2), s(SK.SCALE, 2)),
        sp(23, 5, "sectors", "mask-logic+rotation", 0, s(SK.ROT, 0), s(SK.MSHIFT, 1), s(SK.XOR, 1, other = 0), s(SK.CCYCLE, 2)),
        sp(24, 5, "garden", "alternating+swap", 2, s(SK.ROT, 0, Wrap.ALT), s(SK.MIRROR, 0), s(SK.PROG, 1), s(SK.CSWAP, 2, Wrap.EVERY2), s(SK.MORPH, 2)),
        sp(25, 5, "wreath", "dependent-rotation", 0, s(SK.SHRINK, 0), s(SK.ROT, 1), s(SK.SPIN, 1, Wrap.COND, 0), s(SK.CCYCLE, 2, Wrap.EVERY2)),
    )

    private const val CACHE = 6
    private val cache = object : LinkedHashMap<String, SeqTask>(16, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, SeqTask>?) = size > CACHE
    }

    fun spec(id: String): SeqSpec? = specs.firstOrNull { it.id.equals(id.trim(), true) }

    /** Builds (or returns the cached) task; heavy, so call off the main thread. Null if the budget ran out. */
    fun task(spec: SeqSpec, budget: SearchBudget? = null): SeqTask? {
        synchronized(cache) { cache[spec.id]?.let { return it } }
        val t = SeqGenerator.generate(spec, budget) ?: return null
        synchronized(cache) { cache[spec.id] = t }
        return t
    }

    /**
     * Variety control for serving tasks: from the specs of [level] not yet in [recent] prefer one whose composition AND rule family differ from the
     * most recent ones; falls back gracefully so a pick always exists.
     */
    fun next(level: Int, recent: List<String>): SeqSpec? {
        val pool = specs.filter { level == 0 || it.difficulty == level }
        if (pool.isEmpty()) return null
        val last = recent.takeLast(2).mapNotNull { spec(it) }
        val fresh = pool.filter { it.id !in recent }.ifEmpty { pool }
        return fresh.firstOrNull { c -> last.none { it.template == c.template || it.family == c.family } }
            ?: fresh.firstOrNull { c -> last.none { it.template == c.template } } ?: fresh.first()
    }
}
