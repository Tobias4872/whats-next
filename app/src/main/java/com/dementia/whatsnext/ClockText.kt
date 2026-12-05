package com.dementia.whatsnext

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Patient-facing clock text.
 *
 * The main clock is 12-hour ("6:05"); the period label below the time (see
 * [LanguagePack.period]) disambiguates morning and evening. The caregiver
 * screen keeps its own 24-hour formatter.
 */
object ClockText {

    fun date(now: ZonedDateTime, pack: LanguagePack = GermanLanguagePack): String =
        now.format(DateTimeFormatter.ofPattern(pack.clockDatePattern, pack.locale))

    fun time(now: ZonedDateTime, pack: LanguagePack = GermanLanguagePack): String =
        now.format(DateTimeFormatter.ofPattern(pack.clockTimePattern, pack.locale))
}
