package com.akynex.logicmix.feature.wordlogic.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import com.akynex.logicmix.R
import com.akynex.logicmix.core.designsystem.CategoryScaffold
import com.akynex.logicmix.core.designsystem.GameHeader
import com.akynex.logicmix.core.designsystem.InfoNote
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.core.designsystem.XpLine
import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.engine.Hint
import com.akynex.logicmix.domain.wordlogic.engine.MechanicType
import com.akynex.logicmix.domain.wordlogic.mech.ProverbPuzzle
import com.akynex.logicmix.domain.wordlogic.mech.RebusPuzzle
import com.akynex.logicmix.domain.wordlogic.play.WordGame
import com.akynex.logicmix.feature.game.ActionButton
import com.akynex.logicmix.feature.game.Card

private fun MechanicType.title(): Int = when (this) {
    MechanicType.ANCIENT_CIPHER -> R.string.wlm_title_ac
    MechanicType.WORD_LADDER -> R.string.wlm_title_wlad
    MechanicType.REBUS -> R.string.wlm_title_reb
    MechanicType.CRYPTOGRAM -> R.string.wlm_title_cry
    MechanicType.PROVERBS -> R.string.wlm_title_prv
    MechanicType.SEMANTIC_GROUPING -> R.string.wlm_title_sem
}

private fun instruction(game: WordGame): Int = when (game.puzzle.type) {
    MechanicType.ANCIENT_CIPHER -> R.string.wlm_inst_ac
    MechanicType.WORD_LADDER -> R.string.wlm_inst_wlad
    MechanicType.REBUS -> R.string.wlm_inst_reb
    MechanicType.CRYPTOGRAM -> R.string.wlm_inst_cry
    MechanicType.PROVERBS -> proverbInstruction(game.puzzle as ProverbPuzzle)
    MechanicType.SEMANTIC_GROUPING -> R.string.wlm_inst_sem
}

private fun rejection(code: String): Int = when (code) {
    "NOT_IN_DICT" -> R.string.wlm_rej_not_in_dict
    "NO_DICTIONARY" -> R.string.wlm_rej_no_dict
    "WRONG_LENGTH" -> R.string.wlm_rej_wrong_length
    "MORE_THAN_ONE_LETTER" -> R.string.wlm_rej_one_letter
    "SAME_WORD" -> R.string.wlm_rej_same_word
    "ALREADY_USED" -> R.string.wlm_rej_already_used
    "STEP_LIMIT" -> R.string.wlm_rej_step_limit
    "DUPLICATE_LETTER", "DUPLICATE_SYMBOL" -> R.string.wlm_rej_duplicate
    "LOCKED" -> R.string.wlm_rej_locked
    "TOO_FEW" -> R.string.wlm_rej_too_few
    "TOO_MANY", "TOO_LONG" -> R.string.wlm_rej_too_many
    "NOTHING_TO_REMOVE", "NOTHING_SELECTED", "NO_SELECTION", "EMPTY", "NOT_ASSIGNED" -> R.string.wlm_rej_nothing
    "ALREADY_FOUND", "ALREADY_MATCHED", "ALREADY_SOLVED", "ALREADY_AT_END" -> R.string.wlm_rej_already_done
    else -> R.string.wlm_rej_generic
}

