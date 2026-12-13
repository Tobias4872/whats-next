package com.dementia.whatsnext

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Everything language-specific that is not a caregiver template.
 *
 * The caregiver writes sentence structure in [SpokenTemplates]; this pack
 * supplies words and formatted values. It also formats the caregiver screen's
 * appointment labels, which are not spoken.
 */
interface LanguagePack {

    val language: AppLanguage
    val locale: Locale

    val clockDatePattern: String
    val clockTimePattern: String
    val appointmentDatePattern: String
    val appointmentWeekdayPattern: String
    val appointmentTimePattern: String
    val scheduleOnceFormat: String
    val scheduleDailyFormat: String
    val scheduleWeeklyFormat: String

    fun salutation(): String
    fun weekday(date: LocalDate): String
    fun month(date: LocalDate): String
    fun ordinal(day: Int): String
    fun period(hour: Int): String
    fun timeOfDay(hour: Int): String = period(hour)
    fun spokenTime(time: LocalTime): String
    fun appointmentTime(time: LocalTime): String
    fun appointmentPeriod(hour: Int): String
    fun datePhrase(date: LocalDate): String
    fun whenText(kind: AppointmentWhen, start: LocalDateTime): String
    fun spokenHourWord(hour: Int): String
    fun spokenMinuteWord(minute: Int): String

    fun brightnessWord(percent: Int): String
    fun buttonImageLabel(id: String?): String
    fun voiceCountryName(country: String, language: String): String

    /** Neutral word used when a caregiver leaves the title blank. */
    fun titleFallback(): String

    /** Shared title normalisation for the `$title` placeholder. */
    fun cleanTitle(title: String): String = AppointmentTitle.clean(title, titleFallback())

    fun deleteTitle(appointment: Appointment): String
    fun deleteMessage(appointment: Appointment): String
    fun exceptionDescription(appointment: Appointment): String
    fun exceptionDescription(count: Int): String
    fun appointmentSummary(items: List<Appointment>): String

    fun values(
        plan: AnnouncementPlan,
        appointment: PlannedAppointment?,
        title: String
    ): Map<String, String>

    fun dateLabel(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern(appointmentDatePattern, locale))

    fun timeLabel(time: LocalTime): String =
        time.format(DateTimeFormatter.ofPattern(appointmentTimePattern, locale))

    fun scheduleLabel(appointment: Appointment): String {
        val start = timeLabel(appointment.start.toLocalTime())
        val end = timeLabel(
            appointment.start.plusMinutes(appointment.durationMinutes.toLong()).toLocalTime()
        )
        return when (appointment.recurrence) {
            Recurrence.ONCE -> String.format(
                locale,
                scheduleOnceFormat,
                dateLabel(appointment.start.toLocalDate()),
                start,
                end,
                appointment.title
            )

            Recurrence.DAILY -> String.format(
                locale,
                scheduleDailyFormat,
                start,
                end,
                appointment.title
            )

            Recurrence.WEEKLY -> String.format(
                locale,
                scheduleWeeklyFormat,
                appointment.start.format(
                    DateTimeFormatter.ofPattern(appointmentWeekdayPattern, locale)
                ),
                start,
                end,
                appointment.title
            )
        }
    }
}

abstract class BaseLanguagePack : LanguagePack {

    override fun values(
        plan: AnnouncementPlan,
        appointment: PlannedAppointment?,
        title: String
    ): Map<String, String> {
        val today = plan.now.toLocalDate()
        val currentTime = plan.now.toLocalTime()
        val appointmentStart = if (appointment == null) {
            plan.now.toLocalDateTime()
        } else {
            appointment.start
        }
        val appointmentDate = appointmentStart.toLocalDate()
        val appointmentClockTime = appointmentStart.toLocalTime()
        return mapOf(
            "salutation" to salutation(),
            "date" to datePhrase(today),
            "weekday" to weekday(today),
            "day" to ordinal(today.dayOfMonth),
            "dayNumber" to today.dayOfMonth.toString(),
            "month" to month(today),
            "year" to today.year.toString(),
            "timeOfDay" to timeOfDay(plan.now.hour),
            "time" to spokenTime(currentTime),
            "hour" to spokenHourWord(currentTime.hour),
            "minute" to spokenMinuteWord(currentTime.minute),
            "hourNumber" to hour12(currentTime.hour).toString(),
            "minuteNumber" to currentTime.minute.toString(),
            "appointmentDate" to datePhrase(appointmentDate),
            "appointmentWeekday" to weekday(appointmentDate),
            "appointmentDay" to ordinal(appointmentDate.dayOfMonth),
            "appointmentDayNumber" to appointmentDate.dayOfMonth.toString(),
            "appointmentMonth" to month(appointmentDate),
            "appointmentYear" to appointmentDate.year.toString(),
            "appointmentTime" to appointmentTime(appointmentClockTime),
            "appointmentTimeOfDay" to appointmentPeriod(appointmentClockTime.hour),
            "appointmentHour" to spokenHourWord(appointmentClockTime.hour),
            "appointmentMinute" to spokenMinuteWord(appointmentClockTime.minute),
            "appointmentHourNumber" to hour12(appointmentClockTime.hour).toString(),
            "appointmentMinuteNumber" to appointmentClockTime.minute.toString(),
            "when" to (if (appointment == null) {
                ""
            } else {
                whenText(appointment.whenKind, appointment.start)
            }),
            "title" to cleanTitle(title)
        )
    }

