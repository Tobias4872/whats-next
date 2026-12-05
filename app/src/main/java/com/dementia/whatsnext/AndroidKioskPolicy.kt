package com.dementia.whatsnext

import android.app.Activity
import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.util.Log

internal class AndroidKioskPolicy(private val activity: Activity) : KioskPolicy {

    private val dpm: DevicePolicyManager?
        get() = activity.getSystemService(DevicePolicyManager::class.java)

    private val admin: ComponentName
        get() = ComponentName(activity, AdminReceiver::class.java)

    override fun isDeviceOwner(): Boolean =
        dpm?.isDeviceOwnerApp(activity.packageName) == true

    override fun isDisabled(): Boolean = KioskController.isDisabled(activity)

    override fun persistDisabled(disabled: Boolean): Boolean =
        KioskController.setDisabled(activity, disabled)

    override fun setHomeAndLockTask(): Boolean {
        val manager = dpm ?: return false
        return try {
            manager.setLockTaskPackages(admin, arrayOf(activity.packageName))
            manager.addPersistentPreferredActivity(
                admin,
                homeFilter(),
                ComponentName(activity, MainActivity::class.java)
            )
            true
        } catch (e: Exception) {
            Log.e(TAG, "Could not configure kiosk packages/HOME", e)
            false
        }
    }

    override fun isInLockTask(): Boolean =
        activity.getSystemService(ActivityManager::class.java)
            ?.lockTaskModeState == ActivityManager.LOCK_TASK_MODE_LOCKED

    override fun startLockTask(): Boolean =
        try {
            activity.startLockTask()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Could not start lock task", e)
            false
        }

    override fun stopLockTask(): Boolean =
        try {
            activity.stopLockTask()
            true
        } catch (e: Exception) {
            Log.w(TAG, "stopLockTask failed", e)
            false
        }

    override fun clearHome(): Boolean {
        val manager = dpm ?: return false
        return try {
            manager.clearPackagePersistentPreferredActivities(admin, activity.packageName)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Could not clear persistent HOME", e)
            false
        }
    }

    override fun clearLockTaskPackages(): Boolean {
        val manager = dpm ?: return false
        return try {
            manager.setLockTaskPackages(admin, emptyArray())
            true
        } catch (e: Exception) {
            Log.e(TAG, "Could not clear lock task packages", e)
            false
        }
    }

    private fun homeFilter(): IntentFilter =
        IntentFilter(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addCategory(Intent.CATEGORY_DEFAULT)
        }

    private companion object {
        const val TAG = "WhatsNext"
    }
}
