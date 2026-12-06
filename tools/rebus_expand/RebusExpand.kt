import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.catalog.LanguageDataParser
import com.akynex.logicmix.domain.wordlogic.catalog.RebusCatalog
import com.akynex.logicmix.domain.wordlogic.engine.*
import com.akynex.logicmix.domain.wordlogic.gen.*
import com.akynex.logicmix.domain.wordlogic.mech.RebusEvaluator
import com.akynex.logicmix.domain.wordlogic.mech.RebusPuzzle
import com.akynex.logicmix.domain.wordlogic.pack.*
import com.akynex.logicmix.domain.wordlogic.text.TextRules
import com.akynex.logicmix.feature.wordlogic.rebus.RebusArt
import java.io.File

/** Stage 4D.1 tool: args = repoRoot. Adds VERIFIED rebuses to reb-<lang>.json (catalog 2) and REVIEW_REQUIRED ones to assets/wordlogic/review. */
fun main(args: Array<String>) {
    val root = File(args[0])
    val perLevel = 70
    val picCap = 10
    val langs = ContentLanguage.entries
    // "lang:word" marked '?' in the lexicon need a native check
    val flagged = HashSet<String>()
    val header = langs.map { it.tag }
    File(root, "tools/rebus_lexicon.txt").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.forEach { line ->
        val f = line.split('|')
        for ((i, tag) in header.withIndex()) f.getOrNull(3 + i)?.takeIf { it.endsWith("?") }?.let { flagged += "$tag:${it.dropLast(1)}" }
    }
    println("flagged=$flagged")
    val stat = StringBuilder()
    for (lang in langs) {
        val file = File(root, "wordlogic-data/${lang.tag}.txt")
        val extra = RebusArt.namesByConcept().values.flatten().filter { it.startsWith(lang.tag + ":") }.map { it.substringAfter(':') }.distinct()
        val lines = file.readLines().toMutableList()
        val ni = lines.indexOf("[nouns]")
        lines.add(ni + 1, extra.joinToString(" "))
        val data = LanguageDataParser.parse(lang, lines.joinToString("\n"))
        val nouns = data.nouns.filter { RebusArt.conceptOf(lang, "pic:" + TextRules.normalize(it, lang)) != null }.distinct()
        val packFile = File(root, "app/src/main/assets/wordlogic/packs/reb-${lang.tag}.json")
        val old = (PackCodec.decode(packFile.readText()) as PackParse.Ok).pack
        val base = old.puzzles.filter { it.id.let { id -> id.substringAfterLast('-').toInt() } <= 100 }
        val guard = DuplicateGuard(maxEndpointUses = 2, maxTasksPerProverb = 1)
        base.forEach { guard.admit(it) }
        val seen = base.map { (it as RebusPuzzle).answers }.flatten().toMutableSet()
        val picUse = HashMap<String, Int>()
        var number = 101
        val verified = ArrayList<WordPuzzle>(); val review = ArrayList<WordPuzzle>()
        val rejected = HashMap<String, Int>()
        fun rej(r: String) { rejected[r] = (rejected[r] ?: 0) + 1 }
        val perL = IntArray(6)
        for (level in 1..5) {
            var tries = 0; var have = 0; var fails = 0
            while (have < perLevel && tries < 4000 && fails < 60) {
                val seed = Seeds.derive(44_0001L, "reb2", lang.tag, level, tries++)
                val g = RebusCatalog.generate(data.dictionary, nouns, level, seed, number, guard)
                if (g !is Generated.Ok) { fails++; continue }
                val p = g.value
                val bases = p.terms.mapNotNull { RebusEvaluator.picture(it)?.word }
                val ans = p.answers.first()
                when {
                    p.problems().isNotEmpty() -> rej("problems")
                    ans in seen -> rej("duplicate answer")
                    bases.any { (picUse[it] ?: 0) >= picCap } -> rej("picture over-used")
                    else -> {
                        seen += ans; bases.forEach { picUse[it] = (picUse[it] ?: 0) + 1 }
                        val needs = lang == ContentLanguage.ZH_CN || bases.any { "${lang.tag}:$it" in flagged }
                        if (needs) review += p.copy(review = ReviewStatus.NEEDS_REVIEW) else verified += p.copy(review = ReviewStatus.AUTO_VALIDATED)
                        perL[level]++; have++; number++
                    }
                }
            }
        }
        val all = base + verified
        val pack = PackBuilder.build(MechanicType.REBUS, lang, 2, "rebus-2", old.manifest.sources, all)
        packFile.writeText(PackCodec.encode(pack), Charsets.UTF_8)
        val rdir = File(root, "app/src/main/assets/wordlogic/review").apply { mkdirs() }
        val rf = File(rdir, "reb-${lang.tag}.json")
        if (review.isNotEmpty()) rf.writeText(PackCodec.encode(PackBuilder.build(MechanicType.REBUS, lang, 2, "rebus-2-review", old.manifest.sources, review)), Charsets.UTF_8) else rf.delete()
        stat.append("${lang.tag} nouns=${nouns.size} old=${base.size} verified=${verified.size} review=${review.size} rejected=$rejected levels=${perL.drop(1)}\n")
    }
    print(stat)
}
