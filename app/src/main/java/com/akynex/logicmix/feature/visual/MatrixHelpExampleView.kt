package com.akynex.logicmix.feature.visual

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.domain.help.HelpExample
import com.akynex.logicmix.domain.help.MatrixHelpExamples
import com.akynex.logicmix.domain.visual.matrix2.MxFamily

/** Teaching picture for the Matrix V2 instruction, drawn with the same cell renderer as the real puzzle. */
@Composable
fun MatrixHelpExampleView(example: HelpExample, modifier: Modifier = Modifier) {
    val rows = remember(example) { MatrixHelpExamples.rows(example) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        for (row in rows) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                row.items.forEachIndexed { i, cell ->
                    MxCellView(cell, MxFamily.M1_FORMS, Modifier.widthIn(max = 72.dp).weight(1f).aspectRatio(1f))
                    if (i < row.symbols.size) {
                        Box(Modifier.widthIn(min = 20.dp), contentAlignment = Alignment.Center) {
                            Text(row.symbols[i], style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

val helpExampleRenderer: com.akynex.logicmix.core.help.HelpExampleRenderer = { example, modifier ->
    if (example.name.startsWith("GEAR_")) com.akynex.logicmix.feature.mechanical.gear.GearHelpExampleView(example, modifier)
    else if (example.name.startsWith("LIGHT_")) com.akynex.logicmix.feature.mechanical.light.LightHelpExampleView(example, modifier)
    else if (example.name.startsWith("CLOCK_")) com.akynex.logicmix.feature.mechanical.clock.ClockHelpExampleView(example, modifier)
    else if (example.name.startsWith("LEVER_")) com.akynex.logicmix.feature.mechanical.lever.LeverHelpExampleView(example, modifier)
    else if (example.name.startsWith("HYD_")) com.akynex.logicmix.feature.mechanical.hydraulic.HydraulicHelpExampleView(example, modifier)
    else if (example.name.startsWith("LM_")) com.akynex.logicmix.feature.mechanical.liquidmaze.LiquidMazeHelpExampleView(example, modifier)
    else MatrixHelpExampleView(example, modifier)
}
