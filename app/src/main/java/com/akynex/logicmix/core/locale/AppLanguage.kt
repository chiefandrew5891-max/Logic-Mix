package com.akynex.logicmix.core.locale

import java.util.Locale

enum class AppLanguage(val storedValue: String, val tag: String?) {
    SYSTEM("system", null),
    ENGLISH("en", "en"),
    UKRAINIAN("uk", "uk"),
    RUSSIAN("ru", "ru"),
    ITALIAN("it", "it"),
    SPANISH("es", "es"),
    GERMAN("de", "de"),
    FRENCH("fr", "fr");

    companion object {
        val DEFAULT = ENGLISH

        /** Values written by earlier versions for a language that is no longer supported; they migrate to English. */
        private val REMOVED_STORED = setOf("zh-CN")

        fun isRemovedStored(value: String?) = value in REMOVED_STORED

        fun fromStored(value: String?): AppLanguage =
            if (value in REMOVED_STORED) ENGLISH else entries.firstOrNull { it.storedValue == value } ?: SYSTEM

        /** Supported language matching a system locale tag, or null if the tag is unsupported. */
        fun matchSystemTag(tag: String): AppLanguage? {
            val locale = Locale.forLanguageTag(tag)
            return entries.firstOrNull { it != SYSTEM && it.tag == locale.language }
        }
    }
}

object LanguageResolver {
    /**
     * Concrete UI language. A manual choice wins; "system" takes the first supported language
     * from the system preference list and falls back to English.
     */
    fun effective(selection: AppLanguage, systemTags: List<String>): AppLanguage {
        if (selection != AppLanguage.SYSTEM) return selection
        return systemTags.firstNotNullOfOrNull(AppLanguage::matchSystemTag) ?: AppLanguage.DEFAULT
    }
}
