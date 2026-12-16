package com.akynex.logicmix.domain.visual.place

import com.akynex.logicmix.domain.visual.geo.VisualCareer
import com.akynex.logicmix.domain.visual.geo.VisualLevel
import kotlin.random.Random

enum class InteractiveFamily(val place: PlaceFamily?) {
    POLYOMINO(PlaceFamily.POLYOMINO), DISSECTION(PlaceFamily.DISSECTION), MOSAIC(PlaceFamily.MOSAIC),
    HEX(PlaceFamily.HEX), PARADOX(PlaceFamily.PARADOX), RUSH_HOUR(null), KLOTSKI(null), CUBE_NET(null);
}

sealed interface Interactive {
    val id: String
    val family: InteractiveFamily
    val difficulty: Int
    data class Place(val puzzle: PlacePuzzle, override val family: InteractiveFamily) : Interactive { override val id get() = puzzle.id; override val difficulty get() = puzzle.difficulty }
    data class Slide(val puzzle: SlidePuzzle, override val family: InteractiveFamily) : Interactive { override val id get() = puzzle.id; override val difficulty get() = puzzle.difficulty }
    data class Net(val puzzle: NetPuzzle) : Interactive { override val id get() = puzzle.id; override val family get() = InteractiveFamily.CUBE_NET; override val difficulty get() = puzzle.difficulty }
}

/**
 * The Visual Logic level sequence: about 70% interactive puzzles and 30% classic or generated choice puzzles.
 * The first levels already alternate, interactive families rotate in shuffled rounds without repeating back to back,
 * and difficulty grows with the round. Choice levels keep their old ids (vl-*, vg-*); interactive ones are vi-###.
 */
object VisualMix {
    const val ROUNDS = 30
    private const val LEGACY_SLOTS = 9
    // The original 9 family slots; the retired Silhouette slot stays empty so surviving vi-### ids and seeds never change.
    private val legacyFamilies: List<InteractiveFamily?> = listOf(
        InteractiveFamily.POLYOMINO, null, InteractiveFamily.DISSECTION, InteractiveFamily.MOSAIC, InteractiveFamily.HEX,
        InteractiveFamily.PARADOX, InteractiveFamily.RUSH_HOUR, InteractiveFamily.KLOTSKI, InteractiveFamily.CUBE_NET,
    )
    private const val PATTERN = "ICIICIIICI" // 7 interactive, 3 choice per ten levels

    private val interactiveOrder: List<InteractiveFamily?> by lazy {
        val out = mutableListOf<InteractiveFamily?>()
        for (r in 0 until ROUNDS) {
            var round = legacyFamilies.shuffled(Random(0x1A7E_0000L + r))
            if (out.isNotEmpty() && round.first() == out.last()) round = round.drop(1) + round.first()
            out += round
        }
        out
    }

    /** Stable ordinals (0-based, as in vi-###) of the interactive puzzles that still exist, in play order. */
    private val live: IntArray by lazy {
        val out = ArrayList<Int>()
        for (r in 0 until ROUNDS) {
            var idx = (r * LEGACY_SLOTS until (r + 1) * LEGACY_SLOTS).filter { interactiveOrder[it] != null }
            // Dropping the retired slot can put the same family at a round seam; rotate the round so it never repeats.
            if (out.isNotEmpty() && interactiveOrder[idx.first()] == interactiveOrder[out.last()]) idx = idx.drop(1) + idx.first()
            out += idx
        }
        out.toIntArray()
    }

    val interactiveCount: Int get() = live.size

    /** Slot i is either a stable interactive ordinal (>= 0) or a choice index encoded as -(choiceIndex + 1). */
    private val slots: IntArray by lazy {
        val out = ArrayList<Int>()
        var inter = 0
        var choice = 0
        var i = 0
        while (inter < interactiveCount) {
            if (PATTERN[i % PATTERN.length] == 'I') out += live[inter++] else out += -(choice++ + 1)
            i++
        }
        while (choice < VisualCareer.total) out += -(choice++ + 1)
        out.toIntArray()
    }

    val total: Int get() = slots.size

    fun interactiveFamilyAt(ordinal: Int): InteractiveFamily = interactiveOrder[ordinal]!!

    fun difficultyOf(ordinal: Int): Int = 1 + ordinal / LEGACY_SLOTS * 4 / (ROUNDS - 1)

    fun idOf(ordinal: Int) = "vi-%03d".format(ordinal + 1)

    private val indexById: Map<String, Int> by lazy { (0 until total).mapNotNull { i -> levelId(i)?.let { it to i } }.toMap() }

    /** Позиция задания по стабильному id (или null). */
    fun indexOfId(id: String): Int? = indexById[id]

    fun levelId(index: Int): String? {
        val s = slots.getOrNull(index) ?: return null
        return if (s >= 0) idOf(s) else VisualCareer.idOfIndex(-s - 1)
    }

    fun interactiveAt(ordinal: Int): Interactive {
        val family = interactiveFamilyAt(ordinal)
        val d = difficultyOf(ordinal)
        val seed = 0xB10C_0000L + ordinal * 37L
        val id = idOf(ordinal)
        return when (family) {
            InteractiveFamily.RUSH_HOUR -> Interactive.Slide(SlideSolver.generate(id, d, SlideKind.RUSH_HOUR, seed), family)
            InteractiveFamily.KLOTSKI -> Interactive.Slide(SlideSolver.generate(id, d, SlideKind.KLOTSKI, seed), family)
            InteractiveFamily.CUBE_NET -> Interactive.Net(CubeNets.generate(id, d, seed))
            else -> Interactive.Place(PlaceGenerators.generate(family.place!!, d, seed, id), family)
        }
    }

    sealed interface Level {
        val id: String
        data class Choice(val level: VisualLevel) : Level { override val id get() = level.id }
        data class Hands(val puzzle: Interactive) : Level { override val id get() = puzzle.id }
    }

    fun levelAt(index: Int): Level? {
        val s = slots.getOrNull(index) ?: return null
        return if (s >= 0) Level.Hands(interactiveAt(s)) else VisualCareer.levelAt(-s - 1)?.let { Level.Choice(it) }
    }
}
