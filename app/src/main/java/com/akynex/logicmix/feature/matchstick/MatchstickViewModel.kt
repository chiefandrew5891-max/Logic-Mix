package com.akynex.logicmix.feature.matchstick

import com.akynex.logicmix.domain.content.GameCategory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.akynex.logicmix.core.audio.Sfx
import com.akynex.logicmix.core.audio.SoundEffectsController
import com.akynex.logicmix.core.data.LocalProfileRepository
import com.akynex.logicmix.core.data.ProgressRepository
import com.akynex.logicmix.domain.game.AttemptOutcome
import com.akynex.logicmix.domain.game.GameMode
import com.akynex.logicmix.domain.matchstick.MatchGame
import com.akynex.logicmix.domain.matchstick.MatchMove
import com.akynex.logicmix.domain.matchstick.FigMove
import com.akynex.logicmix.domain.matchstick.FigureGame
import com.akynex.logicmix.domain.matchstick.ShapeGame
import com.akynex.logicmix.domain.matchstick.MatchLevel
import com.akynex.logicmix.domain.matchstick.MatchLevels
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MatchUiState(
    val game: MatchGame? = null,
    val fig: FigureGame? = null,
    val figHint: FigMove? = null,
    val shape: ShapeGame? = null,
    val shapeHint: FigMove? = null,
    val levelNo: Int = 0,
    val allDone: Boolean = false,
    val hint: MatchMove? = null,
    val noHint: Boolean = false,
    val xpAwarded: Int = 0,
    val startedAt: Long = 0L,
)

