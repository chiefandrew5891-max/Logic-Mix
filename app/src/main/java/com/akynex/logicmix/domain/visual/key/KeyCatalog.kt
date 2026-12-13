package com.akynex.logicmix.domain.visual.key

import com.akynex.logicmix.domain.visual.x.SearchBudget

/**
 * The first Keyhole V2 catalog: 30 specs, six per level, each on its own base profile. The level fixes how the key picture relates to the lock:
 * D1 same view, no turn; D2 turned by 90/180/270; D3 seen from the handle (mirrored), no turn; D4 mirrored and turned by multiples of 45;
 * D5 mirrored or not, turned by arbitrary angles. The key may always be turned freely; it is never flipped over except by the view.
 */
object KeyCatalog {
    private val plan: List<Pair<KeyView, Double>> = listOf(
        KeyView.FRONT to 0.0, KeyView.FRONT to 0.0, KeyView.FRONT to 0.0, KeyView.FRONT to 0.0, KeyView.FRONT to 0.0, KeyView.FRONT to 0.0,
        KeyView.FRONT to 90.0, KeyView.FRONT to 180.0, KeyView.FRONT to 270.0, KeyView.FRONT to 90.0, KeyView.FRONT to 270.0, KeyView.FRONT to 180.0,
        KeyView.BACK to 0.0, KeyView.BACK to 0.0, KeyView.BACK to 0.0, KeyView.BACK to 0.0, KeyView.BACK to 0.0, KeyView.BACK to 0.0,
        KeyView.BACK to 90.0, KeyView.BACK to 180.0, KeyView.BACK to 270.0, KeyView.BACK to 45.0, KeyView.BACK to 225.0, KeyView.BACK to 315.0,
        KeyView.BACK to 37.0, KeyView.FRONT to 118.0, KeyView.BACK to 205.0, KeyView.BACK to 301.0, KeyView.FRONT to 64.0, KeyView.BACK to 152.0,
    )

    val specs: List<KeySpec> = plan.mapIndexed { i, (v, a) -> KeySpec("ky-%03d".format(i + 1), KeyProfiles.levelOf(i), i, v, a, 7000L + (i + 1) * 104729L) }

    private const val CACHE = 6
    private val cache = object : LinkedHashMap<String, KeyTask>(16, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, KeyTask>?) = size > CACHE
    }

    fun spec(id: String): KeySpec? = specs.firstOrNull { it.id.equals(id.trim(), true) }

    /** Builds (or returns the cached) task; heavy, so call off the main thread. Null if the budget ran out. */
    fun task(spec: KeySpec, budget: SearchBudget? = null): KeyTask? {
        synchronized(cache) { cache[spec.id]?.let { return it } }
        val t = (if (budget == null) KeyGenerator.generate(spec) else KeyGenerator.generate(spec, budget)) ?: return null
        synchronized(cache) { cache[spec.id] = t }
        return t
    }
}
