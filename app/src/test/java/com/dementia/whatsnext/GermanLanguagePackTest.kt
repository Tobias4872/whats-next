package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Test

class GermanLanguagePackTest {

    @Test
    fun `german period boundaries are complete`() {
        val periods = mapOf(
            0 to "Nacht",
            4 to "Nacht",
            5 to "Morgen",
            8 to "Morgen",
            9 to "Vormittag",
            11 to "Vormittag",
            12 to "Mittag",
            13 to "Mittag",
            14 to "Nachmittag",
            17 to "Nachmittag",
            18 to "Abend",
            21 to "Abend",
            22 to "Nacht",
            23 to "Nacht"
        )
        val appointmentPeriods = mapOf(
            0 to "nachts",
            4 to "nachts",
            5 to "morgens",
            8 to "morgens",
            9 to "vormittags",
            11 to "vormittags",
            12 to "mittags",
            13 to "mittags",
            14 to "nachmittags",
            17 to "nachmittags",
            18 to "abends",
            21 to "abends",
            22 to "nachts",
            23 to "nachts"
        )

        periods.forEach { (hour, word) ->
            assertEquals("period at $hour", word, GermanLanguagePack.period(hour))
        }
        appointmentPeriods.forEach { (hour, word) ->
            assertEquals(
                "appointment period at $hour",
                word,
                GermanLanguagePack.appointmentPeriod(hour)
            )
        }
    }

    @Test
    fun `german labels cover ordinals countries and summaries`() {
        assertEquals("", GermanLanguagePack.ordinal(0))
        assertEquals("", GermanLanguagePack.ordinal(32))
        assertEquals(
            "Nachtkalender",
            GermanLanguagePack.buttonImageLabel(ButtonImageCatalog.NIGHT_ID)
        )
        assertEquals("Kalender", GermanLanguagePack.buttonImageLabel(null))
        assertEquals(
            "Deutschland",
            GermanLanguagePack.voiceCountryName("de", "Deutsch")
        )
        assertEquals(
            "Österreich",
            GermanLanguagePack.voiceCountryName("AT", "Deutsch")
        )
        assertEquals(
            "Schweiz",
            GermanLanguagePack.voiceCountryName("ch", "Deutsch")
        )
        assertEquals(
            "Französisch",
            GermanLanguagePack.voiceCountryName("FR", "Französisch")
        )

        assertEquals("1 einmaliger Termin", GermanLanguagePack.summaryPart(1, Recurrence.ONCE))
        assertEquals("2 einmalige Termine", GermanLanguagePack.summaryPart(2, Recurrence.ONCE))
        assertEquals("1 täglicher Termin", GermanLanguagePack.summaryPart(1, Recurrence.DAILY))
        assertEquals("2 tägliche Termine", GermanLanguagePack.summaryPart(2, Recurrence.DAILY))
        assertEquals("1 wöchentlicher Termin", GermanLanguagePack.summaryPart(1, Recurrence.WEEKLY))
        assertEquals("2 wöchentliche Termine", GermanLanguagePack.summaryPart(2, Recurrence.WEEKLY))
    }
}
