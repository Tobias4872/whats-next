package com.dementia.whatsnext

import java.time.LocalDate
import java.time.LocalDateTime

enum class Recurrence(val storageValue: String) {
    ONCE("once"),
    DAILY("daily"),
    WEEKLY("weekly");

    companion object {
        fun fromStorage(value: String): Recurrence =
            entries.firstOrNull { it.storageValue == value }
                ?: throw IllegalArgumentException("Unknown recurrence: $value")
    }
}

data class Appointment(
    val id: Long = 0L,
    val start: LocalDateTime,
    val title: String,
    val durationMinutes: Int,
    val recurrence: Recurrence = Recurrence.ONCE,
    val excludedDates: Set<LocalDate> = emptySet(),
    /**
     * Optional full spoken sentence with `$placeholders`. `null` keeps the
     * pre-template behaviour: the global appointment template wraps [title].
     */
    val spokenTemplate: String? = null,
    /**
     * Optional bundled picture for the patient screen while this appointment is
     * the relevant one. `null` means the caregiver's default picture.
     */
    val imageId: String? = null
)

/**
 * Applies an edited appointment to its stored original.
 *
 * The id and the skipped dates belong to the series, not to the edit, so they
 * survive a schedule change. They are dropped only when the edit turns the
 * series into a one-time appointment, which cannot have exceptions.
 */
internal fun mergeEdit(existing: Appointment, edited: Appointment): Appointment =
    edited.copy(
        id = existing.id,
        excludedDates = if (edited.recurrence == Recurrence.ONCE) {
            emptySet()
        } else {
            existing.excludedDates
        }
    )
