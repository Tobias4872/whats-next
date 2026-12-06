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
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * LANG-1: the first-run language choice.
 *
 * The picker decides the stored language, the locale every activity is wrapped
 * with, and therefore the caregiver UI, the clock text, the spoken paragraph,
 * and the offline TTS language.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w1280dp-h800dp-land-mdpi")
class LanguagePickerUiTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val now = ZonedDateTime.of(
        2026, 12, 3, 15, 7, 0, 0, ZoneId.of("Europe/Berlin")
    )

    private val expectedGerman = ExpectedScreen(
        clockDate = "Donnerstag, 3. Dezember",
        clockTime = "3:07",
        period = "Nachmittag",
        announcement = "Hallo. Heute ist Donnerstag, der dritte Dezember. " +
            "Es ist Nachmittag, drei Uhr 7. Heute ist kein Termin.",
        ttsLanguage = "de"
    )

    private val expectedEnglish = ExpectedScreen(
        clockDate = "Thursday, 3 December",
        clockTime = "3:07",
        period = "Afternoon",
        announcement = "Hello. Today is Thursday, 3 December. " +
            "It is afternoon, seven past three. There are no appointments today.",
        ttsLanguage = "en"
    )

    @Before
    fun setUp() {
        // "clear app data / install fresh": no stored language, no other state.
        TestState.reset(context)
        AppTime.override { now }
    }

    @After
    fun tearDown() {
        AppTime.reset()
        TestState.reset(context)
    }

    @Test
    fun `first launch offers the picker and German is kept across a restart`() {
        launchClock().use { scenario ->
            // Find language picker, German language button and click it
            scenario.onActivity { activity ->
                assertNotNull(activity.findViewById<View>(R.id.language_picker))
                assertNotNull(activity.findViewById<Button>(R.id.language_german))

                activity.findViewById<Button>(R.id.language_german).performClick()
            }
            idleMainLooper()

            assertEquals(AppLanguage.GERMAN, AppLanguageStore.read(context))

            // Language picker is closed and main screen show German texts
            scenario.onActivity { activity ->
                assertNull(activity.findViewById<View>(R.id.language_picker))
                assertEquals("de", locale(activity))
                assertPatientScreenLanguage(activity, expectedGerman)
            }
        }

        // The caregiver screen is a second activity.
        ActivityScenario.launch(AdminActivity::class.java).use { caregiver ->
            idleMainLooper()
            caregiver.onActivity { activity -> assertEquals("de", locale(activity)) }
        }

        // "Restart the app": a fresh activity must not show the picker again.
        launchClock().use { scenario ->
            scenario.onActivity { activity ->
                assertNull(activity.findViewById<View>(R.id.language_picker))
                assertEquals("de", locale(activity))
                assertPatientScreenLanguage(activity, expectedGerman)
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
                assertNotNull(activity.findViewById<View>(R.id.language_picker))
                assertNotNull(activity.findViewById<Button>(R.id.language_english))

                activity.findViewById<Button>(R.id.language_english).performClick()
            }
            idleMainLooper()

            assertEquals(AppLanguage.ENGLISH, AppLanguageStore.read(context))

            scenario.onActivity { activity ->
                assertNull(activity.findViewById<View>(R.id.language_picker))
                assertEquals("en", locale(activity))
                assertPatientScreenLanguage(activity, expectedEnglish)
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

    private fun assertPatientScreenLanguage(
        activity: MainActivity,
        expected: ExpectedScreen
    ) {
        val clock = requireNotNull(activity.findViewById<ClockView>(R.id.patient_clock))

        assertEquals(expected.clockDate, clock.dateText())
        assertEquals(expected.clockTime, clock.timeText())
        assertEquals(expected.period, clock.periodText())
        assertEquals(expected.ttsLanguage, activity.ttsLocale.language)

        assertEquals(
            expected.announcement,
            AnnouncementComposer.compose(
                now,
                AppointmentLoadResult.Empty,
                activity.spokenTemplates,
                AppLanguageResolver.pack(activity)
            )
        )
    }

    private fun locale(activity: Activity): String =
        activity.resources.configuration.locales[0].language

    private data class ExpectedScreen(
        val clockDate: String,
        val clockTime: String,
        val period: String,
        val announcement: String,
        val ttsLanguage: String
    )
}
