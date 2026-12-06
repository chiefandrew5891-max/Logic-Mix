package com.akynex.logicmix.domain.wordlogic.v2

import com.akynex.logicmix.domain.wordlogic.catalog.CatalogBuilder
import com.akynex.logicmix.domain.wordlogic.gen.ContentQa
import com.akynex.logicmix.domain.wordlogic.pack.PackCodec
import com.akynex.logicmix.domain.wordlogic.pack.PackParse
import com.akynex.logicmix.domain.wordlogic.pack.PackVerifier
import com.akynex.logicmix.domain.wordlogic.pack.WordPack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.text.Normalizer

/** Stage 4B.3: the shipped catalog packs. Counts are the honest actual numbers, not the planned ones. */
class CatalogTest {
    private val packDir = listOf("src/main/assets/wordlogic/packs", "app/src/main/assets/wordlogic/packs").map(::File).first { it.isDirectory }
    private val dataDir = listOf("../wordlogic-data", "wordlogic-data").map(::File).first { it.isDirectory }
    private val files = packDir.listFiles { f -> f.name.endsWith(".json") }!!.sortedBy { it.name }
    private val packs: List<WordPack> by lazy {
        files.map { f ->
            val r = PackCodec.decode(f.readText(Charsets.UTF_8))
            assertTrue("${f.name}: $r", r is PackParse.Ok)
            (r as PackParse.Ok).pack
        }
    }

    @Test fun everyPackIsIntactLicensedAndUniqueIds() {
        packs.forEach { assertEquals(it.manifest.key, emptyList<Any>(), PackVerifier.verify(it)) }
        val ids = packs.flatMap { p -> p.puzzles.map { it.id } }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(files.map { it.name.removeSuffix(".json") }.toSet(), packs.map { it.manifest.key }.toSet())
    }

    @Test fun catalogSizeAndQuotasStayWithinLimits() {
        assertTrue(files.sumOf { it.length() } <= 3_000_000)
        val per = packs.groupBy { it.manifest.mechanic }.mapValues { (_, v) -> v.sumOf { it.puzzles.size } }
        assertTrue("universal ciphers", packs.first { it.manifest.key == "ac-uni" }.puzzles.size in 90..100)
        assertEquals(6, per.size)
        packs.forEach { p -> assertTrue(p.manifest.key, p.puzzles.all { it.difficulty in 1..5 }) }
    }

    @Test fun dataIsNfcNormalised() {
        files.forEach { f -> val s = f.readText(Charsets.UTF_8); assertTrue(f.name, Normalizer.isNormalized(s, Normalizer.Form.NFC)) }
        dataDir.listFiles { f -> f.name.endsWith(".txt") }!!.forEach { f ->
            assertTrue(f.name, Normalizer.isNormalized(f.readText(Charsets.UTF_8), Normalizer.Form.NFC))
        }
    }

    @Test fun wholeCatalogIsSolvableWithoutDuplicates() {
        val data = CatalogBuilder.loadData(dataDir)
        val dicts = data.mapValues { it.value.dictionary }
        val report = ContentQa.review(packs.flatMap { it.puzzles }, dicts)
        assertEquals(emptyList<String>(), report.duplicates)
        assertEquals(emptyList<Any>(), report.findings.filter { it.errors.isNotEmpty() }.map { it.id to it.errors })
    }

    @Test fun reviewRequiredRebusesAreRestoredIsolatedAndNotChinese() {
        val dir = packDir.parentFile.resolve("review")
        val rf = dir.listFiles { f -> f.name.endsWith(".json") }!!.sortedBy { it.name }
        assertEquals(listOf("de", "en", "fr", "it", "ru", "uk"), rf.map { it.name.removePrefix("reb-").removeSuffix(".json") })
        val rp = rf.map { f -> (PackCodec.decode(f.readText(Charsets.UTF_8)) as PackParse.Ok).pack }
        assertEquals(mapOf("de" to 3, "en" to 4, "fr" to 9, "it" to 3, "ru" to 7, "uk" to 5), rp.associate { it.manifest.language!!.tag to it.puzzles.size })
        assertEquals(31, rp.sumOf { it.puzzles.size })
        rp.forEach { assertEquals(it.manifest.key, emptyList<Any>(), PackVerifier.verify(it)) }
        val active = packs.flatMap { p -> p.puzzles.map { it.id } }.toSet()
        assertTrue(rp.flatMap { p -> p.puzzles.map { it.id } }.none { it in active })
    }

    @Test fun noChineseDataOrPacksRemain() {
        assertTrue(packs.none { it.manifest.key.endsWith("zh-CN") })
        assertTrue(com.akynex.logicmix.domain.content.ContentLanguage.entries.none { it.tag.startsWith("zh") })
        assertEquals(7, com.akynex.logicmix.domain.content.ContentLanguage.entries.size)
    }
}
