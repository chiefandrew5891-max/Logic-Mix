package com.akynex.logicmix.domain.game.nummech

enum class HintOutcome { APPLIED, UNDONE, UNAVAILABLE }

/** Игровая сессия без привязки к типу действий: общий слой для ViewModel и контейнера. Поля механики берутся через [TypedSession]. */
interface NumMechSession {
    val definition: PuzzleDefinition
    val solved: Boolean
    val moves: Int
    val canUndo: Boolean
    fun undo()
    fun reset()
    fun encode(): String
    /** Применяет подсказку по текущему состоянию; в тупике откатывает один ход. */
    fun hint(): HintOutcome
}

class TypedSession<A, G : PuzzleGame<A, G>>(override val definition: PuzzleDefinition, private val fresh: () -> G, start: G = fresh()) : NumMechSession {
    var game: G = start
        private set
    override val solved get() = game.solved
    override val moves get() = game.moves
    override val canUndo get() = game.undo() != game
    /** Выполняет действие игрока; false — действие недопустимо или партия уже решена. */
    fun act(action: A): Boolean {
        if (game.solved) return false
        game = game.apply(action) ?: return false
        return true
    }
    override fun undo() { if (!game.solved) game = game.undo() }
    override fun reset() { game = fresh() }
    override fun encode() = game.encode()
    override fun hint(): HintOutcome {
        if (game.solved) return HintOutcome.UNAVAILABLE
        game.hint()?.let { a -> game.apply(a)?.let { game = it; return HintOutcome.APPLIED } }
        if (canUndo) { game = game.undo(); return HintOutcome.UNDONE }
        return HintOutcome.UNAVAILABLE
    }
}

object NumMechSessions {
    /** Открывает сессию; повреждённое сохранение игнорируется (начинается новая партия). */
    fun open(def: PuzzleDefinition, saved: String? = null): NumMechSession? = when (def) {
        is WaterJugsDef -> make(def, saved, { WaterJugsGame(def, def.start) }, { WaterJugsGame.restore(def, it) })
        is BalanceScalesDef -> make(def, saved, { BalanceScalesGame(def) }, { BalanceScalesGame.restore(def, it) })
        is CounterfeitDef -> make(def, saved, { CounterfeitGame(def) }, { CounterfeitGame.restore(def, it) })
        is HourglassDef -> make(def, saved, { HourglassGame(def) }, { HourglassGame.restore(def, it) })
        is BridgeDef -> make(def, saved, { BridgeGame(def) }, { BridgeGame.restore(def, it) })
        is HashiDef -> make(def, saved, { HashiGame(def) }, { HashiGame.restore(def, it) })
        is MagicDef -> make(def, saved, { MagicGame(def) }, { MagicGame.restore(def, it) })
        is PyramidDef -> make(def, saved, { PyramidGame(def) }, { PyramidGame.restore(def, it) })
        is KakuroDef -> make(def, saved, { KakuroGame(def) }, { KakuroGame.restore(def, it) })
        is CryptDef -> make(def, saved, { CryptGame(def) }, { CryptGame.restore(def, it) })
        is MazeDef -> make(def, saved, { MazeGame(def) }, { MazeGame.restore(def, it) })
        else -> null
    }

    private fun <A, G : PuzzleGame<A, G>> make(def: PuzzleDefinition, saved: String?, fresh: () -> G, restore: (String) -> G?): NumMechSession {
        val g = saved?.takeIf { it.isNotEmpty() }?.let { runCatching { restore(it) }.getOrNull() }
        return TypedSession(def, fresh, g ?: fresh())
    }

    fun open(entry: NumMechEntry, saved: String? = null): NumMechSession? = NumMechCatalog.define(entry)?.let { open(it, saved) }
}