@HiltViewModel
class MatchstickViewModel @Inject constructor(
    private val profiles: LocalProfileRepository,
    private val progress: ProgressRepository,
    private val sfx: SoundEffectsController,
    monetization: com.akynex.logicmix.core.monetization.Monetization,
    private val assignments: com.akynex.logicmix.core.balance.PuzzleAssignments,
) : ViewModel() {
    private val analytics = monetization.newGameAnalytics()
    /** Non-null while hosted by Arcade: the task itself is chosen by PuzzleSelectionEngine for this stage (difficulty included). */
    private val arcade = monetization.arcade.activeFor(com.akynex.logicmix.domain.content.GameCategory.MATCHSTICK)
    /** True after a Career task was solved, so "next" continues the mixed Career (possibly in another category). */
    private var careerPending = false
    private val baseCtx = com.akynex.logicmix.core.analytics.GameContext(
        com.akynex.logicmix.domain.content.GameCategory.MATCHSTICK, family = "matchstick", mode = "career")
    override fun onCleared() { analytics.leave() }

    private val profileId = LocalProfileRepository.LOCAL_PROFILE_ID
    private val _state = MutableStateFlow(MatchUiState())
    val state: StateFlow<MatchUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { loadNext() }
    }

    private suspend fun loadNext() {
        profiles.ensureProfile()
        progress.ensureProgress(profileId)
        val assigned = assignments.open(com.akynex.logicmix.domain.content.GameCategory.MATCHSTICK, arcade)
        val position = (assigned as? com.akynex.logicmix.core.balance.Assignment.Puzzle)?.let { MatchLevels.positionOfId(it.id) }
        if (position == null) {
            _state.value = MatchUiState(allDone = true)
            return
        }
        val now = System.currentTimeMillis()
        val (id, family) = when (val level = MatchLevels.levelAt(position)) {
            is MatchLevel.Equation -> {
                _state.value = MatchUiState(game = MatchGame(level.puzzle), levelNo = position + 1, startedAt = now)
                level.puzzle.id to "matchstick"
            }
            is MatchLevel.Figure -> {
                _state.value = MatchUiState(fig = FigureGame(level.puzzle), levelNo = position + 1, startedAt = now)
                level.puzzle.id to "matchstick_${level.puzzle.rule.name.lowercase()}"
            }
            is MatchLevel.Shape -> {
                _state.value = MatchUiState(shape = ShapeGame(level.puzzle), levelNo = position + 1, startedAt = now)
                level.puzzle.id to "matchstick_${level.puzzle.kind.name.lowercase()}"
            }
        }
        analytics.openCategory(baseCtx.copy(family = family))
        analytics.puzzleStarted(id, baseCtx.copy(family = family))
    }

    private val gate = com.akynex.logicmix.core.balance.CompletionGate()

    fun next() {
        gate.next(viewModelScope) {
            if (arcade != null || assignments.next(GameCategory.MATCHSTICK, careerPending) != null) loadNext()
        }
    }

    fun pickUp() = sfx.play(Sfx.MATCHSTICK_PICKUP)

    fun dragMoved() = sfx.play(Sfx.MATCHSTICK_MOVE)

    /** Returns true when the match was actually relocated. */
    fun place(from: Int, to: Int): Boolean {
        val game = _state.value.game ?: return false
        val next = game.move(from, to)
        if (next === game) return false
        _state.update { it.copy(game = next, hint = null, noHint = false) }
        sfx.play(Sfx.MATCHSTICK_PLACE)
        when {
            next.solved -> finish(next)
            next.failed -> { sfx.play(Sfx.WRONG); analytics.attemptFailed() }
        }
        return true
    }

    /** Move or (to < 0) remove a stick of a figure level; true when the figure changed. */
    fun figPlace(from: Int, to: Int): Boolean {
        val game = _state.value.fig ?: return false
        val next = if (to < 0) game.remove(from) else game.move(from, to)
        if (next === game) return false
        _state.update { it.copy(fig = next, figHint = null, noHint = false) }
        sfx.play(Sfx.MATCHSTICK_PLACE)
        when {
            next.solved -> finishFigure(next.puzzle.id, next.hintsUsed)
            next.failed -> { sfx.play(Sfx.WRONG); analytics.attemptFailed() }
        }
        return true
    }

    /** Move a stick of a free-form shape level; true when the shape changed. */
    fun shapePlace(from: Int, to: Int): Boolean {
        val game = _state.value.shape ?: return false
        val next = game.move(from, to)
        if (next === game) return false
        _state.update { it.copy(shape = next, shapeHint = null, noHint = false) }
        sfx.play(Sfx.MATCHSTICK_PLACE)
        when {
            next.solved -> finishFigure(next.puzzle.id, next.hintsUsed)
            next.failed -> { sfx.play(Sfx.WRONG); analytics.attemptFailed() }
        }
        return true
    }

    private fun shapeUpdate(next: ShapeGame, hint: FigMove? = null, noHint: Boolean = false) =
        _state.update { it.copy(shape = next, shapeHint = hint, noHint = noHint) }

    private fun figUpdate(next: FigureGame, hint: FigMove? = null, noHint: Boolean = false) =
        _state.update { it.copy(fig = next, figHint = hint, noHint = noHint) }

    fun undo() {
        _state.value.shape?.let { g ->
            if (g.solved || !g.canUndo) return
            sfx.play(Sfx.BUTTON_TAP)
            shapeUpdate(g.undo())
            return
        }
        _state.value.fig?.let { g ->
            if (g.solved || !g.canUndo) return
            sfx.play(Sfx.BUTTON_TAP)
            figUpdate(g.undo())
            return
        }
        val game = _state.value.game ?: return
        if (game.solved || !game.canUndo) return
        sfx.play(Sfx.BUTTON_TAP)
        _state.update { it.copy(game = game.undo(), hint = null, noHint = false) }
    }

    fun reset() {
        _state.value.shape?.let { g ->
            if (g.solved) return
            sfx.play(Sfx.BUTTON_TAP)
            analytics.restarted()
            shapeUpdate(g.reset())
            return
        }
        _state.value.fig?.let { g ->
            if (g.solved) return
            sfx.play(Sfx.BUTTON_TAP)
            analytics.restarted()
            figUpdate(g.reset())
            return
        }
        val game = _state.value.game ?: return
        if (game.solved) return
        sfx.play(Sfx.BUTTON_TAP)
        analytics.restarted()
        _state.update { it.copy(game = game.reset(), hint = null, noHint = false) }
    }

    fun hint() {
        _state.value.shape?.let { g ->
            if (g.solved) return
            val base = if (g.hintMove() == null) g.reset() else g
            val move = base.hintMove()
            sfx.play(Sfx.HINT)
            analytics.hintRequested()
            if (move == null) { _state.update { it.copy(noHint = true) }; return }
            analytics.hintUsed()
            shapeUpdate(base.withHint(), move)
            return
        }
        _state.value.fig?.let { g ->
            if (g.solved) return
            val base = if (g.hintMove() == null) g.reset() else g
            val move = base.hintMove()
            sfx.play(Sfx.HINT)
            analytics.hintRequested()
            if (move == null) { _state.update { it.copy(noHint = true) }; return }
            analytics.hintUsed()
            figUpdate(base.withHint(), move)
            return
        }
        val game = _state.value.game ?: return
        if (game.solved) return
        // If the player already strayed from every solution, restart from the beginning for the hint.
        val base = if (game.hintMove() == null) game.reset() else game
        val move = base.hintMove()
        sfx.play(Sfx.HINT)
        analytics.hintRequested()
        if (move != null) analytics.hintUsed()
        if (move == null) {
            _state.update { it.copy(noHint = true) }
        } else {
            _state.update { it.copy(game = base.withHint(), hint = move, noHint = false) }
        }
    }

    private fun finishFigure(id: String, hintsUsed: Int) {
        val started = _state.value.startedAt
        gate.finish(viewModelScope, settle = { careerPending = assignments.solved(id, arcade) }) {
            val result = progress.recordAttempt(
                profileId, id, GameMode.CAREER, AttemptOutcome.CORRECT,
                started, System.currentTimeMillis(), hintsUsed, GameCategory.MATCHSTICK,
            )
            _state.update { it.copy(xpAwarded = result.xpAwarded) }
            analytics.completed(result.xpAwarded)
            sfx.play(Sfx.CORRECT)
            if (result.xpAwarded > 0) sfx.play(Sfx.XP_GAIN)
            sfx.play(Sfx.LEVEL_COMPLETE)
        }
    }

    private fun finish(game: MatchGame) {
        val started = _state.value.startedAt
        gate.finish(viewModelScope, settle = { careerPending = assignments.solved(game.puzzle.id, arcade) }) {
            val result = progress.recordAttempt(
                profileId, game.puzzle.id, GameMode.CAREER, AttemptOutcome.CORRECT,
                started, System.currentTimeMillis(), game.hintsUsed, GameCategory.MATCHSTICK,
            )
            _state.update { it.copy(xpAwarded = result.xpAwarded) }
            analytics.completed(result.xpAwarded)
            sfx.play(Sfx.CORRECT)
            if (result.xpAwarded > 0) sfx.play(Sfx.XP_GAIN)
            sfx.play(Sfx.LEVEL_COMPLETE)
        }
    }
}
