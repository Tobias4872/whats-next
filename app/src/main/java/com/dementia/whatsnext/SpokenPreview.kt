package com.dementia.whatsnext

import android.app.Activity
import java.time.ZoneId

/**
 * Representative values for the caregiver's spoken-text previews and the
 * placeholder examples. A non-zero minute keeps the spoken minute placeholders
 * non-empty.
 */
fun spokenPreviewPlan(activity: Activity): Pair<AnnouncementPlan, PlannedAppointment> {
    val now = AppTime.now().toLocalDateTime()
        .withHour(18)
        .withMinute(5)
        .withSecond(0)
        .withNano(0)
    val start = now.toLocalDate().atTime(18, 5)
    val planned = PlannedAppointment(
        appointment = Appointment(
            start = start,
            title = activity.getString(R.string.spoken_preview_title),
            durationMinutes = 60
        ),
        whenKind = AppointmentWhen.AT,
        start = start
    )
    val plan = AnnouncementPlan(
        now = now.atZone(ZoneId.systemDefault()),
        appointment = planned,
        hadAppointmentsToday = true
    )
    return plan to planned
}
