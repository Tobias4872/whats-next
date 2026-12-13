package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class AnnouncementBuilderTest {

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): ZonedDateTime =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, ZoneId.of("Europe/Berlin"))

    private fun appointment(
        id: Long = 1L,
        at: LocalDateTime,
        title: String = "Hausarzt",
        durationMinutes: Int = 60
    ): Appointment = Appointment(
        id = id,
        start = at,
        title = title,
        durationMinutes = durationMinutes
    )

    @Test
    fun `date is spoken with weekday and ordinal`() {
        val text = AnnouncementBuilder.build(at(2026, 12, 3, 15, 7), emptyList())
        assertTrue(text.contains("Donnerstag"))
        assertTrue(text.contains("der dritte Dezember"))
    }

    @Test
    fun `time of day is included`() {
        val text = AnnouncementBuilder.build(at(2026, 12, 3, 15, 7), emptyList())
        assertTrue(text.contains("Nachmittag"))
        assertTrue(text.contains("drei Uhr 7"))
    }

    @Test
    fun `salutation addresses both parents at every hour`() {
        for (hour in listOf(3, 7, 12, 15, 20, 23)) {
            val text = AnnouncementBuilder.build(at(2026, 12, 3, hour, 0), emptyList())
            assertTrue("hour=$hour text=$text", text.startsWith("Hallo. "))
            assertEquals(
                "hour=$hour text=$text",
                1,
                Regex("Hallo\\.").findAll(text).count()
            )
        }
    }

    @Test
    fun `salutation is stored without the final period`() {
        assertEquals("Hallo", AnnouncementBuilder.salutation())
    }

    @Test
    fun `unavailable announcement starts with the personal salutation`() {
        val text = AnnouncementBuilder.buildUnavailable(at(2026, 12, 3, 15, 7))
        assertTrue(text.startsWith("Hallo. "))
        assertTrue(text.contains("Bitte eine Betreuungsperson rufen."))
    }

    @Test
    fun `spoken time variants`() {
        assertEquals("drei Uhr", AnnouncementBuilder.spokenTime(LocalTime.of(15, 0)))
        assertEquals("kurz nach drei", AnnouncementBuilder.spokenTime(LocalTime.of(15, 5)))
        assertEquals("drei Uhr 7", AnnouncementBuilder.spokenTime(LocalTime.of(15, 7)))
        assertEquals("Viertel nach drei", AnnouncementBuilder.spokenTime(LocalTime.of(15, 15)))
        assertEquals("drei Uhr 20", AnnouncementBuilder.spokenTime(LocalTime.of(15, 20)))
        assertEquals("drei Uhr dreißig", AnnouncementBuilder.spokenTime(LocalTime.of(15, 30)))
        assertEquals("drei Uhr 37", AnnouncementBuilder.spokenTime(LocalTime.of(15, 37)))
        assertEquals("Viertel vor vier", AnnouncementBuilder.spokenTime(LocalTime.of(15, 45)))
        assertEquals("drei Uhr 50", AnnouncementBuilder.spokenTime(LocalTime.of(15, 50)))
        assertEquals("kurz vor vier", AnnouncementBuilder.spokenTime(LocalTime.of(15, 55)))
        assertEquals("kurz vor vier", AnnouncementBuilder.spokenTime(LocalTime.of(15, 58)))
    }

    @Test
    fun `one o'clock uses ein before Uhr and eins after nach or vor`() {
        assertEquals("ein Uhr", AnnouncementBuilder.spokenTime(LocalTime.of(1, 0)))
        assertEquals("ein Uhr", AnnouncementBuilder.spokenTime(LocalTime.of(13, 0)))
        assertEquals("ein Uhr 20", AnnouncementBuilder.spokenTime(LocalTime.of(1, 20)))
        assertEquals("ein Uhr 7", AnnouncementBuilder.spokenTime(LocalTime.of(1, 7)))
        assertEquals("ein Uhr dreißig", AnnouncementBuilder.spokenTime(LocalTime.of(13, 30)))
        assertEquals("kurz nach eins", AnnouncementBuilder.spokenTime(LocalTime.of(1, 5)))
        assertEquals("Viertel nach eins", AnnouncementBuilder.spokenTime(LocalTime.of(1, 15)))
        assertEquals("Viertel vor zwei", AnnouncementBuilder.spokenTime(LocalTime.of(1, 45)))
        assertEquals("Viertel vor eins", AnnouncementBuilder.spokenTime(LocalTime.of(12, 45)))
        assertEquals("Viertel vor eins", AnnouncementBuilder.spokenTime(LocalTime.of(0, 45)))
        assertEquals("kurz vor eins", AnnouncementBuilder.spokenTime(LocalTime.of(12, 55)))
    }

    @Test
    fun `appointment time is 12 hour with a time of day`() {
        assertEquals("12 Uhr nachts", AnnouncementBuilder.appointmentTime(LocalTime.of(0, 0)))
        assertEquals("6 Uhr 5 morgens", AnnouncementBuilder.appointmentTime(LocalTime.of(6, 5)))
        assertEquals(
            "9 Uhr 30 vormittags",
            AnnouncementBuilder.appointmentTime(LocalTime.of(9, 30))
        )
        assertEquals("12 Uhr mittags", AnnouncementBuilder.appointmentTime(LocalTime.of(12, 0)))
        assertEquals(
            "2 Uhr nachmittags",
            AnnouncementBuilder.appointmentTime(LocalTime.of(14, 0))
        )
        assertEquals("6 Uhr abends", AnnouncementBuilder.appointmentTime(LocalTime.of(18, 0)))
        assertEquals("6 Uhr 30 abends", AnnouncementBuilder.appointmentTime(LocalTime.of(18, 30)))
        assertEquals("11 Uhr nachts", AnnouncementBuilder.appointmentTime(LocalTime.of(23, 0)))
    }

    @Test
    fun `appointment period boundaries`() {
        assertEquals("4 Uhr 59 nachts", AnnouncementBuilder.appointmentTime(LocalTime.of(4, 59)))
        assertEquals("5 Uhr morgens", AnnouncementBuilder.appointmentTime(LocalTime.of(5, 0)))
        assertEquals("8 Uhr 59 morgens", AnnouncementBuilder.appointmentTime(LocalTime.of(8, 59)))
        assertEquals(
            "9 Uhr vormittags",
            AnnouncementBuilder.appointmentTime(LocalTime.of(9, 0))
        )
        assertEquals(
            "11 Uhr 59 vormittags",
            AnnouncementBuilder.appointmentTime(LocalTime.of(11, 59))
        )
        assertEquals("1 Uhr 59 mittags", AnnouncementBuilder.appointmentTime(LocalTime.of(13, 59)))
        assertEquals(
            "5 Uhr 59 nachmittags",
            AnnouncementBuilder.appointmentTime(LocalTime.of(17, 59))
        )
        assertEquals("9 Uhr 59 abends", AnnouncementBuilder.appointmentTime(LocalTime.of(21, 59)))
        assertEquals("10 Uhr nachts", AnnouncementBuilder.appointmentTime(LocalTime.of(22, 0)))
        assertEquals("11 Uhr 59 nachts", AnnouncementBuilder.appointmentTime(LocalTime.of(23, 59)))
    }

    @Test
    fun `next appointment wins over later ones`() {
        val now = at(2026, 12, 3, 9, 0)
        val appointments = listOf(
            appointment(1, LocalDateTime.of(2026, 12, 3, 8, 0), "Frühstück"),
            appointment(2, LocalDateTime.of(2026, 12, 3, 14, 0), "Hausarzt"),
            appointment(3, LocalDateTime.of(2026, 12, 3, 18, 0), "Abendessen")
        )

        val text = AnnouncementBuilder.build(now, appointments)

        assertTrue(text.contains("2 Uhr nachmittags"))
        assertTrue(text.contains("Hausarzt"))
        assertFalse(text.contains("Abendessen"))
        assertFalse(text.contains("Frühstück"))
    }

    @Test
    fun `evening mentions tomorrow`() {
        val now = at(2026, 12, 3, 19, 0)
        val appointments = listOf(
            appointment(1, LocalDateTime.of(2026, 12, 4, 9, 0), "Physiotherapie")
        )

        val text = AnnouncementBuilder.build(now, appointments)

        assertTrue(text.contains("Morgen"))
        assertTrue(text.contains("9 Uhr vormittags"))
        assertTrue(text.contains("Physiotherapie"))
    }

    @Test
    fun `the earliest appointment tomorrow is announced in the evening`() {
        val now = at(2026, 12, 3, 19, 0)
        val appointments = listOf(
            appointment(1, LocalDateTime.of(2026, 12, 4, 14, 0), "Kaffee", 60),
            appointment(2, LocalDateTime.of(2026, 12, 4, 9, 0), "Physiotherapie", 60)
        )

        val text = AnnouncementBuilder.build(now, appointments)

        assertTrue(text, text.contains("Morgen um 9 Uhr vormittags Physiotherapie."))
        assertFalse(text, text.contains("Kaffee"))
    }

    @Test
    fun `no appointment is stated clearly`() {
        val text = AnnouncementBuilder.build(at(2026, 12, 3, 12, 0), emptyList())
        assertTrue(text.contains("Heute ist kein Termin."))
    }

    @Test
    fun `unreadable appointments are not announced as no appointment`() {
        val text = AnnouncementBuilder.buildUnavailable(at(2026, 12, 3, 15, 7))

        assertTrue(text.contains("Die Termine können gerade nicht gelesen werden."))
        assertTrue(text.contains("Bitte eine Betreuungsperson rufen."))
        assertFalse(text.contains("Heute ist kein Termin."))
        assertFalse(text.contains("Heute ist kein weiterer Termin."))
    }

    @Test
    fun `unreadable appointments still announce date and time`() {
        val text = AnnouncementBuilder.buildUnavailable(at(2026, 12, 3, 15, 7))

        assertTrue(text.contains("Donnerstag"))
        assertTrue(text.contains("der dritte Dezember"))
        assertTrue(text.contains("Nachmittag"))
        assertTrue(text.contains("drei Uhr 7"))
    }

    @Test
    fun `an ongoing appointment is announced as now`() {
        val now = at(2026, 12, 3, 14, 5)
        val appointments = listOf(
            appointment(1, LocalDateTime.of(2026, 12, 3, 14, 0), "Hausarzt", 60)
        )

        val text = AnnouncementBuilder.build(now, appointments)

        assertTrue(text.contains("Jetzt Hausarzt."))
        assertFalse(text.contains("Um 2 Uhr nachmittags"))
        assertFalse(text.contains("Heute ist kein weiterer Termin."))
    }

    @Test
    fun `the now window ends after a third of the duration capped at fifteen minutes`() {
        val appointment = appointment(
            1,
            LocalDateTime.of(2026, 12, 3, 14, 0),
            "Hausarzt",
            60
        )

        assertTrue(
            AnnouncementBuilder.build(at(2026, 12, 3, 14, 0), listOf(appointment))
                .contains("Jetzt Hausarzt")
        )
        assertTrue(
            AnnouncementBuilder.build(at(2026, 12, 3, 14, 14), listOf(appointment))
                .contains("Jetzt Hausarzt")
        )
        val after = AnnouncementBuilder.build(at(2026, 12, 3, 14, 15), listOf(appointment))
        assertFalse(after.contains("Jetzt Hausarzt"))
        assertTrue(after.contains("Heute ist kein weiterer Termin."))
    }

    @Test
    fun `short appointments stop after a third of their duration`() {
        val appointment = appointment(
            1,
            LocalDateTime.of(2026, 12, 3, 14, 0),
            "Hausarzt",
            15
        )

        assertTrue(
            AnnouncementBuilder.build(at(2026, 12, 3, 14, 4), listOf(appointment))
                .contains("Jetzt Hausarzt")
        )
        val after = AnnouncementBuilder.build(at(2026, 12, 3, 14, 5), listOf(appointment))
        assertFalse(after.contains("Jetzt Hausarzt"))
        assertTrue(after.contains("Heute ist kein weiterer Termin."))
    }

    @Test
    fun `thirty minute appointments stop after ten minutes`() {
        val appointment = appointment(
            1,
            LocalDateTime.of(2026, 12, 3, 14, 0),
            "Hausarzt",
            30
        )

        assertTrue(
            AnnouncementBuilder.build(at(2026, 12, 3, 14, 9), listOf(appointment))
                .contains("Jetzt Hausarzt")
        )
        assertFalse(
            AnnouncementBuilder.build(at(2026, 12, 3, 14, 10), listOf(appointment))
                .contains("Jetzt Hausarzt")
        )
    }

    @Test
    fun `appointments within thirty minutes are announced as soon`() {
        val appointment = appointment(
            1,
            LocalDateTime.of(2026, 12, 3, 14, 0),
            "Hausarzt",
            60
        )

        val soon = AnnouncementBuilder.build(at(2026, 12, 3, 13, 30), listOf(appointment))
        assertTrue(
            "soon=$soon",
            soon.contains("Gleich um 2 Uhr nachmittags Hausarzt.")
        )

        val notSoon = AnnouncementBuilder.build(at(2026, 12, 3, 13, 29), listOf(appointment))
        assertTrue(
            "notSoon=$notSoon",
            notSoon.contains("Um 2 Uhr nachmittags Hausarzt.")
        )
    }

    @Test
    fun `an ongoing appointment wins over a later upcoming one`() {
        val now = at(2026, 12, 3, 14, 5)
        val appointments = listOf(
            appointment(1, LocalDateTime.of(2026, 12, 3, 14, 0), "Hausarzt", 60),
            appointment(2, LocalDateTime.of(2026, 12, 3, 15, 0), "Physiotherapie", 60)
        )

        val text = AnnouncementBuilder.build(now, appointments)

        assertTrue(text.contains("Jetzt Hausarzt."))
        assertFalse(text.contains("3 Uhr nachmittags"))
    }

    @Test
    fun `the most recently started ongoing appointment is announced as now`() {
        val now = at(2026, 12, 3, 14, 5)
        val appointments = listOf(
            appointment(1, LocalDateTime.of(2026, 12, 3, 13, 55), "Frühstück", 60),
            appointment(2, LocalDateTime.of(2026, 12, 3, 14, 0), "Hausarzt", 60)
        )

        val text = AnnouncementBuilder.build(now, appointments)

        assertTrue(text, text.contains("Jetzt Hausarzt."))
        assertFalse(text, text.contains("Frühstück"))
    }

    @Test
    fun `an ongoing appointment past its window yields the next upcoming one`() {
        val appointments = listOf(
            appointment(1, LocalDateTime.of(2026, 12, 3, 14, 0), "Hausarzt", 60),
            appointment(2, LocalDateTime.of(2026, 12, 3, 15, 0), "Physiotherapie", 60)
        )

        val at1420 = AnnouncementBuilder.build(at(2026, 12, 3, 14, 20), appointments)
        assertTrue(
            "at1420=" + at1420,
            at1420.contains("Um 3 Uhr nachmittags Physiotherapie.")
        )

        val at1431 = AnnouncementBuilder.build(at(2026, 12, 3, 14, 31), appointments)
        assertTrue(
            "at1431=" + at1431,
            at1431.contains("Gleich um 3 Uhr nachmittags Physiotherapie.")
        )
    }

    @Test
    fun `no further appointment is distinguished from no appointment at all`() {
        val past = appointment(
            1,
            LocalDateTime.of(2026, 12, 3, 10, 0),
            "Hausarzt",
            60
        )

        val after = AnnouncementBuilder.build(at(2026, 12, 3, 12, 0), listOf(past))
        assertTrue(after.contains("Heute ist kein weiterer Termin."))

        val none = AnnouncementBuilder.build(at(2026, 12, 3, 12, 0), emptyList())
        assertTrue(none.contains("Heute ist kein Termin."))
        assertFalse(none.contains("Heute ist kein weiterer Termin."))
    }

    @Test
    fun `past appointments warn only after their now window`() {
        val start = LocalDateTime.of(2026, 12, 3, 14, 0)

        assertFalse(
            AnnouncementBuilder.isPastAndUnannounceable(
                start,
                60,
                LocalDateTime.of(2026, 12, 3, 14, 14)
            )
        )
        assertTrue(
            AnnouncementBuilder.isPastAndUnannounceable(
                start,
                60,
                LocalDateTime.of(2026, 12, 3, 14, 15)
            )
        )
        assertFalse(
            AnnouncementBuilder.isPastAndUnannounceable(
                start,
                15,
                LocalDateTime.of(2026, 12, 3, 14, 4)
            )
        )
        assertTrue(
            AnnouncementBuilder.isPastAndUnannounceable(
                start,
                15,
                LocalDateTime.of(2026, 12, 3, 14, 5)
            )
        )
    }

    @Test
    fun `future and current appointments are never past-unannounceable`() {
        val now = LocalDateTime.of(2026, 12, 3, 14, 0)

        assertFalse(AnnouncementBuilder.isPastAndUnannounceable(now, 60, now))
        assertFalse(
            AnnouncementBuilder.isPastAndUnannounceable(
                now.plusMinutes(5),
                60,
                now
            )
        )
        assertFalse(
            AnnouncementBuilder.isPastAndUnannounceable(
                now.minusMinutes(1),
                60,
                now
            )
        )
        assertTrue(
            AnnouncementBuilder.isPastAndUnannounceable(
                now.minusDays(1),
                60,
                now
            )
        )
    }

    @Test
    fun `daily series occurrence is announced as now`() {
        val now = at(2026, 12, 3, 14, 5)
        val daily = Appointment(
            start = LocalDateTime.of(2026, 12, 1, 14, 0),
            title = "Mittagessen",
            durationMinutes = 60,
            recurrence = Recurrence.DAILY
        )
        val occurrences = AppointmentSchedule.occurrences(
            listOf(daily),
            now.toLocalDate(),
            now.toLocalDate().plusDays(1)
        )

        val text = AnnouncementBuilder.build(now, occurrences)

        assertTrue(text.contains("Jetzt Mittagessen."))
    }

    @Test
    fun `daily exception removes the occurrence`() {
        val now = at(2026, 12, 3, 14, 5)
        val daily = Appointment(
            start = LocalDateTime.of(2026, 12, 1, 14, 0),
            title = "Mittagessen",
            durationMinutes = 60,
            recurrence = Recurrence.DAILY,
            excludedDates = setOf(now.toLocalDate())
        )
        val occurrences = AppointmentSchedule.occurrences(
            listOf(daily),
            now.toLocalDate(),
            now.toLocalDate().plusDays(1)
        )

        val text = AnnouncementBuilder.build(now, occurrences)

        assertFalse(text.contains("Mittagessen"))
        assertTrue(text.contains("Heute ist kein Termin."))
    }

    @Test
    fun `evening skips tomorrows daily occurrence`() {
        val now = at(2026, 12, 3, 19, 0)
        val daily = Appointment(
            start = LocalDateTime.of(2026, 12, 1, 8, 0),
            title = "Frühstück",
            durationMinutes = 30,
            recurrence = Recurrence.DAILY
        )
        val occurrences = AppointmentSchedule.occurrences(
            listOf(daily),
            now.toLocalDate(),
            now.toLocalDate().plusDays(1)
        )

        val text = AnnouncementBuilder.build(now, occurrences)

        assertTrue(text.contains("Heute ist kein weiterer Termin."))
        assertFalse(text, text.contains("Frühstück"))
        assertFalse(text, text.contains("Morgen um"))
    }

    @Test
    fun `evening announces the first non-daily appointment tomorrow`() {
        val now = at(2026, 12, 3, 19, 0)
        val daily = Appointment(
            start = LocalDateTime.of(2026, 12, 1, 8, 0),
            title = "Frühstück",
            durationMinutes = 30,
            recurrence = Recurrence.DAILY
        )
        val weekly = Appointment(
            start = LocalDateTime.of(2026, 11, 27, 14, 0),
            title = "Friseurin",
            durationMinutes = 60,
            recurrence = Recurrence.WEEKLY
        )
        val occurrences = AppointmentSchedule.occurrences(
            listOf(daily, weekly),
            now.toLocalDate(),
            now.toLocalDate().plusDays(1)
        )

        val text = AnnouncementBuilder.build(now, occurrences)

        assertTrue(text.contains("Heute ist kein weiterer Termin."))
        assertTrue(text, text.contains("Morgen um 2 Uhr nachmittags Friseurin."))
        assertFalse(text, text.contains("Frühstück"))
    }

    @Test
    fun `period boundaries`() {
        assertEquals("Nacht", AnnouncementBuilder.period(3))
        assertEquals("Morgen", AnnouncementBuilder.period(6))
        assertEquals("Vormittag", AnnouncementBuilder.period(10))
        assertEquals("Mittag", AnnouncementBuilder.period(12))
        assertEquals("Nachmittag", AnnouncementBuilder.period(15))
        assertEquals("Abend", AnnouncementBuilder.period(20))
        assertEquals("Nacht", AnnouncementBuilder.period(23))
    }

    @Test
    fun `the title is spoken verbatim after the time phrase`() {
        val now = at(2026, 12, 3, 17, 0)
        val appointments = listOf(
            appointment(1, LocalDateTime.of(2026, 12, 3, 18, 0), "gibt es Abendessen", 60)
        )

        val text = AnnouncementBuilder.build(now, appointments)

        assertTrue(text, text.contains("Um 6 Uhr abends gibt es Abendessen."))
        // The app must not add a predicate of its own.
        assertFalse(text, text.contains("ist ein Termin"))
    }

    @Test
    fun `a trailing full stop in the title is not doubled`() {
        val now = at(2026, 12, 3, 17, 0)
        val appointments = listOf(
            appointment(1, LocalDateTime.of(2026, 12, 3, 18, 0), "gibt es Abendessen.", 60)
        )

        val text = AnnouncementBuilder.build(now, appointments)

        assertTrue(text, text.contains("Um 6 Uhr abends gibt es Abendessen."))
        assertFalse(text, text.contains(".."))
    }

    @Test
    fun `line breaks and extra spaces in the title collapse`() {
        val now = at(2026, 12, 3, 17, 0)
        val appointments = listOf(
            appointment(1, LocalDateTime.of(2026, 12, 3, 18, 0), "  gibt es\n  Abendessen  ", 60)
        )

        val text = AnnouncementBuilder.build(now, appointments)

        assertTrue(text, text.contains("Um 6 Uhr abends gibt es Abendessen."))
    }

    @Test
    fun `an over long title is cut at a word boundary`() {
        val long = "kommt die Pflegerin und bringt das Essen und die Medikamente " +
            "vorbei und bleibt noch eine ganze Weile bei uns"
        val now = at(2026, 12, 3, 17, 0)
        val appointments = listOf(
            appointment(1, LocalDateTime.of(2026, 12, 3, 18, 0), long, 60)
        )

        val spoken = AnnouncementBuilder.build(now, appointments)
            .substringAfter("Um 6 Uhr abends ")
            .removeSuffix(".")

        assertTrue("spoken=$spoken", spoken.length <= AnnouncementBuilder.MAX_TITLE_CHARS)
        // Still a prefix of what was entered, cut exactly at a space so the last
        // word is whole.
        assertTrue("spoken=$spoken", long.startsWith(spoken))
        assertFalse("spoken=$spoken", spoken.endsWith(" "))
        assertEquals("spoken=$spoken", ' ', long[spoken.length])
    }

    @Test
    fun `an empty stored title still produces a complete sentence`() {
        val now = at(2026, 12, 3, 17, 0)
        val appointments = listOf(
            appointment(1, LocalDateTime.of(2026, 12, 3, 18, 0), "   ", 60)
        )

        val text = AnnouncementBuilder.build(now, appointments)

        assertTrue(text, text.contains("Um 6 Uhr abends Termin."))
    }

    @Test
    fun `a draft sentence uses the same wording as the announcement`() {
        val now = LocalDateTime.of(2026, 12, 3, 17, 5)

        assertEquals(
            "Um 6 Uhr abends gibt es Abendessen.",
            AnnouncementBuilder.previewSentence(
                start = LocalDateTime.of(2026, 12, 3, 18, 0),
                durationMinutes = 60,
                title = "gibt es Abendessen",
                now = now
            )
        )
    }

    @Test
    fun `a draft inside the lead window is announced as soon`() {
        assertEquals(
            "Gleich um 5 Uhr 30 nachmittags gibt es Abendessen.",
            AnnouncementBuilder.previewSentence(
                start = LocalDateTime.of(2026, 12, 3, 17, 30),
                durationMinutes = 60,
                title = "gibt es Abendessen",
                now = LocalDateTime.of(2026, 12, 3, 17, 10)
            )
        )
    }

    @Test
    fun `a draft inside its now window is announced as now`() {
        assertEquals(
            "Jetzt gibt es Abendessen.",
            AnnouncementBuilder.previewSentence(
                start = LocalDateTime.of(2026, 12, 3, 18, 0),
                durationMinutes = 60,
                title = "gibt es Abendessen",
                now = LocalDateTime.of(2026, 12, 3, 18, 5)
            )
        )
    }

    @Test
    fun `a draft for tomorrow is announced with morgen`() {
        assertEquals(
            "Morgen um 9 Uhr vormittags kommt die Pflegerin.",
            AnnouncementBuilder.previewSentence(
                start = LocalDateTime.of(2026, 12, 4, 9, 0),
                durationMinutes = 60,
                title = "kommt die Pflegerin",
                now = LocalDateTime.of(2026, 12, 3, 19, 0)
            )
        )
    }

    @Test
    fun `a draft in the past is still spoken plainly`() {
        assertEquals(
            "Um 10 Uhr vormittags war der Hausarzt.",
            AnnouncementBuilder.previewSentence(
                start = LocalDateTime.of(2026, 12, 3, 10, 0),
                durationMinutes = 60,
                title = "war der Hausarzt.",
                now = LocalDateTime.of(2026, 12, 3, 15, 0)
            )
        )
    }

    @Test
    fun `compatibility word helpers delegate to the pack`() {
        val date = LocalDate.of(2026, 12, 3)

        assertEquals("Donnerstag", AnnouncementBuilder.weekday(date))
        assertEquals("Thursday", AnnouncementBuilder.weekday(date, EnglishLanguagePack))
        assertEquals("Dezember", AnnouncementBuilder.month(date))
        assertEquals("December", AnnouncementBuilder.month(date, EnglishLanguagePack))
        assertEquals("dritte", AnnouncementBuilder.ordinal(3))
        assertEquals("third", AnnouncementBuilder.ordinal(3, EnglishLanguagePack))
    }

    @Test
    fun `an over long title without spaces is cut to the limit`() {
        val long = "a".repeat(AnnouncementBuilder.MAX_TITLE_CHARS + 20)
        val now = at(2026, 12, 3, 17, 0)
        val appointments = listOf(
            appointment(1, LocalDateTime.of(2026, 12, 3, 18, 0), long, 60)
        )

        val spoken = AnnouncementBuilder.build(now, appointments)
            .substringAfter("Um 6 Uhr abends ")
            .removeSuffix(".")

        assertEquals(AnnouncementBuilder.MAX_TITLE_CHARS, spoken.length)
        assertTrue(long.startsWith(spoken))
    }
}
