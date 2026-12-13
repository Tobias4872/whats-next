package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NightModeTest {

    private fun minutes(hour: Int, minute: Int = 0): Int = hour * 60 + minute

    private val defaults = DisplaySettings()

    @Test
    fun `the default night runs from 22 to 7`() {
        assertTrue(NightMode.presentation(minutes(22), defaults).night)
        assertTrue(NightMode.presentation(minutes(23, 59), defaults).night)
        assertTrue(NightMode.presentation(minutes(0), defaults).night)
        assertTrue(NightMode.presentation(minutes(6, 45), defaults).night)

        assertFalse(NightMode.presentation(minutes(7), defaults).night)
        assertFalse(NightMode.presentation(minutes(21, 45), defaults).night)
        assertFalse(NightMode.presentation(minutes(12), defaults).night)
    }

    @Test
    fun `the window is set to the quarter hour`() {
        val window = NightWindow.of(minutes(21, 45), minutes(6, 30))!!

        assertTrue(window.contains(minutes(21, 45)))
        assertFalse(window.contains(minutes(21, 30)))
        assertTrue(window.contains(minutes(6, 15)))
        assertFalse(window.contains(minutes(6, 30)))
    }

    @Test
    fun `a window may wrap past midnight`() {
        val window = NightWindow.of(minutes(23), minutes(1))!!

        assertTrue(window.contains(minutes(23, 30)))
        assertTrue(window.contains(minutes(0)))
        assertTrue(window.contains(minutes(0, 59)))
        assertFalse(window.contains(minutes(1)))
        assertFalse(window.contains(minutes(12)))
    }

    /** A window that stays inside one day, e.g. the caregiver's 01:00-05:00. */
    @Test
    fun `a window that does not wrap has a normal range`() {
        val window = NightWindow.of(minutes(1), minutes(5))!!

        assertTrue(window.contains(minutes(1)))
        assertTrue(window.contains(minutes(3)))
        assertTrue(window.contains(minutes(4, 59)))
        assertFalse(window.contains(minutes(0, 59)))
        assertFalse(window.contains(minutes(5)))
    }

    /** Only reachable when a window is built directly; [NightWindow.of] rejects it. */
    @Test
    fun `a directly built empty window never contains the clock`() {
        val empty = NightWindow(minutes(3), minutes(3))

        assertFalse(empty.contains(minutes(3)))
        assertFalse(empty.contains(minutes(12)))
    }

    @Test
    fun `an empty or out of range window is rejected`() {
        assertNull(NightWindow.of(minutes(22), minutes(22)))
        assertNull(NightWindow.of(-15, minutes(7)))
        assertNull(NightWindow.of(NightWindow.MINUTES_PER_DAY, minutes(7)))
        assertNull(NightWindow.of(minutes(22), NightWindow.MINUTES_PER_DAY))
        assertNull(NightWindow.of(minutes(22), -15))
    }

    /** A hand-edited value still has to produce a working clock. */
    @Test
    fun `stored minutes snap down to the quarter hour`() {
        val window = NightWindow.of(minutes(22, 7), minutes(7, 14))!!

        assertEquals(minutes(22), window.startMinutes)
        assertEquals(minutes(7), window.endMinutes)
    }

    @Test
    fun `an unreadable window falls back to the default`() {
        val broken = DisplaySettings(night = NightWindow(minutes(22), minutes(22)))

        assertEquals(NightWindow.DEFAULT, broken.sanitized().night)
    }

    @Test
    fun `the day follows the device unless the caregiver opts in`() {
        assertNull(NightMode.presentation(minutes(12), defaults).brightness)
        assertEquals(0.15f, NightMode.presentation(minutes(23), defaults).brightness!!, 0.0001f)

        val custom = DisplaySettings(dayBrightnessPercent = 40)
        assertEquals(0.40f, NightMode.presentation(minutes(12), custom).brightness!!, 0.0001f)
        assertEquals(0.15f, NightMode.presentation(minutes(23), custom).brightness!!, 0.0001f)
    }

    @Test
    fun `brightness is clamped on both ends`() {
        val clamped = DisplaySettings(
            nightBrightnessPercent = 0,
            dayBrightnessPercent = 250
        ).sanitized()

        assertEquals(NightMode.MIN_BRIGHTNESS_PERCENT, clamped.nightBrightnessPercent)
        assertEquals(NightMode.MAX_BRIGHTNESS_PERCENT, clamped.dayBrightnessPercent)
    }

    /**
     * The main screen applies a palette only when the presentation changes, so
     * a brightness-only edit during the same part of the day must still be a
     * different presentation.
     */
    @Test
    fun `changing brightness alone changes the presentation`() {
        val noon = minutes(12)

        assertNotEquals(
            NightMode.presentation(noon, DisplaySettings(dayBrightnessPercent = 40)),
            NightMode.presentation(noon, DisplaySettings(dayBrightnessPercent = 80))
        )
        assertNotEquals(
            NightMode.presentation(minutes(23), DisplaySettings(nightBrightnessPercent = 10)),
            NightMode.presentation(minutes(23), DisplaySettings(nightBrightnessPercent = 30))
        )
    }

    @Test
    fun `brightness words describe the slider`() {
        assertEquals("sehr dunkel", NightMode.brightnessWord(10))
        assertEquals("dunkel", NightMode.brightnessWord(30))
        assertEquals("mittel", NightMode.brightnessWord(60))
        assertEquals("hell", NightMode.brightnessWord(90))
    }
}
