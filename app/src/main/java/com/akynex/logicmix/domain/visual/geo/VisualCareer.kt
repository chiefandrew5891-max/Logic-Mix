package com.akynex.logicmix.domain.visual.geo

import com.akynex.logicmix.domain.visual.VisualPacks
import com.akynex.logicmix.domain.visual.VisualPuzzle
import kotlin.random.Random

/** One Career level: the original hand-built puzzles first (ids and saves unchanged), then generated ones. */
sealed interface VisualLevel {
    val id: String
    data class Classic(val puzzle: VisualPuzzle) : VisualLevel { override val id get() = puzzle.id }
    data class Generated(val puzzle: GeoPuzzle) : VisualLevel { override val id get() = puzzle.id }
}

/**
 * Deterministic family scheduler. Levels are dealt in blocks in a seeded shuffle of the original 13 family slots
 * (the four retired ones stay as empty slots), so every surviving level keeps its id, seed and content exactly.
 * Generated ids (vg-NNN) therefore have gaps; [familyAt] and [difficultyAt] take that stable generated number.
 */
object VisualCareer {
    const val BLOCKS = 12
    private const val LEGACY_SLOTS = 13
    private val legacyFamilies: List<GeoFamily?> = listOf(
        GeoFamily.MATRIX, null, null, null, null, GeoFamily.KEYHOLE, GeoFamily.FRAGMENT, GeoFamily.SPATIAL,
        GeoFamily.PAPER_FOLD, GeoFamily.CUBE_NET, GeoFamily.COMPOSE, GeoFamily.ODD_ONE, GeoFamily.SEQUENCE,
    )

    private val order: List<GeoFamily?> by lazy {
        val out = mutableListOf<GeoFamily?>()
        for (b in 0 until BLOCKS) {
            var block = legacyFamilies.shuffled(Random(0x5EED_0000L + b))
            if (out.isNotEmpty() && block.first() == out.last()) block = block.drop(1) + block.first()
            out += block
        }
        out
    }

    /** Stable generated numbers (0-based, as in vg-NNN) of the families that still exist, in play order. */
    private val live: IntArray by lazy {
        val out = ArrayList<Int>()
        for (b in 0 until BLOCKS) {
            var idx = (b * LEGACY_SLOTS until (b + 1) * LEGACY_SLOTS).filter { order[it] != null }
            // Dropping retired slots can put the same family at a block seam; rotate the block so it never repeats.
            if (out.isNotEmpty() && order[idx.first()] == order[out.last()]) idx = idx.drop(1) + idx.first()
            out += idx
        }
        out.toIntArray()
    }

    val generatedCount: Int get() = live.size
    val total: Int get() = VisualPacks.all.size + generatedCount

    /** Family of the generated puzzle with stable number [generatedIndex] (null for a retired slot). */
    fun familyOrNull(generatedIndex: Int): GeoFamily? = order.getOrNull(generatedIndex)

    fun familyAt(generatedIndex: Int): GeoFamily = order[generatedIndex]!!

    fun difficultyAt(generatedIndex: Int): Int = 1 + (generatedIndex / LEGACY_SLOTS) * 5 / BLOCKS

    fun seedAt(generatedIndex: Int): Long = 0xA11CE000L + generatedIndex * 31L

    fun idAt(generatedIndex: Int) = "vg-%03d".format(generatedIndex + 1)

    /** Id of level [index] without generating it (the generated puzzle always carries [idAt]). */
    fun idOfIndex(index: Int): String? {
        val classic = VisualPacks.all
        return when {
            index < 0 -> null
            index < classic.size -> classic[index].id
            index - classic.size < generatedCount -> idAt(live[index - classic.size])
            else -> null
        }
    }

    fun levelAt(index: Int): VisualLevel? {
        val classic = VisualPacks.all
        if (index < 0) return null
        if (index < classic.size) return VisualLevel.Classic(classic[index])
        val k = index - classic.size
        if (k >= generatedCount) return null
        val g = live[k]
        return VisualLevel.Generated(GeoGenerators.generate(familyAt(g), difficultyAt(g), seedAt(g), idAt(g)))
    }
}
