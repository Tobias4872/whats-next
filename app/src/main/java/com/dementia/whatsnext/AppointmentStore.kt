package com.dementia.whatsnext

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Objects

private const val TAG = "WhatsNext"

sealed class AppointmentLoadResult {
    data class Success(val appointments: List<Appointment>) : AppointmentLoadResult()
    object Empty : AppointmentLoadResult()
    data class Failed(val reason: String) : AppointmentLoadResult()
}

/**
 * Thrown when an appointment change cannot be persisted. The stored data is
 * left unchanged; callers must not report success and should allow a retry.
 */
class AppointmentWriteException(message: String) : IllegalStateException(message)

/**
 * Thrown when a change is refused because the stored appointments cannot be
 * read. Retrying cannot succeed: the caregiver has to reset the stored list
 * first, so callers keep the draft and offer that reset instead of discarding
 * the work. It stays an [IllegalStateException] so existing handlers are
 * unaffected; a handler that needs to tell the two apart catches this first.
 */
class AppointmentUnreadableException(message: String) : IllegalStateException(message)

/**
 * Pure JSON codec for the appointment list. Kept separate from
 * [AppointmentStore] so old/invalid payloads can be tested on the JVM.
 *
 * `duration` is required: there is deliberately no default and no migration.
 */
internal object AppointmentJson {

    fun decode(raw: String): List<Appointment> {
        val array = JSONArray(raw)
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val dates = obj.optJSONArray("excludedDates")
                val excludedDates = if (dates == null) {
                    emptySet<LocalDate>()
                } else {
                    buildSet {
                        for (j in 0 until dates.length()) {
                            add(LocalDate.parse(dates.getString(j)))
                        }
                    }
                }
                add(
                    Appointment(
                        id = obj.optLong("id", 0L),
                        start = LocalDateTime.parse(obj.getString("start")),
                        title = obj.optString("title", "Termin"),
                        durationMinutes = obj.getInt("duration"),
                        recurrence = Recurrence.fromStorage(
                            obj.optString("recurrence", Recurrence.ONCE.storageValue)
                        ),
                        excludedDates = excludedDates,
                        spokenTemplate = obj.optString("spokenTemplate", "")
                            .takeIf { it.isNotBlank() },
                        imageId = obj.optString("imageId", "")
                            .takeIf { it.isNotBlank() }
                    )
                )
            }
        }
    }

    fun encode(items: List<Appointment>): String {
        val array = JSONArray()
        items.forEach { appointment ->
            val excludedDates = JSONArray()
            appointment.excludedDates.sorted().forEach { date ->
                excludedDates.put(date.toString())
            }
            val obj = JSONObject()
                .put("id", appointment.id)
                .put("start", appointment.start.toString())
                .put("title", appointment.title)
                .put("duration", appointment.durationMinutes)
                .put("recurrence", appointment.recurrence.storageValue)
                .put("excludedDates", excludedDates)
            appointment.spokenTemplate?.let { obj.put("spokenTemplate", it) }
            appointment.imageId?.let { obj.put("imageId", it) }
            array.put(obj)
        }
        return array.toString()
    }
}

internal fun parseStoredAppointments(raw: String?): AppointmentLoadResult {
    if (raw == null) return AppointmentLoadResult.Empty
    return try {
        AppointmentLoadResult.Success(AppointmentJson.decode(raw))
    } catch (e: Exception) {
        AppointmentLoadResult.Failed(e.toString())
    }
}

/**
 * The stored appointment a change reported.
 *
 * `AppointmentMutation.Success.changed` is nullable because delete and exception
 * changes have no single focus appointment; `add` and `update` always set it.
 * This is deliberately `Objects.requireNonNull` and not `checkNotNull`: the
 * latter is inlined, so its null test becomes a branch in this file that no test
 * can ever take, while this form keeps the message and leaves the caller free of
 * branches. The contract is unreachable by construction, so the thrown
 * `NullPointerException` is a canary, not an error path.
 */
private fun storedAppointment(changed: Appointment?, operation: String): Appointment =
    Objects.requireNonNull<Appointment>(
        changed,
        "$operation must return the stored appointment"
    )

/**
 * Local appointment storage. One JSON array in SharedPreferences, no network,
 * no database dependency. Good enough for a handful of appointments.
 *
 * A parse failure is reported as [AppointmentLoadResult.Failed]. It must never
 * be treated as an empty list: [add], [update], [delete], and exception changes
 * refuse to write over unreadable stored data.
 *
 * Mutations use `commit()` and are checked through [AppointmentPersistence]. A
 * failed write throws [AppointmentWriteException], and the previous value is
 * restored so a later [load] cannot show a change that never reached disk.
 */