    override fun deleteTitle(appointment: Appointment): String =
        if (appointment.recurrence == Recurrence.ONCE) deleteOnceTitle else deleteSeriesTitle

    override fun deleteMessage(appointment: Appointment): String =
        if (appointment.recurrence == Recurrence.ONCE) {
            appointment.title
        } else {
            "${scheduleLabel(appointment)}\n\n$deleteSeriesSuffix"
        }

    override fun exceptionDescription(appointment: Appointment): String =
        if (appointment.recurrence == Recurrence.ONCE) {
            exceptionOnlyRecurring
        } else {
            exceptionDescription(appointment.excludedDates.size)
        }

    override fun exceptionDescription(count: Int): String =
        if (count == 0) {
            exceptionManage
        } else {
            String.format(locale, exceptionManageCountFormat, count)
        }

    override fun appointmentSummary(items: List<Appointment>): String {
        if (items.isEmpty()) return summaryNone
        val once = items.count { it.recurrence == Recurrence.ONCE }
        val daily = items.count { it.recurrence == Recurrence.DAILY }
        val weekly = items.count { it.recurrence == Recurrence.WEEKLY }
        return listOf(
            summaryPart(once, Recurrence.ONCE),
            summaryPart(daily, Recurrence.DAILY),
            summaryPart(weekly, Recurrence.WEEKLY)
        ).joinToString(", ")
    }

    abstract fun summaryPart(value: Int, recurrence: Recurrence): String
    abstract val summaryNone: String
    abstract val deleteOnceTitle: String
    abstract val deleteSeriesTitle: String
    abstract val deleteSeriesSuffix: String
    abstract val exceptionOnlyRecurring: String
    abstract val exceptionManage: String
    abstract val exceptionManageCountFormat: String

    private fun hour12(hour: Int): Int = if (hour % 12 == 0) 12 else hour % 12
}

object GermanLanguagePack : BaseLanguagePack() {

    override val language = AppLanguage.GERMAN
    override val locale: Locale = Locale.GERMANY

    override val clockDatePattern = "EEEE, d. MMMM"
    override val clockTimePattern = "h:mm"
    override val appointmentDatePattern = "EEEE, d. MMMM yyyy"
    override val appointmentWeekdayPattern = "EEEE"
    override val appointmentTimePattern = "HH:mm"
    override val scheduleOnceFormat = "%1\$s, %2\$s–%3\$s — %4\$s"
    override val scheduleDailyFormat = "Täglich, %1\$s–%2\$s — %3\$s"
    override val scheduleWeeklyFormat = "Jeden %1\$s, %2\$s–%3\$s — %4\$s"

    override val summaryNone = "Keine Termine"
    override val deleteOnceTitle = "Termin löschen?"
    override val deleteSeriesTitle = "Terminserie löschen?"
    override val deleteSeriesSuffix = "Alle Termine dieser Serie werden gelöscht."
    override val exceptionOnlyRecurring = "Ausnahmen nur für wiederkehrende Termine"
    override val exceptionManage = "Ausnahmen verwalten"
    override val exceptionManageCountFormat = "Ausnahmen verwalten, %1\$d gesetzt"

    private val weekdays = arrayOf(
        "Montag", "Dienstag", "Mittwoch", "Donnerstag",
        "Freitag", "Samstag", "Sonntag"
    )

