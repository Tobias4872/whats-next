package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class EnglishLanguagePackTest {

    private val pack = EnglishLanguagePack

    private fun appointment(
        start: LocalDateTime,
        title: String,
        durationMinutes: Int = 60,
        recurrence: Recurrence = Recurrence.ONCE
    ): Appointment = Appointment(
        start = start,
        title = title,
        durationMinutes = durationMinutes,
        recurrence = recurrence
    )

    @Test
    fun `english clock and appointment labels`() {
        val date = LocalDate.of(2026, 12, 3)
        val time = LocalTime.of(18, 5)
        val now = ZonedDateTime.of(2026, 12, 3, 18, 5, 0, 0, ZoneId.of("Europe/London"))

        assertEquals("Thursday, 3 December", ClockText.date(now, pack))
        assertEquals("6:05", ClockText.time(now, pack))
        assertEquals("Thursday, 3 December 2026", pack.dateLabel(date))
        assertEquals("18:05", pack.timeLabel(time))
        assertEquals("Thursday", pack.weekday(date))
        assertEquals("December", pack.month(date))
        assertEquals("Thursday, 3 December", pack.datePhrase(date))
        assertEquals("Hello", pack.salutation())
    }

    @Test
    fun `english schedule labels cover once daily and weekly`() {
        val once = appointment(
            start = LocalDateTime.of(2026, 12, 3, 18, 0),
            title = "Dinner"
        )
        val daily = appointment(
            start = LocalDateTime.of(2026, 12, 1, 8, 0),
            title = "Breakfast",
            durationMinutes = 30,
            recurrence = Recurrence.DAILY
        )
        val weekly = appointment(
            start = LocalDateTime.of(2026, 12, 7, 14, 0),
            title = "Physiotherapy",
            recurrence = Recurrence.WEEKLY
        )

        assertEquals(
            "Thursday, 3 December 2026, 18:00–19:00 — Dinner",
            pack.scheduleLabel(once)
        )
        assertEquals("Daily, 08:00–08:30 — Breakfast", pack.scheduleLabel(daily))
        assertEquals(
            "Every Monday, 14:00–15:00 — Physiotherapy",
            pack.scheduleLabel(weekly)
        )
    }

    @Test
    fun `english summary and dialog labels`() {
        val once = appointment(
            start = LocalDateTime.of(2026, 12, 3, 18, 0),
            title = "Dinner"
        )
        val daily = appointment(
            start = LocalDateTime.of(2026, 12, 1, 8, 0),
            title = "Breakfast",
            durationMinutes = 30,
            recurrence = Recurrence.DAILY
        )
        val weekly = appointment(
            start = LocalDateTime.of(2026, 12, 7, 14, 0),
            title = "Physiotherapy",
            recurrence = Recurrence.WEEKLY
        )

        assertEquals("No appointments", pack.appointmentSummary(emptyList()))
        assertEquals(
            "0 one-time appointments, 1 daily appointment, 1 weekly appointment",
            pack.appointmentSummary(listOf(daily, weekly))
        )
        assertEquals("1 one-time appointment", pack.summaryPart(1, Recurrence.ONCE))
        assertEquals("2 one-time appointments", pack.summaryPart(2, Recurrence.ONCE))
        assertEquals("1 daily appointment", pack.summaryPart(1, Recurrence.DAILY))
        assertEquals("2 daily appointments", pack.summaryPart(2, Recurrence.DAILY))
        assertEquals("1 weekly appointment", pack.summaryPart(1, Recurrence.WEEKLY))
        assertEquals("2 weekly appointments", pack.summaryPart(2, Recurrence.WEEKLY))

        assertEquals("Delete appointment?", pack.deleteTitle(once))
        assertEquals("Dinner", pack.deleteMessage(once))
        assertEquals("Delete recurring series?", pack.deleteTitle(daily))
        assertEquals(
            "Daily, 08:00–08:30 — Breakfast\n\n" +
                "All appointments in this series will be deleted.",
            pack.deleteMessage(daily)
        )

        assertEquals(
            "Exceptions are only for recurring appointments",
            pack.exceptionDescription(once)
        )
        assertEquals("Manage exceptions", pack.exceptionDescription(0))
        assertEquals("Manage exceptions, 2 set", pack.exceptionDescription(2))
        assertEquals("Manage exceptions", pack.exceptionDescription(daily))
        assertEquals("appointment", pack.titleFallback())
        assertEquals("appointment", pack.cleanTitle("   "))
    }

    @Test
    fun `english time of day boundaries`() {
        val periods = mapOf(
            0 to "Night",
            4 to "Night",
            5 to "Morning",
            8 to "Morning",
            9 to "Late morning",
            11 to "Late morning",
            12 to "Midday",
            13 to "Midday",
            14 to "Afternoon",
            17 to "Afternoon",
            18 to "Evening",
            21 to "Evening",
            22 to "Night",
            23 to "Night"
        )
        val appointmentPeriods = mapOf(
            0 to "at night",
            4 to "at night",
            5 to "in the morning",
            8 to "in the morning",
            9 to "in the late morning",
            11 to "in the late morning",
            12 to "at midday",
            13 to "at midday",
            14 to "in the afternoon",
            17 to "in the afternoon",
            18 to "in the evening",
            21 to "in the evening",
            22 to "at night",
            23 to "at night"
        )

        periods.forEach { (hour, word) ->
            assertEquals("period at $hour", word, pack.period(hour))
        }
        appointmentPeriods.forEach { (hour, word) ->
            assertEquals("appointment period at $hour", word, pack.appointmentPeriod(hour))
        }
        assertEquals("evening", pack.timeOfDay(20))
    }

    @Test
    fun `english ordinals times and numbers`() {
        assertEquals("first", pack.ordinal(1))
        assertEquals("twenty-first", pack.ordinal(21))
        assertEquals("thirty-first", pack.ordinal(31))
        assertEquals("", pack.ordinal(0))
        assertEquals("", pack.ordinal(32))

        assertEquals("twenty past three", pack.spokenTime(LocalTime.of(15, 20)))
        assertEquals("twenty-one past three", pack.spokenTime(LocalTime.of(15, 21)))
        assertEquals("quarter to one", pack.spokenTime(LocalTime.of(12, 45)))
        assertEquals("quarter to one", pack.spokenTime(LocalTime.of(0, 45)))

        assertEquals(
            "twelve oh five at night",
            pack.appointmentTime(LocalTime.of(0, 5))
        )
        assertEquals(
            "twelve o'clock at midday",
            pack.appointmentTime(LocalTime.of(12, 0))
        )
        assertEquals(
            "six twenty in the evening",
            pack.appointmentTime(LocalTime.of(18, 20))
        )
        assertEquals(
            "six twenty-one in the evening",
            pack.appointmentTime(LocalTime.of(18, 21))
        )

        assertEquals("twelve", pack.spokenHourWord(0))
        assertEquals("twelve", pack.spokenHourWord(12))
        assertEquals("one", pack.spokenHourWord(13))
        assertEquals("six", pack.spokenHourWord(18))
        assertEquals("", pack.spokenMinuteWord(0))
        assertEquals("five", pack.spokenMinuteWord(5))
        assertEquals("twenty-one", pack.spokenMinuteWord(21))
    }

    @Test
    fun `english when text covers every plan kind`() {
        val start = LocalDateTime.of(2026, 12, 3, 18, 5)

        assertEquals("Now", pack.whenText(AppointmentWhen.NOW, start))
        assertEquals(
            "Soon at six oh five in the evening",
            pack.whenText(AppointmentWhen.SOON, start)
        )
        assertEquals(
            "At six oh five in the evening",
            pack.whenText(AppointmentWhen.AT, start)
        )
        assertEquals(
            "Tomorrow at six oh five in the evening",
            pack.whenText(AppointmentWhen.TOMORROW, start)
        )
    }

    @Test
    fun `english brightness image labels and country names`() {
        assertEquals("very dark", pack.brightnessWord(20))
        assertEquals("dark", pack.brightnessWord(21))
        assertEquals("dark", pack.brightnessWord(35))
        assertEquals("medium", pack.brightnessWord(36))
        assertEquals("medium", pack.brightnessWord(60))
        assertEquals("bright", pack.brightnessWord(61))

        assertEquals(
            "Night calendar",
            pack.buttonImageLabel(ButtonImageCatalog.NIGHT_ID)
        )
        assertEquals("Calendar", pack.buttonImageLabel(null))
        assertEquals("Calendar", pack.buttonImageLabel("missing"))

        assertEquals("Germany", pack.voiceCountryName("de", "German"))
        assertEquals("Austria", pack.voiceCountryName("AT", "German"))
        assertEquals("Switzerland", pack.voiceCountryName("ch", "German"))
        assertEquals("French", pack.voiceCountryName("FR", "French"))
    }
}
