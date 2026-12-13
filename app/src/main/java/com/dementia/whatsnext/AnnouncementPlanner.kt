package com.dementia.whatsnext

import java.time.LocalDateTime
import java.time.ZonedDateTime

/** Which time phrase an appointment sentence needs. */
enum class AppointmentWhen {
    NOW,
    SOON,
    AT,
    TOMORROW
}

data class PlannedAppointment(
    val appointment: Appointment,
    val whenKind: AppointmentWhen,
    val start: LocalDateTime
)

/**
 * Language-free announcement plan. It only decides *what* is relevant; the
 * language pack and the caregiver's templates decide *how* it is said.
 */
data class AnnouncementPlan(
    val now: ZonedDateTime,
    val appointment: PlannedAppointment?,
    val hadAppointmentsToday: Boolean
)

object AnnouncementPlanner {

    private const val LEAD_MINUTES = 30L
    private const val MAX_NOW_MINUTES = 15L

    /**
     * From this hour the clock previews tomorrow's first non-daily
     * appointment, and the screen shows the evening picture when nothing is
     * left today, until midnight.
     */
    const val EVENING_HOUR = 18

    fun plan(now: ZonedDateTime, appointments: List<Appointment>): AnnouncementPlan {
        val date = now.toLocalDate()
        val nowLocal = now.toLocalDateTime()
        val todays = appointments.filter { it.start.toLocalDate() == date }

        val ongoing = todays
            .filter { isInNowWindow(it, nowLocal) }
            .maxByOrNull { it.start }
        val upcoming = todays
            .filter { it.start.isAfter(nowLocal) }
            .minByOrNull { it.start }

        val planned = when {
            ongoing != null -> PlannedAppointment(ongoing, AppointmentWhen.NOW, ongoing.start)

            upcoming != null -> PlannedAppointment(
                upcoming,
                if (!upcoming.start.isAfter(nowLocal.plusMinutes(LEAD_MINUTES))) {
                    AppointmentWhen.SOON
                } else {
                    AppointmentWhen.AT
                },
                upcoming.start
            )

            now.hour >= EVENING_HOUR -> appointments
                .filter { it.start.toLocalDate() == date.plusDays(1) }
                .filterNot { it.isRoutineDaily() }
                .minByOrNull { it.start }
                ?.let { PlannedAppointment(it, AppointmentWhen.TOMORROW, it.start) }

            else -> null
        }

        return AnnouncementPlan(
            now = now,
            appointment = planned,
            hadAppointmentsToday = todays.isNotEmpty()
        )
    }

    /**
     * A daily series is routine (breakfast, lunch); the evening preview only
     * points at one-time and weekly appointments, so it does not end every day
     * with the same sentence. A day with only daily series is announced as
     * "no more today" alone.
     */
    private fun Appointment.isRoutineDaily(): Boolean = recurrence == Recurrence.DAILY

    /**
     * Used by the appointment editor to warn about a one-time appointment that
     * is already outside the announcement window.
     */
    fun isPastAndUnannounceable(
        start: LocalDateTime,
        durationMinutes: Int,
        now: LocalDateTime
    ): Boolean {
        val end = nowWindowEnd(start, durationMinutes)
        return start.isBefore(now) && !now.isBefore(end)
    }

    fun isInNowWindow(appointment: Appointment, now: LocalDateTime): Boolean =
        !now.isBefore(appointment.start) &&
            now.isBefore(nowWindowEnd(appointment.start, appointment.durationMinutes))

    fun nowWindowEnd(start: LocalDateTime, durationMinutes: Int): LocalDateTime {
        val minutes = minOf(MAX_NOW_MINUTES, (durationMinutes / 3).toLong())
        return start.plusMinutes(minutes)
    }
}