    private val months = arrayOf(
        "Januar", "Februar", "März", "April", "Mai", "Juni",
        "Juli", "August", "September", "Oktober", "November", "Dezember"
    )

    private val ordinals = arrayOf(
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

    private val hours = arrayOf(
        "", "eins", "zwei", "drei", "vier", "fünf", "sechs",
        "sieben", "acht", "neun", "zehn", "elf", "zwölf"
    )

    private val ones = arrayOf(
        "null", "eins", "zwei", "drei", "vier", "fünf", "sechs",
        "sieben", "acht", "neun"
    )

    private val teens = arrayOf(
        "zehn", "elf", "zwölf", "dreizehn", "vierzehn", "fünfzehn",
        "sechzehn", "siebzehn", "achtzehn", "neunzehn"
    )

    private val tens = arrayOf("", "", "zwanzig", "dreißig", "vierzig", "fünfzig")

    override fun salutation(): String = "Hallo"

    override fun weekday(date: LocalDate): String = weekdays[date.dayOfWeek.value - 1]

    override fun month(date: LocalDate): String = months[date.monthValue - 1]

    override fun ordinal(day: Int): String =
        if (day in 1..31) ordinals[day] else ""

    override fun period(hour: Int): String = when {
        hour <= 4 -> "Nacht"
        hour <= 8 -> "Morgen"
        hour <= 11 -> "Vormittag"
        hour <= 13 -> "Mittag"
        hour <= 17 -> "Nachmittag"
        hour <= 21 -> "Abend"
        else -> "Nacht"
    }

    override fun spokenTime(time: LocalTime): String {
        val hour12 = if (time.hour % 12 == 0) 12 else time.hour % 12
        val minute = time.minute
        return when {
            minute == 0 -> "${clockHourWord(hour12)} Uhr"
            minute == 15 -> "Viertel nach ${hourWord(hour12)}"
            minute == 30 -> "${clockHourWord(hour12)} Uhr dreißig"
            minute == 45 -> "Viertel vor ${hourWord(nextHour(hour12))}"
            // The first and last five minutes keep the approximate phrase; the
            // rest speaks the real minute instead of a value rounded to five.
            minute <= 5 -> "kurz nach ${hourWord(hour12)}"
            minute >= 55 -> "kurz vor ${hourWord(nextHour(hour12))}"
            else -> "${clockHourWord(hour12)} Uhr $minute"
        }
    }

    override fun appointmentTime(time: LocalTime): String {
        val hour12 = if (time.hour % 12 == 0) 12 else time.hour % 12
        val timePart = if (time.minute == 0) {
            "$hour12 Uhr"
        } else {
            "$hour12 Uhr ${time.minute}"
        }
        return "$timePart ${appointmentPeriod(time.hour)}"
    }

    override fun appointmentPeriod(hour: Int): String = when {
        hour <= 4 -> "nachts"
        hour <= 8 -> "morgens"
        hour <= 11 -> "vormittags"
        hour <= 13 -> "mittags"
        hour <= 17 -> "nachmittags"
        hour <= 21 -> "abends"
        else -> "nachts"
    }

    override fun datePhrase(date: LocalDate): String =
        "${weekday(date)}, der ${ordinal(date.dayOfMonth)} ${month(date)}"

    override fun whenText(kind: AppointmentWhen, start: LocalDateTime): String =
        when (kind) {
            AppointmentWhen.NOW -> "Jetzt"
            AppointmentWhen.SOON -> "Gleich um ${appointmentTime(start.toLocalTime())}"
            AppointmentWhen.AT -> "Um ${appointmentTime(start.toLocalTime())}"
            AppointmentWhen.TOMORROW -> "Morgen um ${appointmentTime(start.toLocalTime())}"
        }

    override fun spokenHourWord(hour: Int): String =
        clockHourWord(if (hour % 12 == 0) 12 else hour % 12)

    override fun spokenMinuteWord(minute: Int): String =
        if (minute == 0) "" else numberWord(minute)

    override fun brightnessWord(percent: Int): String = when {
        percent <= 20 -> "sehr dunkel"
        percent <= 35 -> "dunkel"
        percent <= 60 -> "mittel"
        else -> "hell"
    }

    override fun buttonImageLabel(id: String?): String = when {
        PictureId.customFileName(id) != null -> "Eigenes Bild"
        id == "breakfast" -> "Frühstück"
        id == "lunch" -> "Mittagessen"
        id == "dinner" -> "Abendessen"
        id == "cake_and_coffee" -> "Kaffee und Kuchen"
        id == "reading" -> "Lesen"
        id == "sing" -> "Singen"
        id == "footcare" -> "Fußpflege"
        id == "hair_dresser" -> "Friseur"
        id == "night_calendar" -> "Nachtkalender"
        else -> "Kalender"
    }

    override fun voiceCountryName(country: String, language: String): String =
        when (country.uppercase()) {
            "DE" -> "Deutschland"
            "AT" -> "Österreich"
            "CH" -> "Schweiz"
            else -> language
        }

    override fun summaryPart(value: Int, recurrence: Recurrence): String = when (recurrence) {
        Recurrence.ONCE ->
            if (value == 1) "1 einmaliger Termin" else "$value einmalige Termine"

        Recurrence.DAILY ->
            if (value == 1) "1 täglicher Termin" else "$value tägliche Termine"

        Recurrence.WEEKLY ->
            if (value == 1) "1 wöchentlicher Termin" else "$value wöchentliche Termine"
    }

    override fun titleFallback(): String = "Termin"

    private fun hourWord(hour: Int): String = hours[hour]

    private fun clockHourWord(hour: Int): String = if (hour == 1) "ein" else hourWord(hour)

    private fun nextHour(hour: Int): Int = if (hour == 12) 1 else hour + 1

    private fun numberWord(value: Int): String = when {
        value < 10 -> ones[value]
        value < 20 -> teens[value - 10]
        value % 10 == 0 -> tens[value / 10]
        else -> "${ones[value % 10]}und${tens[value / 10]}"
    }
}

object EnglishLanguagePack : BaseLanguagePack() {

