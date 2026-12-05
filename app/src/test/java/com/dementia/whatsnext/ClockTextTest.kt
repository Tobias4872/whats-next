package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ClockTextTest {

    private fun at(hour: Int, minute: Int): ZonedDateTime =
        ZonedDateTime.of(2026, 12, 3, hour, minute, 0, 0, ZoneId.of("Europe/Berlin"))

    @Test
    fun `time is 12 hour without a leading zero`() {
        assertEquals("6:05", ClockText.time(at(18, 5)))
        assertEquals("6:05", ClockText.time(at(6, 5)))
        assertEquals("12:05", ClockText.time(at(0, 5)))
        assertEquals("12:05", ClockText.time(at(12, 5)))
        assertEquals("11:59", ClockText.time(at(23, 59)))
    }

    @Test
    fun `date keeps the German day and month format`() {
        assertEquals("Donnerstag, 3. Dezember", ClockText.date(at(18, 5)))
    }
}
