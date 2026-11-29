package com.akynex.logicmix.domain.game.nummech

import kotlin.random.Random

enum class CoinMode { LIGHT, HEAVY, UNKNOWN }

/** hiddenCoin/hiddenHeavy фиксируются при генерации и не меняются. Гипотеза кодируется как coin*2 + (1 если тяжелее). */
data class CounterfeitDef(
    val n: Int, val mode: CoinMode, val maxWeighings: Int, val hiddenCoin: Int, val hiddenHeavy: Boolean,
    override val difficulty: Int, override val seed: Long,
) : PuzzleDefinition {
    override val mechanic get() = NumMechanic.COUNTERFEIT
    override val dedupKey get() = "cc:$n:$mode:$maxWeighings"
}

sealed interface CoinAction {
    data class Weigh(val left: Set<Int>, val right: Set<Int>) : CoinAction
    /** Предварительная расстановка монет на чашах: не ход, не взвешивание и не меняет гипотезы; только сохраняется с партией. */
    data class Arrange(val left: Set<Int>, val right: Set<Int>) : CoinAction
    data class Mark(val coin: Int) : CoinAction
    /** diff: null для режимов LIGHT/HEAVY; true — тяжелее, false — легче. */
    data class Accuse(val coin: Int, val heavy: Boolean?) : CoinAction
}

object CoinRules {
    fun initial(d: CounterfeitDef): Set<Int> = (0 until d.n).flatMap { c ->
        when (d.mode) { CoinMode.LIGHT -> listOf(c * 2); CoinMode.HEAVY -> listOf(c * 2 + 1); CoinMode.UNKNOWN -> listOf(c * 2, c * 2 + 1) }
    }.toSet()
    /** 1 — левая тяжелее, -1 — правая тяжелее, 0 — равновесие, если истина — гипотеза h. */
    fun outcome(h: Int, left: Set<Int>, right: Set<Int>): Int {
        val c = h / 2; val diff = if (h % 2 == 1) 1 else -1
        return when (c) { in left -> diff; in right -> -diff; else -> 0 }
    }
    fun truth(d: CounterfeitDef) = d.hiddenCoin * 2 + if (d.hiddenHeavy) 1 else 0
    fun validWeighing(d: CounterfeitDef, l: Set<Int>, r: Set<Int>) =
        l.isNotEmpty() && l.size == r.size && l.intersect(r).isEmpty() && (l + r).all { it in 0 until d.n }
}

/** Планировщик по классам монет: U — обе гипотезы живы, L — только «легче», H — только «тяжелее». */
class CoinPlanner(val n: Int) {
    data class Plan(val ul: Int, val ur: Int, val ll: Int, val lr: Int, val hl: Int, val hr: Int)
    private val memo = HashMap<Long, Boolean>()
    private fun key(u: Int, l: Int, h: Int, k: Int) = (((u * 64L + l) * 64 + h) * 16 + k)

    fun can(u: Int, l: Int, h: Int, k: Int): Boolean {
        if (2 * u + l + h <= 1) return true
        if (k == 0) return false
        val kk = key(u, l, h, k)
        memo[kk]?.let { return it }
        val r = plan(u, l, h, k) != null
        memo[kk] = r; return r
    }

    fun plan(u: Int, l: Int, h: Int, k: Int): Plan? {
        val g = n - u - l - h
        for (ul in 0..u) for (ur in 0..u - ul) for (ll in 0..l) for (lr in 0..l - ll) for (hl in 0..h) for (hr in 0..h - hl) {
            val diff = (ul + ll + hl) - (ur + lr + hr)
            if (kotlin.math.abs(diff) > g) continue
            if (ul + ll + hl + ur + lr + hr == 0) continue
            if (can(0, ur + lr, ul + hl, k - 1) && can(0, ul + ll, ur + hr, k - 1) &&
                can(u - ul - ur, l - ll - lr, h - hl - hr, k - 1)) return Plan(ul, ur, ll, lr, hl, hr)
        }
        return null
    }

