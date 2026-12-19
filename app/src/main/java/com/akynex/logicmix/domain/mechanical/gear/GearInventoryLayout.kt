package com.akynex.logicmix.domain.mechanical.gear

import kotlin.math.ceil
import kotlin.math.max

/** One inventory tile in grid cells; [piece] is the index in the task inventory and its letter is 'A' + piece. */
data class GearTile(val piece: Int, val col: Int, val row: Int, val w: Int, val h: Int)

/** [scale] converts board units to grid cells, shared by every part so their proportions stay true. */
data class GearInventoryPlan(val tiles: List<GearTile>, val columns: Int, val rows: Int, val scale: Double)

/**
 * Widget-style packing of the available parts: small parts take 1x1, larger ones 2x2 or 3x3, a compound part at least 2x1.
 * The plan depends only on the task, never on what is placed, so tiles do not move while a part is dragged.
 */
object GearInventoryLayout {
    private const val FILL = 0.88

    fun pack(pieces: List<GearPiece>, columns: Int): GearInventoryPlan {
        if (pieces.isEmpty()) return GearInventoryPlan(emptyList(), columns, 0, 1.0)
        val maxReach = pieces.maxOf { it.reach }
        // the largest part fits a 3x3 tile; mid-size parts then take 2x2 and small ones 1x1
        val scale = 3.0 * FILL / (2.0 * maxReach).coerceAtLeast(1.0)
        val sizes = pieces.map { p ->
            val n = ceil(2.0 * p.reach * scale / FILL - 1e-9).toInt().coerceIn(1, 3)
            if (p.isCompound && n == 1) 2 to 1 else n to n
        }
        val occ = ArrayList<BooleanArray>()
        fun free(r: Int, c: Int, w: Int, h: Int): Boolean {
            for (rr in r until r + h) for (cc in c until c + w) if (rr < occ.size && occ[rr][cc]) return false
            return true
        }
        val tiles = ArrayList<GearTile>()
        for ((i, s) in sizes.withIndex()) {
            val (w, h) = s
            var r = 0
            var placed = false
            while (!placed) {
                for (c in 0..columns - w) if (free(r, c, w, h)) {
                    while (occ.size < r + h) occ += BooleanArray(columns)
                    for (rr in r until r + h) for (cc in c until c + w) occ[rr][cc] = true
                    tiles += GearTile(i, c, r, w, h)
                    placed = true
                    break
                }
                if (!placed) r++
            }
        }
        return GearInventoryPlan(tiles, columns, max(occ.size, 1), scale)
    }
}
