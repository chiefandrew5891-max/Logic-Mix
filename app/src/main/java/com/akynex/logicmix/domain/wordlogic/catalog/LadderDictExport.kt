package com.akynex.logicmix.domain.wordlogic.catalog

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.dict.DictFile
import java.io.File

/**
 * Writes the processed ladder dictionaries shipped in `assets/wordlogic/dict/<tag>.dict` (the same word lists the ladder
 * packs were generated and validated against, so every step the packs rely on is accepted by the game).
 * `main(dataDir, outDir)`.
 */
object LadderDictExport {
    @JvmStatic
    fun main(args: Array<String>) {
        val out = File(args[1]).apply { mkdirs() }
        for ((lang, data) in CatalogBuilder.loadData(File(args[0]))) {
            if (lang == ContentLanguage.ZH_CN) continue
            val entries = (data.dictionary as com.akynex.logicmix.domain.wordlogic.dict.InMemoryWordDictionary)
                .let { d -> (1..15).flatMap { n -> d.ofLength(n) } }
            File(out, "${lang.tag}.dict").writeText(DictFile.write(lang, LanguageDataParser.DICT_VERSION, LanguageDataParser.dictSource, entries), Charsets.UTF_8)
            println("${lang.tag}: ${entries.size} words")
        }
    }
}
