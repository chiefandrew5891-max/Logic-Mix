package com.akynex.logicmix.domain.game.nummech

/** Текст подсказки; ключи отображаются в строковые ресурсы на стороне UI. Подсказка никогда не меняет состояние партии. */
enum class HintKey {
    HW_1, HW_2_FORCED, HW_2_GENERIC, HW_3_ADD, HW_WRONG_1, HW_WRONG_3,
    MZ_1_SUM, MZ_1_INC, MZ_1_EVEN, MZ_1_ODD, MZ_1_MULT, MZ_1_ARITH, MZ_2, MZ_3, MZ_DEAD,
    WJ_1, WJ_2, WJ_3_POUR, WJ_3_FILL, WJ_3_EMPTY, WJ_DEAD,
    BS_1_EQ, BS_1_SUBSET, BS_1_ALL, BS_1_MIN, BS_1_HIDDEN,
    BS_2_LEFT, BS_2_RIGHT, BS_2_ALL, BS_2_MANY, BS_2_HIDDEN, BS_3_LEFT, BS_3_RIGHT, BS_DEAD,
    CC_1, CC_2, CC_2_ONE, CC_3_WEIGH, CC_3_ACCUSE, CC_DEAD,
    HG_1, HG_2, HG_3_FLIP, HG_3_ADVANCE, HG_DEAD,
    BT_1, BT_2, BT_3_GO_PAIR, BT_3_GO_ONE, BT_3_BACK_ONE, BT_3_BACK_PAIR, BT_DEAD,
    MS_1, MS_2, MS_3_LINE, MS_3_PARTIAL, MS_DEAD,
    PY_1, PY_2, PY_3_TOP, PY_3_BOTTOM, PY_3_TRY, PY_DEAD,
    KK_1, KK_2, KK_3_SINGLE, KK_3_COMBO, KK_3_FEW, KK_DUP, KK_DEAD,
    CA_1, CA_2, CA_3_COLUMN, CA_3_CARRY, CA_DEAD,
}

/** [focus] — индексы объектов поля, которые нужно подсветить (острова, клетка лабиринта, сосуды); [dead] — позиция безвыходная. */
data class HintAdvice(val key: HintKey, val args: List<Any> = emptyList(), val focus: List<Int> = emptyList(), val dead: Boolean = false)

object MechHints {
    const val MAX_LEVEL = 3

    /** Подсказка уровня [level] (1..3) для текущей позиции; null — решено или подсказать нечего. Состояние игры не изменяется. */
    fun advise(game: Any, level: Int): HintAdvice? {
        val l = level.coerceIn(1, MAX_LEVEL)
        return when (game) {
            is HashiGame -> if (game.solved) null else hashi(game, l)
            is MazeGame -> if (game.solved) null else maze(game, l)
            is WaterJugsGame -> if (game.solved) null else jugs(game, l)
            is BalanceScalesGame -> if (game.solved) null else scales(game, l)
            is CounterfeitGame -> if (game.solved) null else coins(game, l)
            is HourglassGame -> if (game.solved) null else hourglass(game, l)
            is BridgeGame -> if (game.solved) null else bridge(game, l)
            is MagicGame -> if (game.solved) null else GridHints.magic(game, l)
            is PyramidGame -> if (game.solved) null else GridHints.pyramid(game, l)
            is KakuroGame -> if (game.solved) null else GridHints.kakuro(game, l)
            is CryptGame -> if (game.solved) null else GridHints.crypt(game, l)
            else -> null
        }
    }

    // ---- Hashi ----

    /** Ребро, значение которого точно нужно увеличить: остров с числом 2k и k соседями требует по два моста к каждому. */
    fun hashiForcedEdge(g: HashiGame): Int? {
        for (i in g.def.islands.indices) {
            val inc = g.topo.incident[i]
            if (inc.isNotEmpty() && g.def.islands[i].n == 2 * inc.size) inc.firstOrNull { g.values[it] < 2 && g.apply(it) != null }?.let { return it }
        }
        return null
    }

