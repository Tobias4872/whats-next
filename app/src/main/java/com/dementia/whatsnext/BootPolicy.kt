package com.dementia.whatsnext

object BootPolicy {
    private const val BOOT_COMPLETED = "android.intent.action.BOOT_COMPLETED"
    private const val QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"

    fun shouldLaunch(action: String?, kioskDisabled: Boolean): Boolean =
        !kioskDisabled && (action == BOOT_COMPLETED || action == QUICKBOOT_POWERON)
}
