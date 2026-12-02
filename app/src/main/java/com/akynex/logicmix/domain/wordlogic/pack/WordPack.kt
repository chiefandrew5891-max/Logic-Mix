package com.akynex.logicmix.domain.wordlogic.pack

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.wordlogic.engine.*
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Versioned language-pack contract (schema 1). One pack = one mechanic in one language (or the universal set).
 * The same format is used for bundled assets, a locally stored last-verified copy and, later, a server download,
 * so domain logic never depends on where a pack came from.
 *
 * Pack JSON:
 * `{ "format":"logicmix-wordpack", "schema":1, "catalog":7, "mechanic":"reb", "lang":"ru"|null, "generator":"...",
 *    "sources":[{name,license,url,attr}], "ids":[...], "sha256":"...", "puzzles":[ {id,type,lang,difficulty,review,schema,data} ] }`
 */
data class PackManifest(
    val schemaVersion: Int,
    /** Monotonic content version; a newer catalog may replace an older one, never the reverse. */
    val catalogVersion: Int,
    val mechanic: MechanicType,
    val language: ContentLanguage?,
    val generator: String,
    val sources: List<ContentSource>,
    val puzzleIds: List<String>,
    /** SHA-256 over the canonical form of the puzzles (see [PackHash]), not over the JSON text. */
    val sha256: String,
) {
    val key: String get() = packKey(mechanic, language)
}

fun packKey(type: MechanicType, language: ContentLanguage?) = "${type.code}-${language?.tag ?: "uni"}"

class WordPack(val manifest: PackManifest, val puzzles: List<WordPuzzle>)

object PackHash {
    /** Order-independent: puzzles are sorted by id, so reordering a file never invalidates it. */
    fun of(puzzles: List<WordPuzzle>): String {
        val text = puzzles.sortedBy { it.id }.joinToString("\n") { it.canonical(includeId = true) }
        return MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }
}

object PackBuilder {
    fun build(type: MechanicType, language: ContentLanguage?, catalogVersion: Int, generator: String, sources: List<ContentSource>, puzzles: List<WordPuzzle>) =
        WordPack(
            PackManifest(PackCodec.SUPPORTED_SCHEMA, catalogVersion, type, language, generator, sources, puzzles.map { it.id }.sorted(), PackHash.of(puzzles)),
            puzzles,
        )
}

sealed interface PackParse {
    data class Ok(val pack: WordPack) : PackParse
    data class Invalid(val reason: String) : PackParse
}

object PackCodec {
    const val FORMAT = "logicmix-wordpack"
    const val SUPPORTED_SCHEMA = 1
    const val MAX_PACK_CHARS = 5_000_000

    fun encode(pack: WordPack): String {
        val m = pack.manifest
        return JSONObject().apply {
            put("format", FORMAT); put("schema", m.schemaVersion); put("catalog", m.catalogVersion)
            put("mechanic", m.mechanic.code); put("lang", m.language?.tag ?: JSONObject.NULL); put("generator", m.generator)
            put("sources", JSONArray().apply { m.sources.forEach { put(PuzzleJson.sourceToJson(it)) } })
            put("ids", JSONArray().apply { m.puzzleIds.forEach { put(it) } }); put("sha256", m.sha256)
            put("puzzles", JSONArray().apply { pack.puzzles.forEach { put(PuzzleJson.encode(it)) } })
        }.toString()
    }

    /** Never throws: damaged, truncated, hostile or unknown-version input becomes [PackParse.Invalid]. */
    fun decode(json: String?): PackParse {
        if (json.isNullOrBlank()) return PackParse.Invalid("empty")
        if (json.length > MAX_PACK_CHARS) return PackParse.Invalid("too large")
        return try {
            val o = JSONObject(json)
            if (o.optString("format") != FORMAT) return PackParse.Invalid("not a word pack")
            val schema = o.int("schema")
            if (schema > SUPPORTED_SCHEMA) return PackParse.Invalid("INCOMPATIBLE_SCHEMA:$schema")
            val mechanic = MechanicType.entries.firstOrNull { it.code == o.str("mechanic") } ?: return PackParse.Invalid("unknown mechanic")
            val lang = if (o.isNull("lang")) null else PuzzleJson.langOf(o.str("lang"))
            val manifest = PackManifest(
                schema, o.int("catalog"), mechanic, lang, o.str("generator"),
                o.arr("sources").objs().map { PuzzleJson.sourceOf2(it) }, o.arr("ids").strs(), o.str("sha256"),
            )
            PackParse.Ok(WordPack(manifest, o.arr("puzzles").objs().map { PuzzleJson.decode(it) }))
        } catch (e: PackFormatException) {
            PackParse.Invalid(e.message ?: "format")
        } catch (e: JSONException) {
            PackParse.Invalid("json: ${e.message}")
        } catch (e: RuntimeException) {
            PackParse.Invalid("unexpected: ${e.javaClass.simpleName}")
        }
    }
}

data class PackProblem(val code: String, val detail: String = "")

object PackVerifier {
    private val allowedLicenses = setOf("CC0", "PUBLIC-DOMAIN", "MIT", "BSD", "APACHE-2.0", "CC-BY", "ORIGINAL")
    private val needsReviewLicenses = setOf("CC-BY-SA", "GPL", "LGPL", "ODBL")

    /** Licence check for source metadata. Share-alike licences are *not* auto-approved: they need a separate decision. */
    fun licenseProblem(s: ContentSource): PackProblem? {
        val l = s.license.trim().uppercase().replace(' ', '-').replace(Regex("-[0-9.]+$"), "")
        return when {
            l.isEmpty() -> PackProblem("LICENSE_MISSING", s.name)
            l in allowedLicenses -> null
            needsReviewLicenses.any { l.startsWith(it) } -> PackProblem("LICENSE_REVIEW_REQUIRED", "${s.name}: ${s.license}")
            else -> PackProblem("LICENSE_NOT_ALLOWED", "${s.name}: ${s.license}")
        }
    }