private fun hintText(key: String): Int? = when (key) {
    "wl.hint.49.1" -> R.string.wlm_hint_49_1
    "wl.hint.49.2" -> R.string.wlm_hint_49_2
    "wl.hint.49.3" -> R.string.wlm_hint_49_3
    "wl.hint.49.3.done" -> R.string.wlm_hint_49_3_done
    "wl.hint.56.1" -> R.string.wlm_hint_56_1
    "wl.hint.56.2" -> R.string.wlm_hint_56_2
    "wl.hint.56.3" -> R.string.wlm_hint_56_3
    "wl.hint.56.3.back" -> R.string.wlm_hint_56_3_back
    "wl.hint.57.1" -> R.string.wlm_hint_57_1
    "wl.hint.57.2" -> R.string.wlm_hint_57_2
    "wl.hint.57.3" -> R.string.wlm_hint_57_3
    "wl.hint.58.1" -> R.string.wlm_hint_58_1
    "wl.hint.58.2" -> R.string.wlm_hint_58_2
    "wl.hint.58.3" -> R.string.wlm_hint_58_3
    "wl.hint.58.3.done" -> R.string.wlm_hint_58_3_done
    "wl.hint.59.1" -> R.string.wlm_hint_59_1
    "wl.hint.59.2" -> R.string.wlm_hint_59_2
    "wl.hint.59.3" -> R.string.wlm_hint_59_3
    "wl.hint.60.1" -> R.string.wlm_hint_60_1
    "wl.hint.60.2" -> R.string.wlm_hint_60_2
    "wl.hint.60.3" -> R.string.wlm_hint_60_3
    else -> null
}

/** Debug entry: a button on the Word Logic screen of debug builds (BuildConfig.WORD_LOGIC_DEBUG), absent in release. */
@Composable
fun WordLogicDebugRoute(onBack: () -> Unit, viewModel: WordMechanicViewModel = hiltViewModel()) {
    LaunchedEffect(Unit) { viewModel.enterDebug() }
    WordMechanicScreen(onBack, viewModel)
}

/** Opens exactly the puzzle chosen by the global engine (stable id); the normal Career/Arcade wiring is Stage 4D. */
@Composable
fun WordMechanicRoute(puzzleId: String, onBack: () -> Unit, viewModel: WordMechanicViewModel = hiltViewModel()) {
    LaunchedEffect(puzzleId) { viewModel.openById(puzzleId) }
    WordMechanicScreen(onBack, viewModel)
}

@Composable
private fun WordMechanicScreen(onBack: () -> Unit, vm: WordMechanicViewModel) {
    val ui by vm.state.collectAsState()
    val game = ui.game
    CategoryScaffold {
        GameHeader(
            title = stringResource(if (game != null) game.puzzle.type.title() else ui.type.title()),
            onBack = onBack,
            subtitle = if (game != null && ui.ids.isNotEmpty()) stringResource(R.string.cat_level, ui.index + 1, ui.ids.size) else null,
        )
        WordMechanicBody(vm, onNext = null)
    }
}

/**
 * The playable part (instruction, board, feedback, actions) without a scaffold, so the Word Logic category screen can host
 * it for puzzles chosen by the global engine. [onNext] != null means hosted: "next" asks the engine instead of the debug list.
 */
@Composable
fun WordMechanicBody(vm: WordMechanicViewModel, onNext: (() -> Unit)?) {
    val ui by vm.state.collectAsState()
    val game = ui.game
    val io = remember(vm) { BoardIo(vm::act, vm::tap) }
    Column(Modifier.fillMaxWidth().imePadding(), verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacingM)) {
        if (ui.debug) DebugPanel(ui, vm)
        if (ui.unavailable) InfoNote(stringResource(R.string.wlm_not_available))
        if (game != null) {
            PuzzleInstruction(stringResource(instruction(game)))
            Board(game, ui, io)
            Feedback(ui, game)
            if (game.solved) Solved(game, ui, vm, onNext) else PuzzleActionBar(game.canUndo, vm::undo, vm::reset, vm::hint, game.hintsUsed)
        }
    }
}

@Composable
private fun Board(game: WordGame, ui: WordMechanicUi, io: BoardIo) {
    when (game.puzzle.type) {
        MechanicType.ANCIENT_CIPHER -> CipherBoard(game, io)
        MechanicType.WORD_LADDER -> LadderBoard(game, ui, io)
        MechanicType.REBUS -> RebusBoard(game, ui, io)
        MechanicType.CRYPTOGRAM -> CryptoBoard(game, io)
        MechanicType.PROVERBS -> ProverbBoard(game, io)
        MechanicType.SEMANTIC_GROUPING -> GroupBoard(game, io)
    }
}

