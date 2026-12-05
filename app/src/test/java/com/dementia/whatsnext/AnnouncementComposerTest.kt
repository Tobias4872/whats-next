package com.dementia.whatsnext

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class AnnouncementComposerTest {

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): ZonedDateTime =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, ZoneId.of("Europe/Berlin"))

    @Test
    fun `announcement starts with the personal salutation`() {
        val text = AnnouncementComposer.compose(
            at(2026, 12, 3, 15, 7),
            AppointmentLoadResult.Empty
        )

        assertTrue(text.startsWith("Hallo. "))
    }

    @Test
    fun `empty load announces no appointment`() {
        val text = AnnouncementComposer.compose(
            at(2026, 12, 3, 12, 0),
            AppointmentLoadResult.Empty
        )

        assertTrue(text.contains("Heute ist kein Termin."))
    }

    @Test
    fun `successful load expands recurring occurrences`() {
        val daily = Appointment(
            start = LocalDateTime.of(2026, 12, 1, 14, 0),
            title = "Mittagessen",
            durationMinutes = 60,
            recurrence = Recurrence.DAILY
        )

        val text = AnnouncementComposer.compose(
            at(2026, 12, 3, 14, 5),
            AppointmentLoadResult.Success(listOf(daily))
        )

        assertTrue(text.contains("Jetzt Mittagessen."))
    }

    @Test
    fun `failed load never claims there is no appointment`() {
        val text = AnnouncementComposer.compose(
            at(2026, 12, 3, 15, 7),
            AppointmentLoadResult.Failed("broken")
        )

        assertTrue(text.contains("Die Termine können gerade nicht gelesen werden."))
        assertFalse(text.contains("Heute ist kein Termin."))
        assertFalse(text.contains("Heute ist kein weiterer Termin."))
    }

    @Test
    fun `evening load mentions tomorrow`() {
        val tomorrow = Appointment(
            start = LocalDateTime.of(2026, 12, 4, 9, 0),
            title = "Physiotherapie",
            durationMinutes = 60
        )

        val text = AnnouncementComposer.compose(
            at(2026, 12, 3, 19, 0),
            AppointmentLoadResult.Success(listOf(tomorrow))
        )

        assertTrue(
            text.contains("Morgen um 9 Uhr vormittags Physiotherapie.")
        )
    }
}
