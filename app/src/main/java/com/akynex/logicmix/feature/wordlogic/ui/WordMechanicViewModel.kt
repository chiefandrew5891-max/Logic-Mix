package com.akynex.logicmix.feature.wordlogic.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akynex.logicmix.core.audio.Sfx
import com.akynex.logicmix.core.audio.SoundEffectsController
import com.akynex.logicmix.core.data.CategoryGames
import com.akynex.logicmix.core.data.SettingsRepository
import com.akynex.logicmix.core.locale.effectiveLanguage
import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.content.GameCategory
import com.akynex.logicmix.domain.wordlogic.dict.WordDictionary
import com.akynex.logicmix.domain.wordlogic.engine.MechanicType
import com.akynex.logicmix.domain.wordlogic.engine.WordPuzzle
import com.akynex.logicmix.domain.wordlogic.mech.WordLadderPuzzle
import com.akynex.logicmix.domain.wordlogic.play.CompletionSink
import com.akynex.logicmix.domain.wordlogic.play.NoReward
import com.akynex.logicmix.domain.wordlogic.play.WinOnce
import com.akynex.logicmix.domain.wordlogic.play.WordGame
import com.akynex.logicmix.feature.wordlogic.rebus.RebusPlayable
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Why the last action did not (fully) succeed; [tick] changes with every event so the same message can repeat. */
sealed interface Notice {
    val tick: Long
    data class Rejected(val code: String, override val tick: Long) : Notice
    data class WrongTry(override val tick: Long) : Notice
}

data class WordMechanicUi(
    val loading: Boolean = true,
    val debug: Boolean = false,
    val game: WordGame? = null,
    val type: MechanicType = MechanicType.ANCIENT_CIPHER,
    /** Language of the selected pack; null = the universal (language-independent) Ancient Cipher set. */
    val language: ContentLanguage? = null,
    /** 0 = every difficulty. */
    val difficulty: Int = 0,
    val languages: List<ContentLanguage?> = emptyList(),
    val ids: List<String> = emptyList(),
    val index: Int = 0,
    /** The pack for this mechanic/language is not installed or not allowed (zh-CN ladders, zh-CN cryptograms...). */
    val unavailable: Boolean = false,
    val notice: Notice? = null,
    val xpAwarded: Int = 0,
    val ladderDictionary: WordDictionary? = null,
    /** Bumped when the game is replaced from outside the board (open, undo, reset, restore) so input buffers resync. */
    val epoch: Long = 0,
    /** True once the win of a normal (non-debug) puzzle has been recorded (XP written), so the host may report it to the director. */
    val rewarded: Boolean = false,
)

/**
 * One ViewModel for the six new mechanics. The game itself is the single source of truth ([WordGame]); boards only
 * send actions. In debug mode (the Word Logic test screen) nothing is rewarded: no XP, no HP, no achievements, no
 * assignment progress, and a separate save slot is used. The same code opens a puzzle by the stable id given by the
 * global selection engine ([openById]) when Career/Arcade start using the new mechanics (Stage 4D).
 */
