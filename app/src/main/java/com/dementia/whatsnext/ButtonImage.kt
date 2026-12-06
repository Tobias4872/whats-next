package com.dementia.whatsnext

/**
 * Fixed set of bundled square images.
 *
 * [ButtonImageCatalog.DEFAULT_ID] is always an entry: it is the picture shown
 * when no appointment (or an appointment without its own choice) is relevant.
 * The caregiver picks one default in the settings and one per appointment.
 *
 * Add new images by placing a square file in `res/drawable-nodpi/` and adding
 * one [ButtonImageChoice] below; the frame colours are required, because the
 * frame carries the day/night press cue.
 */
data class ButtonImageChoice(
    val id: String,
    val resId: Int,
    val dayFrameRes: Int,
    val dayFramePressedRes: Int,
    val nightFrameRes: Int,
    val nightFramePressedRes: Int
)

object ButtonImageCatalog {

    const val DEFAULT_ID = "calendar"

    /** The evening picture; shown by the screen rule, never picked by a caregiver. */
    const val NIGHT_ID = "night_calendar"

    val choices: List<ButtonImageChoice> = listOf(
        ButtonImageChoice(
            id = "calendar",
            resId = R.drawable.calendar,
            dayFrameRes = R.color.calendar_frame_day,
            dayFramePressedRes = R.color.calendar_frame_day_pressed,
            nightFrameRes = R.color.calendar_frame_night,
            nightFramePressedRes = R.color.calendar_frame_night_pressed
        ),
        ButtonImageChoice(
            id = "breakfast",
            resId = R.drawable.breakfast,
            dayFrameRes = R.color.breakfast_frame_day,
            dayFramePressedRes = R.color.breakfast_frame_day_pressed,
            nightFrameRes = R.color.breakfast_frame_night,
            nightFramePressedRes = R.color.breakfast_frame_night_pressed
        ),
        ButtonImageChoice(
            id = "lunch",
            resId = R.drawable.lunch,
            dayFrameRes = R.color.lunch_frame_day,
            dayFramePressedRes = R.color.lunch_frame_day_pressed,
            nightFrameRes = R.color.lunch_frame_night,
            nightFramePressedRes = R.color.lunch_frame_night_pressed
        ),
        ButtonImageChoice(
            id = "dinner",
            resId = R.drawable.dinner,
            dayFrameRes = R.color.dinner_frame_day,
            dayFramePressedRes = R.color.dinner_frame_day_pressed,
            nightFrameRes = R.color.dinner_frame_night,
            nightFramePressedRes = R.color.dinner_frame_night_pressed
        ),
        ButtonImageChoice(
            id = "reading",
            resId = R.drawable.reading,
            dayFrameRes = R.color.reading_frame_day,
            dayFramePressedRes = R.color.reading_frame_day_pressed,
            nightFrameRes = R.color.reading_frame_night,
            nightFramePressedRes = R.color.reading_frame_night_pressed
        ),
        ButtonImageChoice(
            id = "sing",
            resId = R.drawable.sing,
            dayFrameRes = R.color.sing_frame_day,
            dayFramePressedRes = R.color.sing_frame_day_pressed,
            nightFrameRes = R.color.sing_frame_night,
            nightFramePressedRes = R.color.sing_frame_night_pressed
        ),
        ButtonImageChoice(
            id = "footcare",
            resId = R.drawable.footcare,
            dayFrameRes = R.color.footcare_frame_day,
            dayFramePressedRes = R.color.footcare_frame_day_pressed,
            nightFrameRes = R.color.footcare_frame_night,
            nightFramePressedRes = R.color.footcare_frame_night_pressed
        ),
        ButtonImageChoice(
            id = "hair_dresser",
            resId = R.drawable.hair_dresser,
            dayFrameRes = R.color.hair_dresser_frame_day,
            dayFramePressedRes = R.color.hair_dresser_frame_day_pressed,
            nightFrameRes = R.color.hair_dresser_frame_night,
            nightFramePressedRes = R.color.hair_dresser_frame_night_pressed
        ),
        ButtonImageChoice(
            id = "blue_bird",
            resId = R.drawable.blue_bird,
            dayFrameRes = R.color.blue_bird_frame_day,
            dayFramePressedRes = R.color.blue_bird_frame_day_pressed,
            nightFrameRes = R.color.blue_bird_frame_night,
            nightFramePressedRes = R.color.blue_bird_frame_night_pressed
        ),
        ButtonImageChoice(
            id = "red_roses",
            resId = R.drawable.red_roses,
            dayFrameRes = R.color.red_roses_frame_day,
            dayFramePressedRes = R.color.red_roses_frame_day_pressed,
            nightFrameRes = R.color.red_roses_frame_night,
            nightFramePressedRes = R.color.red_roses_frame_night_pressed
        )
    )

    /**
     * Not part of [choices]: the caregiver cannot select it as a default or for
     * an appointment. From 18:00 the screen rule picks it for "nothing left
     * today" and keeps it until midnight.
     */
    val nightChoice: ButtonImageChoice = ButtonImageChoice(
        id = NIGHT_ID,
        resId = R.drawable.night_calendar,
        dayFrameRes = R.color.night_calendar_frame_day,
        dayFramePressedRes = R.color.night_calendar_frame_day_pressed,
        nightFrameRes = R.color.night_calendar_frame_night,
        nightFramePressedRes = R.color.night_calendar_frame_night_pressed
    )

    fun choiceFor(id: String?): ButtonImageChoice? =
        (choices + nightChoice).firstOrNull { it.id == id }

    /** Unknown or missing ids fall back to the default picture. */
    fun normalizedId(id: String?): String {
        val choice = choiceFor(id) ?: return DEFAULT_ID
        return choice.id
    }

    fun labelFor(
        id: String?,
        pack: LanguagePack = GermanLanguagePack
    ): String = pack.buttonImageLabel(normalizedId(id))
}
