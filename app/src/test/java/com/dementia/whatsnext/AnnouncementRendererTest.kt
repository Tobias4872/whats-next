package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class AnnouncementRendererTest {

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): ZonedDateTime =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, ZoneId.of("Europe/Berlin"))

    @Test
    fun `an invalid custom sentence falls back to the default template`() {
        val appointment = Appointment(
            start = LocalDateTime.of(2026, 12, 3, 18, 0),
            title = "Dinner",
            durationMinutes = 60,
            spokenTemplate = "Say \$unknown."
        )
        val plan = AnnouncementPlanner.plan(at(2026, 12, 3, 17, 0), listOf(appointment))
        val planned = requireNotNull(plan.appointment)
        val templates = SpokenTemplates.defaults(AppLanguage.GERMAN)
            .copy(appointment = "Broken \$unknown.")

        assertEquals(
            "Um 6 Uhr abends Dinner.",
            AnnouncementRenderer.appointmentSentence(
                plan,
                planned,
                templates,
                GermanLanguagePack
            )
        )
    }

    @Test
    fun `a blank custom sentence falls back to the default template`() {
        val appointment = Appointment(
            start = LocalDateTime.of(2026, 12, 3, 18, 0),
            title = "Dinner",
            durationMinutes = 60,
            spokenTemplate = ""
        )
        val plan = AnnouncementPlanner.plan(at(2026, 12, 3, 17, 0), listOf(appointment))
        val planned = requireNotNull(plan.appointment)

        assertEquals(
            "Um 6 Uhr abends Dinner.",
            AnnouncementRenderer.appointmentSentence(
                plan,
                planned,
                SpokenTemplates.defaults(AppLanguage.GERMAN),
                GermanLanguagePack
            )
        )
    }

    @Test
    fun `blank sentences are filtered from the paragraph`() {
        val plan = AnnouncementPlanner.plan(at(2026, 12, 3, 17, 0), emptyList())
        val empty = SpokenTemplates("", "", "", "", "", "", "")

        assertEquals("", AnnouncementRenderer.render(plan, empty, GermanLanguagePack))
    }

    @Test
    fun `an invalid no-today sentence falls back to the default`() {
        val plan = AnnouncementPlanner.plan(at(2026, 12, 3, 17, 0), emptyList())
        val templates = SpokenTemplates.defaults(AppLanguage.GERMAN)
            .copy(noToday = "Say \$unknown.")

        val text = AnnouncementRenderer.render(plan, templates, GermanLanguagePack)

        assertTrue(text.endsWith("Heute ist kein Termin."))
        assertFalse(text.contains("\$unknown"))
    }
}