@HiltViewModel
class WordMechanicViewModel @Inject constructor(
    private val content: WordContent,
    private val games: CategoryGames,
    private val settings: SettingsRepository,
    private val sfx: SoundEffectsController,
) : ViewModel() {
    private val _state = MutableStateFlow(WordMechanicUi())
    val state: StateFlow<WordMechanicUi> = _state.asStateFlow()

    private val winOnce = WinOnce()
    private var startedAt = System.currentTimeMillis()
    private var tick = 0L
    private val debug get() = _state.value.debug
    private val saveKey get() = if (debug) DEBUG_KEY else KEY
    private val sink: CompletionSink
        get() = if (debug) NoReward else CompletionSink { id, started, hints, difficulty ->
            games.complete(id, started, hints, GameCategory.WORD_LOGIC, difficulty.toString()).xpAwarded
        }

    /** Starts the debug screen on the first mechanic; any pack of the catalog can then be picked. */
    fun enterDebug() {
        if (_state.value.debug) return
        _state.value = WordMechanicUi(debug = true, loading = true)
        viewModelScope.launch { select(MechanicType.ANCIENT_CIPHER, preferredLanguage(MechanicType.ANCIENT_CIPHER), 0) }
    }

    /** Opens the exact puzzle chosen by the global engine; never substitutes another one. */
    fun openById(id: String) {
        viewModelScope.launch {
            val puzzle = withContext(Dispatchers.Default) { content.catalog.find(id) }
            if (puzzle == null) _state.value = WordMechanicUi(loading = false, unavailable = true)
            else open(puzzle, listOf(id), 0, WordMechanicUi(debug = false))
        }
    }

    fun select(type: MechanicType, language: ContentLanguage?, difficulty: Int) {
        viewModelScope.launch {
            val langs = withContext(Dispatchers.Default) { content.catalog.languages(type) }
            val lang = if (language in langs) language else langs.firstOrNull()
            val puzzles = withContext(Dispatchers.Default) {
                content.catalog.playable(type, lang, PlayableAll).filter { difficulty == 0 || it.difficulty == difficulty }
            }
            val base = _state.value.copy(type = type, language = lang, difficulty = difficulty, languages = langs, ids = puzzles.map { it.id }, loading = false)
            if (puzzles.isEmpty()) _state.value = base.copy(game = null, unavailable = true, index = 0, notice = null)
            else open(puzzles.first(), base.ids, 0, base)
        }
    }

    fun openIndex(index: Int) {
        val ids = _state.value.ids
        if (index !in ids.indices) return
        viewModelScope.launch {
            val p = withContext(Dispatchers.Default) { content.catalog.find(ids[index]) } ?: return@launch
            open(p, ids, index, _state.value)
        }
    }

    fun next() = openIndex(_state.value.index + 1)
    fun previous() = openIndex(_state.value.index - 1)

    private suspend fun open(p: WordPuzzle, ids: List<String>, index: Int, base: WordMechanicUi) {
        val dict = (p as? WordLadderPuzzle)?.let { withContext(Dispatchers.Default) { content.dictionaries.get(it.language) } }
        val raw = games.store.state(if (base.debug) DEBUG_KEY else KEY, p.id)
        val game = withContext(Dispatchers.Default) { content.mechanics.restore(p, raw) }
        startedAt = System.currentTimeMillis()
        _state.value = base.copy(
            loading = false, game = game, ids = ids, index = index, unavailable = false, notice = null, xpAwarded = 0,
            ladderDictionary = dict, epoch = base.epoch + 1, type = p.type, language = base.language.takeIf { base.debug } ?: p.language,
        )
    }

    /** Every user action passes through here: action -> domain rules -> new game -> UI state, sound and save. */
    fun act(action: Any) = change { it.act(action) }
    fun undo() { change { it.undo() }; bumpEpoch() }
    fun reset() { change { it.reset() }; bumpEpoch() }
    fun tap() = sfx.play(Sfx.LETTER_SELECT)
    private fun bumpEpoch() = _state.update { it.copy(epoch = it.epoch + 1) }
    private var lastHintAt = 0L

    /** The domain enforces the limit; the debounce only absorbs double taps and duplicated click events. */
    fun hint() {
        val now = System.currentTimeMillis()
        if (now - lastHintAt < HINT_DEBOUNCE_MS) return
        lastHintAt = now
        val used = _state.value.game?.hintsUsed ?: return
        change { it.requestHint() }
        if ((_state.value.game?.hintsUsed ?: used) > used) sfx.play(Sfx.HINT)
    }

    /** Test mode only: starts the current puzzle over with all three hints available again. */
    /** Debug gallery: how many rebus puzzles use each picture concept (all languages). */
    suspend fun rebusUsage(): Map<String, Int> = withContext(Dispatchers.Default) {
        com.akynex.logicmix.feature.wordlogic.rebus.RebusRenderModel.usage(
            ContentLanguage.entries.flatMap { l -> content.catalog.puzzles(MechanicType.REBUS, l).filterIsInstance<com.akynex.logicmix.domain.wordlogic.mech.RebusPuzzle>() },
        )
    }

    fun resetHintsForTest() {
        if (!_state.value.debug) return
        val g = _state.value.game ?: return
        val fresh = content.mechanics.start(g.puzzle)
        _state.update { it.copy(game = fresh, notice = null, epoch = it.epoch + 1) }
        val id = g.puzzle.id
        viewModelScope.launch { games.store.clearState(saveKey, id) }
    }

    /** Debug: throws the in-memory game away and rebuilds it from its own encoded form, like an app restart. */
    fun simulateRestore() {
        val g = _state.value.game ?: return
        val restored = content.mechanics.restore(g.puzzle, g.encode())
        _state.update { it.copy(game = restored, notice = null, epoch = it.epoch + 1) }
    }

    private fun change(f: (WordGame) -> WordGame) {
        val before = _state.value.game ?: return
        val after = f(before)
        if (after === before) return
        // A refused action advances the session revision; a free hint returns the same session and must not look like a refusal.
        val rejected = after.lastRejection.takeIf { after.revision != before.revision }
        val wrong = rejected == null && after.mistakes > before.mistakes
        tick++
        _state.update {
            it.copy(
                game = after,
                notice = when {
                    rejected != null -> Notice.Rejected(rejected, tick)
                    wrong -> Notice.WrongTry(tick)
                    else -> null
                },
            )
        }
        when {
            rejected != null -> sfx.play(Sfx.WORD_INVALID)
            wrong -> sfx.play(Sfx.WRONG)
            !before.solved && after.solved -> sfx.play(Sfx.CORRECT)
            after.state != before.state -> sfx.play(Sfx.PUZZLE_PLACE)
        }
        if (rejected == null) persist(before, after)
    }

    private fun persist(before: WordGame, after: WordGame) {
        val id = after.puzzle.id
        val key = saveKey
        viewModelScope.launch {
            if (after.solved) {
                games.store.clearState(key, id)
                if (!before.solved && winOnce.first(id)) {
                    val xp = sink.solved(id, startedAt, after.hintsUsed, after.puzzle.difficulty)
                    _state.update { it.copy(xpAwarded = xp, rewarded = !it.debug) }
                }
            } else {
                games.store.saveState(key, id, after.encode())
            }
        }
    }

    private suspend fun preferredLanguage(type: MechanicType): ContentLanguage? {
        val ui = ContentLanguage.forInterface(settings.effectiveLanguage().first())
        val langs = withContext(Dispatchers.Default) { content.catalog.languages(type) }
        return if (ui in langs) ui else langs.firstOrNull()
    }

    companion object {
        const val KEY = "wlm"
        const val DEBUG_KEY = "wlm_dbg"
        private const val HINT_DEBOUNCE_MS = 350L
    }
}
