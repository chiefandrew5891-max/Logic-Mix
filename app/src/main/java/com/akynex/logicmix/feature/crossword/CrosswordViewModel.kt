package com.akynex.logicmix.feature.crossword

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.akynex.logicmix.core.audio.Sfx
import com.akynex.logicmix.core.audio.SoundEffectsController
import com.akynex.logicmix.core.data.CategoryGames
import com.akynex.logicmix.core.data.SettingsRepository
import com.akynex.logicmix.core.locale.effectiveLanguage
import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.crossword.CrosswordEntry
import com.akynex.logicmix.domain.crossword.CrosswordGame
import com.akynex.logicmix.domain.crossword.CrosswordCareer
import com.akynex.logicmix.domain.crossword.CrosswordPuzzle
import com.akynex.logicmix.core.analytics.GameContext
import com.akynex.logicmix.domain.content.GameCategory
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class CheckResult { NONE, MISTAKES, OK }

data class CrosswordUiState(
    val loading: Boolean = true,
    val puzzles: List<CrosswordPuzzle> = emptyList(),
    val language: ContentLanguage = ContentLanguage.EN,
    val unsupported: Boolean = false,
    val index: Int = 0,
    val game: CrosswordGame? = null,
    val check: CheckResult = CheckResult.NONE,
    val allDone: Boolean = false,
    val xpAwarded: Int = 0,
)

@HiltViewModel
class CrosswordViewModel @Inject constructor(
    private val games: CategoryGames,
    private val settings: SettingsRepository,
    private val sfx: SoundEffectsController,
    monetization: com.akynex.logicmix.core.monetization.Monetization,
    private val assignments: com.akynex.logicmix.core.balance.PuzzleAssignments,
) : ViewModel() {
    private val analytics = monetization.newGameAnalytics()
    /** Non-null while hosted by Arcade: the puzzle itself is chosen by PuzzleSelectionEngine for this stage (difficulty included). */
    private val arcade = monetization.arcade.activeFor(com.akynex.logicmix.domain.content.GameCategory.MINI_CROSSWORD)
    /** True after a Career puzzle was solved, so "next" continues the mixed Career (possibly in another category). */
    private var careerPending = false
    override fun onCleared() { analytics.leave() }

    private val _state = MutableStateFlow(CrosswordUiState())
    val state: StateFlow<CrosswordUiState> = _state.asStateFlow()
    private var startedAt = System.currentTimeMillis()
    private var key = KEY_PREFIX

    init {
        // The interface language picks the whole pack; progress is stored per language so packs never mix.
        viewModelScope.launch {
            settings.effectiveLanguage().distinctUntilChanged().collect { language ->
                val content = ContentLanguage.forInterface(language)
                val puzzles = withContext(Dispatchers.Default) { CrosswordCareer.forLanguage(content) }
                key = "$KEY_PREFIX${content.tag}"
                _state.value = CrosswordUiState(loading = false, puzzles = puzzles.orEmpty(), language = content, unsupported = puzzles == null)
                if (puzzles != null) open()
            }
        }
    }

    private suspend fun open() {
        val puzzles = _state.value.puzzles
        val assigned = assignments.open(GameCategory.MINI_CROSSWORD, arcade) as? com.akynex.logicmix.core.balance.Assignment.Puzzle
        val index = assigned?.let { a -> puzzles.indexOfFirst { it.id == a.id } } ?: -1
        if (index < 0) {
            _state.update { it.copy(index = puzzles.size, game = null, allDone = true, xpAwarded = 0, check = CheckResult.NONE) }
            return
        }
        val puzzle = puzzles[index]
        val game = CrosswordGame.restore(puzzle, games.store.state(key, puzzle.id))
        startedAt = System.currentTimeMillis()
        val ctx = GameContext(GameCategory.MINI_CROSSWORD, family = "mini_crossword", mode = "career",
            levelIndex = index + 1, contentLanguage = _state.value.language.tag)
        analytics.openCategory(ctx)
        analytics.puzzleStarted(puzzle.id, ctx, resumed = game.hintsUsed > 0)
        _state.update { it.copy(index = index, game = game, allDone = false, xpAwarded = 0, check = CheckResult.NONE) }
    }

    private fun update(sound: Sfx? = null, check: CheckResult = CheckResult.NONE, change: (CrosswordGame) -> CrosswordGame) {
        val game = _state.value.game ?: return
        if (game.solved) return
        val next = change(game)
        if (next == game && check == CheckResult.NONE) return
        sound?.let { sfx.play(it) }
        _state.update { it.copy(game = next, check = check) }
        if (next.solved) finish(next) else viewModelScope.launch { games.store.saveState(key, next.puzzle.id, next.encode()) }
    }

    fun selectCell(cell: Int) = update(Sfx.CARD_SELECT) { it.select(cell) }

    fun selectEntry(entry: CrosswordEntry) = update(Sfx.CARD_SELECT) { it.selectEntry(entry) }

    fun letter(ch: Char) = update(Sfx.LETTER_INPUT) { it.input(ch) }

    fun delete() = update(Sfx.LETTER_DELETE) { it.delete() }

    fun checkWord() = check { it.checkWord() }

    fun checkAll() = check { it.checkAll() }

    private fun check(change: (CrosswordGame) -> CrosswordGame) {
        val game = _state.value.game ?: return
        if (game.solved) return
        val next = change(game)
        val result = if (next.wrong.isEmpty()) CheckResult.OK else CheckResult.MISTAKES
        sfx.play(if (result == CheckResult.OK) Sfx.WORD_FOUND else Sfx.WRONG)
        if (result == CheckResult.MISTAKES) analytics.attemptFailed()
        _state.update { it.copy(game = next, check = result) }
    }

    fun hintLetter() = hint { it.hintLetter() }

    fun hintWord() = hint { it.hintWord() }

    private fun hint(change: (CrosswordGame) -> CrosswordGame) {
        val before = _state.value.game?.takeIf { !it.solved } ?: return
        analytics.hintRequested()
        update(Sfx.HINT, change = change)
        if ((_state.value.game?.hintsUsed ?: 0) > before.hintsUsed) analytics.hintUsed()
    }

    fun restart() {
        val game = _state.value.game ?: return
        if (game.solved) return
        val next = game.restart()
        analytics.restarted()
        _state.update { it.copy(game = next, check = CheckResult.NONE) }
        viewModelScope.launch { games.store.saveState(key, next.puzzle.id, next.encode()) }
    }

    private val gate = com.akynex.logicmix.core.balance.CompletionGate()

    private fun finish(game: CrosswordGame) {
        gate.finish(viewModelScope, settle = { careerPending = assignments.solved(game.puzzle.id, arcade) }) {
            games.store.clearState(key, game.puzzle.id)
            val result = games.complete(game.puzzle.id, startedAt, game.hintsUsed, GameCategory.MINI_CROSSWORD)
            _state.update { it.copy(xpAwarded = result.xpAwarded) }
            analytics.completed(result.xpAwarded)
            sfx.play(Sfx.CORRECT)
            if (result.xpAwarded > 0) sfx.play(Sfx.XP_GAIN)
        }
    }

    fun next() {
        gate.next(viewModelScope) {
            if (arcade != null || assignments.next(GameCategory.MINI_CROSSWORD, careerPending) != null) open()
        }
    }

    fun playAgain() {
        viewModelScope.launch { open() }
    }

    private companion object { const val KEY_PREFIX = "mini_crossword_" }
}
