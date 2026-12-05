package com.dementia.whatsnext

/**
 * Effect seam for device-owner kiosk state. Tests use a recording fake;
 * production uses Android's DevicePolicyManager/Activity APIs.
 */
internal interface KioskPolicy {
    fun isDeviceOwner(): Boolean
    fun isDisabled(): Boolean
    fun persistDisabled(disabled: Boolean): Boolean
    fun setHomeAndLockTask(): Boolean
    fun isInLockTask(): Boolean
    fun startLockTask(): Boolean
    fun stopLockTask(): Boolean
    fun clearHome(): Boolean
    fun clearLockTaskPackages(): Boolean
}

/**
 * Ordering and failure policy for kiosk mode, independent of Android.
 *
 * Disabling persists the durable opt-out first and does nothing else if that
 * write fails. Enabling never starts lock task while the opt-out is set.
 */
internal class KioskCoordinator(private val policy: KioskPolicy) {

    fun enable(): Boolean {
        if (policy.isDisabled() || !policy.isDeviceOwner()) return false
        if (!policy.setHomeAndLockTask()) return false
        if (policy.isInLockTask()) return true
        return policy.startLockTask()
    }

    fun disable(): Boolean {
        if (!policy.isDeviceOwner()) return false
        if (!policy.persistDisabled(true)) return false
        policy.stopLockTask()
        val homeCleared = policy.clearHome()
        val packagesCleared = policy.clearLockTaskPackages()
        return homeCleared && packagesCleared
    }
}
