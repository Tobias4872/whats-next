package com.dementia.whatsnext

import android.app.Activity
import android.content.Context
import android.view.View
import android.widget.Button
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * LANG-1: the first-run language choice.
 *
 * The picker decides the stored language, the locale every activity is wrapped
 * with, and therefore the caregiver UI, while the clock's spoken paragraph and
 * date/period rendering follow from the same language pack (covered by the
 * ClockText, language-pack and template tests).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w1280dp-h800dp-land-mdpi")
class LanguagePickerUiTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        // "clear app data / install fresh": no stored language, no other state.
        TestState.reset(context)
    }

    @After
    fun tearDown() {
        TestState.reset(context)
    }

    @Test
    fun `first launch offers the picker and German is kept across a restart`() {
        launchClock().use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity.findViewById<View>(R.id.language_picker))
                assertNull("no clock before the choice", activity.findViewById<View>(R.id.patient_root))
                assertNotNull(activity.findViewById<Button>(R.id.language_german))
                assertNotNull(activity.findViewById<Button>(R.id.language_english))

                activity.findViewById<Button>(R.id.language_german).performClick()
            }
            idleMainLooper()

            assertEquals(AppLanguage.GERMAN, AppLanguageStore.read(context))

            scenario.onActivity { activity ->
                assertNull(activity.findViewById<View>(R.id.language_picker))
                assertNotNull(activity.findViewById<View>(R.id.patient_root))
                assertEquals("de", locale(activity))
            }
        }

        // The caregiver screen is a second activity with its own locale wrap.
        ActivityScenario.launch(AdminActivity::class.java).use { caregiver ->
            idleMainLooper()
            caregiver.onActivity { activity -> assertEquals("de", locale(activity)) }
        }

        // "Restart the app": a fresh activity must not show the picker again.
        launchClock().use { scenario ->
            scenario.onActivity { activity ->
                assertNull(activity.findViewById<View>(R.id.language_picker))
                assertNotNull(activity.findViewById<View>(R.id.patient_root))
            }
        }
    }

    /**
     * The device language is German on purpose: the assertion can only pass if
     * the stored English choice drives the locale wrap.
     */
    @Test
    @Config(qualifiers = "de-rDE-w1280dp-h800dp-land-mdpi")
    fun `choosing English is stored and both screens use English`() {
        launchClock().use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<Button>(R.id.language_english).performClick()
            }
            idleMainLooper()

            assertEquals(AppLanguage.ENGLISH, AppLanguageStore.read(context))

            scenario.onActivity { activity ->
                assertNull(activity.findViewById<View>(R.id.language_picker))
                assertNotNull(activity.findViewById<View>(R.id.patient_root))
                assertEquals("en", locale(activity))
            }
        }

        ActivityScenario.launch(AdminActivity::class.java).use { caregiver ->
            idleMainLooper()
            caregiver.onActivity { activity -> assertEquals("en", locale(activity)) }
        }
    }

    private fun launchClock(): ActivityScenario<MainActivity> {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        idleMainLooper()
        return scenario
    }

    private fun locale(activity: Activity): String =
        activity.resources.configuration.locales[0].language
}
