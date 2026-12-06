package com.dementia.whatsnext

import android.content.Context
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The patient screen's caregiver access: a press longer than three seconds in
 * the top-left corner opens the caregiver screen. The rest of the screen stays
 * a tap target; the touch policy itself is covered by TouchGestureTest.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w1280dp-h800dp-land-mdpi")
class MainActivityUiTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        TestState.reset(context)
        TestState.chooseGerman(context)
    }

    @After
    fun tearDown() {
        TestState.reset(context)
    }

    @Test
    fun `a three-second press in the top-left corner opens the caregiver screen`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            idleMainLooper()

            scenario.onActivity { activity ->
                longPress(activity.findViewById<View>(R.id.patient_root))

                assertEquals(
                    AdminActivity::class.java.name,
                    shadowOf(activity).nextStartedActivity?.component?.className
                )
            }
        }
    }
}
