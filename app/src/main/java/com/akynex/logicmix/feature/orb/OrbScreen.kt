package com.akynex.logicmix.feature.orb

import com.akynex.logicmix.core.designsystem.BrandFooter
import com.akynex.logicmix.core.designsystem.backdropVerticalScroll
import com.akynex.logicmix.core.designsystem.LogicMixScreen
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.akynex.logicmix.R
import com.akynex.logicmix.feature.arcade.ArcadeGoalBanner
import com.akynex.logicmix.core.designsystem.GameHeader
import com.akynex.logicmix.core.designsystem.GameTool
import com.akynex.logicmix.core.designsystem.GameToolRow
import com.akynex.logicmix.core.designsystem.GoldStar
import com.akynex.logicmix.core.designsystem.GoldTrophy
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.feature.game.Card

@Composable
fun OrbRoute(onBack: () -> Unit, viewModel: OrbViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    OrbScreen(state, onBack, viewModel)
}

@Composable
private fun OrbScreen(state: OrbUiState, onBack: () -> Unit, vm: OrbViewModel) {
    val colors = LogicMixTokens.colors
    val game = state.game
    LogicMixScreen(Modifier.safeDrawingPadding()) {
        Column(
            Modifier
                .fillMaxSize()
                .backdropVerticalScroll()
                .padding(LogicMixTokens.spacing)
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = com.akynex.logicmix.core.designsystem.stickyFooterArrangement(LogicMixTokens.spacingM),
        ) {
            GameHeader(stringResource(R.string.orb_title), onBack, onRestart = vm::newGame, restartEnabled = !state.busy, help = com.akynex.logicmix.core.designsystem.HelpSpec(com.akynex.logicmix.domain.help.HelpTopics.ORB))
            if (game != null) {
                state.goal?.let { goal ->
                    val shown = minOf(game.lines, goal)
                    ArcadeGoalBanner(pluralStringResource(R.plurals.arcade_goal_lines, goal, goal, shown), shown, goal)
                }
                InfoPanel(game.score, maxOf(state.best, game.score), game.next)
                Text(
                    stringResource(R.string.orb_rules),
                    style = LogicMixTokens.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                OrbBoard(state, vm::tap)
                if (game.over) {
                    Card {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.orb_over), style = LogicMixTokens.typography.headlineMedium, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                            Text(stringResource(R.string.orb_final_score, game.score), color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                if (state.xpAwarded > 0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        GoldStar(size = 20.dp)
                        Text(
                            "  " + stringResource(R.string.game_xp_earned, state.xpAwarded),
                            style = LogicMixTokens.typography.titleMedium,
                            color = colors.gold,
                        )
                    }
                }
                if (state.noHint) {
                    Text(stringResource(R.string.orb_no_hint), color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                GameToolRow(
                    listOf(
                        GameTool(stringResource(R.string.orb_undo), vm::undo, game.canUndo && !state.busy),
                        GameTool(stringResource(R.string.orb_hint), vm::hint, !game.over && !state.busy),
                    ),
                )
            }
            BrandFooter()
        }
    }
}

@Composable
private fun InfoPanel(score: Int, best: Int, next: List<Int>) {
    val shownScore by animateIntAsState(score, label = "score")
    Card {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingM)) {
            Stat(Modifier.weight(1f), stringResource(R.string.orb_score), shownScore.toString()) { GoldStar(size = 22.dp) }
            Stat(Modifier.weight(1f), stringResource(R.string.orb_best), best.toString()) { GoldTrophy(size = 22.dp) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.orb_next), style = LogicMixTokens.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                Row {
                    next.forEach { OrbBall(it, 26.dp) }
                }
            }
        }
    }
}

@Composable
private fun Stat(modifier: Modifier, label: String, value: String, icon: @Composable () -> Unit) {
    Column(modifier) {
        Text(label, style = LogicMixTokens.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            icon()
            Text(value, style = LogicMixTokens.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}
