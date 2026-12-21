package com.akynex.logicmix.domain.help

import com.akynex.logicmix.domain.visual.matrix2.MxCell
import com.akynex.logicmix.domain.visual.matrix2.MxKind
import com.akynex.logicmix.domain.visual.matrix2.MxLogic

/** One teaching row: [items] drawn left to right with a plain [symbols] sign between neighbours; null item is the "?" cell. */
class MxDemoRow(val items: List<MxCell?>, val symbols: List<String>) {
    init { require(symbols.size == items.size - 1) }
}

/**
 * Hand-made teaching models for the Matrix V2 instruction. They are independent of any current task and every result
 * of a sector operation is computed by the same [MxLogic] that builds real puzzles.
 */
object MatrixHelpExamples {
    private fun cell(
        shape: Int = 0, count: Int = 1, rotation: Int = 0, size: Int = 1, fill: Int = 1, mask: Int = 0,
    ) = MxCell(shape, count, rotation, size, fill, mask)

    private fun sector(mask: Int) = cell(mask = mask)

    const val A = 0b00000111   // sectors 0, 1, 2
    const val B = 0b00011100   // sectors 2, 3, 4
    const val TURN_START = 0b00001011

    private fun op(kind: MxKind, symbol: String) =
        MxDemoRow(listOf(sector(A), sector(B), sector(MxLogic.apply(kind, A, B))), listOf(symbol, "="))

    fun rows(example: HelpExample): List<MxDemoRow> = when (example) {
        HelpExample.MX_COUNT -> listOf(MxDemoRow((1..3).map { cell(count = it) }, listOf("→", "→")))
        HelpExample.MX_SHAPE -> listOf(MxDemoRow((0..2).map { cell(shape = it) }, listOf("→", "→")))
        HelpExample.MX_SIZE -> listOf(MxDemoRow((0..2).map { cell(size = it) }, listOf("→", "→")))
        HelpExample.MX_FILL -> listOf(MxDemoRow((0..2).map { cell(fill = it) }, listOf("→", "→")))
        HelpExample.MX_ROTATION -> listOf(MxDemoRow(listOf(0, 2, 4).map { cell(shape = 0, rotation = it) }, listOf("→", "→")))
        HelpExample.MX_ORDER -> listOf(
            MxDemoRow(listOf(cell(shape = 0), cell(shape = 1), cell(shape = 2)), listOf("", "")),
            MxDemoRow(listOf(cell(shape = 1), cell(shape = 2), cell(shape = 0)), listOf("", "")),
            MxDemoRow(listOf(cell(shape = 2), cell(shape = 0), null), listOf("", "")),
        )
        HelpExample.MX_UNION -> listOf(op(MxKind.UNION, "∪"))
        HelpExample.MX_INTERSECTION -> listOf(op(MxKind.INTERSECTION, "∩"))
        HelpExample.MX_DIFFERENCE -> listOf(op(MxKind.DIFFERENCE, "−"))
        HelpExample.MX_XOR -> listOf(op(MxKind.XOR, "⊕"))
        HelpExample.MX_MASK_ROTATE -> listOf(
            MxDemoRow(listOf(1, 2).fold(listOf(sector(TURN_START))) { acc, _ -> acc + sector(MxLogic.rotl(acc.last().mask, 1)) }, listOf("→", "→")),
        )
        HelpExample.MX_COMBINED -> listOf(
            MxDemoRow(
                (0..2).map { cell(size = it, fill = it, mask = MxLogic.rotl(TURN_START, it)) },
                listOf("→", "→"),
            ),
        )
        HelpExample.GEAR_MESH, HelpExample.GEAR_REVERSE, HelpExample.GEAR_COMPOUND,
        HelpExample.LEVER_BALANCE, HelpExample.LEVER_ARMS, HelpExample.LEVER_LINKED,
        HelpExample.CLOCK_INTERVAL, HelpExample.CLOCK_ANGLE, HelpExample.CLOCK_SPEED, HelpExample.CLOCK_SYNC,
        HelpExample.LIGHT_BEAM, HelpExample.LIGHT_CUTS, HelpExample.LIGHT_HEIGHT,
        HelpExample.HYD_FORCE, HelpExample.HYD_FILL, HelpExample.HYD_VALVE -> emptyList() // drawn by the gear / lever example views
        HelpExample.LM_FLOW, HelpExample.LM_OVERFLOW -> emptyList() // drawn by the Liquid Maze example view
    }
}
