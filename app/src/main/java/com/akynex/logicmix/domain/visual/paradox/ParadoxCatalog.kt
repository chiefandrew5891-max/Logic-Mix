package com.akynex.logicmix.domain.visual.paradox

import com.akynex.logicmix.domain.visual.place.Placement

/**
 * Test catalog of the new Area Paradox (ids `vp-###`). Every composition is hand-built from integer coordinates and verified by
 * exact rational tests; it is NOT part of Career or Arcade until the owner approves it.
 *
 * Missing square (Curry triangle): triangles 8×3 and 5×2 have slopes 3/8 and 2/5, so the "hypotenuse" of the 13×5 figure is a
 * bent line; swapping the triangles moves 1/2 cell of area from one side of the straight line to the other, which shows as a free cell.
 * Square to rectangle (Fibonacci): an 8×8 square (area 64) and a 13×5 rectangle (area 65); the pieces' edges have slopes 3/8 and 2/5,
 * leaving a thin parallelogram of area 1 along the diagonal.
 */
object ParadoxCatalog {
    private fun p(vararg xy: Int): List<IPt> = xy.toList().chunked(2).map { IPt(it[0], it[1]) }
    private fun rect(x: Int, y: Int, w: Int, h: Int) = p(x, y, x + w, y, x + w, y + h, x, y + h)
    private fun pl(rot: Int, flip: Int, x: Int, y: Int) = Placement(rot, flip == 1, x, y)

    // ---- Missing square: pieces 8×3 triangle, 5×2 triangle and two rectilinear pieces of area 7 and 8 ----
    private val t8 = ParShape(0, 1, p(0, 3, 8, 3, 8, 0), listOf(p(0, 3, 8, 3, 8, 0)))
    private val t5 = ParShape(1, 0, p(0, 2, 5, 2, 5, 0), listOf(p(0, 2, 5, 2, 5, 0)))
    private val p7 = ParShape(2, 2, p(0, 0, 5, 0, 5, 1, 2, 1, 2, 2, 0, 2), listOf(rect(0, 0, 5, 1), rect(0, 1, 2, 1)))
    private val p8 = ParShape(3, 3, p(2, 0, 5, 0, 5, 2, 0, 2, 0, 1, 2, 1), listOf(rect(2, 0, 3, 1), rect(0, 1, 5, 1)))
    // The area-7 piece split in two for the harder variant.
    private val p7a = ParShape(2, 2, rect(0, 0, 2, 2), listOf(rect(0, 0, 2, 2)))
    private val p7b = ParShape(4, 4, rect(0, 0, 3, 1), listOf(rect(0, 0, 3, 1)))

    private val outlineA = p(0, 5, 13, 5, 13, 0, 8, 2)   // full figure: area 32, bent inwards
    private val outlineB = p(0, 5, 13, 5, 13, 0, 5, 3)   // bent outwards: area 33, one free cell
    private val regionA = Region(outlineA, listOf(p(0, 5, 8, 5, 8, 2), rect(8, 2, 5, 3), p(8, 2, 13, 2, 13, 0)))
    private val regionB = Region(outlineB, listOf(p(0, 5, 5, 5, 5, 3), rect(5, 3, 8, 2), p(5, 3, 13, 3, 13, 0)))

    private val curryA = mapOf(0 to pl(0, 0, 0, 2), 1 to pl(0, 0, 8, 0), 2 to pl(0, 0, 8, 2), 3 to pl(0, 0, 8, 3))
    private val curryB = mapOf(0 to pl(0, 0, 5, 0), 1 to pl(0, 0, 0, 3), 2 to pl(0, 0, 5, 3), 3 to pl(0, 0, 8, 3))
    private val curryA5 = mapOf(0 to pl(0, 0, 0, 2), 1 to pl(0, 0, 8, 0), 2 to pl(0, 0, 8, 2), 3 to pl(0, 0, 8, 3), 4 to pl(0, 0, 10, 2))
    private val curryB5 = mapOf(0 to pl(0, 0, 5, 0), 1 to pl(0, 0, 0, 3), 2 to pl(0, 0, 5, 3), 3 to pl(0, 0, 8, 3), 4 to pl(0, 0, 7, 3))

