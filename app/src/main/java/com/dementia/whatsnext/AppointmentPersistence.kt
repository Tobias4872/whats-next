package com.dementia.whatsnext

import android.content.Context

/**
 * Storage seam for appointments. Tests use an in-memory fake; production uses
 * SharedPreferences. `write`/`clear` return the commit result so callers can
 * refuse to report success when the change did not reach disk.
 */
internal interface AppointmentPersistence {
    fun read(): String?
    fun write(raw: String): Boolean
    fun clear(): Boolean
}

internal class SharedPreferencesAppointmentPersistence(
    context: Context
) : AppointmentPersistence {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun read(): String? = prefs.getString(KEY_ITEMS, null)

    override fun write(raw: String): Boolean =
        prefs.edit().putString(KEY_ITEMS, raw).commit()

    override fun clear(): Boolean =
        prefs.edit().remove(KEY_ITEMS).commit()

    private companion object {
        const val PREFS = "whatsnext"
        const val KEY_ITEMS = "appointments"
    }
}
