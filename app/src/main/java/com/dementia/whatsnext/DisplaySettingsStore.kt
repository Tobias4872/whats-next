package com.dementia.whatsnext

import android.content.Context
import android.content.SharedPreferences
import android.util.Log

/**
 * Storage for the caregiver display settings.
 *
 * Same file as appointments and the kiosk flag, so the existing backup
 * exclusions cover it. Writes use `commit()` and report failure; a caller must
 * not claim the setting was saved when it did not reach disk, and the previous
 * values are restored so a later read cannot observe a change that failed.
 *
 * Reading is fail-safe: every value is passed through [DisplaySettings.sanitized],
 * so a corrupted entry degrades to the default instead of breaking the clock.
 */
internal object DisplaySettingsStore {

    private const val TAG = "WhatsNext"
    private const val PREFS = "whatsnext"
    private const val KEY_NIGHT_START = "night_start_minutes"
    private const val KEY_NIGHT_END = "night_end_minutes"
    private const val KEY_NIGHT_BRIGHTNESS = "night_brightness_percent"
    private const val KEY_DAY_BRIGHTNESS = "day_brightness_percent"

    fun read(context: Context): DisplaySettings {
        val prefs = prefs(context)
        val defaults = DisplaySettings()
        val stored = DisplaySettings(
            night = NightWindow(
                startMinutes = prefs.getInt(KEY_NIGHT_START, defaults.night.startMinutes),
                endMinutes = prefs.getInt(KEY_NIGHT_END, defaults.night.endMinutes)
            ),
            nightBrightnessPercent = prefs.getInt(
                KEY_NIGHT_BRIGHTNESS,
                defaults.nightBrightnessPercent
            ),
            // Absent means "follow the device", which is not the same as a value.
            dayBrightnessPercent = if (prefs.contains(KEY_DAY_BRIGHTNESS)) {
                prefs.getInt(KEY_DAY_BRIGHTNESS, NightMode.MAX_BRIGHTNESS_PERCENT)
            } else {
                null
            }
        )
        val settings = stored.sanitized()
        if (settings != stored) {
            Log.w(TAG, "unreadable display settings $stored, using $settings")
        }
        return settings
    }

    fun write(context: Context, settings: DisplaySettings): Boolean {
        val prefs = prefs(context)
        val previous = read(context)
        val clean = settings.sanitized()
        if (commit(prefs, clean)) {
            Log.i(TAG, "display settings $clean")
            return true
        }
        commit(prefs, previous)
        Log.e(TAG, "could not persist display settings $clean")
        return false
    }

    private fun commit(prefs: SharedPreferences, settings: DisplaySettings): Boolean {
        val editor = prefs.edit()
            .putInt(KEY_NIGHT_START, settings.night.startMinutes)
            .putInt(KEY_NIGHT_END, settings.night.endMinutes)
            .putInt(KEY_NIGHT_BRIGHTNESS, settings.nightBrightnessPercent)
        val day = settings.dayBrightnessPercent
        if (day == null) editor.remove(KEY_DAY_BRIGHTNESS) else editor.putInt(KEY_DAY_BRIGHTNESS, day)
        return editor.commit()
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
