package com.akynex.logicmix.feature.wordlogic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.akynex.logicmix.core.audio.Sfx
import com.akynex.logicmix.core.audio.SoundEffectsController
import com.akynex.logicmix.core.data.CategoryGames
import com.akynex.logicmix.core.data.SettingsRepository
import com.akynex.logicmix.core.locale.effectiveLanguage
import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.WordLogicGame
import com.akynex.logicmix.domain.wordlogic.WordLogicPacks
import com.akynex.logicmix.domain.wordlogic.WordLogicPuzzle
import com.akynex.logicmix.domain.wordlogic.engine.MechanicPolicy
import com.akynex.logicmix.domain.wordlogic.engine.MechanicType
import com.akynex.logicmix.domain.wordlogic.engine.PuzzleId
import com.akynex.logicmix.domain.wordlogic.progress.WordProgress
import com.akynex.logicmix.domain.wordlogic.progress.WordProgressMigration
import com.akynex.logicmix.core.analytics.GameContext
import com.akynex.logicmix.domain.content.GameCategory
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WordLogicUiState(
    val loading: Boolean = true,
    val puzzles: List<WordLogicPuzzle> = emptyList(),
    val index: Int = 0,
    val game: WordLogicGame? = null,
    val unavailable: Boolean = false,
    val allDone: Boolean = false,
    val xpAwarded: Int = 0,
    /** Stable id of a puzzle of the six new mechanics chosen by the global engine; shown by the mechanic host instead of [game]. */
    val mechanicId: String? = null,
)

