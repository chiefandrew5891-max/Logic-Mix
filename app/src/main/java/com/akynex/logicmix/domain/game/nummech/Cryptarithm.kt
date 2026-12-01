package com.akynex.logicmix.domain.game.nummech

import kotlin.random.Random

/**
 * Символы — индексы 0..symbols-1 (UI сопоставляет им графические значки). Число — список символов, старший разряд первым.
 * Равенство внутренне — сложение terms = result. subtraction=true только меняет запись: result − terms[1..] = terms[0].
 */
data class CryptDef(
    val symbols: Int, val terms: List<List<Int>>, val result: List<Int>, val subtraction: Boolean,
    override val difficulty: Int, override val seed: Long,
) : PuzzleDefinition {
    override val mechanic get() = NumMechanic.CRYPTARITHM
    /** Символы, с которых начинается многозначное число (не могут быть нулём). */
    val leading: Set<Int> get() = (terms + listOf(result)).filter { it.size > 1 }.map { it.first() }.toSet()
}

object CryptRules {
    /** Буква символа в записи задания: A, B, C… */
    fun letter(symbol: Int): String = ('A' + symbol).toString()
    fun num(w: List<Int>, a: Map<Int, Int>): Long { var x = 0L; for (s in w) x = x * 10 + a.getValue(s); return x }
    fun check(d: CryptDef, a: Map<Int, Int>): Boolean {
        if (a.size != d.symbols || a.values.toSet().size != a.size || a.values.any { it !in 0..9 }) return false
        if (d.leading.any { a[it] == 0 }) return false
        return d.terms.sumOf { num(it, a) } == num(d.result, a)
    }
}

object CryptSolver {
    /** Поразрядный перебор от младших разрядов с переносом и ранним отсечением. Возвращает (число решений до limit, первое). */
    fun count(d: CryptDef, fixed: Map<Int, Int> = emptyMap(), limit: Int = 2, budget: SearchBudget = SearchBudget(2_000_000, 2_500)): Pair<Int, Map<Int, Int>?> {
        val width = maxOf(d.result.size, d.terms.maxOf { it.size })
        val a = HashMap<Int, Int>(fixed); val used = BooleanArray(10); fixed.values.forEach { if (used[it]) return 0 to null; used[it] = true }
        var cnt = 0; var first: Map<Int, Int>? = null; var out = false
        val lead = d.leading
        fun symAt(w: List<Int>, col: Int) = if (col < w.size) w[w.size - 1 - col] else -1
        fun column(col: Int, carry: Int, k: () -> Unit) {
            if (col == width) { if (carry == 0) k(); return }
            val syms = (d.terms.map { symAt(it, col) } + symAt(d.result, col)).filter { it >= 0 }.distinct().filter { it !in a }
            fun go(i: Int) {
                if (cnt >= limit || out) return
                if (!budget.tick()) { out = true; return }
                if (i == syms.size) {
                    val s = d.terms.sumOf { t -> symAt(t, col).let { if (it < 0) 0 else a.getValue(it) } } + carry
                    val rs = symAt(d.result, col)
                    val rd = if (rs < 0) 0 else a.getValue(rs)
                    if (s % 10 == rd) column(col + 1, s / 10, k)
                    return
                }
                val sym = syms[i]
                for (x in (if (sym in lead) 1 else 0)..9) {
                    if (used[x]) continue
                    used[x] = true; a[sym] = x
                    go(i + 1)
                    a.remove(sym); used[x] = false
                }
            }
            go(0)
        }
        // фиксированные символы с нулём в старшей позиции недопустимы
        if (fixed.any { it.key in lead && it.value == 0 }) return 0 to null
        column(0, 0) { if (CryptRules.check(d, a)) { if (first == null) first = HashMap(a); cnt++ } }
        return (if (out) -1 else cnt) to first
    }
}

sealed interface CryptAction {
    data class Assign(val symbol: Int, val digit: Int) : CryptAction
    data class Unassign(val symbol: Int) : CryptAction
}

