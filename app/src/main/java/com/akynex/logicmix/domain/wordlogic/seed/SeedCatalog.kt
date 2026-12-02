package com.akynex.logicmix.domain.wordlogic.seed

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.engine.WordPuzzle
import com.akynex.logicmix.domain.wordlogic.gen.*

/**
 * Representative generated set used to exercise the whole pipeline (languages x levels x mechanics). Each cell is
 * attempted with a few seeds; cells the small seed data cannot support are reported in [gaps], not faked.
 */
object SeedCatalog {
    data class Cell(val mechanic: String, val language: ContentLanguage?, val level: Int)
    data class Built(val puzzles: List<WordPuzzle>, val gaps: List<Cell>)

    const val BASE_SEED = 4202L
    private const val SEED_TRIES = 6

    fun build(): Built {
        val guard = DuplicateGuard()
        val out = ArrayList<WordPuzzle>()
        val gaps = ArrayList<Cell>()
        var n = 0
        fun <T : WordPuzzle> cell(mech: String, lang: ContentLanguage?, level: Int, make: (seed: Long, number: Int) -> Generated<T>) {
            for (k in 0 until SEED_TRIES) {
                val g = make(BASE_SEED + k, ++n)
                if (g is Generated.Ok) { out += g.value; return }
            }
            gaps += Cell(mech, lang, level)
        }
        for (level in 1..5) cell("cipher-universal", null, level) { s, i -> CipherGenerator.generateUniversal(level, s, i) }
        for (lang in ContentLanguage.entries) {
            val dict = SeedLanguageData.dictionary(lang)
            for (level in 1..5) {
                if (lang != ContentLanguage.ZH_CN) {
                    cell("ladder", lang, level) { s, i -> LadderGenerator.generate(dict, level, s, i, guard) }
                    cell("cipher-language", lang, level) { s, i -> CipherGenerator.generateForLanguage(dict, level, s, i) }
                    cell("rebus", lang, level) { s, i -> RebusBuilder.generate(dict, level, s, i, guard) }
                }
                cell("cryptogram", lang, level) { s, i -> CryptogramGenerator.generate(dict, SeedLanguageData.cryptoTexts(lang), level, s, i, guard) }
                cell("proverb", lang, level) { s, i -> ProverbTaskBuilder.generate(SeedLanguageData.proverbs.getValue(lang), lang, level, s, i, guard) }
                cell("semantic", lang, level) { s, i -> SemanticGenerator.generate(SeedLanguageData.lexicons.getValue(lang), lang, level, s, i, SeedLanguageData.authorSource, guard) }
            }
        }
        return Built(out, gaps)
    }
}
