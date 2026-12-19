package com.akynex.logicmix.feature.mechanical.gear

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.domain.help.HelpExample
import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef
import com.akynex.logicmix.domain.mechanical.gear.Axle
import com.akynex.logicmix.domain.mechanical.gear.AxleRole
import com.akynex.logicmix.domain.mechanical.gear.GearEval
import com.akynex.logicmix.domain.mechanical.gear.GearMechanism
import com.akynex.logicmix.domain.mechanical.gear.GearPhysics
import com.akynex.logicmix.domain.mechanical.gear.GearPiece
import com.akynex.logicmix.domain.mechanical.gear.GearRim
import com.akynex.logicmix.domain.mechanical.gear.GearTask

private class GearDemo(val task: GearTask, val eval: GearEval)

private fun demo(vararg parts: Triple<Double, Double, GearPiece>): GearDemo {
    val axles = parts.mapIndexed { i, (x, y, p) -> Axle(i, x, y, if (i == 0) AxleRole.MOTOR else AxleRole.FIXED, p.withId("d$i")) }
    val task = GearTask(MechanicalTaskRef(GearMechanism.ID, "help", 0, 1, 1), 60.0, axles, emptyList(), emptyList())
    return GearDemo(task, GearPhysics.evaluate(task, emptyMap()))
}

private fun simple(z: Int, plane: Int = 0) = GearPiece("x", listOf(GearRim(plane, z)))

private fun build(example: HelpExample): GearDemo = when (example) {
    // Two meshed gears: the distance between axles is the sum of the pitch radii (10 + 6).
    HelpExample.GEAR_MESH -> demo(Triple(16.0, 20.0, simple(20)), Triple(32.0, 20.0, simple(12)))
    HelpExample.GEAR_REVERSE -> demo(Triple(15.0, 20.0, simple(12)), Triple(27.0, 20.0, simple(12)), Triple(39.0, 20.0, simple(12)))
    else -> demo(
        Triple(12.0, 20.0, simple(20)),
        Triple(28.0, 20.0, GearPiece("x", listOf(GearRim(0, 12), GearRim(1, 20)))),
        Triple(43.0, 20.0, simple(10, plane = 1)),
    )
}

/** Teaching picture for the Gear Mechanism instruction, drawn with the same vector gears as the game. */
@Composable
fun GearHelpExampleView(example: HelpExample, modifier: Modifier = Modifier) {
    val d = remember(example) { build(example) }
    val arrow = MaterialTheme.colorScheme.onSurface
    Canvas(modifier.fillMaxWidth().widthIn(max = 320.dp).aspectRatio(1.5f)) {
        val s = size.width / 60f
        for (plane in intArrayOf(1, 0)) {
            for (axle in d.task.axles) {
                val piece = axle.fixed ?: continue
                piece.rims.forEachIndexed { i, rim ->
                    if (rim.plane != plane) return@forEachIndexed
                    val look = when {
                        axle.role == AxleRole.MOTOR -> GearLooks.copper
                        plane == 1 -> GearLooks.steelDeep
                        else -> GearLooks.steel
                    }
                    drawGearRim(piece, rim, axle.x.toFloat() * s, axle.y.toFloat() * s, s, d.eval.sim.phase(axle.id, i), look)
                }
            }
        }
        if (example != HelpExample.GEAR_COMPOUND) {
            for (axle in d.task.axles) {
                val w = d.eval.sim.omega[axle.id] ?: continue
                val r = (axle.fixed?.reach ?: 8.0).toFloat()
                drawTurnArrow(axle.x.toFloat() * s, axle.y.toFloat() * s - 0f, (r + 2.2f) * s, w.sign > 0, arrow, 1.6.dp.toPx())
            }
        } else {
            val w = d.eval.sim.omega[2]
            val axle = d.task.axles[2]
            if (w != null) drawTurnArrow(axle.x.toFloat() * s, axle.y.toFloat() * s, (axle.fixed!!.reach.toFloat() + 2.2f) * s, w.sign > 0, arrow, 1.6.dp.toPx())
            val m = d.task.axles[0]
            drawTurnArrow(m.x.toFloat() * s, m.y.toFloat() * s, (m.fixed!!.reach.toFloat() + 2.2f) * s, true, arrow, 1.6.dp.toPx())
        }
    }
}