    fun minWeighings(mode: CoinMode, limit: Int = 5): Int? {
        val (u, l, h) = when (mode) { CoinMode.LIGHT -> Triple(0, n, 0); CoinMode.HEAVY -> Triple(0, 0, n); CoinMode.UNKNOWN -> Triple(n, 0, 0) }
        return (0..limit).firstOrNull { can(u, l, h, it) }
    }
}

data class CounterfeitGame(
    val def: CounterfeitDef, val hyps: Set<Int> = CoinRules.initial(def),
    val weighings: List<Triple<Set<Int>, Set<Int>, Int>> = emptyList(), val excluded: Set<Int> = emptySet(),
    val log: List<String> = emptyList(), val answered: Boolean = false,
    val draft: Pair<Set<Int>, Set<Int>> = emptySet<Int>() to emptySet(),
) : PuzzleGame<CoinAction, CounterfeitGame> {
    override val moves get() = weighings.size
    override val solved get() = answered
    val remaining get() = def.maxWeighings - weighings.size
    /** Взвешивания кончились, а ответ неоднозначен — только Reset. */
    val failed get() = !answered && remaining <= 0 && hyps.size > 1

    override fun apply(action: CoinAction): CounterfeitGame? = when (action) {
        is CoinAction.Weigh -> {
            if (answered || remaining <= 0 || !CoinRules.validWeighing(def, action.left, action.right)) null
            else {
                val res = CoinRules.outcome(CoinRules.truth(def), action.left, action.right)
                copy(hyps = hyps.filter { CoinRules.outcome(it, action.left, action.right) == res }.toSet(),
                    weighings = weighings + Triple(action.left, action.right, res),
                    draft = action.left to action.right,
                    log = log + "w:${action.left.sorted().joinToString(".")}/${action.right.sorted().joinToString(".")}")
            }
        }
        is CoinAction.Arrange ->
            if (answered || action.left.intersect(action.right).isNotEmpty() || (action.left + action.right).any { it !in 0 until def.n } ||
                draft == (action.left to action.right)) null
            else copy(draft = action.left to action.right)
        is CoinAction.Mark ->
            if (answered || action.coin !in 0 until def.n) null
            else copy(excluded = if (action.coin in excluded) excluded - action.coin else excluded + action.coin, log = log + "m:${action.coin}")
        is CoinAction.Accuse -> {
            val heavy = action.heavy ?: (def.mode == CoinMode.HEAVY)
            val code = action.coin * 2 + if (heavy) 1 else 0
            // ответ принимается, только если информация однозначно его подтверждает
            if (answered || action.coin !in 0 until def.n || hyps.size != 1 || hyps.single() != code) null
            else copy(answered = true, log = log + "a:$code")
        }
    }

    /** Отменяется только пометка: взвешивание необратимо и ресурс не возвращается. */
    override fun undo(): CounterfeitGame {
        if (answered || log.isEmpty() || !log.last().startsWith("m:")) return this
        val c = log.last().substring(2).toInt()
        return copy(excluded = if (c in excluded) excluded - c else excluded + c, log = log.dropLast(1))
    }
    override fun reset() = CounterfeitGame(def)

    /** Следующее взвешивание или ответ по текущему множеству гипотез; null — стратегия исчерпана, нужен Reset. */
    override fun hint(): CoinAction? {
        if (answered) return null
        if (hyps.size == 1) { val h = hyps.single(); return CoinAction.Accuse(h / 2, if (def.mode == CoinMode.UNKNOWN) h % 2 == 1 else null) }
        if (remaining <= 0) return null
        val cu = (0 until def.n).filter { c -> (c * 2) in hyps && (c * 2 + 1) in hyps }
        val cl = (0 until def.n).filter { c -> (c * 2) in hyps && (c * 2 + 1) !in hyps }
        val ch = (0 until def.n).filter { c -> (c * 2) !in hyps && (c * 2 + 1) in hyps }
        val gen = (0 until def.n).filter { c -> (c * 2) !in hyps && (c * 2 + 1) !in hyps }
        val p = CoinPlanner(def.n).plan(cu.size, cl.size, ch.size, remaining) ?: return null
        val left = ArrayList<Int>(); val right = ArrayList<Int>()
        left += cu.take(p.ul); right += cu.drop(p.ul).take(p.ur)
        left += cl.take(p.ll); right += cl.drop(p.ll).take(p.lr)
        left += ch.take(p.hl); right += ch.drop(p.hl).take(p.hr)
        var g = 0
        while (left.size < right.size) left += gen[g++]
        while (right.size < left.size) right += gen[g++]
        return CoinAction.Weigh(left.toSet(), right.toSet())
    }

    override fun encode() = log.joinToString(",") +
        if (draft.first.isEmpty() && draft.second.isEmpty()) "" else ";d:${draft.first.sorted().joinToString(".")}/${draft.second.sorted().joinToString(".")}"
    companion object {
        private fun parseSet(x: String): Set<Int>? =
            if (x.isEmpty()) emptySet() else x.split(".").map { it.toIntOrNull() ?: return null }.toSet()
        fun restore(def: CounterfeitDef, s: String): CounterfeitGame? {
            var g = CounterfeitGame(def)
            if (s.isEmpty()) return g
            val parts = s.split(";")
            if (parts.size > 2) return null
            for (p in parts[0].split(",").filter { it.isNotEmpty() }) {
                val a: CoinAction = when {
                    p.startsWith("m:") -> CoinAction.Mark(p.substring(2).toIntOrNull() ?: return null)
                    p.startsWith("a:") -> { val c = p.substring(2).toIntOrNull() ?: return null; CoinAction.Accuse(c / 2, c % 2 == 1) }
                    p.startsWith("w:") -> {
                        val (l, r) = p.substring(2).split("/").also { if (it.size != 2) return null }
                        val ls = parseSet(l) ?: return null; val rs = parseSet(r) ?: return null
                        CoinAction.Weigh(ls, rs)
                    }
                    else -> return null
                }
                g = g.apply(a) ?: return null
            }
            if (parts.size == 2) {
                val d = parts[1].takeIf { it.startsWith("d:") }?.substring(2)?.split("/")?.takeIf { it.size == 2 } ?: return null
                g = g.apply(CoinAction.Arrange(parseSet(d[0]) ?: return null, parseSet(d[1]) ?: return null)) ?: g
            }
            return g
        }
    }
}

