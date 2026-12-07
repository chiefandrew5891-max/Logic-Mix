package com.akynex.logicmix.feature.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.akynex.logicmix.core.audio.Sfx
import com.akynex.logicmix.core.audio.SoundEffectsController
import com.akynex.logicmix.core.data.GameSessionStore
import com.akynex.logicmix.core.data.LocalProfileRepository
import com.akynex.logicmix.core.data.ProgressRepository
import com.akynex.logicmix.domain.game.AttemptOutcome
import com.akynex.logicmix.domain.game.GameMode
import com.akynex.logicmix.domain.game.NumberSequenceEngine
import com.akynex.logicmix.domain.game.numlogic.NumberLogicCareer
import com.akynex.logicmix.domain.game.numlogic.NumberLogicCatalog
import com.akynex.logicmix.domain.game.numlogic.NumberLogicItem
import com.akynex.logicmix.domain.game.nummech.HintAdvice
import com.akynex.logicmix.domain.game.nummech.MechHints
import com.akynex.logicmix.domain.game.nummech.NumMechEntry
import com.akynex.logicmix.domain.game.nummech.NumMechSession
import com.akynex.logicmix.domain.game.nummech.NumMechSessions
import com.akynex.logicmix.R
import com.akynex.logicmix.domain.game.NumberSequencePuzzle
import com.akynex.logicmix.domain.game.SolveResult
import com.akynex.logicmix.core.analytics.GameContext
import com.akynex.logicmix.domain.content.GameCategory
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Feedback { NONE, CORRECT, WRONG, INVALID }

/** Task of one of the new mechanics. [rev] changes after every action so the board recomposes; [notice] is a string resource. */
/**
 * Debug-only test mode of Number Logic: [kind] is "all", "classic" or a mechanic code; [difficulty] 0 means any;
 * [id] is empty when the filter matches nothing; [notFound] marks a failed open-by-id.
 */
data class VisualTestUi(val index: Int, val total: Int, val id: String, val kind: String = "all", val difficulty: Int = 0, val notFound: Boolean = false)

/** [hint] — текущая подсказка-карточка, [hintLevel] — сколько уровней подсказки показано в этой позиции; любое действие игрока их сбрасывает. */
data class MechUi(val entry: NumMechEntry, val session: NumMechSession, val rev: Int = 0, val notice: Int? = null, val hint: HintAdvice? = null, val hintLevel: Int = 0, val hintRev: Int = -1)

data class GameUiState(
    val loading: Boolean = true,
    val finished: Boolean = false,
    val puzzle: NumberSequencePuzzle? = null,
    val mech: MechUi? = null,
    val number: Int = 0,
    val total: Int = 0,
    val hintsUsed: Int = 0,
    val input: String = "",
    val feedback: Feedback = Feedback.NONE,
    val xpAwarded: Int = 0,
    val startedAt: Long = 0L,
    val visualTest: VisualTestUi? = null,
) {
    val solved: Boolean get() = feedback == Feedback.CORRECT
    val shownHints: List<String> get() = puzzle?.hints?.take(hintsUsed).orEmpty()
    val maxHints: Int get() = minOf(MechHints.MAX_LEVEL, puzzle?.hints?.size ?: MechHints.MAX_LEVEL)
    val canUseHint: Boolean get() = puzzle != null && !solved && hintsUsed < maxHints
    val canSubmit: Boolean get() = puzzle != null && !solved && input.isNotBlank()
}

