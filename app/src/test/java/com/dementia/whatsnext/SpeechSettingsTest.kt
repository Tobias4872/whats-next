package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeechSettingsTest {

    @Test
    fun `default is the previously hardcoded rate and automatic voice`() {
        val settings = SpeechSettings()

        assertEquals(85, settings.ratePercent)
        assertNull(settings.voiceName)
        assertEquals(0.85f, settings.rate, 0.0001f)
    }

    @Test
    fun `sanitizing clamps, snaps and trims`() {
        assertEquals(70, SpeechSettings(ratePercent = 10).sanitized().ratePercent)
        assertEquals(115, SpeechSettings(ratePercent = 200).sanitized().ratePercent)
        assertEquals(110, SpeechSettings(ratePercent = 112).sanitized().ratePercent)
        assertEquals(115, SpeechSettings(ratePercent = 113).sanitized().ratePercent)
        assertEquals(
            "de-de-voice",
            SpeechSettings(voiceName = "  de-de-voice ").sanitized().voiceName
        )
        assertEquals(
            "de-de-voice",
            SpeechSettings(voiceName = "de-de-voice").sanitized().voiceName
        )
        assertNull(SpeechSettings(voiceName = "   ").sanitized().voiceName)
    }

    @Test
    fun `slider progress maps to the allowed rate steps`() {
        assertEquals(0, SpeechSettings.progressForRate(10))
        assertEquals(3, SpeechSettings.progressForRate(85))
        assertEquals(9, SpeechSettings.progressForRate(200))

        assertEquals(70, SpeechSettings.rateForProgress(0))
        assertEquals(115, SpeechSettings.rateForProgress(9))
        assertEquals(115, SpeechSettings.rateForProgress(100))
    }
}
