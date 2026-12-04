package com.akynex.logicmix.domain.wordlogic.engine

import com.akynex.logicmix.domain.content.ContentLanguage

/** Which language (or language-independence, `null`) each mechanic may have content for. Approved Stage 4B.1 decisions. */
object MechanicPolicy {
    private val european = ContentLanguage.entries - ContentLanguage.ZH_CN

    /** Languages a mechanic may have language-specific puzzles in. */
    fun languages(type: MechanicType): Set<ContentLanguage> = when (type) {
        MechanicType.WORD_LADDER -> european.toSet() // zh-CN excluded from the first version
        MechanicType.ANCIENT_CIPHER -> european.toSet() // zh-CN uses only the universal symbol puzzles
        else -> ContentLanguage.entries.toSet()
    }

    /** Whether the mechanic may have language-independent puzzles (language = null). Only Ancient Cipher: symbols, not words. */
    fun allowsUniversal(type: MechanicType) = type == MechanicType.ANCIENT_CIPHER

    /** Does a puzzle with [language] (null = universal) fit the mechanic? */
    fun allows(type: MechanicType, language: ContentLanguage?): Boolean =
        if (language == null) allowsUniversal(type) else language in languages(type)

    /** Approved target sizes of the future catalog (new puzzles only; universal puzzles are counted once). */
    fun targetPerLanguage(type: MechanicType): Int = when (type) {
        MechanicType.ANCIENT_CIPHER -> 30
        MechanicType.WORD_LADDER -> 50
        MechanicType.REBUS -> 40
        else -> 50
    }

    fun targetUniversal(type: MechanicType): Int = if (type == MechanicType.ANCIENT_CIPHER) 100 else 0

    fun targetTotal(type: MechanicType): Int =
        targetUniversal(type) + targetPerLanguage(type) * languages(type).size
}

/** Stable puzzle ids: `<mechanic code>-<lang tag | uni>-<4-digit number>`, e.g. `reb-ru-0001`, `ac-uni-0001`. Never reused. */
object PuzzleId {
    private val rx = Regex("^([a-z]+)-([a-zA-Z-]+?)-(\\d{4,})$")

    fun format(type: MechanicType, language: ContentLanguage?, number: Int): String {
        require(number in 1..99_999)
        return "${type.code}-${language?.tag ?: "uni"}-${number.toString().padStart(4, '0')}"
    }

    data class Parsed(val type: MechanicType, val language: ContentLanguage?, val number: Int)

    fun parse(id: String): Parsed? {
        val m = rx.matchEntire(id) ?: return null
        val type = MechanicType.entries.firstOrNull { it.code == m.groupValues[1] } ?: return null
        val tag = m.groupValues[2]
        val lang = if (tag == "uni") null else ContentLanguage.entries.firstOrNull { it.tag == tag } ?: return null
        return Parsed(type, lang, m.groupValues[3].toInt())
    }

    fun isValid(id: String) = parse(id) != null
}

/**
 * Activation switches. Since Stage 4C.1 all six mechanics have game screens and are served by Career and Arcade;
 * removing one from the set (together with its MechanicClassification `ready` flag) takes it out of play again.
 */
object WordLogicRollout {
    private val inCareerAndArcade: Set<MechanicType> = MechanicType.entries.toSet()

    /** Legacy switch of the sample catalog; the in-app test tool of Stage 4C works on the real catalog instead. */
    const val DEBUG_CATALOG_ENABLED = false

    fun isActive(type: MechanicType) = type in inCareerAndArcade
}
