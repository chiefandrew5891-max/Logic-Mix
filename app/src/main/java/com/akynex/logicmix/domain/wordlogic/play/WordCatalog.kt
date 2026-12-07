package com.akynex.logicmix.domain.wordlogic.play

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.engine.MechanicPolicy
import com.akynex.logicmix.domain.wordlogic.engine.MechanicType
import com.akynex.logicmix.domain.wordlogic.engine.PuzzleId
import com.akynex.logicmix.domain.wordlogic.engine.WordPuzzle
import com.akynex.logicmix.domain.wordlogic.pack.PackLoad
import com.akynex.logicmix.domain.wordlogic.pack.PackRepository

/**
 * Read access to the Stage 4B.3 catalog for the game UI. A pack is read, verified and decoded once and then kept, so the
 * UI never re-parses JSON while recomposing and only the packs a player actually opens are in memory. A missing pack is
 * reported as unavailable; the English pack is never substituted (approved Stage 4B.1 decision).
 */
class WordCatalog(private val repository: PackRepository) {
    private val cache = HashMap<String, List<WordPuzzle>>()

    /** All puzzles of one pack ordered by id; [language] null = the language-independent Ancient Cipher set. */
    @Synchronized
    fun puzzles(type: MechanicType, language: ContentLanguage?): List<WordPuzzle> {
        if (!MechanicPolicy.allows(type, language)) return emptyList()
        return cache.getOrPut("${type.code}-${language?.tag ?: "uni"}") {
            (repository.load(type, language) as? PackLoad.Loaded)?.pack?.puzzles?.sortedBy { it.id }.orEmpty()
        }
    }

    /** Drops cached packs of every other language (the universal set stays), e.g. after the language changed. */
    @Synchronized
    fun retainOnly(language: ContentLanguage) {
        cache.keys.removeAll { !it.endsWith("-uni") && !it.endsWith("-${language.tag}") }
    }

    fun isAvailable(type: MechanicType, language: ContentLanguage?) = puzzles(type, language).isNotEmpty()

    /** Languages (null = universal) that really have puzzles for [type], in a stable order. */
    fun languages(type: MechanicType): List<ContentLanguage?> =
        (listOf<ContentLanguage?>(null) + ContentLanguage.entries).filter { isAvailable(type, it) }

    /** Opens a puzzle by its stable id; null when the id is unknown or its pack is unavailable. */
    fun find(id: String): WordPuzzle? {
        val parsed = PuzzleId.parse(id) ?: return null
        return puzzles(parsed.type, parsed.language).firstOrNull { it.id == id }
    }

    /** Puzzles of a pack that may be shown; hook for excluding puzzles whose pictures cannot be drawn (see [PlayableFilter]). */
    fun playable(type: MechanicType, language: ContentLanguage?, filter: PlayableFilter = PlayableFilter.All): List<WordPuzzle> =
        puzzles(type, language).filter { filter.allows(it) }
}

fun interface PlayableFilter {
    fun allows(p: WordPuzzle): Boolean

    companion object { val All = PlayableFilter { true } }
}
