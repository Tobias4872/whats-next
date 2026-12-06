package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class SpokenTemplateEngineTest {

    @Test
    fun `known placeholders are replaced`() {
        val text = SpokenTemplateEngine.render(
            "At \$when, \$title.",
            mapOf("when" to "six in the evening", "title" to "dinner is served")
        )

        assertEquals("At six in the evening, dinner is served.", text)
    }

    @Test
    fun `double dollar is a literal dollar sign`() {
        assertEquals("Cost \$5.", SpokenTemplateEngine.render("Cost \$\$5.", emptyMap()))
    }

    @Test
    fun `unknown placeholders are rejected`() {
        assertEquals(setOf("name"), SpokenTemplateEngine.unknownPlaceholders("Hello \$name."))
        assertFalse(SpokenTemplateEngine.isValid("Hello \$name."))
    }

    @Test
    fun `known placeholders are valid`() {
        assertTrue(SpokenTemplateEngine.isValid("\$when \$title."))
        assertTrue(SpokenTemplateEngine.isValid("No placeholders here."))
    }

    @Test
    fun `missing values do not leak the placeholder`() {
        assertEquals("Hello .", SpokenTemplateEngine.render("Hello \$title.", emptyMap()))
    }

    @Test
    fun `long templates are rejected`() {
        val tooLong = "a".repeat(SpokenTemplateEngine.MAX_TEMPLATE_CHARS + 1)
        assertFalse(SpokenTemplateEngine.isValid(tooLong))
    }

    @Test
    fun `all placeholders are unique and complete`() {
        val placeholders = SpokenTemplateEngine.allPlaceholders

        assertEquals(placeholders.toSet().size, placeholders.size)
        assertEquals(27, placeholders.size)
        assertTrue(
            placeholders.containsAll(
                listOf(
                    "salutation", "date", "weekday", "day", "dayNumber",
                    "month", "year", "timeOfDay", "time", "hour", "minute",
                    "hourNumber", "minuteNumber", "appointmentDate",
                    "appointmentWeekday", "appointmentDay",
                    "appointmentDayNumber", "appointmentMonth",
                    "appointmentYear", "appointmentTime",
                    "appointmentTimeOfDay", "appointmentHour",
                    "appointmentMinute", "appointmentHourNumber",
                    "appointmentMinuteNumber", "when", "title"
                )
            )
        )
    }

    @Test
    fun `every placeholder has a preview value`() {
        val plan = AnnouncementPlanner.plan(
            ZonedDateTime.of(2026, 12, 7, 18, 5, 0, 0, ZoneId.of("Europe/Berlin")),
            emptyList()
        )
        val values = EnglishLanguagePack.values(plan, null, "")

        assertEquals(SpokenTemplateEngine.allPlaceholders.toSet(), values.keys)
        assertEquals("", values["when"])
        assertEquals("appointment", values["title"])
        assertEquals(values["date"], values["appointmentDate"])
    }

    @Test
    fun `a dollar sign without a name is kept verbatim`() {
        assertEquals(
            "Cost \$.",
            SpokenTemplateEngine.render("Cost \$.", emptyMap())
        )
        assertEquals(
            "Cost \$1.",
            SpokenTemplateEngine.render("Cost \$1.", emptyMap())
        )
        assertEquals("\$", SpokenTemplateEngine.render("\$", emptyMap()))
    }

    @Test
    fun `a trailing dollar sign is not an unknown placeholder`() {
        assertEquals(
            "Cost \$",
            SpokenTemplateEngine.render("Cost \$", emptyMap())
        )
        assertEquals(
            emptySet<String>(),
            SpokenTemplateEngine.unknownPlaceholders("Cost \$")
        )
        assertTrue(SpokenTemplateEngine.isValid("Cost \$"))
    }

    @Test
    fun `literal dollars are not reported as unknown placeholders`() {
        assertEquals(
            emptySet<String>(),
            SpokenTemplateEngine.unknownPlaceholders("Cost \$\$5.")
        )
        assertEquals(
            emptySet<String>(),
            SpokenTemplateEngine.unknownPlaceholders("A lone \$ sign.")
        )
        assertEquals(
            setOf("name"),
            SpokenTemplateEngine.unknownPlaceholders("Cost \$\$5 for \$name.")
        )
    }
}
