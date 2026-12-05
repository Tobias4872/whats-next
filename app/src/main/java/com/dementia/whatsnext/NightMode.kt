package com.dementia.whatsnext

/**
 * Caregiver-set night window, in minutes since midnight.
 *
 * Both ends are whole quarter hours. The window wraps past midnight, so the
 * default 22:00–07:00 is `start > end` rather than a reversed range.
 */
data class NightWindow(val startMinutes: Int, val endMinutes: Int) {

    fun contains(minuteOfDay: Int): Boolean = when {
        // An empty window is rejected by [of], so this only guards a window
        // built directly (tests, or a future caller) from meaning "all day".
        startMinutes == endMinutes -> false
        startMinutes < endMinutes -> minuteOfDay >= startMinutes && minuteOfDay < endMinutes
        else -> minuteOfDay >= startMinutes || minuteOfDay < endMinutes
    }

    companion object {
        const val QUARTER_MINUTES = 15
        const val MINUTES_PER_DAY = 24 * 60

        val DEFAULT = NightWindow(startMinutes = 22 * 60, endMinutes = 7 * 60)

        /**
         * Validates a stored window. Returns null when an hour is out of range
         * or both ends collide, so callers can fall back to [DEFAULT] instead of
         * inventing a schedule nobody asked for.
         *
         * Values are rounded *down* to the quarter hour rather than rejected: a
         * hand-edited or future-format minute should still give a usable clock,
         * and rounding down keeps the switch on the earlier side.
         */
        fun of(startMinutes: Int, endMinutes: Int): NightWindow? {
            if (startMinutes !in 0 until MINUTES_PER_DAY) return null
            if (endMinutes !in 0 until MINUTES_PER_DAY) return null
            val start = roundDownToQuarter(startMinutes)
            val end = roundDownToQuarter(endMinutes)
            if (start == end) return null
            return NightWindow(start, end)
        }

        fun roundDownToQuarter(minutes: Int): Int =
            minutes / QUARTER_MINUTES * QUARTER_MINUTES
    }
}

/**
 * Everything the caregiver can change about the display.
 *
 * `dayBrightnessPercent == null` means "follow the device", which is the
 * default and the behaviour of every build before this setting existed. The
 * night value is always explicit: a fixed night brightness is the whole point.
 */
data class DisplaySettings(
    val night: NightWindow = NightWindow.DEFAULT,
    val nightBrightnessPercent: Int = NightMode.DEFAULT_NIGHT_BRIGHTNESS_PERCENT,
    val dayBrightnessPercent: Int? = null
) {

    val nightBrightness: Float
        get() = nightBrightnessPercent / 100f

    val dayBrightness: Float?
        get() = dayBrightnessPercent?.let { it / 100f }

    /**
     * Clamps brightness and repairs an unreadable window. Stored values come
     * from SharedPreferences, which is just a file: a corrupted entry must
     * degrade to a working clock, never to a crash or a blank screen.
     */
    fun sanitized(): DisplaySettings = copy(
        night = NightWindow.of(night.startMinutes, night.endMinutes) ?: NightWindow.DEFAULT,
        nightBrightnessPercent = NightMode.clampBrightness(nightBrightnessPercent),
        dayBrightnessPercent = dayBrightnessPercent?.let(NightMode::clampBrightness)
    )
}

/**
 * Day/night presentation policy for the main screen.
 *
 * The caregiver sets when night starts and ends and how bright the screen is.
 * Brightness is a window override, not a system setting; null means "use the
 * system brightness", which is what the day does unless the caregiver opts in.
 */
object NightMode {

    const val MIN_BRIGHTNESS_PERCENT = 10
    const val MAX_BRIGHTNESS_PERCENT = 100
    const val DEFAULT_NIGHT_BRIGHTNESS_PERCENT = 15

    /** What the screen should look like right now. Compared by value. */
    data class Presentation(val night: Boolean, val brightness: Float?)

    fun presentation(minuteOfDay: Int, settings: DisplaySettings): Presentation {
        val night = settings.night.contains(minuteOfDay)
        return Presentation(
            night = night,
            brightness = if (night) settings.nightBrightness else settings.dayBrightness
        )
    }

    fun clampBrightness(percent: Int): Int =
        percent.coerceIn(MIN_BRIGHTNESS_PERCENT, MAX_BRIGHTNESS_PERCENT)

    /** Plain German for the caregiver screen; a bare percentage means nothing there. */
    fun brightnessWord(percent: Int): String = when {
        percent <= 20 -> "sehr dunkel"
        percent <= 35 -> "dunkel"
        percent <= 60 -> "mittel"
        else -> "hell"
    }
}