@HiltViewModel
class GameViewModel @Inject constructor(
    private val profiles: LocalProfileRepository,
    private val progress: ProgressRepository,
    private val sessions: GameSessionStore,
    private val sfx: SoundEffectsController,
    monetization: com.akynex.logicmix.core.monetization.Monetization,
    private val assignments: com.akynex.logicmix.core.balance.PuzzleAssignments,
    handle: androidx.lifecycle.SavedStateHandle,
) : ViewModel() {
    private val analytics = monetization.newGameAnalytics()
    /** Non-null while hosted by Arcade: the task itself is chosen by PuzzleSelectionEngine for this stage (difficulty included). */
    private val arcade = monetization.arcade.activeFor(com.akynex.logicmix.domain.content.GameCategory.NUMBER_SEQUENCE)
    /** True after a Career task was solved, so "next" continues the mixed Career (possibly in another category). */
    private var careerPending = false
    private val genericCtx = GameContext(GameCategory.NUMBER_SEQUENCE, mode = "career")
    private fun ctx(family: String, difficulty: Int, id: String) = genericCtx.copy(
        family = family, difficulty = difficulty.toString(),
        levelIndex = NumberLogicCatalog.indexOf(id) + 1, contentLanguage = "en",
    )
    /** One reward claim per loaded task: a repeated completion event (restored board, double tap) cannot pay twice. */
    private var completionClaimed = false

    override fun onCleared() { analytics.leave() }

    private val profileId = LocalProfileRepository.LOCAL_PROFILE_ID
    private val _state = MutableStateFlow(GameUiState())
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    /** Test mode is reached only through the debug route (BuildConfig.DEBUG); it never runs in a release build. */
    private val visualTest = com.akynex.logicmix.BuildConfig.DEBUG && handle.get<String>("test") != null
    private var testIndex = 0
    private var testKind = "all"
    private var testDifficulty = 0
    private var lastHintAt = 0L

    init { if (visualTest) loadTest() else load() }

    private fun testItems(): List<NumberLogicItem> = NumberLogicCatalog.playable(NumMechBoards.ready).filter { it ->
        (testDifficulty == 0 || it.difficulty == testDifficulty) && when (testKind) {
            "all" -> true
            "classic" -> it is NumberLogicItem.Classic
            else -> it is NumberLogicItem.Mech && it.entry.mechanic.code == testKind
        }
    }

    /** Opens test task [testIndex] with a fresh session and a full hint allowance; nothing is stored, no XP, progress or analytics. */
    private fun loadTest(notFound: Boolean = false) {
        val seq = testItems()
        completionClaimed = false
        if (seq.isEmpty()) {
            _state.value = GameUiState(loading = false, visualTest = VisualTestUi(0, 0, "", testKind, testDifficulty, notFound))
            return
        }
        testIndex = testIndex.coerceIn(0, seq.size - 1)
        val item = seq[testIndex]
        val ui = VisualTestUi(testIndex, seq.size, item.id, testKind, testDifficulty, notFound)
        val now = System.currentTimeMillis()
        _state.value = when (item) {
            is NumberLogicItem.Classic -> GameUiState(loading = false, puzzle = NumberLogicCareer.levelAt(item.careerIndex), number = testIndex + 1, total = seq.size, startedAt = now, visualTest = ui)
            is NumberLogicItem.Mech -> {
                val session = NumMechSessions.open(item.entry) ?: return
                GameUiState(loading = false, mech = MechUi(item.entry, session), number = testIndex + 1, total = seq.size, startedAt = now, visualTest = ui)
            }
        }
    }

    fun testStep(delta: Int) {
        if (!visualTest) return
        testIndex = (testIndex + delta).coerceIn(0, (testItems().size - 1).coerceAtLeast(0))
        loadTest()
    }

    fun testRestart() { if (visualTest) loadTest() }

    fun testSelect(kind: String, difficulty: Int) {
        if (!visualTest) return
        testKind = kind; testDifficulty = difficulty; testIndex = 0
        loadTest()
    }

    fun testOpen(id: String) {
        if (!visualTest) return
        val key = id.trim()
        val at = testItems().indexOfFirst { it.id.equals(key, ignoreCase = true) }
        if (at >= 0) { testIndex = at; loadTest(); return }
        // The id may belong to another mechanic or difficulty: widen the filter instead of failing.
        val item = NumberLogicCatalog.playable(NumMechBoards.ready).firstOrNull { it.id.equals(key, ignoreCase = true) }
        if (item == null) { _state.update { st -> st.copy(visualTest = st.visualTest?.copy(notFound = true)) }; return }
        testKind = "all"; testDifficulty = 0
        testIndex = testItems().indexOfFirst { it.id == item.id }
        loadTest()
    }

    private fun load() {
        viewModelScope.launch {
            _state.value = GameUiState(loading = true)
            completionClaimed = false
            profiles.ensureProfile()
            progress.ensureProgress(profileId)
            // Mechanics without a finished board stay in the catalog but are never served.
            val queue = NumberLogicCatalog.playable(NumMechBoards.ready)
            val stored = sessions.session.first()
            val assigned = assignments.open(GameCategory.NUMBER_SEQUENCE, arcade) as? com.akynex.logicmix.core.balance.Assignment.Puzzle
            val item = assigned?.let { a -> queue.firstOrNull { it.id == a.id } }
            val resumed = item?.takeIf { stored?.puzzleId == it.id }
            if (item == null) {
                sessions.clear()
                _state.value = GameUiState(loading = false, finished = true)
                return@launch
            }
            val session = sessions.begin(item.id, System.currentTimeMillis())
            val number = queue.indexOfFirst { it.id == item.id } + 1
            analytics.openCategory(genericCtx)
            when (item) {
                is NumberLogicItem.Classic -> {
                    val puzzle = NumberLogicCareer.levelAt(item.careerIndex)!!
                    analytics.puzzleStarted(puzzle.id, ctx(puzzle.family.name.lowercase(), puzzle.difficulty, puzzle.id), resumed = resumed != null, hints = session.hintsUsed)
                    _state.value = GameUiState(
                        loading = false, puzzle = puzzle, number = number, total = queue.size,
                        hintsUsed = session.hintsUsed.coerceAtMost(minOf(MechHints.MAX_LEVEL, puzzle.hints.size)), startedAt = session.startedAt,
                    )
                }
                is NumberLogicItem.Mech -> {
                    val saved = session.state.takeIf { resumed != null }
                    val mechSession = NumMechSessions.open(item.entry, saved)
                    if (mechSession == null) { // cannot happen for catalog entries; never show a broken screen
                        sessions.clear()
                        _state.value = GameUiState(loading = false, finished = true)
                        return@launch
                    }
                    analytics.puzzleStarted(item.id, ctx(item.entry.mechanic.code, item.entry.difficulty, item.id), resumed = resumed != null, hints = session.hintsUsed)
                    val used = session.hintsUsed.coerceAtMost(MechHints.MAX_LEVEL)
                    // a resumed task shows its last hint again (recomputed for the restored position, never charged twice)
                    val again = if (used > 0 && !mechSession.solved) mechSession.advise(used) else null
                    _state.value = GameUiState(
                        loading = false, mech = MechUi(item.entry, mechSession, hint = again, hintLevel = if (again?.dead == true) 0 else used, hintRev = 0),
                        number = number, total = queue.size, hintsUsed = used, startedAt = session.startedAt,
                    )
                    if (mechSession.solved) claimMech(item.entry, session.hintsUsed, session.startedAt)
                }
            }
        }
    }

    // ---- new mechanics ----

    private fun bump(notice: Int? = null) = _state.update { st -> st.mech?.let { st.copy(mech = it.copy(rev = it.rev + 1, notice = notice)) } ?: st }

    private fun saveMech() {
        val s = _state.value.mech ?: return
        if (visualTest) return
        val enc = s.session.encode()
        viewModelScope.launch { sessions.setState(s.entry.id, enc) }
    }

    /** Runs a player action on the board; rejected actions play the error sound and change nothing. */
    fun mechAct(block: (NumMechSession) -> Boolean) {
        val s = _state.value
        val m = s.mech ?: return
        if (s.solved || completionClaimed) return
        if (!block(m.session)) { sfx.play(Sfx.WRONG); return }
        sfx.play(Sfx.PUZZLE_PLACE)
        bump(); saveMech(); afterMechChange()
    }

    fun mechUndo() {
        val s = _state.value; val m = s.mech ?: return
        if (s.solved || !m.session.canUndo) return
        sfx.play(Sfx.BUTTON_TAP); m.session.undo(); bump(); saveMech()
    }

    /** Clears the board; the hint counter is kept so a restart cannot win back the no-hint bonus. */
    fun mechReset() {
        val s = _state.value; val m = s.mech ?: return
        if (s.solved) return
        sfx.play(Sfx.BUTTON_TAP); if (!visualTest) analytics.restarted(); m.session.reset(); bump(); saveMech()
    }

    /**
     * Подсказка следующего уровня (1..3) для текущей позиции; игровое состояние она не меняет. Лимит — три на задание,
     * счётчик растёт только после того, как подсказка вычислена и опубликована в состоянии. «Тупик» и отсутствие подсказки лимит не тратят.
     */
    fun mechHint() {
        val now = System.currentTimeMillis()
        if (now - lastHintAt < HINT_DEBOUNCE_MS) return
        lastHintAt = now
        val s = _state.value; val m = s.mech ?: return
        if (s.solved || completionClaimed || s.hintsUsed >= MechHints.MAX_LEVEL) return
        val level = s.hintsUsed + 1
        val advice = m.session.advise(level)
        if (advice == null) { bump(R.string.nm_hint_none); return }
        if (advice.dead) {
            _state.update { st -> st.copy(mech = st.mech?.copy(rev = m.rev + 1, notice = null, hint = advice, hintLevel = s.hintsUsed, hintRev = m.rev + 1)) }
            return
        }
        sfx.play(Sfx.HINT)
        if (!visualTest) { analytics.hintRequested(); analytics.hintUsed() }
        val used = level
        _state.update { st -> st.copy(hintsUsed = used, mech = st.mech?.copy(rev = m.rev + 1, notice = null, hint = advice, hintLevel = level, hintRev = m.rev + 1)) }
        if (!visualTest) viewModelScope.launch { sessions.setHintsUsed(m.entry.id, used) }
    }

    private fun afterMechChange() {
        val st = _state.value; val m = st.mech ?: return
        if (m.session.solved) claimMech(m.entry, st.hintsUsed, st.startedAt)
    }

    private fun claimMech(entry: NumMechEntry, hints: Int, startedAt: Long) {
        if (completionClaimed) return
        completionClaimed = true
        sfx.play(Sfx.CORRECT)
        _state.update { it.copy(feedback = Feedback.CORRECT) }
        if (visualTest) { sfx.play(Sfx.LEVEL_COMPLETE); return } // test runs never pay XP or touch progress
        gate.finish(viewModelScope) {
            val result = progress.recordAttempt(
                profileId, entry.id, GameMode.CAREER, AttemptOutcome.CORRECT,
                startedAt, System.currentTimeMillis(), hints,
                GameCategory.NUMBER_SEQUENCE, entry.difficulty.toString(),
            )
            sessions.clear()
            careerPending = assignments.solved(entry.id, arcade)
            _state.update { it.copy(xpAwarded = result.xpAwarded) }
            analytics.completed(result.xpAwarded)
            if (result.xpAwarded > 0) sfx.play(Sfx.XP_GAIN)
            sfx.play(Sfx.LEVEL_COMPLETE)
        }
    }

    fun onInput(text: String) {
        val before = _state.value
        if (before.solved) return
        val accepted = text.take(MAX_INPUT)
        // One click per digit actually added; deleting or rejected input stays silent.
        if (accepted.length > before.input.length && accepted.last().isDigit()) sfx.play(Sfx.NUMBER_INPUT)
        else if (accepted.length < before.input.length) sfx.play(Sfx.NUMBER_DELETE)
        _state.update { if (it.solved) it else it.copy(input = accepted, feedback = Feedback.NONE) }
    }

    fun useHint() {
        val s = _state.value
        val puzzle = s.puzzle ?: return
        val now = System.currentTimeMillis()
        if (now - lastHintAt < HINT_DEBOUNCE_MS) return
        lastHintAt = now
        if (!s.canUseHint) return
        val used = s.hintsUsed + 1
        sfx.play(Sfx.HINT)
        if (!visualTest) { analytics.hintRequested(); analytics.hintUsed() }
        _state.update { it.copy(hintsUsed = used) }
        if (!visualTest) viewModelScope.launch { sessions.setHintsUsed(puzzle.id, used) }
    }

    fun submit() {
        val s = _state.value
        val puzzle = s.puzzle ?: return
        if (!s.canSubmit) return
        when (NumberSequenceEngine.checkAnswer(puzzle, s.input)) {
            SolveResult.InvalidInput -> _state.update { it.copy(feedback = Feedback.INVALID) }
            SolveResult.Incorrect -> {
                sfx.play(Sfx.WRONG)
                _state.update { it.copy(feedback = Feedback.WRONG) }
                if (!visualTest) { analytics.attemptFailed(); record(puzzle, s, AttemptOutcome.INCORRECT) }
            }
            SolveResult.Correct -> {
                // Lock the screen immediately so a double tap cannot submit twice.
                sfx.play(Sfx.CORRECT)
                _state.update { it.copy(feedback = Feedback.CORRECT) }
                if (visualTest) { sfx.play(Sfx.LEVEL_COMPLETE); return } // test runs never pay XP or touch progress
                gate.finish(viewModelScope) {
                    val result = progress.recordAttempt(
                        profileId, puzzle.id, GameMode.CAREER, AttemptOutcome.CORRECT,
                        s.startedAt, System.currentTimeMillis(), s.hintsUsed,
                        GameCategory.NUMBER_SEQUENCE, puzzle.difficulty.toString(),
                    )
                    sessions.clear()
                    careerPending = assignments.solved(puzzle.id, arcade)
                    _state.update { it.copy(xpAwarded = result.xpAwarded) }
                    analytics.completed(result.xpAwarded)
                    if (result.xpAwarded > 0) sfx.play(Sfx.XP_GAIN)
                    sfx.play(Sfx.LEVEL_COMPLETE)
                }
            }
        }
    }

    private val gate = com.akynex.logicmix.core.balance.CompletionGate()

    fun next() {
        if (visualTest) { testStep(1); return }
        if (!_state.value.solved) return
        gate.next(viewModelScope) {
            if (arcade != null || assignments.next(GameCategory.NUMBER_SEQUENCE, careerPending) != null) load()
        }
    }

    /** Clears this attempt's input and feedback. The hint counter is kept so a restart cannot win back the no-hint bonus. */
    fun restart() {
        if (_state.value.solved || _state.value.puzzle == null) return
        sfx.play(Sfx.BUTTON_TAP)
        if (!visualTest) analytics.restarted()
        _state.update { it.copy(input = "", feedback = Feedback.NONE) }
    }

    private fun record(puzzle: NumberSequencePuzzle, s: GameUiState, outcome: AttemptOutcome) {
        viewModelScope.launch {
            progress.recordAttempt(profileId, puzzle.id, GameMode.CAREER, outcome, s.startedAt, System.currentTimeMillis(), s.hintsUsed)
        }
    }

    private companion object {
        const val MAX_INPUT = 12
        const val HINT_DEBOUNCE_MS = 350L
    }
}
