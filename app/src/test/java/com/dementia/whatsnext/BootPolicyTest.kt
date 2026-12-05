package com.dementia.whatsnext

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BootPolicyTest {

    private val bootCompleted = "android.intent.action.BOOT_COMPLETED"
    private val quickBoot = "android.intent.action.QUICKBOOT_POWERON"

    @Test
    fun `boot completed launches when kiosk is enabled`() {
        assertTrue(BootPolicy.shouldLaunch(bootCompleted, kioskDisabled = false))
    }

    @Test
    fun `quick boot launches when kiosk is enabled`() {
        assertTrue(BootPolicy.shouldLaunch(quickBoot, kioskDisabled = false))
    }

    @Test
    fun `other actions do not launch`() {
        assertFalse(BootPolicy.shouldLaunch("android.intent.action.SCREEN_ON", false))
        assertFalse(BootPolicy.shouldLaunch(null, false))
    }

    @Test
    fun `kiosk disabled never launches`() {
        assertFalse(BootPolicy.shouldLaunch(bootCompleted, kioskDisabled = true))
        assertFalse(BootPolicy.shouldLaunch(quickBoot, kioskDisabled = true))
    }
}
