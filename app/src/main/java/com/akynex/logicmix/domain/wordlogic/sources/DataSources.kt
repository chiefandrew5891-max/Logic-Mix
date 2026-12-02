package com.akynex.logicmix.domain.wordlogic.sources

import com.akynex.logicmix.domain.content.ContentLanguage
import com.akynex.logicmix.domain.content.ContentLanguage.*

/** Whether a fact about a source was verified by reading the license text itself during Stage 4B.2. */
enum class Verification { VERIFIED_FROM_LICENSE_TEXT, FROM_PUBLIC_KNOWLEDGE_UNVERIFIED }

/**
 * What may be done with a source today. Open access is never permission to ship: only [APPROVED_FOR_APK] data may be
 * packaged. [REVIEW_REQUIRED] sources need a separate owner/legal decision on share-alike or per-file terms.
 */
enum class ApkDecision { APPROVED_FOR_APK, REVIEW_REQUIRED, NOT_USED }

data class DataSource(
    val id: String,
    val name: String,
    val url: String,
    /** SPDX-like license of the *data* (not of the tooling around it). */
    val license: String,
    val decision: ApkDecision,
    val commercialUse: String,
    val apkRedistribution: String,
    val attribution: String,
    val shareAlike: Boolean,
    val languages: Set<ContentLanguage>,
    val quality: String,
    val size: String,
    val verification: Verification,
    val verifiedOn: String,
    val note: String,
)

/**
 * Registry of every language-data source considered for Word Logic, with its obligations. Anything not
 * [ApkDecision.APPROVED_FOR_APK] must not appear in a shipped pack; [DataSources.mayShip] is the single gate.
 */
object DataSources {
    private const val DATE = "2026-12-02"
    private val european = ContentLanguage.entries - ZH_CN

    const val ORIGINAL_ID = "akynex-original"

