package com.dementia.whatsnext

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Builds the single German paragraph the app speaks.
 *
 * Deliberately free of Android APIs so it can be unit-tested on the JVM.
 * Wording rules:
 *  - no "du"/"Sie" where it can be avoided
 *  - fixed salutation "Hallo." at all hours
 *  - 12-hour time: the current time is coarse and disambiguated by the
 *    time-of-day word; appointments use exact minutes plus a time-of-day word
 *  - one relevant appointment is mentioned: "Gleich" within 30 minutes,
 *    "Jetzt" for min(duration/3, 15) minutes after the start
 */
object AnnouncementBuilder {

    private val WEEKDAYS = arrayOf(
        "Montag", "Dienstag", "Mittwoch", "Donnerstag",
        "Freitag", "Samstag", "Sonntag"
    )

    private val MONTHS = arrayOf(
        "Januar", "Februar", "März", "April", "Mai", "Juni",
        "Juli", "August", "September", "Oktober", "November", "Dezember"
    )

    private val ORDINALS = arrayOf(
        "", // 0 is unused
        "erste", "zweite", "dritte", "vierte", "fünfte", "sechste",
        "siebte", "achte", "neunte", "zehnte", "elfte", "zwölfte",
        "dreizehnte", "vierzehnte", "fünfzehnte", "sechzehnte",
        "siebzehnte", "achtzehnte", "neunzehnte", "zwanzigste",
        "einundzwanzigste", "zweiundzwanzigste", "dreiundzwanzigste",
        "vierundzwanzigste", "fünfundzwanzigste", "sechsundzwanzigste",
        "siebenundzwanzigste", "achtundzwanzigste", "neunundzwanzigste",
        "dreißigste", "einunddreißigste"
    )

    private val HOURS = arrayOf(
        "", "eins", "zwei", "drei", "vier", "fünf", "sechs",
        "sieben", "acht", "neun", "zehn", "elf", "zwölf"
    )

    fun weekday(date: LocalDate): String = WEEKDAYS[date.dayOfWeek.value - 1]

    fun month(date: LocalDate): String = MONTHS[date.monthValue - 1]

    fun ordinal(day: Int): String = ORDINALS.getOrElse(day) { "" }

    fun period(hour: Int): String = when (hour) {
        in 0..4 -> "Nacht"
        in 5..8 -> "Morgen"
        in 9..11 -> "Vormittag"
        in 12..13 -> "Mittag"
        in 14..17 -> "Nachmittag"
        in 18..21 -> "Abend"
        else -> "Nacht"
    }

    /** Fixed salutation for both parents. The preamble adds the final period. */
    fun salutation(): String = "Hallo"

    /**
     * Spoken 12-hour time, rounded to five minutes.
     * Examples: "drei Uhr", "kurz nach drei", "Viertel vor vier", "drei Uhr dreißig".
     */
    fun spokenTime(time: LocalTime): String {
        val hour12 = if (time.hour % 12 == 0) 12 else time.hour % 12
        val minute = (time.minute / 5) * 5
        return when {
            minute == 0 -> "${clockHourWord(hour12)} Uhr"
            minute == 15 -> "Viertel nach ${hourWord(hour12)}"
            minute == 30 -> "${clockHourWord(hour12)} Uhr dreißig"
            minute == 45 -> "Viertel vor ${hourWord(nextHour(hour12))}"
            minute < 15 -> "kurz nach ${hourWord(hour12)}"
            minute > 45 -> "kurz vor ${hourWord(nextHour(hour12))}"
            else -> "${clockHourWord(hour12)} Uhr $minute"
        }
    }

    /**
     * Spoken 12-hour time for appointments, with a time-of-day word to keep it
     * unambiguous, e.g. "6 Uhr abends" or "9 Uhr 30 vormittags".
     */
    fun appointmentTime(time: LocalTime): String {
        val hour12 = if (time.hour % 12 == 0) 12 else time.hour % 12
        val timePart = if (time.minute == 0) {
            "$hour12 Uhr"
        } else {
            "$hour12 Uhr ${time.minute}"
        }
        return "$timePart ${appointmentPeriod(time.hour)}"
    }

    private fun appointmentPeriod(hour: Int): String = when (hour) {
        in 0..4 -> "nachts"
        in 5..8 -> "morgens"
        in 9..11 -> "vormittags"
        in 12..13 -> "mittags"
        in 14..17 -> "nachmittags"
        in 18..21 -> "abends"
        else -> "nachts"
    }

    private const val LEAD_MINUTES = 30L
    private const val MAX_NOW_MINUTES = 15L

    /** Upper bound for the spoken title; the caregiver field uses the same cap. */
    const val MAX_TITLE_CHARS = 90

    private val WHITESPACE = Regex("\\s+")
    private val TRAILING_PUNCTUATION = charArrayOf('.', '!', '?', ';', ':', ',')

    private const val UNAVAILABLE_MESSAGE =
        "Die Termine können gerade nicht gelesen werden. " +
            "Bitte eine Betreuungsperson rufen."

