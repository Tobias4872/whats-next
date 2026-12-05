package com.dementia.whatsnext

/**
 * Normalises a caregiver-typed appointment title for speech.
 *
 * Whitespace collapses to single spaces, trailing punctuation is dropped so the
 * title can be spliced into a sentence, and an overlong title is cut at a word
 * boundary. An empty result falls back to the pack's neutral word ("Termin" /
 * "appointment") rather than speaking nothing.
 */
object AppointmentTitle {

    fun clean(title: String, fallback: String): String {
        val cleaned = title
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimEnd('.', '!', '?', ';', ':', ',')
            .trim()
        if (cleaned.isBlank()) return fallback
        if (cleaned.length <= AnnouncementBuilder.MAX_TITLE_CHARS) return cleaned
        val cut = cleaned.lastIndexOf(' ', AnnouncementBuilder.MAX_TITLE_CHARS)
        val limited = if (cut > 0) {
            cleaned.substring(0, cut).trim()
        } else {
            cleaned.substring(0, AnnouncementBuilder.MAX_TITLE_CHARS).trim()
        }
        return limited.ifBlank { fallback }
    }
}
