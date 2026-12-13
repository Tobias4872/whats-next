package com.dementia.whatsnext

import android.app.AlertDialog
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowToast

/**
 * The appointment editor is the caregiver's only way to change the list and had
 * no test before it was extracted from `AdminActivity`. These checks pin the
 * wiring the extraction could break: opening it from the list, the required
 * title, saving, and cancelling.
 */
@RunWith(AndroidJUnit4::class)
class AdminAppointmentsUiTest : PatientScreenUiTest() {

    @Test
    fun `an appointment can be saved and cancel leaves the list unchanged`() {
        TestState.chooseGerman(context)

        ActivityScenario.launch(AdminActivity::class.java).use { scenario ->
            openAppointments(scenario)
            scenario.onActivity { activity -> assertTrue(activity.hasText("Noch keine Termine.")) }

            scenario.onActivity { activity -> requireNotNull(activity.buttonByText("Neuer Termin")).performClick() }
            idleMainLooper()

            val editor = requireNotNull(ShadowAlertDialog.getLatestAlertDialog())
            assertTrue(editor.isShowing)

            // An empty title is refused and the editor stays open.
            editor.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            idleMainLooper()
            scenario.onActivity { activity ->
                assertEquals(
                    activity.getString(R.string.title_required),
                    ShadowToast.getTextOfLatestToast()
                )
            }
            assertTrue(editor.isShowing)

            titleField(editor).setText("Abendessen")
            editor.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            idleMainLooper()
            assertFalse(editor.isShowing)

            scenario.onActivity { activity ->
                assertTrue(activity.hasText("Abendessen"))
                assertFalse(activity.hasText("Noch keine Termine."))
            }

            // Reopening and cancelling repaints from storage, not from the draft.
            scenario.onActivity { activity -> requireNotNull(activity.buttonByText("Neuer Termin")).performClick() }
            idleMainLooper()
            val reopened = requireNotNull(ShadowAlertDialog.getLatestAlertDialog())
            reopened.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
            idleMainLooper()
            assertFalse(reopened.isShowing)

            scenario.onActivity { activity -> assertTrue(activity.hasText("Abendessen")) }
        }

        val stored = AppointmentStore(context).load()
        assertTrue(stored is AppointmentLoadResult.Success)
        val appointments = (stored as AppointmentLoadResult.Success).appointments
        assertEquals(1, appointments.size)
        assertEquals("Abendessen", appointments.single().title)
    }

    private fun openAppointments(scenario: ActivityScenario<AdminActivity>) {
        idleMainLooper()
        scenario.onActivity { activity ->
            requireNotNull(activity.viewByDescription("Termine")) {
                "no Termine settings row"
            }.performClick()
        }
        idleMainLooper()
    }

    private fun titleField(dialog: AlertDialog): EditText =
        requireNotNull(findEditText(dialog.window?.decorView)) {
            "no title field in the editor"
        }

    private fun findEditText(view: View?): EditText? {
        if (view is EditText) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                findEditText(view.getChildAt(index))?.let { return it }
            }
        }
        return null
    }
}
