package com.akynex.logicmix.domain.game.nummech

import kotlin.random.Random

/** givens[i] — число в фиксированной клетке (row-major) или 0. Нормальный квадрат: числа 1..n². */
data class MagicDef(val n: Int, val givens: List<Int>, val unique: Boolean, override val difficulty: Int, override val seed: Long) : PuzzleDefinition {
    override val mechanic get() = NumMechanic.MAGIC_SQUARE
    val magic get() = n * (n * n + 1) / 2
}

sealed interface MagicAction {
    data class Place(val cell: Int, val tile: Int) : MagicAction
    data class Clear(val cell: Int) : MagicAction
}

object MagicRules {
    fun lines(n: Int): List<List<Int>> = buildList {
        for (i in 0 until n) { add((0 until n).map { i * n + it }); add((0 until n).map { it * n + i }) }
        add((0 until n).map { it * n + it }); add((0 until n).map { it * n + n - 1 - it })
    }
    fun isMagic(n: Int, g: List<Int>): Boolean {
        if (g.sorted() != (1..n * n).toList()) return false
        val m = n * (n * n + 1) / 2
        return lines(n).all { l -> l.sumOf { g[it] } == m }
    }
    fun rowSum(n: Int, g: List<Int>, r: Int) = (0 until n).sumOf { g[r * n + it] }
    fun colSum(n: Int, g: List<Int>, c: Int) = (0 until n).sumOf { g[it * n + c] }

    /** Базовые квадраты: Siamese (нечётные) и шаблон дополнений (4×4). */
    fun base(n: Int, r: Random): List<Int> {
        val g = IntArray(n * n)
        if (n % 2 == 1) {
            // Siamese с произвольным стартом-«серединой» не нужен: преобразования дают разнообразие
            var x = n / 2; var y = 0
            for (k in 1..n * n) {
                g[y * n + x] = k
                val nx = (x + 1) % n; val ny = (y + n - 1) % n
                if (g[ny * n + nx] != 0) { y = (y + 1) % n } else { x = nx; y = ny }
            }
        } else {
            for (i in 0 until n) for (j in 0 until n) {
                val v = i * n + j + 1
                val diag = (i % 4 == j % 4) || ((i % 4) + (j % 4) == 3)
                g[i * n + j] = if (diag) n * n + 1 - v else v
            }
        }
        return g.toList()
    }
    /** Преобразования, сохраняющие магичность: симметрии квадрата и одинаковая перестановка строк и столбцов, коммутирующая с отражением. */
    fun transform(n: Int, g: List<Int>, r: Random): List<Int> {
        var a = g
        repeat(r.nextInt(4)) { a = List(n * n) { a[(n - 1 - it % n) * n + it / n] } }
        if (r.nextBoolean()) a = List(n * n) { a[(it % n) * n + it / n] }
        // перестановка пар (i, n-1-i): меняем местами пары и/или внутри пары
        val pairs = n / 2
        val order = (0 until pairs).shuffled(r)
        val flip = List(pairs) { r.nextBoolean() }
        val perm = IntArray(n) { it }
        for (p in 0 until pairs) {
            val t = order[p]
            perm[p] = if (flip[p]) n - 1 - t else t
            perm[n - 1 - p] = n - 1 - perm[p]
        }
        a = List(n * n) { a[perm[it / n] * n + perm[it % n]] }
        return a
    }
}

object MagicSolver {
    /** Подсчёт решений (до limit) при заданных fixed (0 — пусто) и без повторов чисел. */
    fun count(n: Int, fixed: List<Int>, limit: Int = 2, budget: SearchBudget = SearchBudget(300_000, 2_500)): Pair<Int, List<Int>?> {
        val m = n * (n * n + 1) / 2
        val g = fixed.toMutableList(); val used = BooleanArray(n * n + 1)
        for (v in g) if (v != 0) { if (used[v]) return 0 to null; used[v] = true }
        val empty = g.indices.filter { g[it] == 0 }.sortedBy { lineLoad(n, it) }
        val lines = MagicRules.lines(n); val byCell = Array(n * n) { c -> lines.filter { c in it } }
        var cnt = 0; var first: List<Int>? = null; var out = false
        fun ok(c: Int): Boolean {
            for (l in byCell[c]) {
                var s = 0; var z = 0
                for (x in l) { s += g[x]; if (g[x] == 0) z++ }
                if (z == 0 && s != m) return false
                if (z > 0 && s >= m) return false
                if (z == 1 && m - s > n * n) return false
            }
            return true
        }
        fun rec(i: Int) {
            if (cnt >= limit || out) return
            if (!budget.tick()) { out = true; return }
            if (i == empty.size) { if (MagicRules.isMagic(n, g)) { if (first == null) first = g.toList(); cnt++ }; return }
            val c = empty[i]
            for (v in 1..n * n) {
                if (used[v]) continue
                used[v] = true; g[c] = v
                if (ok(c)) rec(i + 1)
                g[c] = 0; used[v] = false
            }
        }
        if (empty.isEmpty()) return (if (MagicRules.isMagic(n, g)) 1 else 0) to g
        rec(0)
        return (if (out) -1 else cnt) to first
    }
    private fun lineLoad(n: Int, c: Int): Int { val r = c / n; val col = c % n; return -(1 + (if (r == col) 1 else 0) + (if (r + col == n - 1) 1 else 0)) }
}

