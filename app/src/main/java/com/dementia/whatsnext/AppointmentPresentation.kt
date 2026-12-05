package com.dementia.whatsnext

import java.time.LocalDate
import java.time.LocalDateTime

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

/**
 * Labels shared by the caregiver screen and its confirmation dialogs.
 *
 * The default German pack keeps the existing unit tests and callers working;
 * the caregiver UI passes its active pack explicitly.
 */
object AppointmentLabels {

    fun dateLabel(date: LocalDate, pack: LanguagePack = GermanLanguagePack): String =
        pack.dateLabel(date)

    fun timeLabel(time: java.time.LocalTime, pack: LanguagePack = GermanLanguagePack): String =
        pack.timeLabel(time)

    fun scheduleLabel(
        appointment: Appointment,
        pack: LanguagePack = GermanLanguagePack
    ): String = pack.scheduleLabel(appointment)

    fun deleteTitle(
        appointment: Appointment,
        pack: LanguagePack = GermanLanguagePack
    ): String = pack.deleteTitle(appointment)

    fun deleteMessage(
        appointment: Appointment,
        pack: LanguagePack = GermanLanguagePack
    ): String = pack.deleteMessage(appointment)

    fun exceptionBadge(count: Int): String? = when {
        count <= 0 -> null
        count > 9 -> "9+"
        else -> count.toString()
    }

    fun exceptionDescription(
        appointment: Appointment,
        pack: LanguagePack = GermanLanguagePack
    ): String = pack.exceptionDescription(appointment)

    fun exceptionDescription(
        count: Int,
        pack: LanguagePack = GermanLanguagePack
    ): String = pack.exceptionDescription(count)
}

/** Appointment-template counts shown on the caregiver settings screen. */
object AppointmentSummary {
    fun text(
        appointments: List<Appointment>,
        pack: LanguagePack = GermanLanguagePack
    ): String = pack.appointmentSummary(appointments)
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
            AnnouncementPlanner.isPastAndUnannounceable(start, durationMinutes, now)
}