class AppointmentStore internal constructor(
    private val persistence: AppointmentPersistence
) {

    constructor(context: Context) : this(
        SharedPreferencesAppointmentPersistence(context)
    )

    fun load(): AppointmentLoadResult {
        val result = parseStoredAppointments(persistence.read())
        when (result) {
            AppointmentLoadResult.Empty ->
                Log.d(TAG, "No stored appointments yet")
            is AppointmentLoadResult.Failed ->
                Log.e(TAG, "Failed to parse stored appointments: ${result.reason}")
            is AppointmentLoadResult.Success ->
                Log.i(TAG, "Loaded ${result.appointments.size} appointment(s)")
        }
        return result
    }

    fun add(appointment: Appointment): Appointment {
        val success = AppointmentMutations.add(loadForWrite(), appointment).requireSuccess()
        persist(success.appointments)
        val stored = storedAppointment(success.changed, "add")
        Log.i(TAG, "Added appointment id=${stored.id} at ${stored.start} " +
            "(${stored.durationMinutes} min): ${stored.title}")
        return stored
    }

    /**
     * Replaces the stored appointment with the same id. Skipped dates and the id
     * are kept (see [mergeEdit]); unreadable stored data aborts the write.
     */
    fun update(appointment: Appointment): Appointment {
        val success = AppointmentMutations.update(loadForWrite(), appointment).requireSuccess()
        persist(success.appointments)
        val stored = storedAppointment(success.changed, "update")
        Log.i(TAG, "Updated appointment id=${stored.id} at ${stored.start} " +
            "(${stored.durationMinutes} min): ${stored.title}")
        return stored
    }

    fun delete(id: Long) {
        val success = AppointmentMutations.delete(loadForWrite(), id).requireSuccess()
        persist(success.appointments)
        Log.i(TAG, "Deleted appointment id=$id; ${success.appointments.size} remaining")
    }

    fun find(id: Long): Appointment? =
        when (val result = load()) {
            is AppointmentLoadResult.Success ->
                result.appointments.firstOrNull { it.id == id }
            else -> null
        }

    fun addException(id: Long, date: LocalDate) {
        val success =
            AppointmentMutations.addException(loadForWrite(), id, date).requireSuccess()
        persist(success.appointments)
        Log.i(TAG, "Added exception $date to appointment id=$id")
    }

    fun removeException(id: Long, date: LocalDate) {
        val success =
            AppointmentMutations.removeException(loadForWrite(), id, date).requireSuccess()
        persist(success.appointments)
        Log.i(TAG, "Removed exception $date from appointment id=$id")
    }

    /** Deliberate reset after a parse failure, only after caregiver confirmation. */
    fun clear() {
        val previous = persistence.read()
        if (!persistence.clear()) {
            restore(previous)
            Log.e(TAG, "Could not clear stored appointments")
            throw AppointmentWriteException("Could not clear stored appointments")
        }
        Log.i(TAG, "Cleared stored appointments")
    }

    private fun loadForWrite(): List<Appointment> =
        when (val result = load()) {
            is AppointmentLoadResult.Success -> result.appointments
            AppointmentLoadResult.Empty -> emptyList()
            is AppointmentLoadResult.Failed ->
                throw AppointmentUnreadableException(
                    "Stored appointments are unreadable: ${result.reason}"
                )
        }

    private fun persist(items: List<Appointment>) {
        val encoded = AppointmentJson.encode(items)
        val previous = persistence.read()
        if (!persistence.write(encoded)) {
            restore(previous)
            Log.e(TAG, "Could not persist ${items.size} appointment(s)")
            throw AppointmentWriteException("Could not persist appointments")
        }
        Log.i(TAG, "Saved ${items.size} appointment(s)")
    }

    /**
     * SharedPreferences updates its in-memory map before the disk write, so a
     * failed commit can still make a later read return the new value. Put the
     * previous value back so the UI and the next launch agree with the disk.
     */
    private fun restore(previous: String?) {
        val restored = if (previous == null) {
            persistence.clear()
        } else {
            persistence.write(previous)
        }
        if (!restored) {
            Log.e(TAG, "Could not restore previous appointment data")
        }
    }

    private fun AppointmentMutation.requireSuccess(): AppointmentMutation.Success =
        when (this) {
            is AppointmentMutation.Success -> this
            is AppointmentMutation.Rejected ->
                throw IllegalStateException("Appointment mutation rejected: $reason")
        }
}
