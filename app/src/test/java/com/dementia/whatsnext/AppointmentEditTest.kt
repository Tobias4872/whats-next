package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class AppointmentEditTest {

    private val monday = LocalDateTime.of(2026, 12, 7, 14, 0)
    private val series = Appointment(
        id = 4L,
        start = monday,
        title = "Physiotherapie",
        durationMinutes = 60,
        recurrence = Recurrence.WEEKLY,
        excludedDates = setOf(
            LocalDate.of(2026, 12, 14),
            LocalDate.of(2026, 12, 21)
        )
    )

    @Test
    fun `edit keeps the id of the stored appointment`() {
        val edited = series.copy(id = 0L, title = "Krankengymnastik")

        assertEquals(4L, mergeEdit(series, edited).id)
    }

    @Test
    fun `edit keeps excluded dates when the series is rescheduled`() {
        val edited = series.copy(start = monday.plusHours(2), durationMinutes = 90)

        val merged = mergeEdit(series, edited)

        assertEquals(series.excludedDates, merged.excludedDates)
        assertEquals(monday.plusHours(2), merged.start)
        assertEquals(90, merged.durationMinutes)
    }

    @Test
    fun `edit keeping a recurrence also keeps excluded dates`() {
        val edited = series.copy(recurrence = Recurrence.DAILY)

        assertEquals(series.excludedDates, mergeEdit(series, edited).excludedDates)
        assertEquals(Recurrence.DAILY, mergeEdit(series, edited).recurrence)
    }

    @Test
    fun `turning a series into a one-time appointment clears excluded dates`() {
        val edited = series.copy(recurrence = Recurrence.ONCE)

        val merged = mergeEdit(series, edited)

        assertTrue(merged.excludedDates.isEmpty())
        assertEquals(Recurrence.ONCE, merged.recurrence)
    }

    @Test
    fun `editing a one-time appointment still drops no data`() {
        val once = Appointment(
            id = 9L,
            start = monday,
            title = "Hausarzt",
            durationMinutes = 30
        )

        val merged = mergeEdit(once, once.copy(id = 0L, title = "Zahnarzt"))

        assertEquals(9L, merged.id)
        assertEquals("Zahnarzt", merged.title)
        assertTrue(merged.excludedDates.isEmpty())
    }
}
