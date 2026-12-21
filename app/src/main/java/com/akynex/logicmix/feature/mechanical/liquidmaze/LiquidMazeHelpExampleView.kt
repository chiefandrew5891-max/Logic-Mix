package com.akynex.logicmix.feature.mechanical.liquidmaze

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.core.help.currentAppLanguageTag
import com.akynex.logicmix.domain.help.HelpExample
import com.akynex.logicmix.domain.help.loc
import com.akynex.logicmix.domain.mechanical.MechanicalTaskRef
import com.akynex.logicmix.domain.mechanical.liquidmaze.LiquidMazeLayout
import com.akynex.logicmix.domain.mechanical.liquidmaze.LiquidMazeMechanism
import com.akynex.logicmix.domain.mechanical.liquidmaze.LiquidMazeSolver
import com.akynex.logicmix.domain.mechanical.liquidmaze.LmFeed
import com.akynex.logicmix.domain.mechanical.liquidmaze.LmOutlet
import com.akynex.logicmix.domain.mechanical.liquidmaze.LmTask
import com.akynex.logicmix.domain.mechanical.liquidmaze.LmVessel

private val unit = loc("cm³", "см³", "см³", "cm³", "cm³", "cm³", "cm³")
private val rate = loc("cm³/s", "см³/с", "см³/с", "cm³/s", "cm³/s", "cm³/s", "cm³/s")
private val source = loc("Source", "Джерело", "Источник", "Sorgente", "Fuente", "Quelle", "Source")
private val plug = loc("Plug", "Заглушка", "Заглушка", "Tappo", "Tapón", "Stopfen", "Bouchon")

private fun demo(vessels: List<LmVessel>, feeds: List<LmFeed>, supply: Int) =
    LmTask(MechanicalTaskRef(LiquidMazeMechanism.ID, "lm-help", 0, 1, 1), vessels, feeds, supply, vessels.indices.toList(), listOf(emptyList()))

/** Teaching pictures of the Liquid Maze instruction, drawn by the same code as the game. */
@Composable
fun LiquidMazeHelpExampleView(example: HelpExample, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val lang = currentAppLanguageTag()
    val look = remember(LogicMixTokens.colors.isDark) { LmLook(LogicMixTokens.colors.isDark) }
    // FLOW: a vessel reaches its side outlet and passes the flow on to the lower vessel; OVERFLOW: a plug keeps the liquid in, a drain takes it away.
    val task = remember(example) {
        if (example == HelpExample.LM_FLOW) {
            demo(listOf(LmVessel(4, 0, 2, LmOutlet.OPEN, 2, 1), LmVessel(3, 0, 0)), listOf(LmFeed(0, 1)), 12)
        } else {
            demo(listOf(LmVessel(4, 0, 1, LmOutlet.PLUG, 2), LmVessel(5, 0, 0, LmOutlet.DRAIN, 3)), listOf(LmFeed(0, 1), LmFeed(1, 1)), 8)
        }
    }
    val playback = remember(task) { LmPlayback(task, LiquidMazeSolver.solve(task)) }
    val layout = remember(task) { LiquidMazeLayout.build(task) }
    val frame = remember(task) { playback.at(if (example == HelpExample.LM_FLOW) 3.5 else 2.7) }
    val tau = if (example == HelpExample.LM_FLOW) 3.5 else 2.7
    val text = LmText(unit[lang], rate[lang], source[lang], plug[lang])
    Canvas(modifier.fillMaxWidth().widthIn(max = 320.dp).aspectRatio(lmAspect(layout))) {
        drawLiquidMaze(task, layout, frame, tau, measurer, look, text, listOf("A", "B"))
    }
}