@Composable
private fun Feedback(ui: WordMechanicUi, game: WordGame) {
    val color = LogicMixTokens.colors.gold
    val modifier = Modifier.fillMaxWidth()
    when (val n = ui.notice) {
        is Notice.Rejected -> Text(stringResource(rejection(n.code)), color = color, textAlign = TextAlign.Center, modifier = modifier, style = LogicMixTokens.typography.bodyMedium)
        is Notice.WrongTry -> Text(stringResource(R.string.wlm_wrong), color = color, textAlign = TextAlign.Center, modifier = modifier, style = LogicMixTokens.typography.bodyMedium)
        null -> {}
    }
    val hint = game.hint
    if (hint != null && !game.solved) HintPanel(hint)
}

@Composable
private fun HintPanel(hint: Hint) {
    val res = hintText(hint.key) ?: return
    // Two padded arguments: a hint may carry fewer values than its text references; extra ones are ignored by the formatter.
    val a = hint.args + List(2) { "" }
    Card {
        Text(stringResource(R.string.wlm_hint_level, hint.level), style = LogicMixTokens.typography.labelMedium, color = LogicMixTokens.colors.gold)
        Text(stringResource(res, a[0], a[1]), color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Solved(game: WordGame, ui: WordMechanicUi, vm: WordMechanicViewModel, onNext: (() -> Unit)?) {
    Card {
        Text(stringResource(R.string.game_correct), style = LogicMixTokens.typography.headlineMedium, color = LogicMixTokens.colors.success, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        val extra = when (val p = game.puzzle) {
            is RebusPuzzle -> p.explanation
            is ProverbPuzzle -> p.entry.meaning
            else -> ""
        }
        if (extra.isNotBlank()) Text(extra, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        if (ui.debug) Text(stringResource(R.string.wlm_dbg_no_reward), color = LogicMixTokens.colors.gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        else XpLine(ui.xpAwarded)
    }
    if (onNext != null) ActionButton(stringResource(R.string.game_next), onNext, filled = true)
    else if (ui.index + 1 < ui.ids.size) ActionButton(stringResource(R.string.game_next), vm::next, filled = true)
}

@Composable
private fun DebugPanel(ui: WordMechanicUi, vm: WordMechanicViewModel) {
    InfoNote(stringResource(R.string.wlm_dbg_banner))
    TileFlow {
        MechanicType.entries.forEach { t ->
            WordTile(stringResource(t.title()), if (t == ui.type) TileState.SELECTED else TileState.NORMAL, onClick = { vm.select(t, ui.language, ui.difficulty) })
        }
    }
    TileFlow {
        ui.languages.forEach { l ->
            val label = l?.tag ?: stringResource(R.string.wlm_dbg_universal)
            WordTile(label, if (l == ui.language) TileState.SELECTED else TileState.NORMAL, onClick = { vm.select(ui.type, l, ui.difficulty) })
        }
    }
    TileFlow {
        (0..5).forEach { d ->
            val label = if (d == 0) stringResource(R.string.wlm_dbg_all) else d.toString()
            WordTile(label, if (d == ui.difficulty) TileState.SELECTED else TileState.NORMAL, onClick = { vm.select(ui.type, ui.language, d) })
        }
    }
    val id = ui.game?.puzzle?.id
    if (id != null) Text(id, style = LogicMixTokens.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    TileFlow {
        ActionButton(stringResource(R.string.wlm_dbg_prev), vm::previous, filled = false, enabled = ui.index > 0)
        ActionButton(stringResource(R.string.wlm_dbg_next), vm::next, filled = false, enabled = ui.index + 1 < ui.ids.size)
        ActionButton(stringResource(R.string.wlm_dbg_restore), vm::simulateRestore, filled = false, enabled = ui.game != null)
    }
}
