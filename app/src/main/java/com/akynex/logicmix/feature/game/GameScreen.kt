package com.akynex.logicmix.feature.game

import com.akynex.logicmix.core.designsystem.BrandFooter
import androidx.compose.material3.OutlinedTextFieldDefaults
import com.akynex.logicmix.core.designsystem.backdropVerticalScroll
import com.akynex.logicmix.core.designsystem.LogicMixScreen
import com.akynex.logicmix.core.audio.withTap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import com.akynex.logicmix.domain.game.numlogic.NumText
import com.akynex.logicmix.domain.game.NumberSequencePuzzle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.FitLabel
import com.akynex.logicmix.core.designsystem.GameHeader
import com.akynex.logicmix.core.designsystem.LogicMixIcon
import com.akynex.logicmix.core.designsystem.rememberButtonFit
import com.akynex.logicmix.core.designsystem.LogicMixTokens

@Composable
fun GameRoute(onBack: () -> Unit, onOpenTest: (() -> Unit)? = null, viewModel: GameViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    val mech = remember(viewModel) { MechActions(viewModel::mechAct, viewModel::mechUndo, viewModel::mechReset, viewModel::mechHint, viewModel::testStep, viewModel::testRestart) }
    val test = remember(viewModel) { NumberTestActions(viewModel::testSelect, viewModel::testOpen, viewModel::testStep, viewModel::testRestart) }
    GameScreen(state, onBack, viewModel::onInput, viewModel::submit, viewModel::useHint, viewModel::next, viewModel::restart, mech, test, onOpenTest)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameScreen(
    state: GameUiState,
    onBack: () -> Unit,
    onInput: (String) -> Unit,
    onSubmit: () -> Unit,
    onHint: () -> Unit,
    onNext: () -> Unit,
    onRestart: () -> Unit = {},
    mech: MechActions = MechActions.None,
    test: NumberTestActions? = null,
    onOpenTest: (() -> Unit)? = null,
) {
    val colors = LogicMixTokens.colors
    LogicMixScreen(Modifier.safeDrawingPadding().imePadding()) {
        Column(
            Modifier
                .fillMaxSize()
                .backdropVerticalScroll(state.mech?.entry?.id)
                .padding(LogicMixTokens.spacing)
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = com.akynex.logicmix.core.designsystem.stickyFooterArrangement(LogicMixTokens.spacing),
        ) {
            Header(state, onBack, onRestart)
            if (test != null) state.visualTest?.let { NumberTestPanel(it, test) }
            when {
                state.loading -> Box(Modifier.fillMaxWidth().padding(LogicMixTokens.spacingL), Alignment.Center) { CircularProgressIndicator() }
                state.mech != null -> NumMechContent(state, state.mech, mech, onNext)
                state.visualTest != null && state.puzzle == null -> {}
                state.finished || state.puzzle == null -> FinishedCard(onBack)
                else -> {
                    val puzzle = state.puzzle
                    Card {
                        Text(numTextString(puzzle.question, R.string.game_find_next), style = LogicMixTokens.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (puzzle.rows.isEmpty()) {
                                puzzle.sequence.forEach { NumberChip(it.toString(), false) }
                                NumberChip(if (state.solved) puzzle.answer.toString() else "?", true)
                            }
                        }
                        puzzle.rows.forEach { row ->
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                row.forEach { cell ->
                                    val asked = cell == "?"
                                    NumberChip(if (asked && state.solved) puzzle.answerText() else cell, asked)
                                }
                            }
                        }
                    }
                    if (state.shownHints.isNotEmpty()) {
                        Card {
                            state.shownHints.forEachIndexed { i, hint ->
                                Text(
                                    stringResource(R.string.game_hint_line, i + 1, numTextString(hint)),
                                    style = LogicMixTokens.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                    if (!state.solved && puzzle.choices.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS, Alignment.CenterHorizontally),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            puzzle.choices.forEachIndexed { i, label ->
                                Box(Modifier.clickable { onInput(i.toString()); onSubmit() }) { NumberChip(label, false) }
                            }
                        }
                    } else if (!state.solved) {
                        OutlinedTextField(
                            value = state.input,
                            onValueChange = onInput,
                            label = { Text(stringResource(R.string.game_answer_label)) },
                            singleLine = true,
                            isError = state.feedback == Feedback.WRONG || state.feedback == Feedback.INVALID,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                            shape = LogicMixTokens.radii.medium,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                errorContainerColor = MaterialTheme.colorScheme.surface,
                                disabledContainerColor = MaterialTheme.colorScheme.surface,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    FeedbackText(state)
                    if (state.solved) {
                        ActionButton(stringResource(R.string.game_next), onNext, filled = true)
                    } else {
                        if (puzzle.choices.isEmpty()) {
                            ActionButton(stringResource(R.string.game_submit), onSubmit, filled = true, enabled = state.canSubmit)
                        }
                        ActionButton(
                            stringResource(R.string.game_hint_button, state.hintsUsed, puzzle.hints.size),
                            onHint,
                            filled = false,
                            enabled = state.canUseHint,
                            icon = R.drawable.ic_info,
                        )
                    }
                }
            }
            if (onOpenTest != null && state.visualTest == null) ActionButton(stringResource(R.string.nlt_open), onOpenTest, filled = false)
            BrandFooter()
        }
    }
}

@Composable
private fun Header(state: GameUiState, onBack: () -> Unit, onRestart: () -> Unit) {
    val difficulty = state.puzzle?.difficulty ?: state.mech?.entry?.difficulty
    GameHeader(
        title = stringResource(state.mech?.let { mechTitle(it.entry.mechanic) } ?: R.string.category_number_sequence),
        onBack = onBack,
        subtitle = difficulty?.let { stringResource(R.string.game_task_info, state.number, state.total, it) },
        help = com.akynex.logicmix.core.designsystem.HelpSpec(
            state.mech?.let { com.akynex.logicmix.domain.help.HelpTopics.numMech(it.entry.mechanic) } ?: com.akynex.logicmix.domain.help.HelpTopics.numFamily(state.puzzle?.family ?: com.akynex.logicmix.domain.game.NumFamily.SEQUENCE),
            persist = state.visualTest == null,
            settled = !state.loading,
        ),
    )
}

@Composable
internal fun FeedbackText(state: GameUiState) {
    val colors = LogicMixTokens.colors
    val target = when (state.feedback) {
        Feedback.CORRECT -> colors.success
        Feedback.WRONG, Feedback.INVALID -> MaterialTheme.colorScheme.error
        Feedback.NONE -> Color.Transparent
    }
    val color by animateColorAsState(target, label = "feedback")
    AnimatedVisibility(state.feedback != Feedback.NONE) {
        Column(
            Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val message = when (state.feedback) {
                Feedback.CORRECT -> R.string.game_correct
                Feedback.WRONG -> R.string.game_wrong
                else -> R.string.game_invalid
            }
            Text(stringResource(message), style = LogicMixTokens.typography.headlineMedium, color = color, textAlign = TextAlign.Center)
            if (state.solved) {
                Text(
                    if (state.xpAwarded > 0) stringResource(R.string.game_xp_earned, state.xpAwarded) else stringResource(R.string.game_no_xp),
                    style = LogicMixTokens.typography.titleMedium,
                    color = LogicMixTokens.colors.gold,
                    textAlign = TextAlign.Center,
                )
                state.puzzle?.explanation?.takeIf { it.isNotEmpty() }?.let {
                    Text(
                        stringResource(R.string.game_explanation, it),
                        style = LogicMixTokens.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun FinishedCard(onBack: () -> Unit) {
    Card {
        Text(stringResource(R.string.game_all_done), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.game_all_done_body), style = LogicMixTokens.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    ActionButton(stringResource(R.string.back), onBack, filled = true)
}

@Composable
private fun NumberChip(text: String, highlight: Boolean) {
    val colors = LogicMixTokens.colors
    val shape = LogicMixTokens.radii.medium
    Box(
        Modifier
            .heightIn(min = 52.dp)
            .widthIn(min = 52.dp)
            .clip(shape)
            .background(if (highlight) colors.rewardBrush else colors.cardBrush)
            .border(BorderStroke(if (highlight) 2.dp else 1.dp, if (highlight) colors.gold else colors.cardBorder), shape)
            .padding(horizontal = LogicMixTokens.spacingM, vertical = LogicMixTokens.spacingS),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = LogicMixTokens.typography.headlineMedium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            color = if (highlight) colors.gold else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun ActionButton(label: String, onClick: () -> Unit, filled: Boolean, enabled: Boolean = true, icon: Int? = null) {
    val colors = LogicMixTokens.colors
    val shape = LogicMixTokens.radii.extraLarge
    val background: Brush = if (filled) colors.primaryActionBrush else colors.cardBrush
    val content = if (filled) colors.onGold else MaterialTheme.colorScheme.onSurface
    val style = LogicMixTokens.typography.titleMedium
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val iconSpace = if (icon != null) 24.dp + LogicMixTokens.spacingS else 0.dp
        val fit = rememberButtonFit(listOf(label), style, maxWidth - iconSpace, LogicMixTokens.spacingL)
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = LogicMixTokens.buttonHeight)
                .clip(shape)
                .background(background)
                .border(BorderStroke(if (filled) 0.dp else 1.dp, colors.cardBorder), shape)
                .clickable(enabled = enabled, role = Role.Button, onClick = withTap(onClick))
                .padding(horizontal = fit.padding.dp, vertical = LogicMixTokens.spacingM),
            horizontalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingS, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val tint = if (enabled) content else content.copy(alpha = 0.4f)
            if (icon != null) LogicMixIcon(icon, tint)
            FitLabel(label, fit, style, tint)
        }
    }
}

@Composable
internal fun Card(content: @Composable () -> Unit) {
    val colors = LogicMixTokens.colors
    val shape: Shape = LogicMixTokens.radii.large
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.cardBrush)
            .border(BorderStroke(1.dp, colors.cardBorder), shape)
            .padding(LogicMixTokens.spacing),
        verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingM),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

private fun NumberSequencePuzzle.answerText() = if (choices.isNotEmpty()) choices[answer] else answer.toString()

/** Resolves an encoded Number Logic message in the current locale; plain strings (classic puzzles) pass through. */
@Composable
private fun numTextString(raw: String, fallback: Int? = null): String {
    if (raw.isEmpty()) return if (fallback != null) stringResource(fallback) else ""
    val t = NumText.decode(raw) ?: return raw
    return stringResource(t.msg.stringRes(), *t.args.toTypedArray())
}
