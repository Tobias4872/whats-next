package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KioskCoordinatorTest {

    private class FakeKioskPolicy(
        var deviceOwner: Boolean = true,
        var disabled: Boolean = false,
        var persistResult: Boolean = true,
        var setHomeResult: Boolean = true,
        var inLockTask: Boolean = false,
        var startResult: Boolean = true,
        var stopResult: Boolean = true,
        var clearHomeResult: Boolean = true,
        var clearPackagesResult: Boolean = true
    ) : KioskPolicy {
        val calls = mutableListOf<String>()

        override fun isDeviceOwner(): Boolean {
            calls += "isDeviceOwner"
            return deviceOwner
        }

        override fun isDisabled(): Boolean {
            calls += "isDisabled"
            return disabled
        }

        override fun persistDisabled(disabled: Boolean): Boolean {
            calls += "persistDisabled($disabled)"
            this.disabled = disabled
            return persistResult
        }

        override fun setHomeAndLockTask(): Boolean {
            calls += "setHomeAndLockTask"
            return setHomeResult
        }

        override fun isInLockTask(): Boolean {
            calls += "isInLockTask"
            return inLockTask
        }

        override fun startLockTask(): Boolean {
            calls += "startLockTask"
            return startResult
        }

        override fun stopLockTask(): Boolean {
            calls += "stopLockTask"
            return stopResult
        }

        override fun clearHome(): Boolean {
            calls += "clearHome"
            return clearHomeResult
        }

        override fun clearLockTaskPackages(): Boolean {
            calls += "clearLockTaskPackages"
            return clearPackagesResult
        }
    }

    @Test
    fun `enable does nothing while disabled`() {
        val fake = FakeKioskPolicy(disabled = true)

        assertFalse(KioskCoordinator(fake).enable())
        assertEquals(listOf("isDisabled"), fake.calls)
    }

    @Test
    fun `enable does nothing without device owner`() {
        val fake = FakeKioskPolicy(deviceOwner = false)

        assertFalse(KioskCoordinator(fake).enable())
        assertEquals(listOf("isDisabled", "isDeviceOwner"), fake.calls)
    }

    @Test
    fun `enable configures home then starts lock task`() {
        val fake = FakeKioskPolicy()

        assertTrue(KioskCoordinator(fake).enable())
        assertEquals(
            listOf(
                "isDisabled",
                "isDeviceOwner",
                "setHomeAndLockTask",
                "isInLockTask",
                "startLockTask"
            ),
            fake.calls
        )
    }

    @Test
    fun `enable does not start lock task twice`() {
        val fake = FakeKioskPolicy(inLockTask = true)

        assertTrue(KioskCoordinator(fake).enable())
        assertEquals(
            listOf(
                "isDisabled",
                "isDeviceOwner",
                "setHomeAndLockTask",
                "isInLockTask"
            ),
            fake.calls
        )
    }

    @Test
    fun `enable fails when home configuration fails`() {
        val fake = FakeKioskPolicy(setHomeResult = false)

        assertFalse(KioskCoordinator(fake).enable())
        assertFalse(fake.calls.contains("startLockTask"))
    }

    @Test
    fun `enable fails when lock task cannot start`() {
        val fake = FakeKioskPolicy(startResult = false)

        assertFalse(KioskCoordinator(fake).enable())
    }

    @Test
    fun `disable does nothing without device owner`() {
        val fake = FakeKioskPolicy(deviceOwner = false)

        assertFalse(KioskCoordinator(fake).disable())
        assertEquals(listOf("isDeviceOwner"), fake.calls)
    }

    @Test
    fun `disable aborts before cleanup when the flag cannot be persisted`() {
        val fake = FakeKioskPolicy(persistResult = false)

        assertFalse(KioskCoordinator(fake).disable())
        assertEquals(
            listOf("isDeviceOwner", "persistDisabled(true)"),
            fake.calls
        )
    }

    @Test
    fun `disable persists first then clears home and packages`() {
        val fake = FakeKioskPolicy()

        assertTrue(KioskCoordinator(fake).disable())
        assertEquals(
            listOf(
                "isDeviceOwner",
                "persistDisabled(true)",
                "stopLockTask",
                "clearHome",
                "clearLockTaskPackages"
            ),
            fake.calls
        )
    }

    @Test
    fun `disable reports failure but still attempts all cleanup`() {
        val fake = FakeKioskPolicy(clearHomeResult = false, clearPackagesResult = false)

        assertFalse(KioskCoordinator(fake).disable())
        assertTrue(fake.calls.contains("clearHome"))
        assertTrue(fake.calls.contains("clearLockTaskPackages"))
    }

    @Test
    fun `disable reports failure when only package cleanup fails`() {
        val fake = FakeKioskPolicy(clearPackagesResult = false)

        assertFalse(KioskCoordinator(fake).disable())
        assertEquals(
            listOf(
                "isDeviceOwner",
                "persistDisabled(true)",
                "stopLockTask",
                "clearHome",
                "clearLockTaskPackages"
            ),
            fake.calls
        )
    }

    @Test
    fun `stop lock task failure does not block cleanup`() {
        val fake = FakeKioskPolicy(stopResult = false)

        assertTrue(KioskCoordinator(fake).disable())
        assertTrue(fake.calls.contains("clearHome"))
        assertTrue(fake.calls.contains("clearLockTaskPackages"))
    }
}
