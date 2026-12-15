package com.akynex.logicmix.feature.visual

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.akynex.logicmix.core.audio.Sfx
import com.akynex.logicmix.core.audio.SoundEffectsController
import com.akynex.logicmix.core.data.CategoryGames
import com.akynex.logicmix.domain.visual.VisualDebugCatalog
import com.akynex.logicmix.domain.visual.VisualGame
import com.akynex.logicmix.domain.visual.VisualTestMech
import com.akynex.logicmix.domain.visual.geo.GeoGame
import com.akynex.logicmix.domain.visual.geo.VisualLevel
import com.akynex.logicmix.domain.visual.dissect.DissectCatalog
import com.akynex.logicmix.domain.visual.dissect.DissectGame
import com.akynex.logicmix.domain.visual.dissect.DissectRules
import com.akynex.logicmix.domain.visual.comp.CompCatalog
import com.akynex.logicmix.domain.visual.comp.CompGame
import com.akynex.logicmix.domain.visual.key.KeyCatalog
import com.akynex.logicmix.domain.visual.key.KeyGame
import com.akynex.logicmix.domain.visual.key.KeyV3Catalog
import com.akynex.logicmix.domain.visual.odd.OddCatalog
import com.akynex.logicmix.domain.visual.odd.OddGame
import com.akynex.logicmix.domain.visual.seq.SeqCatalog
import com.akynex.logicmix.domain.visual.seq.SeqGame
import com.akynex.logicmix.domain.visual.silhouette.SilCatalog
import com.akynex.logicmix.domain.visual.silhouette.SilGame
import com.akynex.logicmix.domain.visual.x.Pt
import com.akynex.logicmix.domain.visual.x.SearchBudget
import com.akynex.logicmix.domain.visual.mosaic.MPt
import com.akynex.logicmix.domain.visual.mosaic.MosaicCatalog
import com.akynex.logicmix.domain.visual.mosaic.MosaicGame
import com.akynex.logicmix.domain.visual.paradox.ParadoxCatalog
import com.akynex.logicmix.domain.visual.paradox.ParadoxGame
import com.akynex.logicmix.domain.visual.place.Cell
import com.akynex.logicmix.domain.visual.place.Interactive
import com.akynex.logicmix.domain.visual.place.NetGame
import com.akynex.logicmix.domain.visual.place.PlaceGame
import com.akynex.logicmix.domain.visual.place.Placement
import com.akynex.logicmix.domain.visual.place.SlideGame
import com.akynex.logicmix.domain.visual.place.VisualMix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.akynex.logicmix.core.analytics.GameContext
import com.akynex.logicmix.domain.content.GameCategory
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VisualTestUi(
    val mech: VisualTestMech? = null,
    val difficulty: Int = 0,
    val tasks: List<VisualDebugCatalog.Entry> = emptyList(),
    val pos: Int = -1,
    val notFound: Boolean = false,
) {
    val current: VisualDebugCatalog.Entry? get() = tasks.getOrNull(pos)
}

data class VisualUiState(
    val loading: Boolean = true,
    val total: Int = VisualMix.total,
    val index: Int = 0,
    val game: VisualGame? = null,
    val geo: GeoGame? = null,
    val place: PlaceGame? = null,
    val slide: SlideGame? = null,
    val net: NetGame? = null,
    /** Area Paradox v2; only ever opened from the debug test panel until the owner approves it for Career/Arcade. */
    val paradox: ParadoxGame? = null,
    /** Stained-glass Mosaic; only ever opened from the debug test panel until the owner approves it for Career/Arcade. */
    val mosaic: MosaicGame? = null,
    /** Dissection v2 (cut, then rearrange true-shape paper pieces); debug test panel only until the owner approves it. */
    val dissect: DissectGame? = null,
    /** Silhouette Assembly v2 (move and turn true-shape pieces onto a silhouette); debug test panel only until the owner approves it. */
    val silhouette: SilGame? = null,
    /** Sequence v2 (four pictures, pick the fifth); debug test panel only until the owner approves it. */
    val seq: SeqGame? = null,
    /** Odd One Out v2 (four figures, pick the odd one); debug test panel only until the owner approves it. */
    val odd: OddGame? = null,
    /** Composition v2 (boolean operations on shapes, pick the result); debug test panel only until the owner approves it. */
    val comp: CompGame? = null,
    /** Keyhole v2 (match the lock outline with a key profile seen from a given side and turned); debug test panel only until the owner approves it. */
    val key: KeyGame? = null,
    val family: com.akynex.logicmix.domain.visual.place.InteractiveFamily? = null,
    val allDone: Boolean = false,
    val xpAwarded: Int = 0,
)

