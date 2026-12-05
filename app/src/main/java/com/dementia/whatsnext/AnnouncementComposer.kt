package com.dementia.whatsnext

import java.time.ZonedDateTime

/**
 * Turns the stored appointment result into the single paragraph the app speaks.
 * Kept outside [MainActivity] so the load-failure path is unit-tested.
 */
object AnnouncementComposer {
    fun compose(
        now: ZonedDateTime,
        result: AppointmentLoadResult,
        templates: SpokenTemplates = SpokenTemplates.defaults(AppLanguage.GERMAN),
        pack: LanguagePack = GermanLanguagePack
    ): String = when (result) {
        is AppointmentLoadResult.Success -> AnnouncementRenderer.render(
            AnnouncementPlanner.plan(
                now,
                AppointmentSchedule.occurrences(
                    result.appointments,
                    now.toLocalDate(),
                    now.toLocalDate().plusDays(1)
                )
            ),
            templates,
            pack
        )

        AppointmentLoadResult.Empty -> AnnouncementRenderer.render(
            AnnouncementPlanner.plan(now, emptyList()),
            templates,
            pack
        )

        is AppointmentLoadResult.Failed -> AnnouncementRenderer.renderUnavailable(
            AnnouncementPlanner.plan(now, emptyList()),
            templates,
            pack
        )
    }
}
