package com.dementia.whatsnext

import java.time.ZonedDateTime

/**
 * Turns the stored appointment result into the single paragraph the app speaks.
 * Kept outside [MainActivity] so the load-failure path is unit-tested.
 */
object AnnouncementComposer {
    fun compose(now: ZonedDateTime, result: AppointmentLoadResult): String =
        when (result) {
            is AppointmentLoadResult.Success -> AnnouncementBuilder.build(
                now,
                AppointmentSchedule.occurrences(
                    result.appointments,
                    now.toLocalDate(),
                    now.toLocalDate().plusDays(1)
                )
            )

            AppointmentLoadResult.Empty ->
                AnnouncementBuilder.build(now, emptyList())

            is AppointmentLoadResult.Failed ->
                AnnouncementBuilder.buildUnavailable(now)
        }
}