    fun build(now: ZonedDateTime, appointments: List<Appointment>): String {
        val date = now.toLocalDate()
        val nowLocal = now.toLocalDateTime()
        val parts = preamble(now)

        val todays = appointments.filter { it.start.toLocalDate() == date }
        val ongoing = todays
            .filter { isInNowWindow(it, nowLocal) }
            .maxByOrNull { it.start }
        val upcoming = todays
            .filter { it.start.isAfter(nowLocal) }
            .minByOrNull { it.start }

        when {
            ongoing != null -> {
                parts += "Jetzt ${title(ongoing)}."
            }

            upcoming != null -> {
                val soon = !upcoming.start.isAfter(nowLocal.plusMinutes(LEAD_MINUTES))
                val prefix = if (soon) "Gleich um" else "Um"
                parts += "$prefix ${appointmentTime(upcoming.start.toLocalTime())} " +
                    "${title(upcoming)}."
            }

            else -> {
                parts += if (todays.isNotEmpty()) {
                    "Heute ist kein weiterer Termin."
                } else {
                    "Heute ist kein Termin."
                }
                if (now.hour >= 18) {
                    val tomorrow = appointments
                        .filter { it.start.toLocalDate() == date.plusDays(1) }
                        .minByOrNull { it.start }
                    if (tomorrow != null) {
                        parts += "Morgen um ${appointmentTime(tomorrow.start.toLocalTime())} " +
                            "${title(tomorrow)}."
                    }
                }
            }
        }

        return parts.joinToString(" ")
    }

    /**
     * Used when the stored appointments cannot be read. It must never claim that
     * there are no appointments: say the date/time and ask for a caregiver.
     */
    fun buildUnavailable(now: ZonedDateTime): String =
        (preamble(now) + UNAVAILABLE_MESSAGE).joinToString(" ")

    /**
     * The sentence one appointment produces, for the caregiver screen to play a
     * draft before it is saved. Shares [appointmentTime] and [title] with
     * [build], so the preview cannot drift from what the clock will say.
     */
    fun previewSentence(
        start: LocalDateTime,
        durationMinutes: Int,
        title: String,
        now: LocalDateTime
    ): String {
        val appointment = Appointment(
            start = start,
            title = title,
            durationMinutes = durationMinutes
        )
        val spoken = this.title(appointment)
        val time = appointmentTime(start.toLocalTime())
        return when {
            isInNowWindow(appointment, now) -> "Jetzt $spoken."
            start.toLocalDate().isAfter(now.toLocalDate()) -> "Morgen um $time $spoken."
            !start.isAfter(now) -> "Um $time $spoken."
            !start.isAfter(now.plusMinutes(LEAD_MINUTES)) -> "Gleich um $time $spoken."
            else -> "Um $time $spoken."
        }
    }

    private fun preamble(now: ZonedDateTime): MutableList<String> {
        val date = now.toLocalDate()
        return mutableListOf<String>().apply {
            add("${salutation()}.")
            add("Heute ist ${weekday(date)}, der ${ordinal(date.dayOfMonth)} ${month(date)}.")
            add("Es ist ${period(now.hour)}, ${spokenTime(now.toLocalTime())}.")
        }
    }

    fun isPastAndUnannounceable(
        start: LocalDateTime,
        durationMinutes: Int,
        now: LocalDateTime
    ): Boolean {
        val end = nowWindowEnd(start, durationMinutes)
        return start.isBefore(now) && !now.isBefore(end)
    }

    private fun isInNowWindow(appointment: Appointment, now: LocalDateTime): Boolean =
        !now.isBefore(appointment.start) &&
            now.isBefore(nowWindowEnd(appointment.start, appointment.durationMinutes))

    private fun nowWindowEnd(start: LocalDateTime, durationMinutes: Int): LocalDateTime {
        val minutes = minOf(MAX_NOW_MINUTES, (durationMinutes / 3).toLong())
        return start.plusMinutes(minutes)
    }

    /**
     * The title is spoken verbatim after the time phrase, and the caregiver
     * completes the sentence: "Um 6 Uhr abends gibt es Abendessen." The app
     * never inserts "ist" or a noun of its own, so the title has to read as the
     * continuation. Cleaning is defensive only; the caregiver screen limits the
     * length and refuses an empty title.
     */
    private fun title(appointment: Appointment): String {
        val cleaned = appointment.title
            .replace(WHITESPACE, " ")
            .trim()
            .trimEnd(*TRAILING_PUNCTUATION)
            .trim()
        return clampToWords(cleaned).ifBlank { "Termin" }
    }

    /** Cuts at a word boundary, so the last word is never half spoken. */
    private fun clampToWords(text: String): String {
        if (text.length <= MAX_TITLE_CHARS) return text
        val cut = text.lastIndexOf(' ', MAX_TITLE_CHARS)
        return if (cut > 0) {
            text.substring(0, cut).trim()
        } else {
            text.substring(0, MAX_TITLE_CHARS).trim()
        }
    }

    private fun hourWord(hour: Int): String = HOURS.getOrElse(hour) { "" }

    private fun clockHourWord(hour: Int): String =
        if (hour == 1) "ein" else hourWord(hour)

    private fun nextHour(hour: Int): Int = if (hour == 12) 1 else hour + 1
}
