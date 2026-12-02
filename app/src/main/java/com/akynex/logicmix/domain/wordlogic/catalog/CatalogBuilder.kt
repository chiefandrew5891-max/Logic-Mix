package com.akynex.logicmix.domain.wordlogic.catalog

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.content.ContentLanguage.ZH_CN
import com.akynex.logicmix.domain.wordlogic.engine.ContentSource
import com.akynex.logicmix.domain.wordlogic.engine.MechanicType
import com.akynex.logicmix.domain.wordlogic.engine.WordPuzzle
import com.akynex.logicmix.domain.wordlogic.gen.*
import com.akynex.logicmix.domain.wordlogic.pack.PackBuilder
import com.akynex.logicmix.domain.wordlogic.pack.PackCodec
import com.akynex.logicmix.domain.wordlogic.pack.WordPack
import java.io.File

/** Target number of puzzles for one pack cell and how many were really produced. */
data class CellResult(val key: String, val target: Int, val built: Int, val perLevel: List<Int>, val shortfall: Map<Int, Int>)

class CatalogResult(val packs: List<WordPack>, val cells: List<CellResult>)

/**
 * Builds the full 4B.3 catalog deterministically from the authored [LanguageData]. Quotas are per approved plan; a level
 * whose generator cannot reach its quota with valid, non-duplicate content is reported as a shortfall, never padded.
 */
object CatalogBuilder {
    const val CATALOG_VERSION = 1
    const val BASE_SEED = 43_0003L
    private const val TRIES = 120
    val SHARE = listOf(20, 25, 25, 20, 10)

    /** Splits [total] by the 20/25/25/20/10 distribution; the rounding remainder goes to levels 3, 2, 4. */
    fun quota(total: Int): List<Int> {
        val q = SHARE.map { total * it / 100 }.toMutableList()
        var rest = total - q.sum()
        for (i in listOf(2, 1, 3, 0, 4)) { if (rest == 0) break; q[i]++; rest-- }
        return q
    }

    private val ORIGINAL = ContentSource("AKYneX studio original", "ORIGINAL")
    private val TRADITIONAL = LanguageDataParser.TRADITIONAL

    fun build(data: Map<ContentLanguage, LanguageData>): CatalogResult {
        val packs = ArrayList<WordPack>()
        val cells = ArrayList<CellResult>()

        fun <T : WordPuzzle> cell(
            type: MechanicType, lang: ContentLanguage?, total: Int, sources: List<ContentSource>, generatorId: String,
            guard: DuplicateGuard, make: (level: Int, seed: Long, number: Int) -> Generated<T>,
        ) {
            val t0 = System.currentTimeMillis()
            val out = ArrayList<WordPuzzle>()
            val per = IntArray(5)
            val short = HashMap<Int, Int>()
            var number = 1
            quota(total).forEachIndexed { i, want ->
                val level = i + 1
                var have = 0
                var tries = 0
                while (have < want && tries < want * 8 + TRIES) {
                    val seed = Seeds.derive(BASE_SEED, type.code, lang?.tag, level, tries++)
                    val g = make(level, seed, number)
                    if (g is Generated.Ok) { out += g.value; per[i]++; have++; number++ }
                }
                if (have < want) short[level] = want - have
            }
            if (out.isNotEmpty()) packs += PackBuilder.build(type, lang, CATALOG_VERSION, generatorId, sources, out)
            System.err.println("  ${type.code}-${lang?.tag} ${System.currentTimeMillis() - t0} ms")
            cells += CellResult("${type.code}-${lang?.tag ?: "uni"}", total, out.size, per.toList(), short)
        }

        val uniGuard = DuplicateGuard(maxEndpointUses = 2, maxTasksPerProverb = 1)
        cell(MechanicType.ANCIENT_CIPHER, null, 100, listOf(ORIGINAL), GeneratorVersions.CIPHER, uniGuard) { l, s, n ->
            CipherGenerator.generateUniversal(l, s, n).let { g -> if (g is Generated.Ok && uniGuard.check(g.value).duplicate) Generated.Failed("DUP", 1) else g.also { if (it is Generated.Ok) uniGuard.admit(it.value) } }
        }
        for ((lang, d) in data) {
            val guard = DuplicateGuard(maxEndpointUses = 2, maxTasksPerProverb = 1)
            if (lang != ZH_CN) {
                cell(MechanicType.ANCIENT_CIPHER, lang, 30, listOf(ORIGINAL), GeneratorVersions.CIPHER, guard) { l, s, n ->
                    CipherGenerator.generateForLanguage(d.dictionary, l, s, n).let { g -> if (g is Generated.Ok && guard.check(g.value).duplicate) Generated.Failed("DUP", 1) else g.also { if (it is Generated.Ok) guard.admit(it.value) } }
                }
                cell(MechanicType.WORD_LADDER, lang, 50, listOf(ORIGINAL), GeneratorVersions.LADDER, guard) { l, s, n -> LadderGenerator.generate(d.dictionary, l, s, n, guard) }
            }
            cell(MechanicType.REBUS, lang, 40, listOf(ORIGINAL), GeneratorVersions.REBUS, guard) { l, s, n -> RebusCatalog.generate(d.dictionary, d.nouns, l, s, n, guard) }
            cell(MechanicType.CRYPTOGRAM, lang, 50, listOf(ORIGINAL, TRADITIONAL), GeneratorVersions.CRYPTOGRAM, guard) { l, s, n -> CryptogramGenerator.generate(d.dictionary, d.crypto, l, s, n, guard) }
            cell(MechanicType.PROVERBS, lang, 50, listOf(ORIGINAL, TRADITIONAL), GeneratorVersions.PROVERBS, guard) { l, s, n -> ProverbTaskBuilder.generate(d.proverbs, lang, l, s, n, guard) }
            cell(MechanicType.SEMANTIC_GROUPING, lang, 50, listOf(ORIGINAL), GeneratorVersions.GROUPING, guard) { l, s, n -> SemanticGenerator.generate(d.lexicon, lang, l, s, n, ORIGINAL, guard) }
        }
        return CatalogResult(packs, cells)
    }

    fun loadData(dir: File): Map<ContentLanguage, LanguageData> =
        ContentLanguage.entries.mapNotNull { l -> File(dir, "${l.tag}.txt").takeIf { it.isFile }?.let { l to LanguageDataParser.parse(l, it.readText(Charsets.UTF_8)) } }.toMap()

    /** `main(dataDir, packDir)`: regenerates every pack file and prints the shortfalls. */
    @JvmStatic
    fun main(args: Array<String>) {
        val result = build(loadData(File(args[0])))
        val out = File(args[1]).apply { mkdirs() }
        out.listFiles()?.filter { it.name.endsWith(".json") }?.forEach { it.delete() }
        for (p in result.packs) File(out, "${p.manifest.key}.json").writeText(PackCodec.encode(p), Charsets.UTF_8)
        for (c in result.cells) println("${c.key} ${c.built}/${c.target} ${c.perLevel} short=${c.shortfall}")
    }
}
