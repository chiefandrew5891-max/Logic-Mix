package com.akynex.logicmix.domain.balance

import com.akynex.logicmix.domain.game.numlogic.NumberLogicCareer
import com.akynex.logicmix.domain.visual.geo.VisualCareer
import com.akynex.logicmix.domain.visual.place.VisualMix
import com.akynex.logicmix.domain.content.ContentLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stage 5P: ids and difficulties are read without generating puzzles, and must equal what generation would give. */
class CatalogPerformanceTest {
    @Test fun numberLogicMetaMatchesGeneratedLevels() {
        for (i in 0 until NumberLogicCareer.total) {
            val p = NumberLogicCareer.levelAt(i)!!
            assertEquals(p.id to p.difficulty, NumberLogicCareer.metaAt(i))
        }
        assertEquals(null, NumberLogicCareer.metaAt(-1))
        assertEquals(null, NumberLogicCareer.metaAt(NumberLogicCareer.total))
    }

    @Test fun visualIdsMatchGeneratedLevels() {
        for (i in 0 until VisualCareer.total) assertEquals(VisualCareer.levelAt(i)!!.id, VisualCareer.idOfIndex(i))
        assertEquals(null, VisualCareer.idOfIndex(VisualCareer.total))
        for (i in 0 until VisualMix.total) {
            val expected = VisualMix.levelAt(i)!!.id
            assertEquals(expected, VisualMix.levelId(i))
        }
    }

    @Test fun languageScopedIndexKeepsUniversalAndOwnLanguageOnly() {
        val all = PuzzleCatalogIndex.all
        assertEquals(all.size, all.map { it.id }.toSet().size)
        for (l in ContentLanguage.entries) {
            val scoped = PuzzleCatalogIndex.forLanguage(l.tag)
            assertEquals(all.filter { it.languages == null || l.tag in it.languages }, scoped)
            assertTrue(scoped.none { it.languages != null && l.tag !in it.languages })
            assertTrue(scoped.size < all.size)
        }
    }
}
