package com.akynex.logicmix.domain.game.nummech

/** Единый источник геометрии для отрисовки и касаний квадратных сеток (Magic Squares, Kakuro). Начало координат — левый верхний угол Canvas. */
object SquareGrid {
    fun cell(width: Float, cols: Int) = width / cols
    fun height(width: Float, cols: Int, rows: Int) = cell(width, cols) * rows

    /** Индекс клетки (row-major) под точкой касания или -1, если точка вне сетки. */
    fun cellAt(cols: Int, rows: Int, width: Float, x: Float, y: Float): Int {
        if (width <= 0f) return -1
        val s = cell(width, cols)
        if (x < 0f || y < 0f || x >= s * cols || y >= s * rows) return -1
        return (y / s).toInt() * cols + (x / s).toInt()
    }
}

/** Геометрия числовой пирамиды: блоки каждого ряда центрируются; верхний блок лежит между двумя нижними. */
class PyramidGeometry(val rows: Int, val width: Float) {
    val gap = width * 0.02f
    /** Ширина блока: нижний ряд (rows блоков) занимает всю ширину. */
    val bw = (width - gap * (rows - 1)) / rows
    val bh = minOf(bw * 0.62f, width * 0.16f)
    val rowGap = bh * 0.22f
    val height = rows * bh + (rows - 1) * rowGap

    fun left(r: Int, c: Int) = width / 2f - (r + 1) * bw / 2f - r * gap / 2f + c * (bw + gap)
    fun top(r: Int) = r * (bh + rowGap)
    fun centerX(r: Int, c: Int) = left(r, c) + bw / 2f
    fun centerY(r: Int) = top(r) + bh / 2f

    /** Индекс блока (PyramidRules.idx) под точкой касания или -1. Блоки не перекрываются, поэтому попадание однозначно. */
    fun cellAt(x: Float, y: Float): Int {
        for (r in 0 until rows) {
            if (y < top(r) || y > top(r) + bh) continue
            for (c in 0..r) if (x >= left(r, c) && x <= left(r, c) + bw) return PyramidRules.idx(r, c)
        }
        return -1
    }
}
