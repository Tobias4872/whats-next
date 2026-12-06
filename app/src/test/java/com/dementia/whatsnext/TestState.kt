package com.dementia.whatsnext

import android.content.Context
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** Seeds and clears the one preferences file the app uses. */
internal object TestState {

    private const val PREFS = "whatsnext"

    fun reset(context: Context) {
        context.deleteSharedPreferences(PREFS)
    }

    fun chooseGerman(context: Context) {
        check(AppLanguageStore.write(context, AppLanguage.GERMAN)) { "could not store language" }
    }
}

internal fun idleMainLooper() {
    shadowOf(Looper.getMainLooper()).idle()
}

/** A press held past the caregiver threshold, with the system clock advanced. */
internal fun longPress(
    view: View,
    holdMillis: Long = 3_200L,
    x: Float = 20f,
    y: Float = 20f
) {
    val down = SystemClock.uptimeMillis()
    view.dispatchTouchEvent(MotionEvent.obtain(down, down, MotionEvent.ACTION_DOWN, x, y, 0))
    ShadowSystemClock.advanceBy(Duration.ofMillis(holdMillis))
    val up = SystemClock.uptimeMillis()
    view.dispatchTouchEvent(MotionEvent.obtain(down, up, MotionEvent.ACTION_UP, x, y, 0))
    idleMainLooper()
}
