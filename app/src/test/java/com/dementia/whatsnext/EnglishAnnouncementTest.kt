package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class EnglishAnnouncementTest {

    private val templates = SpokenTemplates.defaults(AppLanguage.ENGLISH)

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): ZonedDateTime =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, ZoneId.of("Europe/Berlin"))

    @Test
    fun `english default paragraph`() {
        val text = AnnouncementBuilder.build(
            at(2026, 12, 3, 15, 7),
            emptyList(),
            templates,
            EnglishLanguagePack
        )

        assertEquals(
            "Hello. Today is Thursday, 3 December. It is afternoon, seven past three. " +
                "There are no appointments today.",
            text
        )
    }

    @Test
    fun `english appointment sentence uses the caregiver title`() {
        val appointment = Appointment(
            start = LocalDateTime.of(2026, 12, 3, 18, 0),
            title = "dinner is served",
            durationMinutes = 60
        )

        val text = AnnouncementBuilder.build(
            at(2026, 12, 3, 15, 0),
            listOf(appointment),
            templates,
            EnglishLanguagePack
        )

        assertTrue(text.contains("At six o'clock in the evening dinner is served."))
    }

    @Test
    fun `english custom spoken template can reorder the sentence`() {
        val appointment = Appointment(
            start = LocalDateTime.of(2026, 12, 3, 18, 0),
            title = "dinner",
            durationMinutes = 60,
            spokenTemplate = "At \$appointmentTime, \$title."
        )

        val text = AnnouncementBuilder.build(
            at(2026, 12, 3, 15, 0),
            listOf(appointment),
            templates,
            EnglishLanguagePack
        )

        assertTrue(text.contains("At six o'clock in the evening, dinner."))
    }

    @Test
    fun `english evening includes no-more-today and tomorrow`() {
        val earlierToday = Appointment(
            start = LocalDateTime.of(2026, 12, 3, 10, 0),
            title = "coffee",
            durationMinutes = 30,
            recurrence = Recurrence.ONCE
        )
        val appointment = Appointment(
            start = LocalDateTime.of(2026, 12, 4, 8, 0),
            title = "breakfast with the nurse",
            durationMinutes = 30,
            recurrence = Recurrence.ONCE
        )
        val occurrences = AppointmentSchedule.occurrences(
            listOf(earlierToday, appointment),
            at(2026, 12, 3, 19, 0).toLocalDate(),
            at(2026, 12, 3, 19, 0).toLocalDate().plusDays(1)
        )

        val text = AnnouncementBuilder.build(
            at(2026, 12, 3, 19, 0),
            occurrences,
            templates,
            EnglishLanguagePack
        )

        assertTrue(text.contains("There are no more appointments today."))
        assertTrue(text.contains("Tomorrow at eight o'clock in the morning breakfast with the nurse."))
    }

    @Test
    fun `english evening skips tomorrows daily occurrence`() {
        val daily = Appointment(
            start = LocalDateTime.of(2026, 12, 1, 8, 0),
            title = "breakfast",
            durationMinutes = 30,
            recurrence = Recurrence.DAILY
        )
        val occurrences = AppointmentSchedule.occurrences(
            listOf(daily),
            at(2026, 12, 3, 19, 0).toLocalDate(),
            at(2026, 12, 3, 19, 0).toLocalDate().plusDays(1)
        )

        val text = AnnouncementBuilder.build(
            at(2026, 12, 3, 19, 0),
            occurrences,
            templates,
            EnglishLanguagePack
        )

        assertTrue(text.contains("There are no more appointments today."))
        assertFalse(text, text.contains("breakfast"))
        assertFalse(text, text.contains("Tomorrow at"))
    }

    @Test
    fun `english spoken time variants`() {
        assertEquals("three o'clock", EnglishLanguagePack.spokenTime(LocalTime.of(15, 0)))
        assertEquals("five past three", EnglishLanguagePack.spokenTime(LocalTime.of(15, 5)))
        assertEquals("seven past three", EnglishLanguagePack.spokenTime(LocalTime.of(15, 7)))
        assertEquals("quarter past three", EnglishLanguagePack.spokenTime(LocalTime.of(15, 15)))
        assertEquals("half past three", EnglishLanguagePack.spokenTime(LocalTime.of(15, 30)))
        assertEquals("quarter to four", EnglishLanguagePack.spokenTime(LocalTime.of(15, 45)))
        assertEquals("seven to four", EnglishLanguagePack.spokenTime(LocalTime.of(15, 53)))
        assertEquals("five to four", EnglishLanguagePack.spokenTime(LocalTime.of(15, 55)))
    }

    @Test
    fun `english appointment time variants`() {
        assertEquals("six o'clock in the evening", EnglishLanguagePack.appointmentTime(LocalTime.of(18, 0)))
        assertEquals("six oh five in the evening", EnglishLanguagePack.appointmentTime(LocalTime.of(18, 5)))
        assertEquals("six thirty in the evening", EnglishLanguagePack.appointmentTime(LocalTime.of(18, 30)))
        assertEquals("six forty-five in the evening", EnglishLanguagePack.appointmentTime(LocalTime.of(18, 45)))
    }

    @Test
    fun `english unavailable announcement asks for a caregiver`() {
        val text = AnnouncementBuilder.buildUnavailable(
            at(2026, 12, 3, 15, 7),
            templates,
            EnglishLanguagePack
        )

        assertTrue(text.startsWith("Hello. "))
        assertTrue(text.contains("Please call a caregiver."))
    }
}
