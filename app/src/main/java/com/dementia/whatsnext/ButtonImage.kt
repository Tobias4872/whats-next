package com.dementia.whatsnext

/**
 * Fixed set of bundled images that can replace the tap-invitation circle.
 *
 * `"default"` is not an entry here: it means the normal "Tippen um zu hören"
 * drawing. Add new images by placing a file in `res/drawable-nodpi/` and adding
 * one [ButtonImageChoice] below.
 */
data class ButtonImageChoice(
    val id: String,
    val label: String,
    val resId: Int,
    val dayRingRes: Int? = null,
    val dayRingPressedRes: Int? = null,
    val nightRingRes: Int? = null,
    val nightRingPressedRes: Int? = null
)

object ButtonImageCatalog {

    const val DEFAULT_ID = "default"
    const val DEFAULT_LABEL = "Standard (Tippen um zu hören)"

    val choices: List<ButtonImageChoice> = listOf(
        ButtonImageChoice(
            id = "blue_bird",
            label = "Blauer Vogel",
            resId = R.drawable.blue_bird,
            dayRingRes = R.color.blue_bird_ring_day,
            dayRingPressedRes = R.color.blue_bird_ring_day_pressed,
            nightRingRes = R.color.blue_bird_ring_night,
            nightRingPressedRes = R.color.blue_bird_ring_night_pressed
        ),
        ButtonImageChoice(
            id = "red_roses",
            label = "Rote Rosen",
            resId = R.drawable.red_roses,
            dayRingRes = R.color.red_roses_ring_day,
            dayRingPressedRes = R.color.red_roses_ring_day_pressed,
            nightRingRes = R.color.red_roses_ring_night,
            nightRingPressedRes = R.color.red_roses_ring_night_pressed
        )
    )

    fun choiceFor(id: String?): ButtonImageChoice? =
        choices.firstOrNull { it.id == id }

    /** Unknown or missing ids fall back to the normal text circle. */
    fun normalizedId(id: String?): String =
        if (id != null && choiceFor(id) != null) id else DEFAULT_ID

    fun labelFor(id: String?): String =
        choiceFor(id)?.label ?: DEFAULT_LABEL
}
