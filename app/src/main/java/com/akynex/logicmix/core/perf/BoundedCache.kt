package com.akynex.logicmix.core.perf

/**
 * Small thread-safe LRU cache bounded by total weight (e.g. bytes or "puzzle units"), not only by entry count.
 * Holds immutable puzzle definitions; never caches mutable play state.
 */
class BoundedCache<K : Any, V : Any>(
    private val maxWeight: Long,
    private val weigher: (V) -> Long = { 1L },
) {
    private val map = LinkedHashMap<K, V>(16, 0.75f, true)
    private var weight = 0L

    @Synchronized fun get(key: K): V? = map[key]

    @Synchronized fun put(key: K, value: V) {
        val w = weigher(value)
        if (w > maxWeight) return
        map.remove(key)?.let { weight -= weigher(it) }
        map[key] = value
        weight += w
        val it = map.entries.iterator()
        while (weight > maxWeight && it.hasNext()) {
            val e = it.next()
            weight -= weigher(e.value)
            it.remove()
        }
    }

    @Synchronized fun remove(key: K) { map.remove(key)?.let { weight -= weigher(it) } }

    @Synchronized fun clear() { map.clear(); weight = 0 }

    @get:Synchronized val size: Int get() = map.size

    @get:Synchronized val totalWeight: Long get() = weight

    @Synchronized fun keys(): Set<K> = map.keys.toSet()
}
