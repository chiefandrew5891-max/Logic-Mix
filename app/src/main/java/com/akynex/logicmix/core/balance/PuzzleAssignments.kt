package com.akynex.logicmix.core.balance

import com.akynex.logicmix.core.data.CategoryStore
import com.akynex.logicmix.core.data.LocalProfileRepository
import com.akynex.logicmix.core.data.ProgressRepository
import com.akynex.logicmix.core.data.SettingsRepository
import com.akynex.logicmix.core.locale.effectiveLanguage
import com.akynex.logicmix.domain.arcade.ArcadeStage
import com.akynex.logicmix.domain.balance.BalanceConfig
import com.akynex.logicmix.domain.balance.DirectorState
import com.akynex.logicmix.domain.balance.PuzzleDirector
import com.akynex.logicmix.domain.balance.SelectionContext
import com.akynex.logicmix.domain.balance.SelectionResult
import com.akynex.logicmix.domain.content.CategoryAvailability
import com.akynex.logicmix.domain.content.GameCategory
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Что должен открыть экран категории. Результат единого PuzzleSelectionEngine, а не собственный выбор экрана. */
sealed interface Assignment {
    data class Puzzle(val id: String, val category: GameCategory, val difficulty: Int, val mechanic: String) : Assignment

    /** Нет выбранных и доступных категорий. Жизни, XP и награды не затрагиваются. */
    data object NoCategories : Assignment

    /** Категории есть, но подходящих заданий нет. Жизни, XP и награды не затрагиваются. */
    data object NoContent : Assignment
}

/**
 * Android-обёртка над чистым [PuzzleDirector]: собирает контекст (уровень Career, решённые id, язык, доступность,
 * веса), хранит [DirectorState] в DataStore и сообщает экранам, что открыть. Единая точка выбора заданий для Career,
 * прямого входа в категорию и Arcade.
 */
@Singleton
class PuzzleAssignments @Inject constructor(
    private val store: CategoryStore,
    private val progress: ProgressRepository,
    private val settings: SettingsRepository,
    private val profiles: LocalProfileRepository,
    private val wordContent: com.akynex.logicmix.feature.wordlogic.ui.WordContent,
) {
    private val mutex = Mutex()
    private var cached: DirectorState? = null
    private val _navigate = MutableSharedFlow<GameCategory>(extraBufferCapacity = 1)

    /** Career решил, что следующее задание — в другой категории: хост переходит на её экран. */
    val navigate: SharedFlow<GameCategory> = _navigate.asSharedFlow()

    private suspend fun load(): DirectorState = cached ?: DirectorState.decode(store.text(KEY)).also { cached = it }

    private suspend fun save(state: DirectorState) {
        cached = state
        store.setText(KEY, state.encode())
    }

    private suspend fun context(): SelectionContext {
        val id = LocalProfileRepository.LOCAL_PROFILE_ID
        profiles.ensureProfile()
        progress.ensureProgress(id)
        val language = settings.effectiveLanguage().first()
        val prefs = settings.gameStyle.first()
        val available = CategoryAvailability.arcadeAvailable(language)
        // Отдельной настройки весов в приложении нет: единственные сигналы предпочтений — отмеченные категории.
        val liked = prefs.trainerCategories + listOfNotNull(prefs.preferredCategory)
        val contentLanguage = com.akynex.logicmix.domain.content.ContentLanguage.forInterface(language)
        // First use builds the index (and reads the packs of the active language only); never on the main thread.
        val catalog = withContext(Dispatchers.Default) {
            com.akynex.logicmix.domain.balance.PuzzleCatalogIndex.forLanguage(contentLanguage.tag) + wordContent.selectionRefs(contentLanguage)
        }
        return SelectionContext(
            careerLevel = progress.getProgress(id).level,
            language = contentLanguage.tag,
            available = available,
            solved = progress.solvedPuzzleIds(id).toSet(),
            weights = liked.filter { it in available }.associateWith { BalanceConfig.PREFERRED_WEIGHT },
            catalog = catalog,
        )
    }

    private fun SelectionResult.toAssignment(): Assignment = when (this) {
        is SelectionResult.Picked -> Assignment.Puzzle(ref.id, ref.category, ref.difficulty, ref.mechanic)
        SelectionResult.NoCategories -> Assignment.NoCategories
        SelectionResult.NoContent -> Assignment.NoContent
    }

    /** «Начать игру» / «Продолжить»: смешанный Career. Незавершённое задание возвращается то же самое. */
    suspend fun career(): Assignment = mutex.withLock {
        val (next, result) = PuzzleDirector.career(load(), context())
        save(next)
        result.toAssignment()
    }

    /** Задание для экрана категории: этап Arcade, слот Career или прямой вход в категорию. */
    suspend fun open(category: GameCategory, stage: ArcadeStage?): Assignment = mutex.withLock {
        val ctx = context()
        val (next, result) = if (stage != null) PuzzleDirector.arcade(load(), stage, ctx) else PuzzleDirector.forCategory(load(), category, ctx)
        save(next)
        result.toAssignment()
    }

    /**
     * Read-only forecast of the id that follows [currentId] once it is solved. Runs the pure director on a copy of the
     * state and never saves it, so it cannot change progress, the director slot, XP or HP. Used only for prefetching:
     * a wrong forecast merely wastes one background preparation.
     */
    suspend fun peekNext(category: GameCategory, currentId: String, afterCareer: Boolean, stage: ArcadeStage?): String? = mutex.withLock {
        if (stage != null) return@withLock null // Arcade stage slots are pinned by stage; nothing to predict safely
        val ctx = context().let { it.copy(solved = it.solved + currentId) }
        val after = PuzzleDirector.solved(load(), currentId, ctx.careerLevel)
        val (_, result) = if (afterCareer) PuzzleDirector.career(after, ctx) else PuzzleDirector.forCategory(after, category, ctx)
        (result as? SelectionResult.Picked)?.ref?.takeIf { it.category == category }?.id
    }

    /** Незавершённое задание Career в этой категории (ничего не подбирает и не создаёт), иначе null. */
    suspend fun careerSlot(category: GameCategory): Assignment.Puzzle? = mutex.withLock {
        val slot = load().career.slot?.takeIf { it.category == category } ?: return@withLock null
        Assignment.Puzzle(slot.id, slot.category, slot.difficulty, slot.mechanic)
    }

    /**
     * Экран сообщает о решении после того, как XP уже записан. Возвращает true, если это было задание Career:
     * тогда [next] продолжит смешанный Career, а не останется в категории.
     */
    suspend fun solved(id: String, stage: ArcadeStage?): Boolean = mutex.withLock {
        val state = load()
        val level = progress.getProgress(LocalProfileRepository.LOCAL_PROFILE_ID).level
        val career = state.career.slot?.id == id
        save(if (stage != null) PuzzleDirector.arcadeSolved(state, id) else PuzzleDirector.solved(state, id, level))
        career
    }

    /**
     * Следующее задание после решения. После задания Career выбирает движок; если категория другая, посылает
     * [navigate] и возвращает null — этот экран закрывается. Вне Career остаётся в той же категории.
     */
    suspend fun next(category: GameCategory, afterCareer: Boolean): Assignment? {
        if (!afterCareer) return open(category, null)
        val a = career()
        if (a is Assignment.Puzzle && a.category != category) {
            _navigate.emit(a.category)
            return null
        }
        return a
    }

    private companion object { const val KEY = "puzzle_director.v1" }
}