    fun verify(pack: WordPack): List<PackProblem> {
        val m = pack.manifest
        val out = mutableListOf<PackProblem>()
        if (m.schemaVersion != PackCodec.SUPPORTED_SCHEMA) out += PackProblem("INCOMPATIBLE_SCHEMA", m.schemaVersion.toString())
        if (m.catalogVersion < 1) out += PackProblem("BAD_CATALOG_VERSION")
        if (!MechanicPolicy.allows(m.mechanic, m.language)) out += PackProblem("POLICY", "${m.mechanic.code} is not allowed for ${m.language?.tag ?: "universal"}")
        if (pack.puzzles.isEmpty()) out += PackProblem("EMPTY")
        if (m.sources.isEmpty()) out += PackProblem("LICENSE_MISSING", "no sources declared")
        m.sources.mapNotNull { licenseProblem(it) }.let { out += it }
        if (m.puzzleIds.sorted() != pack.puzzles.map { it.id }.sorted()) out += PackProblem("ID_LIST_MISMATCH")
        if (m.sha256 != PackHash.of(pack.puzzles)) out += PackProblem("HASH_MISMATCH")
        val ids = HashSet<String>(); val keys = HashSet<String>()
        for (p in pack.puzzles) {
            if (!ids.add(p.id)) out += PackProblem("DUPLICATE_ID", p.id)
            if (!keys.add(p.contentKey())) out += PackProblem("DUPLICATE_CONTENT", p.id)
            val parsed = PuzzleId.parse(p.id)
            if (parsed == null || parsed.type != p.type || parsed.language != p.language) out += PackProblem("BAD_ID", p.id)
            if (p.type != m.mechanic) out += PackProblem("MECHANIC_MISMATCH", p.id)
            if (p.language != m.language) out += PackProblem("LANGUAGE_MISMATCH", p.id)
            if (p.schemaVersion > PackCodec.SUPPORTED_SCHEMA) out += PackProblem("INCOMPATIBLE_PUZZLE_SCHEMA", p.id)
            p.problems().forEach { out += PackProblem("PUZZLE_INVALID", "${p.id}: $it") }
        }
        return out
    }
}

/** Persistence of the last verified pack per pack key. Two slots allow rolling back one version. */
interface LastVerifiedStore {
    fun current(key: String): String?
    fun previous(key: String): String?

    /** Moves the current copy to the previous slot and stores [json] as the current one, atomically from the caller's view. */
    fun promote(key: String, json: String)
}

class InMemoryLastVerifiedStore : LastVerifiedStore {
    private val cur = HashMap<String, String>(); private val prev = HashMap<String, String>()
    override fun current(key: String) = cur[key]
    override fun previous(key: String) = prev[key]
    override fun promote(key: String, json: String) { cur[key]?.let { prev[key] = it }; cur[key] = json }
}

sealed interface InstallResult {
    data class Installed(val catalogVersion: Int) : InstallResult
    data class Rejected(val problems: List<PackProblem>) : InstallResult
    data class NotNewer(val installed: Int, val offered: Int) : InstallResult
}

sealed interface PackLoad {
    enum class Origin { LAST_VERIFIED, PREVIOUS_VERIFIED, BUNDLED }
    data class Loaded(val pack: WordPack, val origin: Origin) : PackLoad
    /** No usable pack: the UI shows the localized "not available" message. English is never substituted. */
    data object Unavailable : PackLoad
}

/**
 * Chooses the pack to play: a stored last-verified copy (re-verified on every read), then the previous one, then the
 * bundled asset. A candidate is stored only after it passes [PackVerifier] and is newer than the installed one.
 * Network code (a later stage) only has to call [install]; nothing here touches Firebase or the network.
 */
class PackRepository(private val store: LastVerifiedStore, private val bundled: (String) -> String?) {
    private fun usable(json: String?): WordPack? =
        (PackCodec.decode(json) as? PackParse.Ok)?.pack?.takeIf { PackVerifier.verify(it).isEmpty() }

    fun install(json: String): InstallResult {
        val parsed = PackCodec.decode(json)
        if (parsed is PackParse.Invalid) return InstallResult.Rejected(listOf(PackProblem("INVALID_FORMAT", parsed.reason)))
        val pack = (parsed as PackParse.Ok).pack
        val problems = PackVerifier.verify(pack)
        if (problems.isNotEmpty()) return InstallResult.Rejected(problems)
        val key = pack.manifest.key
        val installed = usable(store.current(key))?.manifest?.catalogVersion ?: usable(bundled(key))?.manifest?.catalogVersion ?: 0
        if (pack.manifest.catalogVersion <= installed) return InstallResult.NotNewer(installed, pack.manifest.catalogVersion)
        store.promote(key, json)
        return InstallResult.Installed(pack.manifest.catalogVersion)
    }

    fun load(type: MechanicType, language: ContentLanguage?): PackLoad {
        val key = packKey(type, language)
        usable(store.current(key))?.let { return PackLoad.Loaded(it, PackLoad.Origin.LAST_VERIFIED) }
        usable(store.previous(key))?.let { return PackLoad.Loaded(it, PackLoad.Origin.PREVIOUS_VERIFIED) }
        usable(bundled(key))?.let { return PackLoad.Loaded(it, PackLoad.Origin.BUNDLED) }
        return PackLoad.Unavailable
    }
}
