package com.akynex.logicmix.core

import com.akynex.logicmix.core.designsystem.ThemeMode
import com.akynex.logicmix.core.locale.AppLanguage
import com.akynex.logicmix.core.locale.LanguageResolver
import com.akynex.logicmix.domain.content.ContentLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageAndThemeTest {
    @Test
    fun systemUsesFirstSupportedSystemLanguage() {
        assertEquals(AppLanguage.UKRAINIAN, LanguageResolver.effective(AppLanguage.SYSTEM, listOf("xx-YY", "uk-UA", "en")))
    }

    @Test
    fun unsupportedSystemLanguageFallsBackToEnglish() {
        assertEquals(AppLanguage.ENGLISH, LanguageResolver.effective(AppLanguage.SYSTEM, listOf("ja-JP", "ko")))
        assertEquals(AppLanguage.ENGLISH, LanguageResolver.effective(AppLanguage.SYSTEM, emptyList()))
    }

    @Test
    fun manualChoiceWinsOverSystem() {
        assertEquals(AppLanguage.GERMAN, LanguageResolver.effective(AppLanguage.GERMAN, listOf("fr")))
    }

    @Test
    fun removedLanguageFallsBackToEnglish() {
        listOf("zh-CN", "zh-Hans-SG", "zh-TW", "zh-Hant").forEach { assertNull(it, AppLanguage.matchSystemTag(it)) }
        assertEquals(AppLanguage.ENGLISH, LanguageResolver.effective(AppLanguage.SYSTEM, listOf("zh-CN", "zh-Hant")))
        assertEquals(AppLanguage.ITALIAN, LanguageResolver.effective(AppLanguage.SYSTEM, listOf("zh-CN", "it")))
    }

    @Test
    fun legacyStoredChineseMigratesToEnglish() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromStored("zh-CN"))
        assertTrue(AppLanguage.isRemovedStored("zh-CN"))
        assertFalse(AppLanguage.isRemovedStored("en"))
    }

    @Test
    fun allSevenLanguagesRoundTripThroughStorage() {
        val real = AppLanguage.entries.filter { it != AppLanguage.SYSTEM }
        assertEquals(7, real.size)
        assertEquals(listOf("en", "uk", "ru", "it", "es", "de", "fr"), real.map { it.storedValue })
        real.forEach { assertEquals(it, AppLanguage.fromStored(it.storedValue)) }
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromStored(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromStored("garbage"))
    }

    @Test
    fun contentLanguageFollowsInterfaceWithEnglishFallback() {
        assertEquals(ContentLanguage.RU, ContentLanguage.forInterface(AppLanguage.RUSSIAN))
        assertEquals(7, ContentLanguage.entries.size)
        assertEquals(ContentLanguage.EN, ContentLanguage.forInterface(AppLanguage.SYSTEM))
    }

    @Test
    fun themeModeResolvesDarkness() {
        assertTrue(ThemeMode.SYSTEM.isDark(true))
        assertFalse(ThemeMode.SYSTEM.isDark(false))
        assertFalse(ThemeMode.LIGHT.isDark(true))
        assertTrue(ThemeMode.DARK.isDark(false))
    }

    @Test
    fun themeModeStorageDefaultsToSystem() {
        ThemeMode.entries.forEach { assertEquals(it, ThemeMode.fromStored(it.storedValue)) }
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored("x"))
    }
}