@HiltViewModel
class WordLogicViewModel @Inject constructor(
    private val games: CategoryGames,
    private val settings: SettingsRepository,
    private val sfx: SoundEffectsController,
    monetization: com.akynex.logicmix.core.monetization.Monetization,
    private val assignments: com.akynex.logicmix.core.balance.PuzzleAssignments,
) : ViewModel() {
    private val analytics = monetization.newGameAnalytics()
    /** Non-null while hosted by Arcade: the puzzle itself is chosen by PuzzleSelectionEngine for this stage (difficulty included). */
    private val arcade = monetization.arcade.activeFor(com.akynex.logicmix.domain.content.GameCategory.WORD_LOGIC)
    override fun onCleared() { analytics.leave() }

    private val _state = MutableStateFlow(WordLogicUiState())
    val state: StateFlow<WordLogicUiState> = _state.asStateFlow()
    private var startedAt = System.currentTimeMillis()
    private var progress = WordProgress.EMPTY
    /** True after a Career puzzle was solved, so "next" continues the mixed Career (possibly in another category). */
    private var careerPending = false
    private val ids get() = _state.value.puzzles.map { it.id }

    init {
        viewModelScope.launch {
            val lang = ContentLanguage.forInterface(settings.effectiveLanguage().first())
            val resolved = WordLogicPacks.resolve(lang)
            val hasNewContent = MechanicType.entries.any { MechanicPolicy.allows(it, lang) }
            progress = loadProgress()
            _state.value = WordLogicUiState(loading = false, puzzles = resolved.puzzles, unavailable = false)
            openAssigned()
            if (_state.value.allDone && resolved.puzzles.isEmpty() && !hasNewContent) _state.update { it.copy(allDone = false, unavailable = true) }
        }
    }

    private suspend fun openAssigned() {
        val puzzles = _state.value.puzzles
        val assigned = assignments.open(GameCategory.WORD_LOGIC, arcade) as? com.akynex.logicmix.core.balance.Assignment.Puzzle
        val index = assigned?.let { a -> puzzles.indexOfFirst { it.id == a.id } } ?: -1
        if (index < 0) {
            val newId = assigned?.id?.takeIf { PuzzleId.isValid(it) }
            if (newId != null) {
                careerPending = false
                _state.update { it.copy(game = null, mechanicId = newId, allDone = false, unavailable = false, xpAwarded = 0) }
                return
            }
            // Nothing left to assign: "unavailable" only when the language has no Word Logic content at all.
            _state.update { it.copy(index = puzzles.size, game = null, mechanicId = null, allDone = true, unavailable = false, xpAwarded = 0) }
            return
        }
        _state.update { it.copy(mechanicId = null) }
        open(index)
    }

    /** A puzzle of the new mechanics was solved and its XP is recorded: tell the director, exactly once per puzzle. */
    fun mechanicSolved(id: String) {
        if (_state.value.mechanicId != id) return
        gate.finish(viewModelScope, settle = { careerPending = assignments.solved(id, arcade) }) { }
    }

    /** Reads the id-based progress and merges XP-recorded solves into it; safe to run on every start (idempotent, only adds). */
    private suspend fun loadProgress(): WordProgress {
        val migrated = WordProgressMigration.migrate(WordProgress.decode(games.store.text(PROGRESS_KEY)), games.solvedIds())
        games.store.setText(PROGRESS_KEY, migrated.encode())
        return migrated
    }

    private suspend fun open(index: Int) {
        val puzzles = _state.value.puzzles
        val puzzle = puzzles[index]
        val game = WordLogicGame.restore(puzzle, games.store.state(KEY, puzzle.id))
        startedAt = System.currentTimeMillis()
        val ctx = GameContext(GameCategory.WORD_LOGIC, family = puzzle.type.name.lowercase(), mode = "career",
            difficulty = puzzle.difficulty.toString(), levelIndex = index + 1, contentLanguage = puzzle.language.tag)
        analytics.openCategory(ctx)
        analytics.puzzleStarted(puzzle.id, ctx, resumed = game.hintsUsed > 0)
        _state.update { it.copy(index = index, game = game, allDone = false, xpAwarded = 0) }
    }

    private fun persist(game: WordLogicGame) {
        viewModelScope.launch { games.store.saveState(KEY, game.puzzle.id, game.encode()) }
    }

    fun choose(optionId: String) {
        val game = _state.value.game ?: return
        val next = game.choose(optionId)
        if (next === game) return
        sfx.play(Sfx.CARD_SELECT)
        _state.update { it.copy(game = next) }
        if (next.solved) finish(next) else {
            sfx.play(Sfx.WRONG)
            analytics.attemptFailed()
            persist(next)
        }
    }

    fun hint() {
        val game = _state.value.game ?: return
        val next = game.hint()
        if (next === game) return
        sfx.play(Sfx.HINT)
        analytics.hintRequested(); analytics.hintUsed()
        _state.update { it.copy(game = next) }
        persist(next)
    }

    fun restart() {
        val game = _state.value.game ?: return
        if (game.solved) return
        val next = game.restart()
        analytics.restarted()
        _state.update { it.copy(game = next) }
        persist(next)
    }

    private val gate = com.akynex.logicmix.core.balance.CompletionGate()

    private fun finish(game: WordLogicGame) {
        gate.finish(viewModelScope, settle = { careerPending = assignments.solved(game.puzzle.id, arcade) }) {
            games.store.clearState(KEY, game.puzzle.id)
            progress = progress.with(game.puzzle.id)
            games.store.setText(PROGRESS_KEY, progress.encode())
            val result = games.complete(game.puzzle.id, startedAt, game.hintsUsed, GameCategory.WORD_LOGIC, game.puzzle.difficulty.toString())
            _state.update { it.copy(xpAwarded = result.xpAwarded) }
            analytics.completed(result.xpAwarded)
            sfx.play(Sfx.CORRECT)
            if (result.xpAwarded > 0) sfx.play(Sfx.XP_GAIN)
        }
    }

    fun next() {
        gate.next(viewModelScope) {
            if (arcade != null || assignments.next(GameCategory.WORD_LOGIC, careerPending) != null) openAssigned()
        }
    }

    fun playAgain() {
        viewModelScope.launch { openAssigned() }
    }

    private companion object {
        const val KEY = "word_logic"
        const val PROGRESS_KEY = "word_logic.progress.v2"
    }
}
