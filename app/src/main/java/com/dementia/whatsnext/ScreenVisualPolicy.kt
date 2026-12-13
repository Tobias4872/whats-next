package com.dementia.whatsnext

/**
 * Decides which picture the patient screen shows while the clock ticks.
 *
 * The relevant appointment comes from [AnnouncementPlanner]. One deliberate
 * exception: from 18:00 the evening picture replaces tomorrow's preview until
 * midnight, while the spoken paragraph may still announce tomorrow.
 */
object ScreenVisualPolicy {

    /**
     * @param defaultImageId the caregiver's default picture; unknown or missing
     *   ids fall back to [ButtonImageCatalog.DEFAULT_ID]. A `custom:` id is a
     *   caregiver photo; whether its file exists is checked by
     *   [PictureResolver], not here.
     * @param loadFailed true when [AppointmentStore.load] returned
     *   `AppointmentLoadResult.Failed`; the screen then keeps the default
     *   picture, because it has no caption to explain the problem.
     * @return a picture id, safe to hand to [PictureResolver.resolve].
     */
    fun resolve(
        plan: AnnouncementPlan,
        loadFailed: Boolean,
        defaultImageId: String
    ): String {
        val fallback = PictureId.displayableOrNull(defaultImageId)
            ?: ButtonImageCatalog.DEFAULT_ID
        if (loadFailed) return fallback

        if (isEveningWithoutToday(plan)) return ButtonImageCatalog.NIGHT_ID

        val planned = plan.appointment ?: return fallback
        return planned.appointment.imageId
            ?.let { PictureId.displayableOrNull(it) }
            ?: fallback
    }

    /**
     * From [AnnouncementPlanner.EVENING_HOUR] with nothing ongoing or upcoming
     * today, the screen shows the evening picture until midnight. The planner's
     * only remaining answer by then is tomorrow's first non-daily appointment;
     * the screen deliberately hides that preview until the day rolls over.
     */
    private fun isEveningWithoutToday(plan: AnnouncementPlan): Boolean =
        plan.now.hour >= AnnouncementPlanner.EVENING_HOUR &&
            (plan.appointment == null ||
                plan.appointment.whenKind == AppointmentWhen.TOMORROW)
}
