package com.dementia.whatsnext

import android.os.LocaleList
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The system language used by the first-run picker before a choice is stored.
 *
 * Reads a real [LocaleList], so it runs under Robolectric rather than as a
 * plain JVM test. An empty default list cannot be installed with
 * `LocaleList.setDefault` (it rejects empty lists), hence [primaryLanguage]
 * is exercised directly.
 */
@RunWith(AndroidJUnit4::class)
class SystemLanguageTest {

    @Test
    fun `the system language is the primary locale's language`() {
        assertEquals(
            LocaleList.getDefault()[0].language,
            AppLanguageResolver.systemLanguage()
        )
    }

    @Test
    fun `the primary locale decides the language`() {
        assertEquals(
            "de",
            AppLanguageResolver.primaryLanguage(LocaleList.forLanguageTags("de-DE"))
        )
    }

    @Test
    fun `a secondary locale does not win over the primary one`() {
        assertEquals(
            "en",
            AppLanguageResolver.primaryLanguage(LocaleList.forLanguageTags("en-US,de-DE"))
        )
    }

    @Test
    fun `an empty locale list falls back to english`() {
        assertEquals(
            "en",
            AppLanguageResolver.primaryLanguage(LocaleList.forLanguageTags(""))
        )
    }
}
