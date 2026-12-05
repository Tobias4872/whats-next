package com.dementia.whatsnext

import android.content.Context
import android.content.SharedPreferences
import android.util.Log

/**
 * Storage for the caregiver speech settings.
 *
 * Uses the same `whatsnext` preferences as appointments, display settings and
 * the kiosk flag, so the existing backup exclusions cover it. Writes use
 * `commit()` and restore the previous values on failure.
 */
internal object SpeechSettingsStore {

    private const val TAG = "WhatsNext"
    private const val PREFS = "whatsnext"
    private const val KEY_RATE_PERCENT = "speech_rate_percent"
    private const val KEY_VOICE_NAME = "speech_voice_name"

    fun read(context: Context): SpeechSettings {
        val prefs = prefs(context)
        val defaults = SpeechSettings()
        val stored = SpeechSettings(
            ratePercent = prefs.getInt(KEY_RATE_PERCENT, defaults.ratePercent),
            voiceName = prefs.getString(KEY_VOICE_NAME, defaults.voiceName)
        )
        val settings = stored.sanitized()
        if (settings != stored) {
            Log.w(TAG, "unreadable speech settings $stored, using $settings")
        }
        return settings
    }

    fun write(context: Context, settings: SpeechSettings): Boolean {
        val prefs = prefs(context)
        val previous = read(context)
        val clean = settings.sanitized()
        if (commit(prefs, clean)) {
            Log.i(TAG, "speech settings $clean")
            return true
        }
        commit(prefs, previous)
        Log.e(TAG, "could not persist speech settings $clean")
        return false
    }

    private fun commit(prefs: SharedPreferences, settings: SpeechSettings): Boolean {
        val editor = prefs.edit().putInt(KEY_RATE_PERCENT, settings.ratePercent)
        val voice = settings.voiceName
        if (voice == null) editor.remove(KEY_VOICE_NAME) else editor.putString(KEY_VOICE_NAME, voice)
        return editor.commit()
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