    override val language = AppLanguage.ENGLISH
    override val locale: Locale = Locale.UK

    override val clockDatePattern = "EEEE, d MMMM"
    override val clockTimePattern = "h:mm"
    override val appointmentDatePattern = "EEEE, d MMMM yyyy"
    override val appointmentWeekdayPattern = "EEEE"
    override val appointmentTimePattern = "HH:mm"
    override val scheduleOnceFormat = "%1\$s, %2\$s–%3\$s — %4\$s"
    override val scheduleDailyFormat = "Daily, %1\$s–%2\$s — %3\$s"
    override val scheduleWeeklyFormat = "Every %1\$s, %2\$s–%3\$s — %4\$s"

    override val summaryNone = "No appointments"
    override val deleteOnceTitle = "Delete appointment?"
    override val deleteSeriesTitle = "Delete recurring series?"
    override val deleteSeriesSuffix = "All appointments in this series will be deleted."
    override val exceptionOnlyRecurring = "Exceptions are only for recurring appointments"
    override val exceptionManage = "Manage exceptions"
    override val exceptionManageCountFormat = "Manage exceptions, %1\$d set"

    private val weekdays = arrayOf(
        "Monday", "Tuesday", "Wednesday", "Thursday",
        "Friday", "Saturday", "Sunday"
    )

    private val months = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    private val ordinals = arrayOf(
        "",
        "first", "second", "third", "fourth", "fifth", "sixth",
        "seventh", "eighth", "ninth", "tenth", "eleventh", "twelfth",
        "thirteenth", "fourteenth", "fifteenth", "sixteenth",
        "seventeenth", "eighteenth", "nineteenth", "twentieth",
        "twenty-first", "twenty-second", "twenty-third", "twenty-fourth",
        "twenty-fifth", "twenty-sixth", "twenty-seventh", "twenty-eighth",
        "twenty-ninth", "thirtieth", "thirty-first"
    )

    private val ones = arrayOf(
        "zero", "one", "two", "three", "four", "five", "six",
        "seven", "eight", "nine"
    )

    private val teens = arrayOf(
        "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen",
        "sixteen", "seventeen", "eighteen", "nineteen"
    )

    private val tens = arrayOf("", "", "twenty", "thirty", "forty", "fifty")

    override fun salutation(): String = "Hello"

    override fun weekday(date: LocalDate): String = weekdays[date.dayOfWeek.value - 1]

    override fun month(date: LocalDate): String = months[date.monthValue - 1]

    override fun ordinal(day: Int): String =
        if (day in 1..31) ordinals[day] else ""