    private fun hashi(g: HashiGame, level: Int): HintAdvice? {
        val sol = HashiSolver.solve(g.def, g.topo, 1).solution ?: return null
        val wrong = g.values.indices.firstOrNull { g.values[it] > sol[it] }
        if (wrong != null) {
            val e = g.topo.edges[wrong]
            return if (level == 1) HintAdvice(HintKey.HW_WRONG_1, dead = true) else HintAdvice(HintKey.HW_WRONG_3, focus = listOf(e.a, e.b), dead = true)
        }
        return when (level) {
            1 -> HintAdvice(HintKey.HW_1)
            2 -> {
                val i = g.def.islands.indices.firstOrNull { isl ->
                    val inc = g.topo.incident[isl]
                    inc.isNotEmpty() && g.def.islands[isl].n == 2 * inc.size && inc.any { g.values[it] < 2 }
                }
                if (i != null) HintAdvice(HintKey.HW_2_FORCED, listOf(g.def.islands[i].n, g.topo.incident[i].size)) else HintAdvice(HintKey.HW_2_GENERIC)
            }
            else -> {
                val e = hashiForcedEdge(g) ?: g.values.indices.firstOrNull { g.values[it] < sol[it] && g.apply(it) != null } ?: return null
                val ed = g.topo.edges[e]
                HintAdvice(HintKey.HW_3_ADD, focus = listOf(ed.a, ed.b))
            }
        }
    }

    // ---- Number Maze ----

    private fun maze(g: MazeGame, level: Int): HintAdvice? {
        val d = g.def
        val next = MazeSolver.solve(d, g.path, 1).path?.getOrNull(g.path.size)
        if (next == null) return HintAdvice(HintKey.MZ_DEAD, focus = listOf(g.path.last()), dead = true)
        return when (level) {
            1 -> when (d.kind) {
                MazeKind.SUM -> HintAdvice(HintKey.MZ_1_SUM, listOf(d.target - g.state))
                MazeKind.INC -> HintAdvice(HintKey.MZ_1_INC, listOf(g.state))
                MazeKind.PARITY -> HintAdvice(if (g.state == 0) HintKey.MZ_1_EVEN else HintKey.MZ_1_ODD)
                MazeKind.MULT -> HintAdvice(HintKey.MZ_1_MULT)
                MazeKind.ARITH -> HintAdvice(HintKey.MZ_1_ARITH, listOf(g.state, d.target))
            }
            2 -> HintAdvice(HintKey.MZ_2)
            else -> HintAdvice(HintKey.MZ_3, focus = listOf(next))
        }
    }

    // ---- Water Jugs ----

    private fun jugs(g: WaterJugsGame, level: Int): HintAdvice? {
        val d = g.def
        val plan = WaterJugsSolver.solve(d, g.state)
        if (plan == null || (d.maxMoves != null && g.moves + plan.size > d.maxMoves)) return HintAdvice(HintKey.WJ_DEAD, dead = true)
        return when (level) {
            1 -> HintAdvice(HintKey.WJ_1)
            2 -> HintAdvice(HintKey.WJ_2, listOf(d.goal.filterNotNull().joinToString(", ")))
            else -> when (val a = plan.firstOrNull() ?: return null) {
                is JugAction.Pour -> HintAdvice(HintKey.WJ_3_POUR, listOf(d.caps[a.from], d.caps[a.to]), listOf(a.from, a.to))
                is JugAction.Fill -> HintAdvice(HintKey.WJ_3_FILL, listOf(d.caps[a.i]), listOf(a.i))
                is JugAction.Empty -> HintAdvice(HintKey.WJ_3_EMPTY, listOf(d.caps[a.i]), listOf(a.i))
            }
        }
    }

    // ---- Balance Scales ----

