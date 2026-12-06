package com.dementia.whatsnext

import android.app.Activity
import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Shared fixture for UI tests that assert the patient screen after a language
 * choice: a pinned clock and a clean preferences file around every test.
 *
 * The concrete tests stay in `*UiTest` classes; this base only holds setup and
 * the assertions both of them need.
 */
@Config(qualifiers = "w1280dp-h800dp-land-mdpi")
abstract class PatientScreenUiTest {

    protected val context: Context = ApplicationProvider.getApplicationContext()

    protected val now: ZonedDateTime = ZonedDateTime.of(
        2026, 12, 3, 15, 7, 0, 0, ZoneId.of("Europe/Berlin")
    )

    @Before
    fun resetPatientScreenState() {
        TestState.reset(context)
        AppTime.override { now }
    }

    @After
    fun clearPatientScreenState() {
        AppTime.reset()
        TestState.reset(context)
    }

    protected fun launchClock(): ActivityScenario<MainActivity> {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        idleMainLooper()
        return scenario
    }

    protected fun assertPatientScreenLanguage(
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

    protected fun languageOf(activity: Activity): String =
        activity.resources.configuration.locales[0].language
}

/** The clock texts, spoken paragraph, and TTS language for one language. */
data class ExpectedScreen(
    val clockDate: String,
    val clockTime: String,
    val period: String,
    val announcement: String,
    val ttsLanguage: String
)
