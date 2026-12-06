package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class AppointmentScheduleTest {

    private fun appointment(
        start: LocalDateTime,
        recurrence: Recurrence = Recurrence.ONCE,
        excludedDates: Set<LocalDate> = emptySet()
    ): Appointment = Appointment(
        start = start,
        title = "Test",
        durationMinutes = 60,
        recurrence = recurrence,
        excludedDates = excludedDates
    )

    @Test
    fun `one-time occurs only on its date`() {
        val item = appointment(LocalDateTime.of(2026, 12, 3, 14, 0))

        assertTrue(AppointmentSchedule.occursOn(item, LocalDate.of(2026, 12, 3)))
        assertFalse(AppointmentSchedule.occursOn(item, LocalDate.of(2026, 12, 4)))
        assertEquals(
            listOf(LocalDateTime.of(2026, 12, 3, 14, 0)),
            AppointmentSchedule.occurrences(
                listOf(item),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 5)
            ).map { it.start }
        )
    }

    @Test
    fun `daily expands from its start date`() {
        val item = appointment(
            LocalDateTime.of(2026, 12, 1, 8, 0),
            Recurrence.DAILY
        )

        val starts = AppointmentSchedule.occurrences(
            listOf(item),
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 3)
        ).map { it.start }

        assertEquals(
            listOf(
                LocalDateTime.of(2026, 12, 1, 8, 0),
                LocalDateTime.of(2026, 12, 2, 8, 0),
                LocalDateTime.of(2026, 12, 3, 8, 0)
            ),
            starts
        )
    }

    @Test
    fun `daily does not occur before its start`() {
        val item = appointment(
            LocalDateTime.of(2026, 12, 2, 8, 0),
            Recurrence.DAILY
        )

        val starts = AppointmentSchedule.occurrences(
            listOf(item),
            LocalDate.of(2026, 11, 30),
            LocalDate.of(2026, 12, 3)
        ).map { it.start }

        assertEquals(
            listOf(
                LocalDateTime.of(2026, 12, 2, 8, 0),
                LocalDateTime.of(2026, 12, 3, 8, 0)
            ),
            starts
        )
    }

    @Test
    fun `daily skips excluded dates`() {
        val excluded = LocalDate.of(2026, 12, 2)
        val item = appointment(
            LocalDateTime.of(2026, 12, 1, 8, 0),
            Recurrence.DAILY,
            setOf(excluded)
        )

        val starts = AppointmentSchedule.occurrences(
            listOf(item),
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 3)
        ).map { it.start }

        assertEquals(
            listOf(
                LocalDateTime.of(2026, 12, 1, 8, 0),
                LocalDateTime.of(2026, 12, 3, 8, 0)
            ),
            starts
        )
        assertFalse(AppointmentSchedule.occursOn(item, excluded))
        assertTrue(AppointmentSchedule.isOccurrenceDate(item, excluded))
    }

    @Test
    fun `weekly occurs only on the start weekday`() {
        val item = appointment(
            LocalDateTime.of(2026, 12, 1, 14, 0),
            Recurrence.WEEKLY
        )

        val starts = AppointmentSchedule.occurrences(
            listOf(item),
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 15)
        ).map { it.start }

        assertEquals(
            listOf(
                LocalDateTime.of(2026, 12, 1, 14, 0),
                LocalDateTime.of(2026, 12, 8, 14, 0),
                LocalDateTime.of(2026, 12, 15, 14, 0)
            ),
            starts
        )
        assertFalse(
            AppointmentSchedule.occursOn(item, LocalDate.of(2026, 12, 3))
        )
    }

    @Test
    fun `weekly expands from a later date`() {
        val item = appointment(
            LocalDateTime.of(2026, 12, 1, 14, 0),
            Recurrence.WEEKLY
        )

        val starts = AppointmentSchedule.occurrences(
            listOf(item),
            LocalDate.of(2026, 12, 3),
            LocalDate.of(2026, 12, 15)
        ).map { it.start }

        assertEquals(
            listOf(
                LocalDateTime.of(2026, 12, 8, 14, 0),
                LocalDateTime.of(2026, 12, 15, 14, 0)
            ),
            starts
        )
    }

    @Test
    fun `weekly skips excluded occurrences`() {
        val excluded = LocalDate.of(2026, 12, 8)
        val item = appointment(
            LocalDateTime.of(2026, 12, 1, 14, 0),
            Recurrence.WEEKLY,
            setOf(excluded)
        )

        val starts = AppointmentSchedule.occurrences(
            listOf(item),
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 15)
        ).map { it.start }

        assertEquals(
            listOf(
                LocalDateTime.of(2026, 12, 1, 14, 0),
                LocalDateTime.of(2026, 12, 15, 14, 0)
            ),
            starts
        )
    }

    @Test
    fun `next occurrence chooses the next valid date`() {
        val daily = appointment(
            LocalDateTime.of(2026, 12, 1, 8, 0),
            Recurrence.DAILY
        )
        assertEquals(
            LocalDate.of(2026, 12, 3),
            AppointmentSchedule.nextOccurrence(daily, LocalDate.of(2026, 12, 3))
        )

        val weekly = appointment(
            LocalDateTime.of(2026, 12, 1, 14, 0),
            Recurrence.WEEKLY
        )
        assertEquals(
            LocalDate.of(2026, 12, 8),
            AppointmentSchedule.nextOccurrence(weekly, LocalDate.of(2026, 12, 3))
        )

        val once = appointment(LocalDateTime.of(2026, 12, 3, 14, 0))
        assertEquals(
            LocalDate.of(2026, 12, 3),
            AppointmentSchedule.nextOccurrence(once, LocalDate.of(2026, 12, 3))
        )
        assertNull(
            AppointmentSchedule.nextOccurrence(once, LocalDate.of(2026, 12, 4))
        )
    }

    @Test
    fun `excluded dates are skipped by next occurrence`() {
        val daily = appointment(
            LocalDateTime.of(2026, 12, 1, 8, 0),
            Recurrence.DAILY,
            setOf(LocalDate.of(2026, 12, 3))
        )

        assertEquals(
            LocalDate.of(2026, 12, 4),
            AppointmentSchedule.nextOccurrence(daily, LocalDate.of(2026, 12, 3))
        )
    }

    @Test
    fun `a reversed range has no occurrences`() {
        val item = appointment(
            LocalDateTime.of(2026, 12, 3, 14, 0),
            Recurrence.DAILY
        )

        assertEquals(
            emptyList<Appointment>(),
            AppointmentSchedule.occurrences(
                listOf(item),
                LocalDate.of(2026, 12, 5),
                LocalDate.of(2026, 12, 1)
            )
        )
    }

    @Test
    fun `weekly next occurrence skips excluded dates`() {
        val weekly = appointment(
            LocalDateTime.of(2026, 12, 1, 14, 0),
            Recurrence.WEEKLY,
            setOf(LocalDate.of(2026, 12, 8))
        )

        assertEquals(
            LocalDate.of(2026, 12, 15),
            AppointmentSchedule.nextOccurrence(weekly, LocalDate.of(2026, 12, 8))
        )
    }

    @Test
    fun `one-time occurrences outside the range are skipped`() {
        val item = appointment(LocalDateTime.of(2026, 12, 3, 14, 0))

        assertEquals(
            emptyList<Appointment>(),
            AppointmentSchedule.occurrences(
                listOf(item),
                LocalDate.of(2026, 12, 5),
                LocalDate.of(2026, 12, 10)
            )
        )
        assertEquals(
            emptyList<Appointment>(),
            AppointmentSchedule.occurrences(
                listOf(item),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 2)
            )
        )
    }

    @Test
    fun `an excluded one-time occurrence is skipped`() {
        val item = appointment(
            start = LocalDateTime.of(2026, 12, 3, 14, 0),
            excludedDates = setOf(LocalDate.of(2026, 12, 3))
        )

        assertEquals(
            emptyList<Appointment>(),
            AppointmentSchedule.occurrences(
                listOf(item),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 5)
            )
        )
    }

    @Test
    fun `one-time next occurrence is null when its date is excluded`() {
        val item = appointment(
            start = LocalDateTime.of(2026, 12, 3, 14, 0),
            excludedDates = setOf(LocalDate.of(2026, 12, 3))
        )

        assertNull(
            AppointmentSchedule.nextOccurrence(item, LocalDate.of(2026, 12, 3))
        )
    }
}
