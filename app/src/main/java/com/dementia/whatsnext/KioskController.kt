package com.dementia.whatsnext

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.util.Log

/**
 * Owns device-owner kiosk state.
 *
 * The caregiver can turn kiosk mode off from the caregiver screen. That
 * choice is persisted so a process restart, activity recreation, or reboot
 * does not silently lock the tablet again. Disabling also clears the persistent
 * HOME role and the lock-task package list; enabling restores all three.
 *
 * The ordering/failure rules live in [KioskCoordinator]; Android effects live
 * in [AndroidKioskPolicy].
 */
object KioskController {

    private const val TAG = "WhatsNext"
    private const val PREFS = "whatsnext"
    private const val KEY_DISABLED = "kiosk_disabled"

    fun isDisabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DISABLED, false)

    /**
     * Persists the durable kiosk opt-out. Returns false when the write failed;
     * the previous value is restored so [isDisabled] cannot report a change
     * that never reached disk.
     */
    fun setDisabled(context: Context, disabled: Boolean): Boolean {
        val preferences = prefs(context)
        val previous = preferences.getBoolean(KEY_DISABLED, false)
        val saved = preferences.edit().putBoolean(KEY_DISABLED, disabled).commit()
        if (saved) {
            Log.i(TAG, "kiosk_disabled=$disabled")
        } else {
            preferences.edit().putBoolean(KEY_DISABLED, previous).commit()
            Log.e(TAG, "Could not persist kiosk_disabled=$disabled")
        }
        return saved
    }

    fun isDeviceOwner(context: Context): Boolean =
        context.getSystemService(DevicePolicyManager::class.java)
            ?.isDeviceOwnerApp(context.packageName) == true

    fun enable(activity: Activity): Boolean {
        val enabled = KioskCoordinator(AndroidKioskPolicy(activity)).enable()
        Log.i(TAG, if (enabled) "Kiosk enabled" else "Kiosk not enabled")
        return enabled
    }

    fun disable(activity: Activity): Boolean {
        val disabled = KioskCoordinator(AndroidKioskPolicy(activity)).disable()
        Log.i(TAG, "Kiosk disable complete=$disabled")
        return disabled
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
