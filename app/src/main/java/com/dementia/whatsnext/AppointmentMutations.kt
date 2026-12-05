package com.dementia.whatsnext

import java.time.LocalDate

enum class MutationError {
    NOT_FOUND,
    ONE_TIME_HAS_NO_EXCEPTIONS,
    DATE_ALREADY_EXCLUDED,
    DATE_NOT_AN_OCCURRENCE
}

sealed interface AppointmentMutation {
    data class Success(
        val appointments: List<Appointment>,
        val changed: Appointment? = null
    ) : AppointmentMutation

    data class Rejected(val reason: MutationError) : AppointmentMutation
}

/**
 * Pure appointment-list changes. Storage and UI are responsible for persisting
 * the returned list and reporting [AppointmentMutation.Rejected] to the user.
 */
object AppointmentMutations {
    fun add(appointments: List<Appointment>, appointment: Appointment): AppointmentMutation {
        val nextId = (appointments.maxOfOrNull { it.id } ?: 0L) + 1L
        val stored = appointment.copy(
            id = nextId,
            excludedDates = if (appointment.recurrence == Recurrence.ONCE) {
                emptySet()
            } else {
                appointment.excludedDates
            }
        )
        return AppointmentMutation.Success(appointments + stored, stored)
    }

    fun update(appointments: List<Appointment>, appointment: Appointment): AppointmentMutation {
        val index = appointments.indexOfFirst { it.id == appointment.id }
        if (index < 0) return AppointmentMutation.Rejected(MutationError.NOT_FOUND)
        val stored = mergeEdit(appointments[index], appointment)
        return AppointmentMutation.Success(
            appointments.toMutableList().apply { set(index, stored) },
            stored
        )
    }

    fun delete(appointments: List<Appointment>, id: Long): AppointmentMutation =
        AppointmentMutation.Success(appointments.filterNot { it.id == id })

    fun addException(
        appointments: List<Appointment>,
        id: Long,
        date: LocalDate
    ): AppointmentMutation {
        val index = appointments.indexOfFirst { it.id == id }
        if (index < 0) return AppointmentMutation.Rejected(MutationError.NOT_FOUND)
        val appointment = appointments[index]
        if (appointment.recurrence == Recurrence.ONCE) {
            return AppointmentMutation.Rejected(MutationError.ONE_TIME_HAS_NO_EXCEPTIONS)
        }
        if (date in appointment.excludedDates) {
            return AppointmentMutation.Rejected(MutationError.DATE_ALREADY_EXCLUDED)
        }
        if (!AppointmentSchedule.isOccurrenceDate(appointment, date)) {
            return AppointmentMutation.Rejected(MutationError.DATE_NOT_AN_OCCURRENCE)
        }
        val stored = appointment.copy(excludedDates = appointment.excludedDates + date)
        return AppointmentMutation.Success(
            appointments.toMutableList().apply { set(index, stored) }
        )
    }

    fun removeException(
        appointments: List<Appointment>,
        id: Long,
        date: LocalDate
    ): AppointmentMutation {
        val index = appointments.indexOfFirst { it.id == id }
        if (index < 0) return AppointmentMutation.Rejected(MutationError.NOT_FOUND)
        val appointment = appointments[index]
        if (appointment.recurrence == Recurrence.ONCE) {
            return AppointmentMutation.Rejected(MutationError.ONE_TIME_HAS_NO_EXCEPTIONS)
        }
        val stored = appointment.copy(excludedDates = appointment.excludedDates - date)
        return AppointmentMutation.Success(
            appointments.toMutableList().apply { set(index, stored) }
        )
    }
}
