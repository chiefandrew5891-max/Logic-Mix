package com.akynex.logicmix.domain.visual

import com.akynex.logicmix.domain.balance.PuzzleCatalogIndex
import com.akynex.logicmix.domain.content.GameCategory
import com.akynex.logicmix.domain.visual.place.VisualMix

/**
 * Debug-only index of the active Visual Logic tasks (the old 438-task sequence, without the inactive `vx-` pack).
 * Built from ids and difficulties only: no puzzle is generated until one is actually opened.
 */
object VisualDebugCatalog {
    data class Entry(val index: Int, val id: String, val kind: String, val difficulty: Int)

    const val KIND_ALL = "all"

    val entries: List<Entry> by lazy {
        val meta = PuzzleCatalogIndex.all.filter { it.category == GameCategory.VISUAL_LOGIC }.associateBy { it.id }
        (0 until VisualMix.total).mapNotNull { i ->
            val id = VisualMix.levelId(i) ?: return@mapNotNull null
            val ref = meta[id]
            Entry(i, id, kindOf(id), ref?.difficulty ?: 0)
        }
    }

    private fun kindOf(id: String) = when {
        id.startsWith("vi-") -> "interactive"
        id.startsWith("vg-") -> "generated"
        else -> "classic"
    }

    val kinds: List<String> = listOf(KIND_ALL, "classic", "generated", "interactive")

    /** [difficulty] 0 means any. */
    fun filter(kind: String, difficulty: Int): List<Entry> =
        entries.filter { (kind == KIND_ALL || it.kind == kind) && (difficulty == 0 || it.difficulty == difficulty) }

    fun byId(id: String): Entry? = entries.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) }
}
