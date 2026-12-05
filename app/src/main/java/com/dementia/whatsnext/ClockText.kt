package com.dementia.whatsnext

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Patient-facing clock text.
 *
 * The main clock is 12-hour ("6:05"); the period label below the time (see
 * [AnnouncementBuilder.period]) disambiguates morning and evening. The caregiver
 * screen keeps its own 24-hour formatter.
 */
object ClockText {
    private val dateFormatter =
        DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMANY)
    private val timeFormatter =
        DateTimeFormatter.ofPattern("h:mm", Locale.GERMANY)

    fun date(now: ZonedDateTime): String = now.format(dateFormatter)

    fun time(now: ZonedDateTime): String = now.format(timeFormatter)
}
