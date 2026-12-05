package com.dementia.whatsnext

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Compatibility facade around [AnnouncementPlanner] and [AnnouncementRenderer].
 *
 * New code should use the planner/renderer directly. The default arguments keep
 * the old German behaviour and its tests intact.
 */
object AnnouncementBuilder {

    /** Upper bound for the short appointment title; the caregiver field uses it. */
    const val MAX_TITLE_CHARS = 90

    /** Upper bound for a caregiver-written spoken template. */
    const val MAX_SPOKEN_TEMPLATE_CHARS = SpokenTemplateEngine.MAX_TEMPLATE_CHARS

    fun build(
        now: ZonedDateTime,
        appointments: List<Appointment>,
        templates: SpokenTemplates = SpokenTemplates.defaults(AppLanguage.GERMAN),
        pack: LanguagePack = GermanLanguagePack
    ): String = AnnouncementRenderer.render(
        AnnouncementPlanner.plan(now, appointments),
        templates,
        pack
    )

    /**
     * Used when the stored appointments cannot be read. It must never claim that
     * there are no appointments: say the date/time and ask for a caregiver.
     */
    fun buildUnavailable(
        now: ZonedDateTime,
        templates: SpokenTemplates = SpokenTemplates.defaults(AppLanguage.GERMAN),
        pack: LanguagePack = GermanLanguagePack
    ): String = AnnouncementRenderer.renderUnavailable(
        AnnouncementPlanner.plan(now, emptyList()),
        templates,
        pack
    )

    /**
     * The sentence one appointment produces, for the caregiver screen to play a
     * draft before it is saved. Shares the planner and renderer with [build], so
     * the preview cannot drift from what the clock will say.
     */
    fun previewSentence(
        start: LocalDateTime,
        durationMinutes: Int,
        title: String,
        now: LocalDateTime,
        templates: SpokenTemplates = SpokenTemplates.defaults(AppLanguage.GERMAN),
        pack: LanguagePack = GermanLanguagePack,
        spokenTemplate: String? = null
    ): String {
        val appointment = Appointment(
            start = start,
            title = title,
            durationMinutes = durationMinutes,
            spokenTemplate = spokenTemplate
        )
        val planned = PlannedAppointment(
            appointment = appointment,
            whenKind = previewWhen(appointment, now),
            start = start
        )
        val plan = AnnouncementPlan(
            now = now.atZone(ZoneId.systemDefault()),
            appointment = planned,
            hadAppointmentsToday = false
        )
        return AnnouncementRenderer.appointmentSentence(plan, planned, templates, pack)
    }

    fun isPastAndUnannounceable(
        start: LocalDateTime,
        durationMinutes: Int,
        now: LocalDateTime
    ): Boolean = AnnouncementPlanner.isPastAndUnannounceable(start, durationMinutes, now)

    fun salutation(pack: LanguagePack = GermanLanguagePack): String = pack.salutation()

    fun weekday(date: LocalDate, pack: LanguagePack = GermanLanguagePack): String =
        pack.weekday(date)

    fun month(date: LocalDate, pack: LanguagePack = GermanLanguagePack): String =
        pack.month(date)

    fun ordinal(day: Int, pack: LanguagePack = GermanLanguagePack): String =
        pack.ordinal(day)

    fun period(hour: Int, pack: LanguagePack = GermanLanguagePack): String =
        pack.period(hour)

    fun spokenTime(time: LocalTime, pack: LanguagePack = GermanLanguagePack): String =
        pack.spokenTime(time)

    fun appointmentTime(time: LocalTime, pack: LanguagePack = GermanLanguagePack): String =
        pack.appointmentTime(time)

    private fun previewWhen(appointment: Appointment, now: LocalDateTime): AppointmentWhen {
        val start = appointment.start
        return when {
            AnnouncementPlanner.isInNowWindow(appointment, now) -> AppointmentWhen.NOW
            start.toLocalDate().isAfter(now.toLocalDate()) -> AppointmentWhen.TOMORROW
            !start.isAfter(now) -> AppointmentWhen.AT
            !start.isAfter(now.plusMinutes(30)) -> AppointmentWhen.SOON
            else -> AppointmentWhen.AT
        }
    }
}
