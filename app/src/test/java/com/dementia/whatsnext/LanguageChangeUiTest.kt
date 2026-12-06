package com.dementia.whatsnext

import android.app.Activity
import android.app.AlertDialog
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlertDialog

/**
 * LANG-2: change the language later on the caregiver screen.
 *
 * The stored choice is changed through the settings row and its warning. The
 * caregiver activity recreates in the new language, untouched spoken defaults
 * follow it, sentences the caregiver wrote stay as written, and the clock and
 * TTS use the new language.
 */
@RunWith(AndroidJUnit4::class)
class LanguageChangeUiTest : PatientScreenUiTest() {

    /** The German custom salutation survives; the untouched defaults switch. */
    private val expectedEnglishAfterChange = ExpectedScreen(
        clockDate = "Thursday, 3 December",
        clockTime = "3:07",
        period = "Afternoon",
        announcement = "Hallo zusammen. Today is Thursday, 3 December. " +
            "It is afternoon, seven past three. There are no appointments today.",
        ttsLanguage = "en"
    )

    @Test
    fun `changing the language later keeps custom sentences and switches defaults`() {
        TestState.chooseGerman(context)
        val customized = SpokenTemplates.defaults(AppLanguage.GERMAN)
            .copy(salutation = "Hallo zusammen.")
        check(SpokenTemplateStore.write(context, AppLanguage.GERMAN, customized)) {
            "could not store spoken templates"
        }

        ActivityScenario.launch(AdminActivity::class.java).use { scenario ->
            idleMainLooper()

            scenario.onActivity { activity ->
                val languageRow = settingsRow(activity, "Sprache")
                assertEquals("Sprache, Deutsch", languageRow.contentDescription.toString())
                languageRow.performClick()
            }
            idleMainLooper()

            val picker = requireNotNull(ShadowAlertDialog.getLatestAlertDialog())
            picker.listView.performItemClick(null, 1, 1L)
            picker.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            idleMainLooper()

            val warning = requireNotNull(ShadowAlertDialog.getLatestAlertDialog())
            assertEquals(
                "Bereits selbst geschriebene Sätze bleiben in der bisherigen Sprache. " +
                    "Die Standard-Sätze wechseln in die neue Sprache.",
                shadowOf(warning).message.toString()
            )

            warning.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            idleMainLooper()

            scenario.onActivity { activity ->
                assertEquals("en", languageOf(activity))
                assertEquals("Language", activity.getString(R.string.settings_language))
                assertEquals(
                    "Language, English",
                    settingsRow(activity, "Language").contentDescription.toString()
                )
            }
        }

        val english = SpokenTemplateStore.sanitized(context, AppLanguage.ENGLISH)
        assertEquals("Hallo zusammen.", english.salutation)
        assertEquals(SpokenTemplates.defaults(AppLanguage.ENGLISH).date, english.date)
        assertEquals(SpokenTemplates.defaults(AppLanguage.ENGLISH).time, english.time)
        assertEquals(SpokenTemplates.defaults(AppLanguage.ENGLISH).noToday, english.noToday)

        launchClock().use { scenario ->
            scenario.onActivity { activity ->
                assertPatientScreenLanguage(activity, expectedEnglishAfterChange)
            }
        }
    }

    /** Settings rows are programmatic, so find them by their content description. */
    private fun settingsRow(activity: Activity, label: String): View {
        val content = activity.findViewById<ViewGroup>(android.R.id.content)
        return requireNotNull(findByDescription(content, label)) {
            "no settings row '$label'"
        }
    }

    private fun findByDescription(view: View, label: String): View? {
        val description = view.contentDescription?.toString()
        if (description == label || description?.startsWith("$label, ") == true) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                findByDescription(view.getChildAt(index), label)?.let { return it }
            }
        }
        return null
    }
}
