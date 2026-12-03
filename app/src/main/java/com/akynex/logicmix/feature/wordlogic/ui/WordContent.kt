package com.akynex.logicmix.feature.wordlogic.ui

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import com.akynex.logicmix.domain.wordlogic.pack.InMemoryLastVerifiedStore
import com.akynex.logicmix.domain.wordlogic.pack.PackRepository
import com.akynex.logicmix.domain.wordlogic.play.LadderDictionaries
import com.akynex.logicmix.domain.wordlogic.play.WordCatalog
import com.akynex.logicmix.domain.wordlogic.play.WordMechanics
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Bundled Word Logic content of the six new mechanics: the Stage 4B.3 packs and the ladder dictionaries, read from
 * assets on first use and cached, fully offline. One instance serves every screen.
 */
@Singleton
class WordContent @Inject constructor(@ApplicationContext private val context: Context) {
    val catalog: WordCatalog by lazy { WordCatalog(PackRepository(InMemoryLastVerifiedStore()) { key -> read("wordlogic/packs/$key.json") }) }
    val dictionaries = LadderDictionaries { read("wordlogic/dict/${it.tag}.dict") }
    val mechanics = WordMechanics(dictionaries)

    private fun read(path: String): String? = try {
        context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
    } catch (_: IOException) {
        null
    }
}

/** Every filter that keeps unplayable puzzles (undrawable Rebus pictures, colliding proverb halves) out of the pool. */
val PlayableAll = com.akynex.logicmix.domain.wordlogic.play.PlayableFilter { p ->
    com.akynex.logicmix.feature.wordlogic.rebus.RebusPlayable.allows(p) && com.akynex.logicmix.domain.wordlogic.play.ProverbPlayable.allows(p)
}