    val all: List<DataSource> = listOf(
        DataSource(
            ORIGINAL_ID, "AKYneX studio original content", "-", "ORIGINAL", ApkDecision.APPROVED_FOR_APK,
            "yes (own work)", "yes", "none required", false, ContentLanguage.entries.toSet(),
            "authored by the project; rebus, proverb and grouping items still need native-speaker review", "a few KB per language in the test sets",
            Verification.VERIFIED_FROM_LICENSE_TEXT, DATE, "The only data in the APK today: authored test dictionaries, lexicons and puzzles.",
        ),
        DataSource(
            "traditional-proverbs", "Traditional proverbs and sayings (public domain wording)", "-", "PUBLIC-DOMAIN", ApkDecision.APPROVED_FOR_APK,
            "yes", "yes", "none required", false, ContentLanguage.entries.toSet(),
            "wording must be a widely attested traditional form, not a copy of a modern collection", "tiny",
            Verification.FROM_PUBLIC_KNOWLEDGE_UNVERIFIED, DATE,
            "Only the traditional saying itself; explanations are authored. A modern anthology's selection or commentary is not public domain.",
        ),
        DataSource(
            "kaikki", "Kaikki.org (machine-readable Wiktionary extracts)", "https://kaikki.org/", "CC BY-SA 4.0 (+ GFDL), inherited from Wiktionary",
            ApkDecision.REVIEW_REQUIRED, "allowed by the license with attribution and share-alike", "possible only after a decision on share-alike for derived word lists",
            "attribution to Wiktionary contributors and a license link", true, ContentLanguage.entries.toSet(),
            "very broad, with parts of speech and categories; contains inflections, obsolete and dialect entries that need filtering",
            "raw dumps are hundreds of MB to GB per language: never bundled; only a filtered word list could be derived",
            Verification.FROM_PUBLIC_KNOWLEDGE_UNVERIFIED, DATE,
            "The host could not be reached from the build environment, so terms were not re-read. Highest-value source; ship nothing until the owner decides on share-alike.",
        ),
        DataSource(
            "wikidata", "Wikidata", "https://www.wikidata.org/", "CC0 1.0 (structured data)",
            ApkDecision.REVIEW_REQUIRED, "yes", "yes for CC0 structured statements and labels", "none required (credit is courteous)", false, ContentLanguage.entries.toSet(),
            "good for categories (instance of / subclass of) and multilingual labels; labels can be wrong or missing per language",
            "queries return small subsets; full dumps are never bundled",
            Verification.FROM_PUBLIC_KNOWLEDGE_UNVERIFIED, DATE,
            "Statements are CC0, but sitelinks and text of linked Wikipedia pages are not. Could not be re-verified online here; use only labels/statements.",
        ),
        DataSource(
            "libreoffice-dictionaries", "LibreOffice dictionaries (Hunspell)", "https://github.com/LibreOffice/dictionaries", "per dictionary: en_US = SCOWL permissive; others vary (GPL/LGPL/MPL)",
            ApkDecision.REVIEW_REQUIRED, "depends on each dictionary", "depends on each dictionary; GPL/LGPL need a decision", "per dictionary README", false, european.toSet(),
            "spell-check lists with affix rules: valid spellings, not game vocabulary; no frequency or meaning; zh-CN is not covered",
            "a few hundred KB to a few MB each, but needs affix expansion",
            Verification.VERIFIED_FROM_LICENSE_TEXT, DATE,
            "Verified only for en_US (README_en_US.txt: SCOWL, permissive notices, parts public domain). The other languages' licenses must be read per dictionary before use.",
        ),
        DataSource(
            "wordfreq", "wordfreq (frequency lists)", "https://github.com/rspeer/wordfreq", "code Apache-2.0; data CC BY-SA 4.0 plus the terms of its underlying corpora",
            ApkDecision.REVIEW_REQUIRED, "code yes; data: allowed with attribution and share-alike, sub-source terms must be checked", "possible only after a share-alike decision",
            "credit to wordfreq and its listed data sources", true, ContentLanguage.entries.toSet(),
            "good frequency ranks for 40+ languages; a 2021 snapshot; no definitions",
            "best-list files are small (≈100 KB–1 MB per language) but only ranks are needed",
            Verification.VERIFIED_FROM_LICENSE_TEXT, DATE,
            "README License section: code under Apache, data files 'may be redistributed under CC BY-SA 4.0' and include other Creative Commons-licensed sources.",
        ),
        DataSource(
            "cc-cedict", "CC-CEDICT (Chinese–English dictionary)", "https://cc-cedict.org/", "CC BY-SA (4.0 as published by MDBG)",
            ApkDecision.REVIEW_REQUIRED, "allowed with attribution and share-alike", "possible only after a share-alike decision", "credit CC-CEDICT and keep the license notice", true,
            setOf(ZH_CN), "good simplified/traditional words with pinyin; definitions are English, so they must not be shown as zh-CN meanings", "≈10 MB raw; a filtered pinyin/word list would be far smaller",
            Verification.FROM_PUBLIC_KNOWLEDGE_UNVERIFIED, DATE,
            "The host could not be reached from the build environment, so terms were not re-read. Use only for pinyin of words the project already authored.",
        ),
    )

    private val byId = all.associateBy { it.id }
    fun get(id: String): DataSource? = byId[id]

    /** The single gate: only an explicitly approved source may feed a distributed pack. Unknown ids are refused. */
    fun mayShip(id: String): Boolean = byId[id]?.decision == ApkDecision.APPROVED_FOR_APK

    /** Attribution lines for the sources that require one and are actually shipped (for an about/licenses screen). */
    fun attributions(shippedIds: Collection<String>): List<String> =
        shippedIds.mapNotNull { byId[it] }.filter { it.decision == ApkDecision.APPROVED_FOR_APK && !it.attribution.startsWith("none") }
            .map { "${it.name} — ${it.license}: ${it.attribution}" }.distinct()
}