    private val bendSlivers = listOf(Sliver(p(0, 5, 8, 2, 13, 0), gain = false), Sliver(p(0, 5, 5, 3, 13, 0), gain = true))
    private val bendLine = IPt(0, 5) to IPt(13, 0)

    // ---- Square to rectangle: two trapezoids with parallel sides 3 and 5 and two right triangles with legs 3 and 8 ----
    private val z1 = ParShape(0, 0, p(0, 0, 5, 0, 5, 5, 0, 3), listOf(p(0, 0, 5, 0, 5, 5, 0, 3)))
    private val z2 = ParShape(1, 1, p(0, 3, 5, 5, 5, 8, 0, 8), listOf(p(0, 3, 5, 5, 5, 8, 0, 8)))
    private val r1 = ParShape(2, 2, p(5, 0, 8, 0, 5, 8), listOf(p(5, 0, 8, 0, 5, 8)))
    private val r2 = ParShape(3, 3, p(8, 0, 8, 8, 5, 8), listOf(p(8, 0, 8, 8, 5, 8)))

    private val square = Region(rect(0, 0, 8, 8), listOf(rect(0, 0, 8, 8)))
    private val oblong = Region(rect(0, 0, 13, 5), listOf(rect(0, 0, 13, 5)))
    private val squareArr = mapOf(0 to pl(0, 0, 0, 0), 1 to pl(0, 0, 0, 3), 2 to pl(0, 0, 5, 0), 3 to pl(0, 0, 5, 0))
    private val oblongArr = mapOf(0 to pl(0, 0, 8, 0), 1 to pl(0, 0, 0, 0), 2 to pl(1, 0, 0, 0), 3 to pl(1, 0, 5, 2))
    private val diagSliver = listOf(Sliver(p(0, 0, 5, 2, 13, 5, 8, 3), gain = true))
    private val diagLine = IPt(0, 0) to IPt(13, 5)

    val all: List<ParadoxPuzzle> = listOf(
        ParadoxPuzzle("vp-001", 1, ParadoxKind.MISSING_SQUARE, listOf(t8, t5, p7, p8), regionB, outlineA, curryA, curryB,
            distinctFrom = listOf(0, 1), gapAppears = true, slivers = bendSlivers, apparentLine = bendLine),
        ParadoxPuzzle("vp-002", 2, ParadoxKind.MISSING_SQUARE, listOf(t8, t5, p7, p8), regionA, outlineB, curryB, curryA,
            gapAppears = false, slivers = bendSlivers, apparentLine = bendLine),
        ParadoxPuzzle("vp-003", 3, ParadoxKind.SQUARE_TO_RECTANGLE, listOf(z1, z2, r1, r2), oblong, square.outline, squareArr, oblongArr,
            gapAppears = true, slivers = diagSliver, apparentLine = diagLine),
        ParadoxPuzzle("vp-004", 4, ParadoxKind.SQUARE_TO_RECTANGLE, listOf(z1, z2, r1, r2), square, oblong.outline, oblongArr, squareArr,
            gapAppears = false, slivers = diagSliver, apparentLine = diagLine),
        ParadoxPuzzle("vp-005", 5, ParadoxKind.MISSING_SQUARE, listOf(t8, t5, p7a, p8, p7b), regionB, outlineA, curryA5, curryB5,
            distinctFrom = listOf(0, 1), gapAppears = true, slivers = bendSlivers, apparentLine = bendLine),
    )

    fun byId(id: String): ParadoxPuzzle? = all.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) }
    fun tasks(difficulty: Int = 0): List<ParadoxPuzzle> = all.filter { difficulty == 0 || it.difficulty == difficulty }
}
