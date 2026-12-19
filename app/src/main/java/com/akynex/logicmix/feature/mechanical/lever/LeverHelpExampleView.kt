package com.akynex.logicmix.feature.mechanical.lever

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.domain.help.HelpExample
import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef
import com.akynex.logicmix.domain.mechanical.lever.LeverBeam
import com.akynex.logicmix.domain.mechanical.lever.LeverLayout
import com.akynex.logicmix.domain.mechanical.lever.LeverMechanism
import com.akynex.logicmix.domain.mechanical.lever.LeverSlot
import com.akynex.logicmix.domain.mechanical.lever.LeverSlotKind
import com.akynex.logicmix.domain.mechanical.lever.LeverState
import com.akynex.logicmix.domain.mechanical.lever.LeverTask

private fun fixed(id: Int, beam: Int, x: Int, m: Int) = LeverSlot(id, beam, x, LeverSlotKind.FIXED, m)

private fun demo(example: HelpExample): LeverTask {
    val ref = MechanicalTaskRef(LeverMechanism.ID, "help", 0, 1, 1)
    return when (example) {
        // equal arms, equal weights
        HelpExample.LEVER_BALANCE -> LeverTask(ref, listOf(LeverBeam(0, 10, listOf(5))), listOf(fixed(0, 0, 2, 2), fixed(1, 0, 8, 2)), emptyList())
        // 4 x 2 = 2 x 4
        HelpExample.LEVER_ARMS -> LeverTask(ref, listOf(LeverBeam(0, 10, listOf(5))), listOf(fixed(0, 0, 3, 4), fixed(1, 0, 9, 2)), emptyList())
        // the lower beam weighs 3 in total and pulls at the hanging point 8
        else -> LeverTask(
            ref,
            listOf(LeverBeam(0, 10, listOf(5)), LeverBeam(1, 6, listOf(3))),
            listOf(
                fixed(0, 0, 2, 3), LeverSlot(1, 0, 8, LeverSlotKind.LINK, child = 1),
                fixed(2, 1, 2, 2), fixed(3, 1, 5, 1),
            ),
            emptyList(),
        )
    }
}

/** Teaching picture for the Lever Logic instruction, drawn with the same weights and beams as the game. */
@Composable
fun LeverHelpExampleView(example: HelpExample, modifier: Modifier = Modifier) {
    val task = remember(example) { demo(example) }
    val geometry = remember(task) { LeverLayout.geometry(task, LeverState()) }
    val measurer = rememberTextMeasurer()
    Canvas(modifier.fillMaxWidth().widthIn(max = 320.dp).aspectRatio(1.5f)) {
        val vp = LeverLayout.fit(task, size.width.toDouble(), size.height.toDouble(), 6.dp.toPx().toDouble(), 4.dp.toPx().toDouble())
        val s = vp.scale.toFloat()
        val dy = (size.height - vp.height.toFloat()) / 2f
        fun at(x: Double, y: Double) = Offset(vp.x(x).toFloat(), vp.y(y).toFloat() + dy)
        val u = LeverLayout.U.toFloat()
        for (beam in task.beams) {
            val p = beam.initialPivot
            val pv = geometry.pivots[beam.id].let { at(it.x, it.y) }
            val top = task.parentSlot(beam.id)?.let { geometry.slots.getValue(it.id) }?.let { at(it.x, it.y) } ?: Offset(pv.x, at(0.0, 0.0).y)
            drawLine(LeverLooks.beam.edge, top, pv, 0.6f * s, StrokeCap.Round)
            val l = Offset(pv.x - p * u * s, pv.y)
            val r = Offset(pv.x + (beam.length - p) * u * s, pv.y)
            drawLine(LeverLooks.beam.edge, l, r, 3.6f * s, StrokeCap.Round)
            drawLine(LeverLooks.beam.body, l, r, 2.6f * s, StrokeCap.Round)
            for (k in 0..beam.length) drawCircle(LeverLooks.beam.edge, 0.45f * s, Offset(l.x + k * u * s, l.y))
            drawCircle(LeverLooks.copper.body, 1.5f * s, pv)
        }
        for (slot in task.slots) {
            if (slot.kind != LeverSlotKind.FIXED) continue
            val sp = geometry.slots.getValue(slot.id).let { at(it.x, it.y) }
            drawWeight(measurer, slot.mass, sp.x, sp.y, s, LeverLooks.steel, 1f, rope = true)
        }
    }
}