@HiltViewModel
class VisualViewModel @Inject constructor(
    private val games: CategoryGames,
    private val sfx: SoundEffectsController,
    monetization: com.akynex.logicmix.core.monetization.Monetization,
    private val assignments: com.akynex.logicmix.core.balance.PuzzleAssignments,
    handle: androidx.lifecycle.SavedStateHandle,
) : ViewModel() {
    /** Debug builds only: browse the old tasks by index/id. Never touches XP, HP, progress, the director or saves. */
    private val testMode = com.akynex.logicmix.BuildConfig.DEBUG && handle.get<String>("test") != null
    private val analytics = monetization.newGameAnalytics()
    /** Non-null while hosted by Arcade: the puzzle itself is chosen by PuzzleSelectionEngine for this stage (difficulty included). */
    private val arcade = monetization.arcade.activeFor(com.akynex.logicmix.domain.content.GameCategory.VISUAL_LOGIC)
    /** True after a Career puzzle was solved, so "next" continues the mixed Career (possibly in another category). */
    private var careerPending = false
    private val baseCtx = GameContext(GameCategory.VISUAL_LOGIC, mode = "career")
    // Prepares only the immutable definition of the likely next puzzle; activation still goes through PuzzleAssignments.
    private val prefetcher = com.akynex.logicmix.core.perf.Prefetcher(com.akynex.logicmix.core.perf.BoundedCache<String, VisualMix.Level>(2)) { id ->
        VisualMix.indexOfId(id)?.let { VisualMix.levelAt(it) }
    }

    override fun onCleared() { prefetcher.release(); analytics.leave() }

    private val _state = MutableStateFlow(VisualUiState())
    val state: StateFlow<VisualUiState> = _state.asStateFlow()
    private var startedAt = System.currentTimeMillis()

    init { if (!testMode) viewModelScope.launch { openAssigned() } else _state.value = VisualUiState(loading = false) }

    // ---- Debug test mode (same principle as the Word Logic test screen): pick a mechanic, optionally a difficulty or task. ----
    private val _test = MutableStateFlow(VisualTestUi())
    val test: StateFlow<VisualTestUi> = _test.asStateFlow()
    val isTest: Boolean get() = testMode

    fun testSelect(mech: VisualTestMech, difficulty: Int) {
        if (!testMode) return
        val list = VisualDebugCatalog.tasks(mech, difficulty)
        _test.value = VisualTestUi(mech, difficulty, list, if (list.isEmpty()) -1 else 0)
        showTest()
    }

    fun testPick(pos: Int) = testMove(pos)
    fun testStep(delta: Int) = testMove(_test.value.pos + delta)
    fun testRestart() = showTest()

    /** Back to the list of mechanics; nothing stays open. */
    fun testBack() {
        if (!testMode) return
        stopHint()
        _test.value = VisualTestUi()
        _state.value = VisualUiState(loading = false)
    }

    fun testOpenId(text: String) {
        if (!testMode) return
        val hit = VisualDebugCatalog.byId(text)
        if (hit == null) { _test.update { it.copy(notFound = true) }; return }
        val list = VisualDebugCatalog.tasks(hit.mech)
        _test.value = VisualTestUi(hit.mech, 0, list, list.indexOfFirst { it.id == hit.id })
        showTest()
    }

    private fun testMove(pos: Int) {
        val t = _test.value
        if (!testMode || pos !in t.tasks.indices) return
        _test.value = t.copy(pos = pos, notFound = false)
        showTest()
    }

    private fun showTest() {
        val entry = _test.value.current
        if (entry == null) { _state.value = VisualUiState(loading = false); return }
        testJob?.cancel()
        if (entry.mech == VisualTestMech.AreaParadox) { openParadox(entry.index); return }
        if (entry.mech == VisualTestMech.MosaicV2) { openMosaic(entry.index); return }
        if (entry.mech == VisualTestMech.DissectV2) { openDissect(entry.index); return }
        if (entry.mech == VisualTestMech.SilhouetteV2) { openSilhouette(entry.index); return }
        if (entry.mech == VisualTestMech.SequenceV2) { openSequence(entry.index); return }
        if (entry.mech == VisualTestMech.OddV2) { openOdd(entry.index); return }
        if (entry.mech == VisualTestMech.CompositionV2) { openComp(entry.index); return }
        if (entry.mech == VisualTestMech.KeyholeV2) { openKey(entry.index); return }
        if (entry.mech == VisualTestMech.KeyholeV3) { openKeyV3(entry.index); return }
        testJob = viewModelScope.launch { open(entry.index) }
    }

    private var testJob: kotlinx.coroutines.Job? = null

    private fun openParadox(catalogIndex: Int) {
        val puzzle = ParadoxCatalog.all.getOrNull(catalogIndex)
        _state.value = if (puzzle == null) VisualUiState(loading = false) else VisualUiState(loading = false, index = catalogIndex, total = ParadoxCatalog.all.size, paradox = ParadoxGame(puzzle))
    }

    /** Generation (a few hundred ms at most, bounded by attempt count) runs off the main thread and is cached by [MosaicCatalog]. */
    private fun openMosaic(catalogIndex: Int) {
        _state.value = VisualUiState(loading = true)
        testJob = viewModelScope.launch {
            val puzzle = withContext(kotlinx.coroutines.Dispatchers.Default) { runCatching { MosaicCatalog.puzzle(catalogIndex) }.getOrNull() }
            _state.value = if (puzzle == null) VisualUiState(loading = false) else VisualUiState(loading = false, index = catalogIndex, total = MosaicCatalog.specs.size, mosaic = MosaicGame(puzzle))
        }
    }

    // ---- Dissection (test mode only: no saves, XP, HP or director involvement) ----
    private var hintJob: kotlinx.coroutines.Job? = null
    private var hintBudget: SearchBudget? = null

    private fun stopHint() { hintBudget?.cancel(); hintJob?.cancel(); hintJob = null; hintBudget = null }

    /** Building a task (exact geometry, possibly generated by seed) runs off the main thread; [DissectCatalog] keeps a small LRU. */
    private fun openDissect(catalogIndex: Int) {
        stopHint()
        _state.value = VisualUiState(loading = true)
        testJob = viewModelScope.launch {
            val puzzle = withContext(Dispatchers.Default) { runCatching { DissectCatalog.puzzle(catalogIndex) }.getOrNull() }
            _state.value = if (puzzle == null) VisualUiState(loading = false) else VisualUiState(loading = false, index = catalogIndex, total = DissectCatalog.specs.size, dissect = DissectGame.start(puzzle))
        }
    }

    private fun dissectAction(ok: Sfx = Sfx.PUZZLE_MOVE, f: (DissectGame) -> DissectGame?): Boolean {
        val g = _state.value.dissect ?: return false
        stopHint()
        val next = f(g)
        if (next == null) { sfx.play(Sfx.WRONG); return false }
        _state.update { it.copy(dissect = next) }
        sfx.play(if (next.solved && !g.solved) Sfx.CORRECT else ok)
        return true
    }

    fun dissectCut(piece: Int, a: Pt, b: Pt) = dissectAction(Sfx.PUZZLE_PLACE) { it.cut(piece, a, b) }
    fun dissectFinish() { dissectAction { it.finishCutting() } }
    fun dissectBack() { dissectAction { it.backToCutting() } }
    fun dissectUndo() { dissectAction { it.undo() } }
    fun dissectReset() { dissectAction { it.reset() } }
    fun dissectPickUp(piece: Int) { dissectAction { it.pickUp(piece) } }
    fun dissectTurn(piece: Int, rot: Int, flip: Boolean) { dissectAction { it.turn(piece, rot, flip) } }

    /** Snaps to the nearest legal exact placement within [radius] (world units); a miss costs nothing and simply returns the piece to the tray. */
    fun dissectDrop(piece: Int, rot: Int, flip: Boolean, tx: Double, ty: Double, radius: Double): Boolean {
        val g = _state.value.dissect ?: return false
        stopHint()
        val pl = DissectRules.snap(g.puzzle, g.state, piece, rot, flip, tx, ty, radius)
        val next = pl?.let { g.place(piece, it) }
        if (next == null) { sfx.play(Sfx.WRONG); _state.update { it.copy(dissect = g.turn(piece, rot, flip) ?: g) }; return false }
        _state.update { it.copy(dissect = next) }
        sfx.play(if (next.solved) Sfx.CORRECT else Sfx.PUZZLE_PLACE)
        return true
    }

    /** The hint search is bounded and cancellable; any other action cancels it, and nothing is spent unless a hint is actually shown. */
    private fun dissectHint() {
        val g = _state.value.dissect ?: return
        if (g.solved) return
        stopHint()
        val budget = DissectRules.defaultBudget()
        hintBudget = budget
        hintJob = viewModelScope.launch {
            val next = withContext(Dispatchers.Default) { runCatching { g.hint(budget) }.getOrNull() }
            if (next != null && _state.value.dissect === g) {
                if (next.shown != null) sfx.play(Sfx.HINT)
                _state.update { it.copy(dissect = next) }
            }
        }
    }

    // ---- Silhouette Assembly (test mode only: no saves, XP, HP or director involvement) ----
    /** Template import and validation run off the main thread; [SilCatalog] keeps a small LRU. */
    private fun openSilhouette(catalogIndex: Int) {
        stopHint()
        _state.value = VisualUiState(loading = true)
        testJob = viewModelScope.launch {
            val puzzle = withContext(Dispatchers.Default) { runCatching { SilCatalog.puzzle(catalogIndex) }.getOrNull() }
            _state.value = if (puzzle == null) VisualUiState(loading = false) else VisualUiState(loading = false, index = catalogIndex, total = SilCatalog.specs.size, silhouette = SilGame.start(puzzle))
        }
    }

    private fun silAction(ok: Sfx = Sfx.PUZZLE_MOVE, f: (SilGame) -> SilGame?): Boolean {
        val g = _state.value.silhouette ?: return false
        stopHint()
        val next = f(g)
        if (next == null) { sfx.play(Sfx.WRONG); return false }
        _state.update { it.copy(silhouette = next) }
        sfx.play(if (next.solved && !g.solved) Sfx.CORRECT else ok)
        return true
    }

    fun silPlace(piece: Int, x: Double, y: Double) = silAction(Sfx.PUZZLE_PLACE) { it.place(piece, x, y) }
    fun silPick(piece: Int) { silAction { it.pick(piece) } }
    fun silTurn(piece: Int, dir: Int) { silAction { it.turn(piece, dir) } }
    fun silFlip(piece: Int) { silAction { it.flip(piece) } }
    fun silUndo() { silAction { it.undo() } }
    fun silReset() { silAction { it.reset() } }

    /** Hints are cheap, but still run off the main thread with a budget and are cancelled by any other action; nothing is spent unless a hint is shown. */
    private fun silHint() {
        val g = _state.value.silhouette ?: return
        if (g.solved) return
        stopHint()
        val budget = SearchBudget(200_000, 400)
        hintBudget = budget
        hintJob = viewModelScope.launch {
            val next = withContext(Dispatchers.Default) { runCatching { g.hint(budget) }.getOrNull() }
            if (next != null && _state.value.silhouette === g) {
                if (next.shown != null) sfx.play(Sfx.HINT)
                _state.update { it.copy(silhouette = next) }
            }
        }
    }

    // ---- Sequence v2 (test mode only: no saves, XP, HP or director involvement) ----
    /** Task generation is deterministic but not free, so it runs off the main thread under a budget; [SeqCatalog] keeps a small cache. */
    private fun openSequence(catalogIndex: Int) {
        stopHint()
        _state.value = VisualUiState(loading = true)
        testJob = viewModelScope.launch {
            val spec = SeqCatalog.specs.getOrNull(catalogIndex)
            val task = withContext(Dispatchers.Default) { spec?.let { runCatching { SeqCatalog.task(it, SearchBudget(2_000_000, 8_000)) }.getOrNull() } }
            _state.value = if (task == null) VisualUiState(loading = false) else VisualUiState(loading = false, index = catalogIndex, total = SeqCatalog.specs.size, seq = SeqGame.start(task))
        }
    }

    fun seqChoose(option: Int) {
        val g = _state.value.seq ?: return
        val next = g.choose(option)
        if (next == null) { sfx.play(Sfx.WRONG); return }
        _state.update { it.copy(seq = next) }
        sfx.play(if (next.solved) Sfx.CORRECT else Sfx.WRONG)
    }

    private fun seqHint() {
        val g = _state.value.seq ?: return
        val next = g.hint()
        if (next.hintsUsed > g.hintsUsed) sfx.play(Sfx.HINT)
        _state.update { it.copy(seq = next) }
    }

    private fun seqRestart() {
        val g = _state.value.seq ?: return
        _state.update { it.copy(seq = g.restart()) }
    }

    // ---- Odd One Out v2 (test mode only: no saves, XP, HP or director involvement) ----
    /** The generator and the alternative-rule check run off the main thread under a budget; [OddCatalog] keeps a small cache. */
    private fun openOdd(catalogIndex: Int) {
        stopHint()
        _state.value = VisualUiState(loading = true)
        testJob = viewModelScope.launch {
            val spec = OddCatalog.specs.getOrNull(catalogIndex)
            val task = withContext(Dispatchers.Default) { spec?.let { runCatching { OddCatalog.task(it, SearchBudget(2_000_000, 8_000)) }.getOrNull() } }
            _state.value = if (task == null) VisualUiState(loading = false) else VisualUiState(loading = false, index = catalogIndex, total = OddCatalog.specs.size, odd = OddGame.start(task))
        }
    }

    fun oddChoose(option: Int) {
        val g = _state.value.odd ?: return
        val next = g.choose(option)
        if (next == null) { sfx.play(Sfx.WRONG); return }
        _state.update { it.copy(odd = next) }
        sfx.play(if (next.solved) Sfx.CORRECT else Sfx.WRONG)
    }

    private fun oddHint() {
        val g = _state.value.odd ?: return
        val next = g.hint()
        if (next.hintsUsed > g.hintsUsed) sfx.play(Sfx.HINT)
        _state.update { it.copy(odd = next) }
    }

    private fun oddRestart() {
        val g = _state.value.odd ?: return
        _state.update { it.copy(odd = g.restart()) }
    }

    // ---- Composition v2 (test mode only: no saves, XP, HP or director involvement) ----
    /** The generator and the validator run off the main thread under a budget; [CompCatalog] keeps a small cache. */
    private fun openComp(catalogIndex: Int) {
        stopHint()
        _state.value = VisualUiState(loading = true)
        testJob = viewModelScope.launch {
            val spec = CompCatalog.specs.getOrNull(catalogIndex)
            val task = withContext(Dispatchers.Default) { spec?.let { runCatching { CompCatalog.task(it, SearchBudget(60_000, 8_000)) }.getOrNull() } }
            _state.value = if (task == null) VisualUiState(loading = false) else VisualUiState(loading = false, index = catalogIndex, total = CompCatalog.specs.size, comp = CompGame.start(task))
        }
    }

    fun compChoose(option: Int) {
        val g = _state.value.comp ?: return
        val next = g.choose(option)
        if (next == null) { sfx.play(Sfx.WRONG); return }
        _state.update { it.copy(comp = next) }
        sfx.play(if (next.solved) Sfx.CORRECT else Sfx.WRONG)
    }

    private fun compHint() {
        val g = _state.value.comp ?: return
        val next = g.hint()
        if (next.hintsUsed > g.hintsUsed) sfx.play(Sfx.HINT)
        _state.update { it.copy(comp = next) }
    }

    private fun compRestart() {
        val g = _state.value.comp ?: return
        _state.update { it.copy(comp = g.restart()) }
    }

    // ---- Keyhole v2 (test mode only: no saves, XP, HP or director involvement) ----
    /** The generator and the validator run off the main thread under a budget; [KeyCatalog] keeps a small cache. */
    private fun openKey(catalogIndex: Int) {
        stopHint()
        _state.value = VisualUiState(loading = true)
        testJob = viewModelScope.launch {
            val spec = KeyCatalog.specs.getOrNull(catalogIndex)
            val task = withContext(Dispatchers.Default) { spec?.let { runCatching { KeyCatalog.task(it, SearchBudget(60_000, 20_000)) }.getOrNull() } }
            _state.value = if (task == null) VisualUiState(loading = false) else VisualUiState(loading = false, index = catalogIndex, total = KeyCatalog.specs.size, key = KeyGame.start(task))
        }
    }

    /** Keyhole V3 demo tasks; same off-thread generation under a budget, the task is cached in [KeyV3Catalog]. */
    private fun openKeyV3(catalogIndex: Int) {
        stopHint()
        _state.value = VisualUiState(loading = true)
        testJob = viewModelScope.launch {
            val spec = KeyV3Catalog.specs.getOrNull(catalogIndex)
            val task = withContext(Dispatchers.Default) { spec?.let { runCatching { KeyV3Catalog.task(it) }.getOrNull() } }
            _state.value = if (task == null) VisualUiState(loading = false) else VisualUiState(loading = false, index = catalogIndex, total = KeyV3Catalog.specs.size, key = KeyGame.start(task))
        }
    }

    fun keyChoose(option: Int) {
        val g = _state.value.key ?: return
        if (g.lost) return
        val next = g.choose(option)
        if (next == null) { sfx.play(Sfx.WRONG); return }
        _state.update { it.copy(key = next) }
        sfx.play(if (next.solved) Sfx.CORRECT else Sfx.WRONG)
        // The defeat is reached once: choose() refuses every further tap on a lost game, so the replacement is scheduled exactly once.
        if (next.lost) {
            val round = ++keyRound
            val spec = next.task.spec
            testJob = viewModelScope.launch {
                kotlinx.coroutines.delay(1400)
                val task = withContext(Dispatchers.Default) { runCatching { KeyV3Catalog.replacement(spec, round) }.getOrNull() }
                val cur = _state.value
                if (task != null && cur.key?.task === next.task) _state.value = cur.copy(key = KeyGame.start(task))
            }
        }
    }

    private var keyRound = 0

    private fun keyHint() {
        val g = _state.value.key ?: return
        val next = g.hint()
        if (next.hintsUsed > g.hintsUsed) sfx.play(Sfx.HINT)
        _state.update { it.copy(key = next) }
    }

    private fun keyRestart() {
        val g = _state.value.key ?: return
        _state.update { it.copy(key = g.restart()) }
    }

    // ---- Mosaic (test mode only: no saves, XP, HP or director involvement) ----
    /** Returns true when the piece fitted a hole; false sends it back to the tray. */
    fun mosaicPlace(pieceId: Int, at: MPt): Boolean {
        val g = _state.value.mosaic ?: return false
        val next = g.place(pieceId, at)
        if (next == null) { sfx.play(Sfx.WRONG); return false }
        _state.update { it.copy(mosaic = next) }
        sfx.play(if (next.solved) Sfx.CORRECT else Sfx.PUZZLE_PLACE)
        return true
    }

    fun mosaicRotate(pieceId: Int, dir: Int) = mosaicAction { it.rotate(pieceId, dir) }
    fun mosaicUndo() = mosaicAction { it.undo() }
    fun mosaicReset() = mosaicAction { it.reset() }

    private fun mosaicAction(f: (MosaicGame) -> MosaicGame?) {
        val next = f(_state.value.mosaic ?: return) ?: return
        sfx.play(Sfx.PUZZLE_MOVE)
        _state.update { it.copy(mosaic = next) }
    }

    private fun mosaicHint() {
        val next = _state.value.mosaic?.hint() ?: return
        sfx.play(Sfx.HINT)
        _state.update { it.copy(mosaic = next) }
    }

    // ---- Area Paradox v2 (test mode only: no saves, XP, HP or director involvement) ----
    /** Returns true when the piece stayed on the sheet; false sends it back to the tray. */
    fun paradoxPlace(pieceId: Int, p: Placement): Boolean {
        val g = _state.value.paradox ?: return false
        val next = g.place(pieceId, p)
        if (next == null) { sfx.play(Sfx.WRONG); return false }
        _state.update { it.copy(paradox = next) }
        sfx.play(if (next.solved) Sfx.CORRECT else Sfx.PUZZLE_PLACE)
        return true
    }

    fun paradoxLift(pieceId: Int) = paradoxAction { it.remove(pieceId) }
    fun paradoxUndo() = paradoxAction { it.undo() }
    fun paradoxReset() = paradoxAction { it.reset() }

    private fun paradoxAction(f: (ParadoxGame) -> ParadoxGame?) {
        val next = f(_state.value.paradox ?: return) ?: return
        sfx.play(Sfx.PUZZLE_MOVE)
        _state.update { it.copy(paradox = next) }
    }

    private fun paradoxHint() {
        val next = _state.value.paradox?.hint() ?: return
        sfx.play(if (next.solved) Sfx.CORRECT else Sfx.HINT)
        _state.update { it.copy(paradox = next) }
    }

    private fun prefetchNext(currentId: String) {
        viewModelScope.launch(Dispatchers.Default) {
            val next = assignments.peekNext(GameCategory.VISUAL_LOGIC, currentId, assignments.careerSlot(GameCategory.VISUAL_LOGIC)?.id == currentId, arcade) ?: return@launch
            prefetcher.prefetch(viewModelScope, next)
        }
    }

    private suspend fun openAssigned() {
        val assigned = assignments.open(GameCategory.VISUAL_LOGIC, arcade) as? com.akynex.logicmix.core.balance.Assignment.Puzzle
        val index = assigned?.let { VisualMix.indexOfId(it.id) }
        if (index == null) {
            _state.value = VisualUiState(loading = false, index = VisualMix.total, allDone = true)
            return
        }
        open(index)
    }

    private suspend fun open(index: Int) {
        val id = VisualMix.levelId(index)
        val level = (id?.let { prefetcher.get(viewModelScope, it) }) ?: withContext(Dispatchers.Default) { VisualMix.levelAt(index) }
        if (level == null) {
            _state.value = VisualUiState(loading = false, index = VisualMix.total, allDone = true)
            return
        }
        startedAt = System.currentTimeMillis()
        prefetcher.drop(level.id)
        if (!testMode) prefetchNext(level.id)
        val saved = if (testMode) null else games.store.state(KEY, level.id) ?: games.store.state(LEGACY_KEY, level.id)
        if (!testMode) analytics.openCategory(baseCtx)
        val (family, difficulty) = when (level) {
            is VisualMix.Level.Choice -> when (val c = level.level) {
                is VisualLevel.Classic -> "classic" to null
                is VisualLevel.Generated -> c.puzzle.family.name.lowercase() to c.puzzle.difficulty.toString()
            }
            is VisualMix.Level.Hands -> level.puzzle.family.name.lowercase() to level.puzzle.difficulty.toString()
        }
        if (!testMode) analytics.puzzleStarted(level.id, baseCtx.copy(family = family, difficulty = difficulty, levelIndex = index + 1), resumed = saved != null)
        _state.value = when (level) {
            is VisualMix.Level.Choice -> when (val c = level.level) {
                is VisualLevel.Classic -> VisualUiState(loading = false, index = index, game = VisualGame.restore(c.puzzle, saved))
                is VisualLevel.Generated -> VisualUiState(loading = false, index = index, geo = GeoGame.restore(c.puzzle, saved))
            }
            is VisualMix.Level.Hands -> when (val h = level.puzzle) {
                is Interactive.Place -> VisualUiState(loading = false, index = index, family = h.family, place = PlaceGame.restore(h.puzzle, saved))
                is Interactive.Slide -> VisualUiState(loading = false, index = index, family = h.family, slide = SlideGame.restore(h.puzzle, saved))
                is Interactive.Net -> VisualUiState(loading = false, index = index, family = h.family, net = NetGame.restore(h.puzzle, saved))
            }
        }
    }

    private fun save(id: String, raw: String) { if (!testMode) viewModelScope.launch { games.store.saveState(KEY, id, raw) } }

    /** Returns true when the piece stayed on the board; false sends it back to the tray. */
    fun placePiece(pieceId: Int, p: Placement): Boolean {
        val g = _state.value.place ?: return false
        val next = g.place(pieceId, p)
        if (next == null) { sfx.play(Sfx.WRONG); return false } // trying positions costs nothing
        _state.update { it.copy(place = next) }
        sfx.play(Sfx.PUZZLE_PLACE)
        if (next.solved) finish(next.puzzle.id, next.hintsUsed) else save(next.puzzle.id, next.encode())
        return true
    }

    fun liftPiece(pieceId: Int) = placeAction { it.remove(pieceId) }

    fun undoPlace() = placeAction { it.undo() }

    fun resetPlace() = placeAction { it.reset() }

    private fun placeAction(f: (PlaceGame) -> PlaceGame?) {
        val g = _state.value.place ?: return
        val next = f(g) ?: return
        sfx.play(Sfx.PUZZLE_MOVE)
        _state.update { it.copy(place = next) }
        save(next.puzzle.id, next.encode())
    }

    fun slideMove(blockId: Int, dx: Int, dy: Int): Boolean {
        val g = _state.value.slide ?: return false
        val next = g.move(blockId, dx, dy) ?: return false
        _state.update { it.copy(slide = next) }
        sfx.play(Sfx.PUZZLE_MOVE)
        if (next.solved) finish(next.puzzle.id, next.hintsUsed) else save(next.puzzle.id, next.encode())
        return true
    }

    fun slideUndo() = slideAction { it.undo() }

    fun slideReset() = slideAction { it.reset() }

    private fun slideAction(f: (SlideGame) -> SlideGame?) {
        val g = _state.value.slide ?: return
        val next = f(g) ?: return
        sfx.play(Sfx.PUZZLE_MOVE)
        _state.update { it.copy(slide = next) }
        save(next.puzzle.id, next.encode())
    }

    fun netTap(cell: Cell) {
        val g = _state.value.net ?: return
        val next = g.tap(cell)
        if (next == null) {
            if (g.solved) return
            sfx.play(Sfx.WRONG); analytics.attemptFailed()
            val failed = g.failedTap()
            _state.update { it.copy(net = failed) }
            save(failed.puzzle.id, failed.encode())
            return
        }
        _state.update { it.copy(net = next) }
        sfx.play(Sfx.PUZZLE_PLACE)
        finish(next.puzzle.id, next.hintsUsed)
    }

    private fun handsHint() {
        val s = _state.value
        s.place?.let { g -> g.hint()?.let { n -> hinted(); _state.update { it.copy(place = n) }; if (n.solved) finish(n.puzzle.id, n.hintsUsed) else save(n.puzzle.id, n.encode()) } }
        s.slide?.let { g -> g.hint()?.let { n -> hinted(); _state.update { it.copy(slide = n) }; if (n.solved) finish(n.puzzle.id, n.hintsUsed) else save(n.puzzle.id, n.encode()) } }
        s.net?.let { g ->
            // Reveals a correct square by playing it.
            if (g.hintsUsed >= com.akynex.logicmix.domain.hint.HintPolicy.DEFAULT_MAX) return
            val answer = g.validCells().firstOrNull() ?: return
            g.tap(answer)?.let { n -> val h = n.copy(hintsUsed = g.hintsUsed + 1); hinted(); _state.update { it.copy(net = h) }; finish(h.puzzle.id, h.hintsUsed) }
        }
    }

    private fun hinted() { sfx.play(Sfx.HINT); analytics.hintRequested(); analytics.hintUsed() }

    private fun persist(game: VisualGame) {
        if (!testMode) viewModelScope.launch { games.store.saveState(KEY, game.puzzle.id, game.encode()) }
    }

    private fun persist(game: GeoGame) {
        if (!testMode) viewModelScope.launch { games.store.saveState(KEY, game.puzzle.id, game.encode()) }
    }

    fun choose(optionId: String) {
        _state.value.geo?.let { return chooseGeo(it, optionId) }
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
        if (_state.value.paradox != null) return paradoxHint()
        if (_state.value.mosaic != null) return mosaicHint()
        if (_state.value.dissect != null) return dissectHint()
        if (_state.value.silhouette != null) return silHint()
        if (_state.value.seq != null) return seqHint()
        if (_state.value.odd != null) return oddHint()
        if (_state.value.comp != null) return compHint()
        if (_state.value.key != null) return keyHint()
        if (_state.value.family != null) return handsHint()
        _state.value.geo?.let { return hintGeo(it) }
        val game = _state.value.game ?: return
        val next = game.hint()
        if (next === game) return
        sfx.play(Sfx.HINT)
        analytics.hintRequested(); analytics.hintUsed()
        _state.update { it.copy(game = next) }
        persist(next)
    }

    fun restart() {
        _state.value.paradox?.let { return paradoxReset() }
        _state.value.mosaic?.let { return mosaicReset() }
        _state.value.dissect?.let { return dissectReset() }
        _state.value.silhouette?.let { return silReset() }
        _state.value.seq?.let { return seqRestart() }
        _state.value.odd?.let { return oddRestart() }
        _state.value.comp?.let { return compRestart() }
        _state.value.key?.let { return keyRestart() }
        _state.value.place?.let { return resetPlace() }
        _state.value.slide?.let { return slideReset() }
        _state.value.geo?.let { return restartGeo(it) }
        val game = _state.value.game ?: return
        if (game.solved) return
        val next = game.restart()
        analytics.restarted()
        _state.update { it.copy(game = next) }
        persist(next)
    }

    private fun chooseGeo(game: GeoGame, optionId: String) {
        val next = game.choose(optionId)
        if (next === game) return
        sfx.play(Sfx.CARD_SELECT)
        _state.update { it.copy(geo = next) }
        if (next.solved) finish(next.puzzle.id, next.hintsUsed) else {
            sfx.play(Sfx.WRONG)
            analytics.attemptFailed()
            persist(next)
        }
    }

    private fun hintGeo(game: GeoGame) {
        val next = game.hint()
        if (next === game) return
        sfx.play(Sfx.HINT)
        analytics.hintRequested(); analytics.hintUsed()
        _state.update { it.copy(geo = next) }
        persist(next)
    }

    private fun restartGeo(game: GeoGame) {
        if (game.solved) return
        val next = game.restart()
        analytics.restarted()
        _state.update { it.copy(geo = next) }
        persist(next)
    }

    private fun finish(game: VisualGame) = finish(game.puzzle.id, game.hintsUsed)

    private val gate = com.akynex.logicmix.core.balance.CompletionGate()

    private fun finish(puzzleId: String, hintsUsed: Int) {
        if (testMode) { sfx.play(Sfx.CORRECT); return }
        gate.finish(viewModelScope, settle = { careerPending = assignments.solved(puzzleId, arcade) }) {
            games.store.clearState(KEY, puzzleId)
            val result = games.complete(puzzleId, startedAt, hintsUsed, GameCategory.VISUAL_LOGIC)
            _state.update { it.copy(xpAwarded = result.xpAwarded) }
            analytics.completed(result.xpAwarded)
            sfx.play(Sfx.CORRECT)
            if (result.xpAwarded > 0) sfx.play(Sfx.XP_GAIN)
        }
    }

    fun next() {
        if (testMode) { testStep(1); return }
        gate.next(viewModelScope) {
            if (arcade != null || assignments.next(GameCategory.VISUAL_LOGIC, careerPending) != null) openAssigned()
        }
    }

    fun playAgain() {
        if (testMode) { testRestart(); return }
        viewModelScope.launch { openAssigned() }
    }

    private companion object {
        const val KEY = "visual_logic_v2"
        const val LEGACY_KEY = "visual_logic"
    }
}
