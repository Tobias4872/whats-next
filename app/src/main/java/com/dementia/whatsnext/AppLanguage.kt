package com.dementia.whatsnext

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/**
 * The one language chosen when the app is set up.
 *
 * The choice drives the caregiver UI, the spoken templates, the placeholder
 * vocabulary, and the offline TTS voice. It is deliberately not tied to the
 * system language after setup: a dementia patient may use a device whose system
 * language differs from the language spoken at home.
 */
enum class AppLanguage(val code: String) {
    GERMAN("de"),
    ENGLISH("en");

    companion object {
        fun fromCode(code: String?): AppLanguage? =
            entries.firstOrNull { it.code == code }
    }
}

internal object AppLanguageStore {

    private const val PREFS = "whatsnext"
    private const val KEY_LANGUAGE = "app_language"

    fun read(context: Context): AppLanguage? =
        AppLanguage.fromCode(prefs(context).getString(KEY_LANGUAGE, null))

    fun isChosen(context: Context): Boolean = read(context) != null

    /** Durable first-run choice; failure is reported so the caller can retry. */
    fun write(context: Context, language: AppLanguage): Boolean {
        val prefs = prefs(context)
        val previous = prefs.getString(KEY_LANGUAGE, null)
        if (prefs.edit().putString(KEY_LANGUAGE, language.code).commit()) return true
        val restore = prefs.edit()
        if (previous == null) restore.remove(KEY_LANGUAGE) else restore.putString(KEY_LANGUAGE, previous)
        restore.commit()
        return false
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

object AppLanguageResolver {

    /** System language before the caregiver has chosen one. */
    fun systemLanguage(): String = primaryLanguage(LocaleList.getDefault())

    /**
     * The primary locale's language, or English when the list has none.
     * Split from [systemLanguage] so the empty-list fallback is testable.
     */
    internal fun primaryLanguage(locales: LocaleList): String {
        val primary = locales[0] ?: return "en"
        return primary.language
    }

    /**
     * The stored choice wins. Before the first-run picker has stored one, the
     * system language decides which translation the setup screen uses.
     */
    fun resolve(stored: AppLanguage?, systemLanguage: String): AppLanguage =
        stored ?: if (systemLanguage.startsWith("de")) {
            AppLanguage.GERMAN
        } else {
            AppLanguage.ENGLISH
        }

    fun effective(context: Context): AppLanguage =
        resolve(AppLanguageStore.read(context), systemLanguage())

    fun pack(language: AppLanguage): LanguagePack = when (language) {
        AppLanguage.GERMAN -> GermanLanguagePack
        AppLanguage.ENGLISH -> EnglishLanguagePack
    }

    fun pack(context: Context): LanguagePack = pack(effective(context))

    fun templates(language: AppLanguage): SpokenTemplates =
        SpokenTemplates.defaults(language)

    /** Wraps an activity context so `getString` follows the stored choice. */
    fun wrap(context: Context): Context {
        val language = effective(context)
        val locale = Locale.forLanguageTag(language.code)
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(locale)
        configuration.setLayoutDirection(locale)
        return context.createConfigurationContext(configuration)
    }
}
