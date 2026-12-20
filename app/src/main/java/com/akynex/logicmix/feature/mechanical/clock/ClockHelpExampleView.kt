package com.akynex.logicmix.feature.mechanical.clock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.domain.help.HelpExample
import com.akynex.logicmix.domain.mechanical.clock.ClockMath
import com.akynex.logicmix.domain.mechanical.clock.Rate

/** Teaching picture for the Clockwork instruction, drawn with the same dial as the game. */
@Composable
fun ClockHelpExampleView(example: HelpExample, modifier: Modifier = Modifier) {
    val times = when (example) {
        HelpExample.CLOCK_INTERVAL -> listOf(3 * 60 + 10, 3 * 60 + 40)
        HelpExample.CLOCK_ANGLE -> listOf(3 * 60)
        HelpExample.CLOCK_SPEED -> listOf(60, 60 + 30 * 2)
        else -> listOf(0, 6 * 60)
    }
    val captions = when (example) {
        HelpExample.CLOCK_SPEED -> listOf("0 min", "30 min · ×2")
        HelpExample.CLOCK_SYNC -> listOf("×1", "×1/2")
        HelpExample.CLOCK_INTERVAL -> listOf("+30 min", "")
        else -> listOf("90°", "")
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        times.forEachIndexed { i, t ->
            androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ClockFaceView(t, if (times.size == 1) 150.dp else 120.dp, ClockMath.format(t), showAngle = example == HelpExample.CLOCK_ANGLE)
                Text(
                    ClockMath.format(t) + if (captions[i].isNotEmpty()) " · ${captions[i]}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
