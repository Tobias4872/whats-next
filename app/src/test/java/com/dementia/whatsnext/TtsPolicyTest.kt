package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsPolicyTest {

    @Test
    fun `uninitialized tap is ignored`() {
        assertEquals(
            TapOutcome.Ignore,
            TtsTapPolicy.decideTap(
                initialized = false,
                ready = false,
                setupRequired = true,
                audible = false
            )
        )
    }

    @Test
    fun `not ready with setup required shows setup`() {
        assertEquals(
            TapOutcome.ShowSetup,
            TtsTapPolicy.decideTap(
                initialized = true,
                ready = false,
                setupRequired = true,
                audible = true
            )
        )
    }

    @Test
    fun `not ready without setup required waits`() {
        assertEquals(
            TapOutcome.WaitForReady,
            TtsTapPolicy.decideTap(
                initialized = true,
                ready = false,
                setupRequired = false,
                audible = true
            )
        )
    }

    @Test
    fun `ready but muted shows muted`() {
        assertEquals(
            TapOutcome.ShowMuted,
            TtsTapPolicy.decideTap(
                initialized = true,
                ready = true,
                setupRequired = false,
                audible = false
            )
        )
    }

    @Test
    fun `ready and audible speaks`() {
        assertEquals(
            TapOutcome.Speak,
            TtsTapPolicy.decideTap(
                initialized = true,
                ready = true,
                setupRequired = false,
                audible = true
            )
        )
    }

    @Test
    fun `audibility requires volume and no mute`() {
        assertTrue(AudioAudibility.isAudible(1, muted = false))
        assertFalse(AudioAudibility.isAudible(0, muted = false))
        assertFalse(AudioAudibility.isAudible(5, muted = true))
    }
}
