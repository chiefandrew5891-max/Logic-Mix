package com.akynex.logicmix.feature.wordlogic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.CategoryScaffold
import com.akynex.logicmix.core.designsystem.ChoiceCard
import com.akynex.logicmix.core.designsystem.ChoiceState
import com.akynex.logicmix.core.designsystem.GameHeader
import com.akynex.logicmix.core.designsystem.GameTool
import com.akynex.logicmix.core.designsystem.GameToolRow
import com.akynex.logicmix.core.designsystem.InfoNote
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.core.designsystem.XpLine
import com.akynex.logicmix.domain.wordlogic.WordLogicType
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card
import com.akynex.logicmix.feature.wordlogic.ui.WordMechanicBody
import com.akynex.logicmix.feature.wordlogic.ui.WordMechanicViewModel

private fun WordLogicType.prompt(): Int = when (this) {
    WordLogicType.ODD_ONE_OUT -> R.string.wl_prompt_odd
    WordLogicType.ANALOGY -> R.string.wl_prompt_analogy
    WordLogicType.PAIR -> R.string.wl_prompt_pair
    WordLogicType.COMMON_CATEGORY -> R.string.wl_prompt_common
    WordLogicType.SEQUENCE -> R.string.wl_prompt_sequence
}

@Composable
fun WordLogicRoute(onBack: () -> Unit, onOpenDebug: (() -> Unit)? = null, viewModel: WordLogicViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    val game = state.game
    val mechanicId = state.mechanicId
    CategoryScaffold {
        GameHeader(
            title = stringResource(R.string.category_word_logic),
            onBack = onBack,
            subtitle = if (game != null) stringResource(R.string.cat_level, state.index + 1, state.puzzles.size) else null,
            help = when {
                mechanicId != null -> com.akynex.logicmix.domain.wordlogic.engine.PuzzleId.parse(mechanicId)?.let { com.akynex.logicmix.core.designsystem.HelpSpec(com.akynex.logicmix.domain.help.HelpTopics.wordMech(it.type)) }
                game != null -> com.akynex.logicmix.core.designsystem.HelpSpec(com.akynex.logicmix.domain.help.HelpTopics.wordLegacy(game.puzzle.type))
                else -> null
            },
        )
        if (state.unavailable) InfoNote(stringResource(R.string.wl_unavailable))
        if (onOpenDebug != null && com.akynex.logicmix.BuildConfig.WORD_LOGIC_DEBUG) ActionButton(stringResource(R.string.wlm_dbg_open), onOpenDebug, filled = false)
        if (mechanicId != null) {
            // One ViewModel per puzzle id: its win is recorded once and a new assignment always starts from a clean board.
            val mech: WordMechanicViewModel = hiltViewModel(key = "wlm:$mechanicId")
            LaunchedEffect(mechanicId) { mech.openById(mechanicId) }
            val mechUi by mech.state.collectAsState()
            LaunchedEffect(mechUi.rewarded, mechanicId) { if (mechUi.rewarded) viewModel.mechanicSolved(mechanicId) }
            WordMechanicBody(mech, onNext = if (mechUi.rewarded) viewModel::next else null)
        }
        if (state.allDone) {
            Card {
                Text(stringResource(R.string.game_all_done), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center)
                Text(stringResource(R.string.game_all_done_body), color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
            }
            ActionButton(stringResource(R.string.cat_play_again), viewModel::playAgain, filled = true)
        }
        if (game != null) {
            val puzzle = game.puzzle
            Text(stringResource(puzzle.type.prompt()), style = LogicMixTokens.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            if (puzzle.statement().isNotEmpty()) {
                Card { Text(puzzle.statement(), style = LogicMixTokens.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center) }
            }
            puzzle.options.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingM)) {
                    pair.forEach { option ->
                        val choice = when {
                            game.solved && option.id == puzzle.correctId -> ChoiceState.CORRECT
                            option.id in game.wrong -> ChoiceState.WRONG
                            option.id in game.eliminated || game.solved -> ChoiceState.DISABLED
                            else -> ChoiceState.IDLE
                        }
                        ChoiceCard(choice, { viewModel.choose(option.id) }, Modifier.weight(1f).fillMaxHeight()) {
                            Text(option.text, style = LogicMixTokens.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            if (game.hintShown && !game.solved) {
                Text(stringResource(R.string.cat_hint_line, puzzle.hint), color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            if (game.solved) {
                Card {
                    Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center)
                    Text(stringResource(R.string.game_explanation, puzzle.explanation), color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
                    XpLine(state.xpAwarded)
                }
                ActionButton(stringResource(R.string.game_next), viewModel::next, filled = true)
            } else {
                GameToolRow(listOf(GameTool(stringResource(R.string.cat_hint), viewModel::hint)))
            }
        }
    }
}