data class CryptGame(val def: CryptDef, val a: Map<Int, Int> = emptyMap(), val history: List<Map<Int, Int>> = emptyList()) : PuzzleGame<CryptAction, CryptGame> {
    override val moves get() = history.size
    override val solved get() = CryptRules.check(def, a)
    /** Свободные цифры для панели. */
    fun freeDigits() = (0..9).filter { it !in a.values }
    override fun apply(action: CryptAction): CryptGame? {
        val n = a.toMutableMap()
        when (action) {
            is CryptAction.Assign -> {
                if (action.symbol !in 0 until def.symbols || action.digit !in 0..9) return null
                if (action.digit == 0 && action.symbol in def.leading) return null // число не может начинаться с нуля
                if (a.entries.any { it.value == action.digit && it.key != action.symbol }) return null
                if (a[action.symbol] == action.digit) return null
                n[action.symbol] = action.digit
            }
            is CryptAction.Unassign -> { if (action.symbol !in a) return null; n.remove(action.symbol) }
        }
        return CryptGame(def, n, history + listOf(a))
    }
    override fun undo() = if (history.isEmpty()) this else CryptGame(def, history.last(), history.dropLast(1))
    override fun reset() = CryptGame(def)
    /** Если назначения совместимы с решением — назначить следующий символ; иначе снять неверное. */
    override fun hint(): CryptAction? {
        if (solved) return null
        val (c, sol) = CryptSolver.count(def, emptyMap(), 1)
        if (c < 1 || sol == null) return null
        a.entries.firstOrNull { sol[it.key] != it.value }?.let { return CryptAction.Unassign(it.key) }
        // сначала символы младших разрядов: они дают наибольше информации о переносах
        val order = (def.terms.map { it.reversed() } + listOf(def.result.reversed())).flatMap { it.withIndex().toList() }.sortedBy { it.index }.map { it.value }.distinct()
        val s = order.firstOrNull { it !in a } ?: return null
        return CryptAction.Assign(s, sol.getValue(s))
    }
    override fun encode() = (history + listOf(a)).joinToString("|") { m -> m.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" } }
    companion object {
        fun restore(def: CryptDef, s: String): CryptGame? = runCatching {
            val l = s.split("|").map { p -> if (p.isEmpty()) emptyMap() else p.split(",").associate { x -> x.split("=").let { it[0].toInt() to it[1].toInt() } } }
            if (l.first().isNotEmpty() || l.any { m -> m.keys.any { it !in 0 until def.symbols } || m.values.any { it !in 0..9 } || m.values.toSet().size != m.size }) return null
            CryptGame(def, l.last(), l.dropLast(1))
        }.getOrNull()
    }
}

object CryptGenerator : PuzzleGenerator<CryptDef> {
    override fun generate(difficulty: Int, seed: Long): CryptDef? {
        val r = Random(seed)
        repeat(6000) {
            val k = when (difficulty) { 1 -> 3; 2 -> 4 + r.nextInt(2); 3 -> 6 + r.nextInt(2); 4 -> 7 + r.nextInt(2); else -> 9 + r.nextInt(2) }
            val digits = (0..9).shuffled(r).take(k)
            val sub = difficulty >= 2 && r.nextInt(4) == 0
            val maxLen = intArrayOf(0, 2, 3, 4, 4, 5)[difficulty.coerceIn(1, 5)]
            val terms = if (difficulty >= 4 && r.nextInt(3) == 0) 3 else 2
            fun rnd(len: Int): Long? {
                var x = 0L
                repeat(len) { i -> val c = digits.filter { it != 0 || i > 0 }; if (c.isEmpty()) return null; x = x * 10 + c[r.nextInt(c.size)] }
                return x
            }
            val ts = List(terms) { rnd(r.nextInt(maxOf(1, maxLen - 1), maxLen + 1)) ?: return@repeat }
            val sum = ts.sum()
            val sumDigits = sum.toString().map { it - '0' }
            // результат должен использовать только выбранные цифры, и все цифры должны быть задействованы
            if (sumDigits.any { it !in digits }) return@repeat
            val used = (ts.flatMap { it.toString().toList() } + sum.toString().toList()).map { it - '0' }.toSet()
            if (used != digits.toSet()) return@repeat
            val map = used.toList().shuffled(r).withIndex().associate { (i, dg) -> dg to i }
            fun enc(x: Long) = x.toString().map { map.getValue(it - '0') }
            val def = CryptDef(used.size, ts.map { enc(it) }, enc(sum), sub, difficulty, seed)
            if (CryptSolver.count(def, emptyMap(), 2).first == 1) return def
        }
        return null
    }
}
