package com.dementia.whatsnext

import android.content.Context
import android.content.SharedPreferences
import android.util.Log

/** The spoken sentences the caregiver can edit. */
enum class SpokenTemplateKey(val storageKey: String) {
    SALUTATION("spoken_salutation"),
    DATE("spoken_date"),
    TIME("spoken_time"),
    APPOINTMENT("spoken_appointment"),
    NO_MORE_TODAY("spoken_no_more_today"),
    NO_TODAY("spoken_no_today"),
    UNAVAILABLE("spoken_unavailable")
}

/**
 * The complete set of spoken templates for one language.
 *
 * Templates contain `$placeholders`; [SpokenTemplateEngine] fills them. The
 * caregiver owns sentence structure, the language pack owns vocabulary.
 */
data class SpokenTemplates(
    val salutation: String,
    val date: String,
    val time: String,
    val appointment: String,
    val noMoreToday: String,
    val noToday: String,
    val unavailable: String
) {

    fun value(key: SpokenTemplateKey): String = when (key) {
        SpokenTemplateKey.SALUTATION -> salutation
        SpokenTemplateKey.DATE -> date
        SpokenTemplateKey.TIME -> time
        SpokenTemplateKey.APPOINTMENT -> appointment
        SpokenTemplateKey.NO_MORE_TODAY -> noMoreToday
        SpokenTemplateKey.NO_TODAY -> noToday
        SpokenTemplateKey.UNAVAILABLE -> unavailable
    }

    fun with(key: SpokenTemplateKey, value: String): SpokenTemplates = when (key) {
        SpokenTemplateKey.SALUTATION -> copy(salutation = value)
        SpokenTemplateKey.DATE -> copy(date = value)
        SpokenTemplateKey.TIME -> copy(time = value)
        SpokenTemplateKey.APPOINTMENT -> copy(appointment = value)
        SpokenTemplateKey.NO_MORE_TODAY -> copy(noMoreToday = value)
        SpokenTemplateKey.NO_TODAY -> copy(noToday = value)
        SpokenTemplateKey.UNAVAILABLE -> copy(unavailable = value)
    }

    companion object {

        fun defaults(language: AppLanguage): SpokenTemplates = when (language) {
            AppLanguage.GERMAN -> SpokenTemplates(
                salutation = "Hallo.",
                date = "Heute ist \$date.",
                time = "Es ist \$timeOfDay, \$time.",
                appointment = "\$when \$title.",
                noMoreToday = "Heute ist kein weiterer Termin.",
                noToday = "Heute ist kein Termin.",
                unavailable = "Die Termine können gerade nicht gelesen werden. " +
                    "Bitte eine Betreuungsperson rufen."
            )

            AppLanguage.ENGLISH -> SpokenTemplates(
                salutation = "Hello.",
                date = "Today is \$date.",
                time = "It is \$timeOfDay, \$time.",
                appointment = "\$when \$title.",
                noMoreToday = "There are no more appointments today.",
                noToday = "There are no appointments today.",
                unavailable = "The appointments cannot be read right now. " +
                    "Please call a caregiver."
            )
        }
    }
}

/**
 * Durable storage for the global spoken templates.
 *
 * A template equal to the current language default is stored by removing its
 * key, so untouched templates follow a later language change. Edited templates
 * keep their key and stay in the language the caregiver wrote them in.
 */
internal object SpokenTemplateStore {

    private const val TAG = "WhatsNext"
    private const val PREFS = "whatsnext"

    fun read(context: Context, language: AppLanguage): SpokenTemplates {
        val defaults = SpokenTemplates.defaults(language)
        val prefs = prefs(context)
        return SpokenTemplates(
            salutation = storedOrDefault(prefs, SpokenTemplateKey.SALUTATION, defaults),
            date = storedOrDefault(prefs, SpokenTemplateKey.DATE, defaults),
            time = storedOrDefault(prefs, SpokenTemplateKey.TIME, defaults),
            appointment = storedOrDefault(prefs, SpokenTemplateKey.APPOINTMENT, defaults),
            noMoreToday = storedOrDefault(prefs, SpokenTemplateKey.NO_MORE_TODAY, defaults),
            noToday = storedOrDefault(prefs, SpokenTemplateKey.NO_TODAY, defaults),
            unavailable = storedOrDefault(prefs, SpokenTemplateKey.UNAVAILABLE, defaults)
        )
    }

    /**
     * Reads and repairs templates whose placeholders are unknown. A corrupt
     * template must never be spoken as `$foo`; the default sentence is safer.
     */
    fun sanitized(context: Context, language: AppLanguage): SpokenTemplates {
        val read = read(context, language)
        val defaults = SpokenTemplates.defaults(language)
        val repaired = SpokenTemplateKey.entries.fold(read) { current, key ->
            val template = current.value(key)
            if (SpokenTemplateEngine.isValid(template)) {
                current
            } else {
                Log.w(TAG, "invalid spoken template ${key.storageKey}; using default")
                current.with(key, defaults.value(key))
            }
        }
        return if (SpokenTemplateKey.entries.all { repaired.value(it).isBlank() }) {
            Log.w(TAG, "all spoken templates are empty; using defaults")
            defaults
        } else {
            repaired
        }
    }

    fun isCustomized(context: Context, key: SpokenTemplateKey): Boolean =
        prefs(context).contains(key.storageKey)

    /**
     * Stores the set. Defaults are removed so they can follow a language change;
     * an edited sentence is written with `commit()`.
     */
    fun write(context: Context, language: AppLanguage, templates: SpokenTemplates): Boolean {
        val prefs = prefs(context)
        val defaults = SpokenTemplates.defaults(language)
        val previous = snapshot(prefs)
        val editor = prefs.edit()
        SpokenTemplateKey.entries.forEach { key ->
            val value = templates.value(key)
            if (value == defaults.value(key)) {
                editor.remove(key.storageKey)
            } else {
                editor.putString(key.storageKey, value)
            }
        }
        if (editor.commit()) return true
        restore(prefs, previous)
        Log.e(TAG, "could not persist spoken templates")
        return false
    }

    fun reset(context: Context): Boolean {
        val prefs = prefs(context)
        val previous = snapshot(prefs)
        val editor = prefs.edit()
        SpokenTemplateKey.entries.forEach { editor.remove(it.storageKey) }
        if (editor.commit()) return true
        restore(prefs, previous)
        Log.e(TAG, "could not reset spoken templates")
        return false
    }

    private fun storedOrDefault(
        prefs: SharedPreferences,
        key: SpokenTemplateKey,
        defaults: SpokenTemplates
    ): String = prefs.getString(key.storageKey, null) ?: defaults.value(key)

    private fun snapshot(prefs: SharedPreferences): Map<String, String?> =
        SpokenTemplateKey.entries.associate { it.storageKey to prefs.getString(it.storageKey, null) }

    private fun restore(prefs: SharedPreferences, previous: Map<String, String?>) {
        val editor = prefs.edit()
        previous.forEach { (key, value) ->
            if (value == null) editor.remove(key) else editor.putString(key, value)
        }
        if (!editor.commit()) {
            Log.e(TAG, "could not restore previous spoken templates")
        }
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
