package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class AnalogClockTest {

    @Test
    fun `hands point to twelve at midnight and noon`() {
        assertEquals(0f, AnalogClock.hands(LocalTime.of(0, 0)).hourDegrees, 0.01f)
        assertEquals(0f, AnalogClock.hands(LocalTime.of(0, 0)).minuteDegrees, 0.01f)
        assertEquals(0f, AnalogClock.hands(LocalTime.of(12, 0)).hourDegrees, 0.01f)
        assertEquals(0f, AnalogClock.hands(LocalTime.of(12, 0)).minuteDegrees, 0.01f)
    }

    @Test
    fun `hour hand follows the minutes`() {
        val halfPastSix = AnalogClock.hands(LocalTime.of(6, 30))
        assertEquals(195f, halfPastSix.hourDegrees, 0.01f)
        assertEquals(180f, halfPastSix.minuteDegrees, 0.01f)

        val quarterToTen = AnalogClock.hands(LocalTime.of(9, 45))
        assertEquals(292.5f, quarterToTen.hourDegrees, 0.01f)
        assertEquals(270f, quarterToTen.minuteDegrees, 0.01f)
    }

    @Test
    fun `seconds do not move the hands`() {
        val withoutSeconds = AnalogClock.hands(LocalTime.of(10, 15, 0))
        val withSeconds = AnalogClock.hands(LocalTime.of(10, 15, 42))

        assertEquals(withoutSeconds.hourDegrees, withSeconds.hourDegrees, 0.01f)
        assertEquals(withoutSeconds.minuteDegrees, withSeconds.minuteDegrees, 0.01f)
    }

    @Test
    fun `late evening stays on the twelve hour dial`() {
        val hands = AnalogClock.hands(LocalTime.of(23, 59))
        assertEquals(359.5f, hands.hourDegrees, 0.01f)
        assertEquals(354f, hands.minuteDegrees, 0.01f)
    }
}
