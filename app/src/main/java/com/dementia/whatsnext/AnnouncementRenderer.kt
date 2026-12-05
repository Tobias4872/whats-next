package com.dementia.whatsnext

/**
 * Renders a plan with the caregiver's templates and the language pack.
 *
 * Invalid stored templates (unknown placeholders) fall back to the language
 * default. That is the last line of defence: a patient must never hear a raw
 * `$placeholder`.
 */
object AnnouncementRenderer {

    fun render(
        plan: AnnouncementPlan,
        templates: SpokenTemplates,
        pack: LanguagePack
    ): String {
        val defaults = SpokenTemplates.defaults(pack.language)
        val parts = preamble(plan, templates, defaults, pack)

        val planned = plan.appointment
        val tomorrow = planned?.whenKind == AppointmentWhen.TOMORROW
        if (planned == null || tomorrow) {
            val template = if (plan.hadAppointmentsToday) {
                templates.noMoreToday
            } else {
                templates.noToday
            }
            val fallback = if (plan.hadAppointmentsToday) {
                defaults.noMoreToday
            } else {
                defaults.noToday
            }
            parts += renderTemplate(safe(template, fallback), plan, null, "", pack)
        }
        if (planned != null) {
            parts += appointmentSentence(plan, planned, templates, pack)
        }
        return join(parts)
    }

    fun renderUnavailable(
        plan: AnnouncementPlan,
        templates: SpokenTemplates,
        pack: LanguagePack
    ): String {
        val defaults = SpokenTemplates.defaults(pack.language)
        val parts = preamble(plan, templates, defaults, pack)
        parts += renderTemplate(
            safe(templates.unavailable, defaults.unavailable),
            plan,
            null,
            "",
            pack
        )
        return join(parts)
    }

    /** The appointment sentence alone, used by the caregiver preview. */
    fun appointmentSentence(
        plan: AnnouncementPlan,
        planned: PlannedAppointment,
        templates: SpokenTemplates,
        pack: LanguagePack
    ): String {
        val defaults = SpokenTemplates.defaults(pack.language)
        val custom = planned.appointment.spokenTemplate
            ?.takeIf { it.isNotBlank() && SpokenTemplateEngine.isValid(it) }
        val template = custom ?: safe(templates.appointment, defaults.appointment)
        return renderTemplate(template, plan, planned, planned.appointment.title, pack)
    }

    private fun preamble(
        plan: AnnouncementPlan,
        templates: SpokenTemplates,
        defaults: SpokenTemplates,
        pack: LanguagePack
    ): MutableList<String> = mutableListOf<String>().apply {
        add(renderTemplate(safe(templates.salutation, defaults.salutation), plan, null, "", pack))
        add(renderTemplate(safe(templates.date, defaults.date), plan, null, "", pack))
        add(renderTemplate(safe(templates.time, defaults.time), plan, null, "", pack))
    }

    private fun renderTemplate(
        template: String,
        plan: AnnouncementPlan,
        appointment: PlannedAppointment?,
        title: String,
        pack: LanguagePack
    ): String = SpokenTemplateEngine.render(template, pack.values(plan, appointment, title))

    private fun safe(template: String, fallback: String): String =
        if (SpokenTemplateEngine.isValid(template)) template else fallback

    private fun join(parts: List<String>): String =
        parts.filter { it.isNotBlank() }.joinToString(" ")
}
