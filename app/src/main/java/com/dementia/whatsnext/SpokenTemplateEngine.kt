package com.dementia.whatsnext

/**
 * Tiny, dependency-free placeholder engine.
 *
 * Syntax:
 *  - `$name` is replaced by a language-pack value
 *  - `$$` is a literal dollar sign
 *  - unknown names are rejected by [unknownPlaceholders] and never spoken
 *
 * This deliberately is not a template language: no conditions, loops, or code.
 */
object SpokenTemplateEngine {

    const val MAX_TEMPLATE_CHARS = 240

    /** Every placeholder the app can fill, grouped only for the editor UI. */
    val allPlaceholders: List<String> = listOf(
        "salutation",
        "date",
        "weekday",
        "day",
        "dayNumber",
        "month",
        "year",
        "timeOfDay",
        "time",
        "hour",
        "minute",
        "hourNumber",
        "minuteNumber",
        "appointmentDate",
        "appointmentWeekday",
        "appointmentDay",
        "appointmentDayNumber",
        "appointmentMonth",
        "appointmentYear",
        "appointmentTime",
        "appointmentTimeOfDay",
        "appointmentHour",
        "appointmentMinute",
        "appointmentHourNumber",
        "appointmentMinuteNumber",
        "when",
        "title"
    )

    private val known = allPlaceholders.toSet()
    private val placeholder = Regex("""\$([A-Za-z][A-Za-z0-9_]*)""")
    private val whitespace = Regex("""[ \t\r\n]+""")

    fun unknownPlaceholders(template: String): Set<String> =
        names(template).filterNot { it in known }.toSet()

    fun isValid(template: String): Boolean =
        template.length <= MAX_TEMPLATE_CHARS && unknownPlaceholders(template).isEmpty()

    fun render(template: String, values: Map<String, String>): String {
        val out = StringBuilder(template.length)
        var index = 0
        while (index < template.length) {
            val character = template[index]
            if (character != '$') {
                out.append(character)
                index++
                continue
            }
            if (index + 1 < template.length && template[index + 1] == '$') {
                out.append('$')
                index += 2
                continue
            }
            val match = placeholder.matchAt(template, index)
            if (match == null) {
                out.append(character)
                index++
                continue
            }
            out.append(values[match.groupValues[1]].orEmpty())
            index = match.range.last + 1
        }
        return out.toString().replace(whitespace, " ").trim()
    }

    private fun names(template: String): List<String> {
        val names = mutableListOf<String>()
        var index = 0
        while (index < template.length) {
            if (template[index] != '$') {
                index++
                continue
            }
            if (index + 1 < template.length && template[index + 1] == '$') {
                index += 2
                continue
            }
            val match = placeholder.matchAt(template, index)
            if (match == null) {
                index++
            } else {
                names += match.groupValues[1]
                index = match.range.last + 1
            }
        }
        return names
    }
}