    override fun period(hour: Int): String = when {
        hour <= 4 -> "Night"
        hour <= 8 -> "Morning"
        hour <= 11 -> "Late morning"
        hour <= 13 -> "Midday"
        hour <= 17 -> "Afternoon"
        hour <= 21 -> "Evening"
        else -> "Night"
    }

    override fun timeOfDay(hour: Int): String = period(hour).lowercase(Locale.UK)

    override fun spokenTime(time: LocalTime): String {
        val hour12 = if (time.hour % 12 == 0) 12 else time.hour % 12
        val minute = time.minute
        val hour = numberWord(hour12)
        val next = numberWord(nextHour(hour12))
        return when {
            minute == 0 -> "$hour o'clock"
            minute == 15 -> "quarter past $hour"
            minute == 30 -> "half past $hour"
            minute == 45 -> "quarter to $next"
            minute < 30 -> "${numberWord(minute)} past $hour"
            else -> "${numberWord(60 - minute)} to $next"
        }
    }

    override fun appointmentTime(time: LocalTime): String {
        val hour12 = if (time.hour % 12 == 0) 12 else time.hour % 12
        val hour = numberWord(hour12)
        val minute = when {
            time.minute == 0 -> ""
            time.minute < 10 -> " oh ${ones[time.minute]}"
            else -> " ${numberWord(time.minute)}"
        }
        val clock = if (minute.isEmpty()) "$hour o'clock" else "$hour$minute"
        return "$clock ${appointmentPeriod(time.hour)}"
    }

    override fun appointmentPeriod(hour: Int): String = when {
        hour <= 4 -> "at night"
        hour <= 8 -> "in the morning"
        hour <= 11 -> "in the late morning"
        hour <= 13 -> "at midday"
        hour <= 17 -> "in the afternoon"
        hour <= 21 -> "in the evening"
        else -> "at night"
    }

    override fun datePhrase(date: LocalDate): String =
        "${weekday(date)}, ${date.dayOfMonth} ${month(date)}"

    override fun whenText(kind: AppointmentWhen, start: LocalDateTime): String =
        when (kind) {
            AppointmentWhen.NOW -> "Now"
            AppointmentWhen.SOON -> "Soon at ${appointmentTime(start.toLocalTime())}"
            AppointmentWhen.AT -> "At ${appointmentTime(start.toLocalTime())}"
            AppointmentWhen.TOMORROW -> "Tomorrow at ${appointmentTime(start.toLocalTime())}"
        }

    override fun spokenHourWord(hour: Int): String =
        numberWord(if (hour % 12 == 0) 12 else hour % 12)

    override fun spokenMinuteWord(minute: Int): String =
        if (minute == 0) "" else numberWord(minute)

    override fun brightnessWord(percent: Int): String = when {
        percent <= 20 -> "very dark"
        percent <= 35 -> "dark"
        percent <= 60 -> "medium"
        else -> "bright"
    }

    override fun buttonImageLabel(id: String?): String = when {
        PictureId.customFileName(id) != null -> "Custom picture"
        id == "breakfast" -> "Breakfast"
        id == "lunch" -> "Lunch"
        id == "dinner" -> "Dinner"
        id == "cake_and_coffee" -> "Coffee and cake"
        id == "reading" -> "Reading"
        id == "sing" -> "Singing"
        id == "footcare" -> "Foot care"
        id == "hair_dresser" -> "Hairdresser"
        id == "night_calendar" -> "Night calendar"
        else -> "Calendar"
    }

    override fun voiceCountryName(country: String, language: String): String =
        when (country.uppercase()) {
            "DE" -> "Germany"
            "AT" -> "Austria"
            "CH" -> "Switzerland"
            else -> language
        }

    override fun summaryPart(value: Int, recurrence: Recurrence): String = when (recurrence) {
        Recurrence.ONCE ->
            if (value == 1) "1 one-time appointment" else "$value one-time appointments"

        Recurrence.DAILY ->
            if (value == 1) "1 daily appointment" else "$value daily appointments"

        Recurrence.WEEKLY ->
            if (value == 1) "1 weekly appointment" else "$value weekly appointments"
    }

    override fun titleFallback(): String = "appointment"

    private fun nextHour(hour: Int): Int = if (hour == 12) 1 else hour + 1

    private fun numberWord(value: Int): String = when {
        value < 10 -> ones[value]
        value < 20 -> teens[value - 10]
        value % 10 == 0 -> tens[value / 10]
        else -> "${tens[value / 10]}-${ones[value % 10]}"
    }
}
