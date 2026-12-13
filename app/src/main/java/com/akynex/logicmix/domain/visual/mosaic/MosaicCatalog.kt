package com.akynex.logicmix.domain.visual.mosaic

/**
 * Artistic catalog: the 15 approved stained-glass compositions, three per difficulty. Debug-only until the owner approves the mechanic.
 * Pictures are prepared offline (tools/mosaic_art_prepare.py) into resources `mosaic/art/<key>.mz` and loaded lazily, one at a time (LRU of 4).
 * The id order matches the owner's list: D1 cat, tulips, sailboat; D2 clownfish, sunflowers, mountain lake; D3 hummingbird, Japanese garden, sea turtle;
 * D4 peacock, Mediterranean village, coral reef; D5 tree of life, castle, phoenix.
 */
object MosaicCatalog {
    val specs: List<MosaicSpec> = listOf(
        MosaicSpec("mp-001", MosaicSource.ART, MosaicKind.ART, 1, 101, "cat"),
        MosaicSpec("mp-002", MosaicSource.ART, MosaicKind.ART, 1, 202, "tulips"),
        MosaicSpec("mp-003", MosaicSource.ART, MosaicKind.ART, 1, 303, "sailboat"),
        MosaicSpec("mp-004", MosaicSource.ART, MosaicKind.ART, 2, 404, "clownfish"),
        MosaicSpec("mp-005", MosaicSource.ART, MosaicKind.ART, 2, 505, "sunflowers"),
        MosaicSpec("mp-006", MosaicSource.ART, MosaicKind.ART, 2, 606, "lake"),
        MosaicSpec("mp-007", MosaicSource.ART, MosaicKind.ART, 3, 707, "hummingbird"),
        MosaicSpec("mp-008", MosaicSource.ART, MosaicKind.ART, 3, 808, "sakura"),
        MosaicSpec("mp-009", MosaicSource.ART, MosaicKind.ART, 3, 909, "turtle"),
        MosaicSpec("mp-010", MosaicSource.ART, MosaicKind.ART, 4, 1010, "peacock"),
        MosaicSpec("mp-011", MosaicSource.ART, MosaicKind.ART, 4, 1111, "village"),
        MosaicSpec("mp-012", MosaicSource.ART, MosaicKind.ART, 4, 1212, "reef"),
        MosaicSpec("mp-013", MosaicSource.ART, MosaicKind.ART, 5, 1313, "tree"),
        MosaicSpec("mp-014", MosaicSource.ART, MosaicKind.ART, 5, 1414, "castle"),
        MosaicSpec("mp-015", MosaicSource.ART, MosaicKind.ART, 5, 1515, "phoenix"),
    )

    private val cache = object : LinkedHashMap<String, MosaicPuzzle>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MosaicPuzzle>) = size > 4
    }

    /** Generates (or returns the cached) puzzle; the cache is bounded to a few entries. */
    @Synchronized
    fun puzzle(index: Int): MosaicPuzzle? {
        val spec = specs.getOrNull(index) ?: return null
        return cache.getOrPut(spec.id) { MosaicGenerator.generate(spec) }
    }
}
