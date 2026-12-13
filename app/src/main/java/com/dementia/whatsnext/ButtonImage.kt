package com.dementia.whatsnext

import java.io.File

/** Where a square picture comes from: a bundled asset or a caregiver's photo. */
sealed interface PictureSource {
    data class Bundled(val resId: Int) : PictureSource

    /** A normalised photo in the app's private pictures directory. */
    data class CachedFile(val file: File) : PictureSource
}

/**
 * A square picture the patient screen can draw.
 *
 * [ButtonImageCatalog.DEFAULT_ID] is always an entry: it is the picture shown
 * when no appointment (or an appointment without its own choice) is relevant.
 * The caregiver picks one default in the settings and one per appointment.
 *
 * Bundled images are added by placing a square file in `res/drawable-nodpi/`
 * and adding one [ButtonImageChoice] below; the frame colours are required,
 * because the frame carries the day/night press cue. A caregiver photo reuses
 * one shared frame set (see [ButtonImageCatalog.customChoice]).
 */
data class ButtonImageChoice(
    val id: String,
    val source: PictureSource,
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
            source = PictureSource.Bundled(R.drawable.calendar),
            dayFrameRes = R.color.calendar_frame_day,
            dayFramePressedRes = R.color.calendar_frame_day_pressed,
            nightFrameRes = R.color.calendar_frame_night,
            nightFramePressedRes = R.color.calendar_frame_night_pressed
        ),
        ButtonImageChoice(
            id = "breakfast",
            source = PictureSource.Bundled(R.drawable.breakfast),
            dayFrameRes = R.color.breakfast_frame_day,
            dayFramePressedRes = R.color.breakfast_frame_day_pressed,
            nightFrameRes = R.color.breakfast_frame_night,
            nightFramePressedRes = R.color.breakfast_frame_night_pressed
        ),
        ButtonImageChoice(
            id = "lunch",
            source = PictureSource.Bundled(R.drawable.lunch),
            dayFrameRes = R.color.lunch_frame_day,
            dayFramePressedRes = R.color.lunch_frame_day_pressed,
            nightFrameRes = R.color.lunch_frame_night,
            nightFramePressedRes = R.color.lunch_frame_night_pressed
        ),
        ButtonImageChoice(
            id = "dinner",
            source = PictureSource.Bundled(R.drawable.dinner),
            dayFrameRes = R.color.dinner_frame_day,
            dayFramePressedRes = R.color.dinner_frame_day_pressed,
            nightFrameRes = R.color.dinner_frame_night,
            nightFramePressedRes = R.color.dinner_frame_night_pressed
        ),
        ButtonImageChoice(
            id = "cake_and_coffee",
            source = PictureSource.Bundled(R.drawable.cake_and_coffee),
            dayFrameRes = R.color.cake_and_coffee_frame_day,
            dayFramePressedRes = R.color.cake_and_coffee_frame_day_pressed,
            nightFrameRes = R.color.cake_and_coffee_frame_night,
            nightFramePressedRes = R.color.cake_and_coffee_frame_night_pressed
        ),
        ButtonImageChoice(
            id = "reading",
            source = PictureSource.Bundled(R.drawable.reading),
            dayFrameRes = R.color.reading_frame_day,
            dayFramePressedRes = R.color.reading_frame_day_pressed,
            nightFrameRes = R.color.reading_frame_night,
            nightFramePressedRes = R.color.reading_frame_night_pressed
        ),
        ButtonImageChoice(
            id = "sing",
            source = PictureSource.Bundled(R.drawable.sing),
            dayFrameRes = R.color.sing_frame_day,
            dayFramePressedRes = R.color.sing_frame_day_pressed,
            nightFrameRes = R.color.sing_frame_night,
            nightFramePressedRes = R.color.sing_frame_night_pressed
        ),
        ButtonImageChoice(
            id = "footcare",
            source = PictureSource.Bundled(R.drawable.footcare),
            dayFrameRes = R.color.footcare_frame_day,
            dayFramePressedRes = R.color.footcare_frame_day_pressed,
            nightFrameRes = R.color.footcare_frame_night,
            nightFramePressedRes = R.color.footcare_frame_night_pressed
        ),
        ButtonImageChoice(
            id = "hair_dresser",
            source = PictureSource.Bundled(R.drawable.hair_dresser),
            dayFrameRes = R.color.hair_dresser_frame_day,
            dayFramePressedRes = R.color.hair_dresser_frame_day_pressed,
            nightFrameRes = R.color.hair_dresser_frame_night,
            nightFramePressedRes = R.color.hair_dresser_frame_night_pressed
        )
    )

    /**
     * Not part of [choices]: the caregiver cannot select it as a default or for
     * an appointment. From 18:00 the screen rule picks it for "nothing left
     * today" and keeps it until midnight.
     */
    val nightChoice: ButtonImageChoice = ButtonImageChoice(
        id = NIGHT_ID,
        source = PictureSource.Bundled(R.drawable.night_calendar),
        dayFrameRes = R.color.night_calendar_frame_day,
        dayFramePressedRes = R.color.night_calendar_frame_day_pressed,
        nightFrameRes = R.color.night_calendar_frame_night,
        nightFramePressedRes = R.color.night_calendar_frame_night_pressed
    )

    /**
     * A caregiver's imported photo. It shares one frame set: the frame is the
     * app's cue, not the photo's, and colours derived from an arbitrary photo
     * could not keep the contrast floors.
     */
    fun customChoice(file: File): ButtonImageChoice = ButtonImageChoice(
        id = PictureId.custom(file.name),
        source = PictureSource.CachedFile(file),
        dayFrameRes = R.color.custom_picture_frame_day,
        dayFramePressedRes = R.color.custom_picture_frame_day_pressed,
        nightFrameRes = R.color.custom_picture_frame_night,
        nightFramePressedRes = R.color.custom_picture_frame_night_pressed
    )

    fun choiceFor(id: String?): ButtonImageChoice? =
        (choices + nightChoice).firstOrNull { it.id == id }

    fun labelFor(
        id: String?,
        pack: LanguagePack = GermanLanguagePack
    ): String =
        pack.buttonImageLabel(PictureId.displayableOrNull(id) ?: DEFAULT_ID)
}
