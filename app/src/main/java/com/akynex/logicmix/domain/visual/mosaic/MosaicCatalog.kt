package com.akynex.logicmix.domain.visual.mosaic

/**
 * First test catalog: 15 hand-picked specs, three per difficulty. Debug-only until the owner approves the mechanic.
 * Every task is a recognisable picture (the lead lines follow its contours). Source groups: PROCEDURAL = motifs drawn by code, VECTOR = vector motifs,
 * IMAGE = pictures prepared by tools/mosaic/prepare_template.py.
 * Puzzles are generated on demand from compact specs, nothing is stored per task.
 */
object MosaicCatalog {
    val specs: List<MosaicSpec> = listOf(
        MosaicSpec("mp-001", MosaicSource.PROCEDURAL, MosaicKind.TEMPLATE, 1, 101, "cottage"),
        MosaicSpec("mp-002", MosaicSource.PROCEDURAL, MosaicKind.TEMPLATE, 2, 202, "sunflower"),
        MosaicSpec("mp-003", MosaicSource.PROCEDURAL, MosaicKind.TEMPLATE, 3, 303, "seahorse"),
        MosaicSpec("mp-004", MosaicSource.PROCEDURAL, MosaicKind.TEMPLATE, 4, 404, "owl"),
        MosaicSpec("mp-005", MosaicSource.PROCEDURAL, MosaicKind.TEMPLATE, 1, 505, "tulips"),
        MosaicSpec("mp-006", MosaicSource.VECTOR, MosaicKind.TEMPLATE, 2, 606, "butterfly"),
        MosaicSpec("mp-007", MosaicSource.VECTOR, MosaicKind.TEMPLATE, 3, 707, "lotus"),
        MosaicSpec("mp-008", MosaicSource.VECTOR, MosaicKind.TEMPLATE, 4, 808, "harbor"),
        MosaicSpec("mp-009", MosaicSource.VECTOR, MosaicKind.TEMPLATE, 5, 909, "moontree"),
        MosaicSpec("mp-010", MosaicSource.VECTOR, MosaicKind.TEMPLATE, 5, 1010, "lighthouse"),
        MosaicSpec("mp-011", MosaicSource.IMAGE, MosaicKind.TEMPLATE, 3, 1111, "sunset"),
        MosaicSpec("mp-012", MosaicSource.IMAGE, MosaicKind.TEMPLATE, 4, 1212, "koi"),
        MosaicSpec("mp-013", MosaicSource.IMAGE, MosaicKind.TEMPLATE, 5, 1313, "peacock"),
        MosaicSpec("mp-014", MosaicSource.IMAGE, MosaicKind.TEMPLATE, 1, 1414, "peaks"),
        MosaicSpec("mp-015", MosaicSource.IMAGE, MosaicKind.TEMPLATE, 2, 1515, "blossom"),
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
