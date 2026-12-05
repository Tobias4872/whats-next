package com.dementia.whatsnext

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Caregiver-list ordering: recurring series first, then one-time appointments. */
object AppointmentListOrder {
    fun forDisplay(items: List<Appointment>): List<Appointment> {
        val recurring = items
            .filter { it.recurrence != Recurrence.ONCE }
            .sortedWith(compareBy({ it.start.toLocalTime() }, { it.title }))
        val oneTime = items
            .filter { it.recurrence == Recurrence.ONCE }
            .sortedBy { it.start }
        return recurring + oneTime
    }
}

/** German labels shared by the caregiver screen and its confirmation dialogs. */
object AppointmentLabels {
    private val dateFormatter =
        DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMANY)
    private val weekdayFormatter =
        DateTimeFormatter.ofPattern("EEEE", Locale.GERMANY)
    private val timeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.GERMANY)

    fun dateLabel(date: LocalDate): String = date.format(dateFormatter)

    fun timeLabel(time: LocalTime): String = time.format(timeFormatter)

    fun scheduleLabel(appointment: Appointment): String {
        val startTime = appointment.start.format(timeFormatter)
        val endTime = appointment.start
            .plusMinutes(appointment.durationMinutes.toLong())
            .format(timeFormatter)
        return when (appointment.recurrence) {
            Recurrence.ONCE ->
                "${appointment.start.format(dateFormatter)}, " +
                    "$startTime–$endTime — ${appointment.title}"
            Recurrence.DAILY ->
                "Täglich, $startTime–$endTime — ${appointment.title}"
            Recurrence.WEEKLY ->
                "Jeden ${appointment.start.format(weekdayFormatter)}, " +
                    "$startTime–$endTime — ${appointment.title}"
        }
    }

    fun deleteTitle(appointment: Appointment): String =
        if (appointment.recurrence == Recurrence.ONCE) {
            "Termin löschen?"
        } else {
            "Terminserie löschen?"
        }

    fun deleteMessage(appointment: Appointment): String =
        if (appointment.recurrence == Recurrence.ONCE) {
            appointment.title
        } else {
            "${scheduleLabel(appointment)}\n\nAlle Termine dieser Serie werden gelöscht."
        }

    fun exceptionBadge(count: Int): String? = when {
        count <= 0 -> null
        count > 9 -> "9+"
        else -> count.toString()
    }

    fun exceptionDescription(appointment: Appointment): String =
        if (appointment.recurrence == Recurrence.ONCE) {
            "Ausnahmen nur für wiederkehrende Termine"
        } else {
            exceptionDescription(appointment.excludedDates.size)
        }

    fun exceptionDescription(count: Int): String =
        if (count == 0) {
            "Ausnahmen verwalten"
        } else {
            "Ausnahmen verwalten, $count gesetzt"
        }
}

/** Appointment-template counts shown on the caregiver settings screen. */
object AppointmentSummary {
    fun text(appointments: List<Appointment>): String {
        if (appointments.isEmpty()) return "Keine Termine"

        val once = appointments.count { it.recurrence == Recurrence.ONCE }
        val daily = appointments.count { it.recurrence == Recurrence.DAILY }
        val weekly = appointments.count { it.recurrence == Recurrence.WEEKLY }
        return listOf(
            count(once, "einmaliger", "einmalige"),
            count(daily, "täglicher", "tägliche"),
            count(weekly, "wöchentlicher", "wöchentliche")
        ).joinToString(", ")
    }

    private fun count(value: Int, singular: String, plural: String): String =
        if (value == 1) "1 $singular Termin" else "$value $plural Termine"
}

/** Duration spinner contents, including a legacy duration not in the fixed list. */
object DurationChoices {
    val fixed: List<Int> = listOf(15, 30, 45, 60, 90, 120)

    fun forExisting(existing: Appointment?): List<Int> {
        val options = fixed.toMutableList()
        if (existing != null && existing.durationMinutes !in options) {
            options.add(existing.durationMinutes)
            options.sort()
        }
        return options
    }

    fun selectedDuration(existing: Appointment?): Int =
        existing?.durationMinutes ?: 60

    fun selectedIndex(existing: Appointment?): Int =
        forExisting(existing).indexOf(selectedDuration(existing))
}

object AppointmentDefaults {
    fun newAppointmentStart(now: LocalDateTime): LocalDateTime =
        now.plusHours(1).withMinute(0).withSecond(0).withNano(0)
}

object AppointmentValidation {
    fun needsPastWarning(
        recurrence: Recurrence,
        start: LocalDateTime,
        durationMinutes: Int,
        now: LocalDateTime
    ): Boolean =
        recurrence == Recurrence.ONCE &&
            AnnouncementBuilder.isPastAndUnannounceable(start, durationMinutes, now)
}
