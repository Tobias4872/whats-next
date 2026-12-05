package com.dementia.whatsnext

import java.time.LocalTime

/**
 * Pure hand angles for the analog clock. Degrees are measured clockwise from
 * twelve o'clock. Seconds are ignored so the minute hand moves once per minute.
 */
object AnalogClock {

    data class Hands(val hourDegrees: Float, val minuteDegrees: Float)

    fun hands(time: LocalTime): Hands {
        val minute = time.minute
        val hour = (time.hour % 12) + minute / 60f
        return Hands(
            hourDegrees = hour * 30f,
            minuteDegrees = minute * 6f
        )
    }
}
