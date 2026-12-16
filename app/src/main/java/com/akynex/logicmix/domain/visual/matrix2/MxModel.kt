package com.akynex.logicmix.domain.visual.matrix2

/** One cell: a glyph (shape, count, rotation in 45-degree steps, size, fill) plus an 8-sector overlay mask. */
data class MxCell(val shape: Int, val count: Int, val rotation: Int, val size: Int, val fill: Int, val mask: Int) {
    operator fun get(a: MxAttr): Int = when (a) {
        MxAttr.SHAPE -> shape; MxAttr.COUNT -> count; MxAttr.ROTATION -> rotation
        MxAttr.SIZE -> size; MxAttr.FILL -> fill; MxAttr.MASK -> mask
    }

    fun with(a: MxAttr, v: Int): MxCell = when (a) {
        MxAttr.SHAPE -> copy(shape = v); MxAttr.COUNT -> copy(count = v); MxAttr.ROTATION -> copy(rotation = v)
        MxAttr.SIZE -> copy(size = v); MxAttr.FILL -> copy(fill = v); MxAttr.MASK -> copy(mask = v)
    }
}

/** Properties of a matrix cell. MASK is an 8-sector overlay (bit i = sector i), the others are small integers. */
enum class MxAttr(val range: Int, val base: Int) {
    SHAPE(3, 0), COUNT(4, 1), ROTATION(8, 0), SIZE(3, 0), FILL(3, 0), MASK(256, 0),
}

enum class MxKind { STEP, LATIN, SUM, DIFF, ROW_CONST, UNION, INTERSECTION, DIFFERENCE, XOR, ROTATE }

/** The pattern types of Matrix V2 (19 of them). */
enum class MxPattern(val attr: MxAttr, val kind: MxKind) {
    SHAPE_STEP(MxAttr.SHAPE, MxKind.STEP), COUNT_STEP(MxAttr.COUNT, MxKind.STEP), ROTATION_STEP(MxAttr.ROTATION, MxKind.STEP),
    SIZE_STEP(MxAttr.SIZE, MxKind.STEP), FILL_STEP(MxAttr.FILL, MxKind.STEP),
    SHAPE_LATIN(MxAttr.SHAPE, MxKind.LATIN), SIZE_LATIN(MxAttr.SIZE, MxKind.LATIN), FILL_LATIN(MxAttr.FILL, MxKind.LATIN),
    COUNT_SUM(MxAttr.COUNT, MxKind.SUM), COUNT_DIFF(MxAttr.COUNT, MxKind.DIFF),
    SHAPE_ROW(MxAttr.SHAPE, MxKind.ROW_CONST), COUNT_ROW(MxAttr.COUNT, MxKind.ROW_CONST),
    ROTATION_ROW(MxAttr.ROTATION, MxKind.ROW_CONST), FILL_ROW(MxAttr.FILL, MxKind.ROW_CONST),
    MASK_UNION(MxAttr.MASK, MxKind.UNION), MASK_INTERSECTION(MxAttr.MASK, MxKind.INTERSECTION),
    MASK_DIFFERENCE(MxAttr.MASK, MxKind.DIFFERENCE), MASK_XOR(MxAttr.MASK, MxKind.XOR), MASK_ROTATE(MxAttr.MASK, MxKind.ROTATE);

    val isMask: Boolean get() = attr == MxAttr.MASK
}

/** The six artistic families; each prefers some properties so that its pictures stay in its visual language. */
enum class MxFamily(val tag: String, val preferred: List<MxAttr>) {
    M1_FORMS("M1", listOf(MxAttr.SHAPE, MxAttr.COUNT, MxAttr.SIZE)),
    M2_RINGS("M2", listOf(MxAttr.COUNT, MxAttr.SIZE, MxAttr.FILL)),
    M3_SECTORS("M3", listOf(MxAttr.ROTATION, MxAttr.FILL, MxAttr.COUNT)),
    M4_STARS("M4", listOf(MxAttr.SHAPE, MxAttr.ROTATION, MxAttr.SIZE)),
    M5_GRAPHS("M5", listOf(MxAttr.COUNT, MxAttr.SHAPE, MxAttr.FILL)),
    M6_LAYERS("M6", listOf(MxAttr.SIZE, MxAttr.FILL, MxAttr.ROTATION)),
}

/** A generated task: [grid] is n x n and its last cell is the missing one, [options] contains it exactly once at [answer]. */
class MxTask(
    val id: String, val level: Int, val family: MxFamily, val n: Int, val grid: List<List<MxCell>>,
    val rules: List<MxPattern>, val options: List<MxCell>, val answer: Int, val seed: Int,
) {
    val missing: MxCell get() = grid[n - 1][n - 1]
    fun visible(r: Int, c: Int): MxCell? = if (r == n - 1 && c == n - 1) null else grid[r][c]
    fun fingerprint(): String = grid.joinToString("/") { row -> row.joinToString(",") { it.toString() } } + rules.joinToString(",")

    companion object {
        val OPTIONS = intArrayOf(4, 5, 6, 8, 10)
        const val LEVELS = 5
    }
}