data class MagicGame(val def: MagicDef, val cells: List<Int> = def.givens, val history: List<List<Int>> = emptyList()) : PuzzleGame<MagicAction, MagicGame> {
    override val moves get() = history.size
    override val solved get() = MagicRules.isMagic(def.n, cells)
    fun fixed(i: Int) = def.givens[i] != 0
    /** Доступные плитки: числа 1..n², ещё не стоящие на поле. */
    fun tiles() = (1..def.n * def.n).filter { it !in cells }
    override fun apply(action: MagicAction): MagicGame? {
        val nc = cells.toMutableList()
        when (action) {
            is MagicAction.Place -> {
                if (action.cell !in cells.indices || fixed(action.cell) || action.tile !in 1..def.n * def.n) return null
                if (action.tile in cells && cells[action.cell] != action.tile) return null
                if (cells[action.cell] == action.tile) return null
                nc[action.cell] = action.tile // заменяет прежнюю плитку; она возвращается в панель
            }
            is MagicAction.Clear -> { if (action.cell !in cells.indices || fixed(action.cell) || cells[action.cell] == 0) return null; nc[action.cell] = 0 }
        }
        return MagicGame(def, nc, history + listOf(cells))
    }
    override fun undo() = if (history.isEmpty()) this else MagicGame(def, history.last(), history.dropLast(1))
    override fun reset() = MagicGame(def)
    /** Если текущая расстановка достраивается — подсказка клетки; иначе предлагается убрать последнюю поставленную плитку. */
    override fun hint(): MagicAction? {
        if (solved) return null
        val (c, s) = MagicSolver.count(def.n, cells, 1)
        if (c >= 1 && s != null) {
            val i = cells.indices.filter { cells[it] == 0 }.minByOrNull { 0 } ?: return null
            return MagicAction.Place(i, s[i])
        }
        val i = cells.indices.lastOrNull { !fixed(it) && cells[it] != 0 } ?: return null
        return MagicAction.Clear(i)
    }
    override fun encode() = (history + listOf(cells)).joinToString("|") { it.joinToString(",") }
    companion object {
        fun restore(def: MagicDef, s: String): MagicGame? = runCatching {
            val l = s.split("|").map { p -> p.split(",").map { it.toInt() } }
            if (l.any { it.size != def.n * def.n } || l.first() != def.givens) return null
            MagicGame(def, l.last(), l.dropLast(1))
        }.getOrNull()
    }
}

/** Ввод с цифровой панели: клавиша 1..n² ставит число в выбранную клетку, 0 очищает её. Чистая функция — одна точка правды для UI и тестов. */
object MagicInput {
    sealed interface Press {
        data class Do(val action: MagicAction) : Press
        data object NoCell : Press
        data object Fixed : Press
        data object AlreadyEmpty : Press
    }
    fun press(game: MagicGame, selected: Int, key: Int): Press = when {
        selected !in game.cells.indices -> Press.NoCell
        game.fixed(selected) -> Press.Fixed
        key == 0 -> if (game.cells[selected] == 0) Press.AlreadyEmpty else Press.Do(MagicAction.Clear(selected))
        else -> Press.Do(MagicAction.Place(selected, key))
    }
}

object MagicGenerator : PuzzleGenerator<MagicDef> {
    override fun generate(difficulty: Int, seed: Long): MagicDef? {
        val r = Random(seed)
        val n = when (difficulty) { 1, 2 -> 3; 3 -> if (r.nextBoolean()) 3 else 4; 4 -> 4; else -> if (r.nextInt(3) == 0) 4 else 5 }
        val target = when (n) { 3 -> if (difficulty == 1) 6 else 4; 4 -> if (difficulty == 3) 10 else 8; else -> 12 + r.nextInt(3) }
        repeat(30) {
            val sol = MagicRules.transform(n, MagicRules.base(n, r), r)
            if (!MagicRules.isMagic(n, sol)) return@repeat
            val g = sol.toMutableList()
            for (c in g.indices.shuffled(r)) {
                if (g.count { it != 0 } <= target) break
                val keep = g[c]; g[c] = 0
                val (cnt, _) = MagicSolver.count(n, g, 2)
                if (cnt != 1) g[c] = keep
            }
            if (g.count { it != 0 } > target + 3 || MagicSolver.count(n, g, 2).first != 1) return@repeat
            return MagicDef(n, g, true, difficulty, seed)
        }
        return null
    }
}
