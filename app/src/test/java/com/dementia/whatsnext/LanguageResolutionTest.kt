package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LanguageResolutionTest {

    @Test
    fun `stored german wins over an english system`() {
        assertEquals(
            AppLanguage.GERMAN,
            AppLanguageResolver.resolve(AppLanguage.GERMAN, "en")
        )
    }

    @Test
    fun `stored english wins over a german system`() {
        assertEquals(
            AppLanguage.ENGLISH,
            AppLanguageResolver.resolve(AppLanguage.ENGLISH, "de")
        )
    }

    @Test
    fun `without a stored choice a german system selects german`() {
        assertEquals(
            AppLanguage.GERMAN,
            AppLanguageResolver.resolve(null, "de")
        )
    }

    @Test
    fun `without a stored choice an unsupported system falls back to english`() {
        assertEquals(
            AppLanguage.ENGLISH,
            AppLanguageResolver.resolve(null, "fr")
        )
    }

    @Test
    fun `language codes parse to the matching language`() {
        assertEquals(AppLanguage.GERMAN, AppLanguage.fromCode("de"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en"))
        assertNull(AppLanguage.fromCode(null))
        assertNull(AppLanguage.fromCode("fr"))
        assertNull(AppLanguage.fromCode("DE"))
    }

    @Test
    fun `language codes map to the matching pack`() {
        assertEquals(AppLanguage.GERMAN, AppLanguageResolver.pack(AppLanguage.GERMAN).language)
        assertEquals(AppLanguage.ENGLISH, AppLanguageResolver.pack(AppLanguage.ENGLISH).language)
    }

    @Test
    fun `templates resolve to the language defaults`() {
        assertEquals(
            SpokenTemplates.defaults(AppLanguage.GERMAN),
            AppLanguageResolver.templates(AppLanguage.GERMAN)
        )
        assertEquals(
            SpokenTemplates.defaults(AppLanguage.ENGLISH),
            AppLanguageResolver.templates(AppLanguage.ENGLISH)
        )
    }
}
