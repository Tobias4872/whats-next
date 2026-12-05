package com.dementia.whatsnext

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters

/**
 * Pure occurrence expansion for one-time, daily and weekly appointments.
 *
 * `Appointment.start` is the first occurrence. A weekly series recurs on the
 * weekday of that first occurrence. `excludedDates` removes individual
 * occurrences without removing the series.
 */
object AppointmentSchedule {

    fun isOccurrenceDate(appointment: Appointment, date: LocalDate): Boolean {
        val startDate = appointment.start.toLocalDate()
        if (date.isBefore(startDate)) return false
        return when (appointment.recurrence) {
            Recurrence.ONCE -> date == startDate
            Recurrence.DAILY -> true
            Recurrence.WEEKLY -> date.dayOfWeek == startDate.dayOfWeek
        }
    }

    fun occursOn(appointment: Appointment, date: LocalDate): Boolean =
        isOccurrenceDate(appointment, date) && date !in appointment.excludedDates

    fun occurrences(
        appointments: List<Appointment>,
        from: LocalDate,
        to: LocalDate
    ): List<Appointment> {
        if (to.isBefore(from)) return emptyList()
        return buildList {
            appointments.forEach { appointment ->
                when (appointment.recurrence) {
                    Recurrence.ONCE -> {
                        val date = appointment.start.toLocalDate()
                        if (!date.isBefore(from) && !date.isAfter(to) &&
                            occursOn(appointment, date)
                        ) {
                            add(appointment)
                        }
                    }

                    Recurrence.DAILY -> {
                        var date = maxOf(appointment.start.toLocalDate(), from)
                        while (!date.isAfter(to)) {
                            if (occursOn(appointment, date)) {
                                add(appointment.atDate(date))
                            }
                            date = date.plusDays(1)
                        }
                    }

                    Recurrence.WEEKLY -> {
                        val startDate = appointment.start.toLocalDate()
                        var date = maxOf(startDate, from)
                        if (date.dayOfWeek != startDate.dayOfWeek) {
                            date = date.with(TemporalAdjusters.next(startDate.dayOfWeek))
                        }
                        while (!date.isAfter(to)) {
                            if (occursOn(appointment, date)) {
                                add(appointment.atDate(date))
                            }
                            date = date.plusWeeks(1)
                        }
                    }
                }
            }
        }.sortedBy { it.start }
    }

    /**
     * Next occurrence on or after [from], or null for a past one-time
     * appointment. Used to choose a sensible default in the exception dialog.
     */
    fun nextOccurrence(appointment: Appointment, from: LocalDate): LocalDate? {
        val startDate = appointment.start.toLocalDate()
        var date = maxOf(startDate, from)
        return when (appointment.recurrence) {
            Recurrence.ONCE ->
                startDate.takeIf { it == date && it !in appointment.excludedDates }

            Recurrence.DAILY -> {
                while (date in appointment.excludedDates) date = date.plusDays(1)
                date
            }

            Recurrence.WEEKLY -> {
                if (date.dayOfWeek != startDate.dayOfWeek) {
                    date = date.with(TemporalAdjusters.next(startDate.dayOfWeek))
                }
                while (date in appointment.excludedDates) date = date.plusWeeks(1)
                date
            }
        }
    }

    private fun Appointment.atDate(date: LocalDate): Appointment =
        copy(start = LocalDateTime.of(date, start.toLocalTime()))
}
