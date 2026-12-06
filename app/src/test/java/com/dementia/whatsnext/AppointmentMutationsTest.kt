package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class AppointmentMutationsTest {

    private fun once(
        id: Long = 0L,
        start: LocalDateTime = LocalDateTime.of(2026, 12, 3, 14, 0),
        title: String = "Hausarzt",
        duration: Int = 60,
        excluded: Set<LocalDate> = emptySet()
    ): Appointment = Appointment(
        id = id,
        start = start,
        title = title,
        durationMinutes = duration,
        recurrence = Recurrence.ONCE,
        excludedDates = excluded
    )

    private fun daily(
        id: Long = 0L,
        start: LocalDateTime = LocalDateTime.of(2026, 12, 1, 8, 0),
        title: String = "Frühstück",
        duration: Int = 30,
        excluded: Set<LocalDate> = emptySet()
    ): Appointment = Appointment(
        id = id,
        start = start,
        title = title,
        durationMinutes = duration,
        recurrence = Recurrence.DAILY,
        excludedDates = excluded
    )

    private fun weekly(
        id: Long = 0L,
        start: LocalDateTime = LocalDateTime.of(2026, 12, 7, 14, 0),
        title: String = "Physiotherapie",
        duration: Int = 60,
        excluded: Set<LocalDate> = emptySet()
    ): Appointment = Appointment(
        id = id,
        start = start,
        title = title,
        durationMinutes = duration,
        recurrence = Recurrence.WEEKLY,
        excludedDates = excluded
    )

    @Test
    fun `add assigns the next id after the highest one`() {
        val existing = listOf(once(id = 5), once(id = 3), once(id = 7))
        val result = AppointmentMutations.add(
            existing,
            once(title = "Zahnarzt")
        ) as AppointmentMutation.Success

        assertEquals(8L, result.changed!!.id)
        assertEquals(4, result.appointments.size)
    }

    @Test
    fun `add strips exceptions from a one-time appointment`() {
        val result = AppointmentMutations.add(
            emptyList(),
            once(excluded = setOf(LocalDate.of(2026, 12, 3)))
        ) as AppointmentMutation.Success

        assertTrue(result.changed!!.excludedDates.isEmpty())
    }

    @Test
    fun `add keeps exceptions on a series`() {
        val excluded = setOf(LocalDate.of(2026, 12, 8))
        val result = AppointmentMutations.add(
            emptyList(),
            daily(excluded = excluded)
        ) as AppointmentMutation.Success

        assertEquals(excluded, result.changed!!.excludedDates)
    }

    @Test
    fun `update preserves id and skipped dates`() {
        val excluded = setOf(LocalDate.of(2026, 12, 8))
        val existing = daily(id = 4, excluded = excluded)
        val edited = daily(id = 4, start = LocalDateTime.of(2026, 12, 2, 9, 0))

        val result = AppointmentMutations.update(listOf(existing), edited)
            as AppointmentMutation.Success

        assertEquals(4L, result.changed!!.id)
        assertEquals(LocalDateTime.of(2026, 12, 2, 9, 0), result.changed!!.start)
        assertEquals(excluded, result.changed!!.excludedDates)
    }

    @Test
    fun `turning a series into a one-time appointment clears exceptions`() {
        val existing = daily(
            id = 4,
            excluded = setOf(LocalDate.of(2026, 12, 8))
        )
        val edited = once(id = 4)

        val result = AppointmentMutations.update(listOf(existing), edited)
            as AppointmentMutation.Success

        assertEquals(4L, result.changed!!.id)
        assertTrue(result.changed!!.excludedDates.isEmpty())
    }

    @Test
    fun `update rejects an unknown id`() {
        assertEquals(
            AppointmentMutation.Rejected(MutationError.NOT_FOUND),
            AppointmentMutations.update(listOf(once(id = 1)), once(id = 99))
        )
    }

    @Test
    fun `delete removes only the matching id`() {
        val first = once(id = 1, title = "A")
        val second = once(id = 2, title = "B")

        val result = AppointmentMutations.delete(listOf(first, second), id = 1)
            as AppointmentMutation.Success

        assertEquals(listOf(second), result.appointments)
    }

    @Test
    fun `addException rejects unknown id`() {
        assertEquals(
            AppointmentMutation.Rejected(MutationError.NOT_FOUND),
            AppointmentMutations.addException(
                listOf(daily(id = 1)),
                id = 99,
                date = LocalDate.of(2026, 12, 8)
            )
        )
    }

    @Test
    fun `addException rejects a one-time appointment`() {
        assertEquals(
            AppointmentMutation.Rejected(MutationError.ONE_TIME_HAS_NO_EXCEPTIONS),
            AppointmentMutations.addException(
                listOf(once(id = 1)),
                id = 1,
                date = LocalDate.of(2026, 12, 3)
            )
        )
    }

    @Test
    fun `addException rejects an already excluded date`() {
        val excluded = LocalDate.of(2026, 12, 8)
        assertEquals(
            AppointmentMutation.Rejected(MutationError.DATE_ALREADY_EXCLUDED),
            AppointmentMutations.addException(
                listOf(daily(id = 1, excluded = setOf(excluded))),
                id = 1,
                date = excluded
            )
        )
    }

    @Test
    fun `addException rejects a non-occurrence date`() {
        assertEquals(
            AppointmentMutation.Rejected(MutationError.DATE_NOT_AN_OCCURRENCE),
            AppointmentMutations.addException(
                listOf(weekly(id = 1)),
                id = 1,
                date = LocalDate.of(2026, 12, 8)
            )
        )
        assertEquals(
            AppointmentMutation.Rejected(MutationError.DATE_NOT_AN_OCCURRENCE),
            AppointmentMutations.addException(
                listOf(weekly(id = 1)),
                id = 1,
                date = LocalDate.of(2026, 12, 1)
            )
        )
    }

    @Test
    fun `addException adds a valid occurrence`() {
        val date = LocalDate.of(2026, 12, 14)
        val result = AppointmentMutations.addException(
            listOf(weekly(id = 1)),
            id = 1,
            date = date
        ) as AppointmentMutation.Success

        assertEquals(setOf(date), result.appointments.single().excludedDates)
    }

    @Test
    fun `removeException removes the date`() {
        val date = LocalDate.of(2026, 12, 14)
        val result = AppointmentMutations.removeException(
            listOf(weekly(id = 1, excluded = setOf(date))),
            id = 1,
            date = date
        ) as AppointmentMutation.Success

        assertTrue(result.appointments.single().excludedDates.isEmpty())
    }

    @Test
    fun `removeException rejects an unknown id`() {
        assertEquals(
            AppointmentMutation.Rejected(MutationError.NOT_FOUND),
            AppointmentMutations.removeException(
                listOf(weekly(id = 1)),
                id = 99,
                date = LocalDate.of(2026, 12, 14)
            )
        )
    }

    @Test
    fun `removeException rejects a one-time appointment`() {
        assertEquals(
            AppointmentMutation.Rejected(MutationError.ONE_TIME_HAS_NO_EXCEPTIONS),
            AppointmentMutations.removeException(
                listOf(once(id = 1)),
                id = 1,
                date = LocalDate.of(2026, 12, 3)
            )
        )
    }
}