    private fun scales(g: BalanceScalesGame, level: Int): HintAdvice? {
        val d = g.def
        val sol = ScaleSolver.solve(d, g.assign)
        if (sol == null) {
            // найти груз, который мешает: после его снятия решение появляется
            val culprit = g.assign.indices.reversed().firstOrNull { i ->
                g.assign[i] != 0 && ScaleSolver.solve(d, g.assign.toMutableList().also { it[i] = 0 }) != null
            }
            return HintAdvice(HintKey.BS_DEAD, listOfNotNull(culprit?.let { d.weights[it] }), dead = true)
        }
        return when (level) {
            1 -> HintAdvice(when (d.kind) {
                ScaleKind.EQUALIZE -> HintKey.BS_1_EQ
                ScaleKind.SUBSET -> HintKey.BS_1_SUBSET
                ScaleKind.USE_ALL -> HintKey.BS_1_ALL
                ScaleKind.MINIMAL -> HintKey.BS_1_MIN
                ScaleKind.HIDDEN -> HintKey.BS_1_HIDDEN
            })
            2 -> {
                val l = ScaleRules.left(d, g.assign); val r = ScaleRules.right(d, g.assign)
                when {
                    d.kind == ScaleKind.HIDDEN -> HintAdvice(HintKey.BS_2_HIDDEN)
                    l > r -> HintAdvice(HintKey.BS_2_LEFT, listOf(l - r))
                    r > l -> HintAdvice(HintKey.BS_2_RIGHT, listOf(r - l))
                    d.kind == ScaleKind.USE_ALL -> HintAdvice(HintKey.BS_2_ALL)
                    d.maxWeights != null && ScaleRules.placed(g.assign) > d.maxWeights -> HintAdvice(HintKey.BS_2_MANY, listOf(d.maxWeights))
                    else -> HintAdvice(HintKey.BS_1_EQ)
                }
            }
            else -> {
                val i = g.assign.indices.firstOrNull { g.assign[it] == 0 && sol[it] != 0 }
                    ?: g.assign.indices.firstOrNull { g.assign[it] != sol[it] } ?: return null
                HintAdvice(if (sol[i] == 1) HintKey.BS_3_LEFT else HintKey.BS_3_RIGHT, listOf(d.weights[i]), listOf(i))
            }
        }
    }

    // ---- Counterfeit Coin ----

    private fun coins(g: CounterfeitGame, level: Int): HintAdvice? {
        if (g.failed) return HintAdvice(HintKey.CC_DEAD, dead = true)
        val act = g.hint()
        if (act == null) return HintAdvice(HintKey.CC_DEAD, dead = true)
        return when (level) {
            1 -> HintAdvice(HintKey.CC_1)
            2 -> if (g.hyps.size == 1) HintAdvice(HintKey.CC_2_ONE) else HintAdvice(HintKey.CC_2, listOf(g.hyps.map { it / 2 }.distinct().size))
            else -> when (act) {
                is CoinAction.Accuse -> HintAdvice(HintKey.CC_3_ACCUSE, listOf(act.coin + 1), listOf(act.coin))
                is CoinAction.Weigh -> HintAdvice(
                    HintKey.CC_3_WEIGH,
                    listOf(act.left.sorted().joinToString(" ") { (it + 1).toString() }, act.right.sorted().joinToString(" ") { (it + 1).toString() }),
                    (act.left + act.right).sorted(),
                )
                else -> null
            }
        }
    }

    // ---- Hourglasses ----

    private fun hourglass(g: HourglassGame, level: Int): HintAdvice? {
        val d = g.def
        val plan = HourglassSolver.solve(d, g.state) ?: return HintAdvice(HintKey.HG_DEAD, dead = true)
        return when (level) {
            1 -> HintAdvice(HintKey.HG_1, listOf(d.target))
            2 -> HintAdvice(HintKey.HG_2, listOf(g.state.time, d.target))
            else -> when (val a = plan.firstOrNull() ?: return null) {
                is HourAction.Flip -> HintAdvice(HintKey.HG_3_FLIP, listOf(d.caps[a.i]), listOf(a.i))
                HourAction.Advance -> HintAdvice(HintKey.HG_3_ADVANCE)
            }
        }
    }

    // ---- Bridge and Torch ----

    private fun bridge(g: BridgeGame, level: Int): HintAdvice? {
        val d = g.def
        val (best, path) = BridgeSolver.solve(d, g.state) ?: return HintAdvice(HintKey.BT_DEAD, dead = true)
        if (g.elapsed + best > d.limit) return HintAdvice(HintKey.BT_DEAD, listOf(g.elapsed, d.limit), dead = true)
        return when (level) {
            1 -> HintAdvice(HintKey.BT_1)
            2 -> HintAdvice(HintKey.BT_2, listOf(g.elapsed, d.limit))
            else -> {
                val mask = path.firstOrNull()?.mask ?: return null
                val who = d.times.indices.filter { mask shr it and 1 == 1 }
                val t = who.map { d.times[it] }
                val back = g.state.torchFar
                val key = when { !back && t.size == 2 -> HintKey.BT_3_GO_PAIR; !back -> HintKey.BT_3_GO_ONE; t.size == 2 -> HintKey.BT_3_BACK_PAIR; else -> HintKey.BT_3_BACK_ONE }
                HintAdvice(key, t, who)
            }
        }
    }
}