object CounterfeitGenerator : PuzzleGenerator<CounterfeitDef> {
    override fun generate(difficulty: Int, seed: Long): CounterfeitDef? {
        val r = Random(seed)
        repeat(40) {
            val (mode, n) = when (difficulty) {
                1 -> (if (r.nextBoolean()) CoinMode.LIGHT else CoinMode.HEAVY) to r.nextInt(3, 5)
                2 -> (if (r.nextBoolean()) CoinMode.LIGHT else CoinMode.HEAVY) to r.nextInt(5, 10)
                3 -> if (r.nextInt(3) == 0) CoinMode.UNKNOWN to r.nextInt(4, 6) else (if (r.nextBoolean()) CoinMode.LIGHT else CoinMode.HEAVY) to r.nextInt(10, 28)
                4 -> CoinMode.UNKNOWN to r.nextInt(5, 11)
                else -> if (r.nextInt(3) == 0) (if (r.nextBoolean()) CoinMode.LIGHT else CoinMode.HEAVY) to r.nextInt(28, 41) else CoinMode.UNKNOWN to r.nextInt(9, 13)
            }
            val k = CoinPlanner(n).minWeighings(mode) ?: return@repeat
            val limit = k + if (difficulty <= 4 && r.nextInt(3) == 0) 1 else 0
            return CounterfeitDef(n, mode, limit, r.nextInt(n), if (mode == CoinMode.UNKNOWN) r.nextBoolean() else mode == CoinMode.HEAVY, difficulty, seed)
        }
        return null
    }
}

/** New (left, right) coin sets after putting coin [c] on [pan] (1 left, 2 right, 0 off the scales); a coin is never on two pans. */
fun coinPlacement(left: Set<Int>, right: Set<Int>, c: Int, pan: Int): Pair<Set<Int>, Set<Int>> =
    (if (pan == 1) left + c else left - c) to (if (pan == 2) right + c else right - c)
