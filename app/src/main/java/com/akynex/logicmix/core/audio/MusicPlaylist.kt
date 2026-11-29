package com.akynex.logicmix.core.audio

import com.akynex.logicmix.domain.content.GameCategory

/**
 * Background-music tracks are optional raw resources named music_01, music_02, ... (see AUDIO_ASSETS.md).
 * Tracks are found by name at runtime, so the app compiles and runs with none of them present.
 */
object MusicPlaylist {
    const val PREFIX = "music_"
    private const val MAX_NUMBERED = 50

    /**
     * Themed tracks per category (raw resource names: lowercase, no extension). To theme another category, add its
     * files to res/raw and list the names here; nothing else changes. Categories without an entry use the general list.
     */
    val categoryTracks: Map<GameCategory, List<String>> = mapOf(
        GameCategory.MATCHSTICK to listOf("matchstick_music01", "matchstick_music02"),
    )

    /** Extra names can be appended here to register tracks that do not follow the music_NN pattern. */
    val extraTrackNames: List<String> = emptyList()

    /** Candidate names in playback order: music_01..music_50, then [extraTrackNames]. */
    val candidates: List<String> =
        (1..MAX_NUMBERED).map { PREFIX + it.toString().padStart(2, '0') } + extraTrackNames

    /** Keeps only the tracks whose resource exists ([lookup] returns 0 when missing), in order. */
    fun resolve(names: List<String> = candidates, lookup: (String) -> Int): List<Int> =
        resolveEntries(names, lookup).map { it.id }

    fun resolveEntries(names: List<String> = candidates, lookup: (String) -> Int): List<MusicEntry> =
        names.map { MusicEntry(it, lookup(it)) }.filter { it.id != 0 }.distinctBy { it.id }
}

/** A track found in res/raw: [name] identifies it across launches, [id] is the resource. */
data class MusicEntry(val name: String, val id: Int)

/** Pure playlist navigation, kept free of Android so it is unit-testable. */
object MusicNavigation {
    fun next(index: Int, count: Int): Int = if (count <= 0) 0 else (index + 1) % count

    fun previous(index: Int, count: Int): Int = if (count <= 0) 0 else (index - 1 + count) % count

    /** Random first track; with several tracks the one played last time is skipped. */
    fun startIndex(names: List<String>, lastName: String?, random: kotlin.random.Random): Int {
        if (names.isEmpty()) return 0
        val last = names.indexOf(lastName)
        if (names.size == 1 || last < 0) return random.nextInt(names.size)
        val pick = random.nextInt(names.size - 1)
        return if (pick >= last) pick + 1 else pick
    }
}

/** Music plays only when the user enabled it, the app is visible and there is something to play. */
fun shouldPlayMusic(enabled: Boolean, inForeground: Boolean, trackCount: Int): Boolean =
    enabled && inForeground && trackCount > 0

/** Music and effects have independent volume paths; this is the single place the music one is mapped. */
fun musicPlayerVolume(settingsVolume: Float): Float = volumeGain(settingsVolume)

/** Which playlist the player should follow: everything (menus), one category in order, or everything shuffled (Arcade). */
sealed interface MusicScope {
    data object General : MusicScope
    data class Category(val category: GameCategory) : MusicScope
    data object ArcadeShuffle : MusicScope
}

/** The tracks to play for a scope; [key] is equal for equal plans, so an unchanged plan never restarts the music. */
data class MusicPlan(val entries: List<MusicEntry>, val shuffle: Boolean) {
    val key: String get() = (if (shuffle) "S:" else "O:") + entries.joinToString(",") { it.name }
}

object MusicPlans {
    /** [all] is every resolved bundled track: numbered ones first, then the themed ones. */
    fun plan(scope: MusicScope, all: List<MusicEntry>): MusicPlan = when (scope) {
        MusicScope.General -> MusicPlan(all, false)
        MusicScope.ArcadeShuffle -> MusicPlan(all, true)
        is MusicScope.Category -> {
            val themed = MusicPlaylist.categoryTracks[scope.category].orEmpty().mapNotNull { n -> all.firstOrNull { it.name == n } }
            if (themed.isEmpty()) MusicPlan(all, false) else MusicPlan(themed, false)
        }
    }

    fun allNames(): List<String> = (MusicPlaylist.candidates + MusicPlaylist.categoryTracks.values.flatten()).distinct()

    fun scopeForRoute(route: String?, category: GameCategory?): MusicScope = when {
        route == "arcade" -> MusicScope.ArcadeShuffle
        category != null -> MusicScope.Category(category)
        else -> MusicScope.General
    }
}
