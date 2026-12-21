package com.akynex.logicmix.feature.mechanical.hydraulic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.help.HelpExample

/** Teaching pictures of the Hydraulic Mechanisms instruction, drawn with the same pistons, cylinders and valves as the game. */
@Composable
fun HydraulicHelpExampleView(example: HelpExample, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val ink = if (LogicMixTokens.colors.isDark) Color(0xFFE8F1F6) else Color(0xFF16324A)
    Canvas(modifier.fillMaxWidth().widthIn(max = 320.dp).aspectRatio(1.5f)) {
        val w = size.width
        val h = size.height
        val ts = (w / density) / 360f * 11f
        when (example) {
            HelpExample.HYD_FORCE -> {
                // the same pressure on a narrow and on a wide piston: the wide one lifts more but needs more liquid per cm
                val widths = listOf(0.2f, 0.4f)
                val loads = listOf("F = 2 × 3 = 6 N", "F = 4 × 3 = 12 N")
                for (i in 0..1) {
                    val cx = w * (0.25f + 0.5f * i)
                    val cw = w * widths[i]
                    val top = h * 0.42f
                    val ch = h * 0.42f
                    cylinder(cx - cw / 2, top, cw, ch, 0.7f)
                    piston(cx, top + ch * 0.3f, cw, ch * 0.3f)
                    weight(cx, top, cw * 0.7f, h * 0.12f, if (i == 0) "6 N" else "12 N", measurer, ts)
                    label(measurer, "S = ${if (i == 0) 2 else 4} cm²", cx, top + ch + ts * 1.4f, ink, ts)
                    label(measurer, loads[i], cx, h * 0.1f, HydLooks.gold, ts)
                }
                label(measurer, "p = 3 N/cm²", w * 0.5f, h * 0.2f, ink, ts)
            }
            HelpExample.HYD_FILL -> {
                // one pump stroke of 3 cm³ is split by the dosers: 1 cm³ to A, 2 cm³ to B
                cylinder(w * 0.05f, h * 0.1f, w * 0.15f, h * 0.35f, 0.6f)
                piston(w * 0.125f, h * 0.3f, w * 0.12f, h * 0.15f)
                label(measurer, "3 cm³", w * 0.125f, h * 0.52f, ink, ts)
                pipe(Offset(w * 0.2f, h * 0.2f), Offset(w * 0.4f, h * 0.2f), h * 0.04f, true)
                for (i in 0..1) {
                    val cx = w * (0.5f + 0.3f * i)
                    pipe(Offset(w * 0.4f, h * 0.2f), Offset(cx, h * 0.2f), h * 0.04f, true)
                    pipe(Offset(cx, h * 0.2f), Offset(cx, h * 0.45f), h * 0.04f, true)
                    cylinder(cx - w * 0.07f, h * 0.55f, w * 0.14f, h * 0.35f, if (i == 0) 0.3f else 0.55f)
                    label(measurer, "+${i + 1} cm³", cx + w * 0.11f, h * 0.33f, HydLooks.gold, ts)
                    label(measurer, ('A' + i).toString(), cx, h * 0.96f, ink, ts)
                }
            }
            else -> {
                // open: handle along the pipe; closed: handle across it
                pipe(Offset(w * 0.08f, h * 0.3f), Offset(w * 0.92f, h * 0.3f), h * 0.06f, true)
                valve(Offset(w * 0.3f, h * 0.3f), ts * 2f, true)
                valve(Offset(w * 0.7f, h * 0.3f), ts * 2f, false)
                label(measurer, "open", w * 0.3f, h * 0.62f, ink, ts)
                label(measurer, "closed", w * 0.7f, h * 0.62f, ink, ts)
                label(measurer, "W = p × V", w * 0.5f, h * 0.85f, HydLooks.gold, ts * 1.1f)
            }
        }
    }
}
