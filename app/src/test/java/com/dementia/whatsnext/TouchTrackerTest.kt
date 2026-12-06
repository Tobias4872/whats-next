package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchTrackerTest {

    private fun tracker() = TouchTracker(adminCornerPx = 220f, swipeSlopPx = 40f)

    @Test
    fun `quick tap speaks`() {
        val tracker = tracker()

        assertNull(tracker.onEvent(TouchEvent.Down(300f, 300f, 1000L)))
        assertEquals(TouchAction.SPEAK, tracker.onEvent(TouchEvent.Up(1100L)))
    }

    @Test
    fun `three second hold in corner opens caregiver screen`() {
        val tracker = tracker()

        tracker.onEvent(TouchEvent.Down(10f, 10f, 0L))
        assertEquals(TouchAction.OPEN_ADMIN, tracker.onEvent(TouchEvent.Up(3000L)))
    }

    @Test
    fun `just under three seconds in corner speaks`() {
        val tracker = tracker()

        tracker.onEvent(TouchEvent.Down(10f, 10f, 0L))
        assertEquals(TouchAction.SPEAK, tracker.onEvent(TouchEvent.Up(2999L)))
    }

    @Test
    fun `long hold outside corner speaks`() {
        val tracker = tracker()

        tracker.onEvent(TouchEvent.Down(300f, 300f, 0L))
        assertEquals(TouchAction.SPEAK, tracker.onEvent(TouchEvent.Up(5000L)))
    }

    @Test
    fun `small movement still counts as a tap`() {
        val tracker = tracker()

        tracker.onEvent(TouchEvent.Down(300f, 300f, 0L))
        tracker.onEvent(TouchEvent.Move(320f, 300f))
        assertEquals(TouchAction.SPEAK, tracker.onEvent(TouchEvent.Up(1000L)))
    }

    @Test
    fun `movement beyond the slop suppresses speech`() {
        val tracker = tracker()

        tracker.onEvent(TouchEvent.Down(300f, 300f, 0L))
        tracker.onEvent(TouchEvent.Move(360f, 300f))
        assertEquals(TouchAction.NONE, tracker.onEvent(TouchEvent.Up(1000L)))
    }

    @Test
    fun `swipe in the caregiver corner does not open admin`() {
        val tracker = tracker()

        tracker.onEvent(TouchEvent.Down(10f, 10f, 0L))
        tracker.onEvent(TouchEvent.Move(100f, 10f))
        assertEquals(TouchAction.NONE, tracker.onEvent(TouchEvent.Up(4000L)))
    }

    @Test
    fun `swipe state resets for the next gesture`() {
        val tracker = tracker()

        tracker.onEvent(TouchEvent.Down(300f, 300f, 0L))
        tracker.onEvent(TouchEvent.Move(360f, 300f))
        assertEquals(TouchAction.NONE, tracker.onEvent(TouchEvent.Up(1000L)))

        tracker.onEvent(TouchEvent.Down(300f, 300f, 2000L))
        assertEquals(TouchAction.SPEAK, tracker.onEvent(TouchEvent.Up(2100L)))
    }

    @Test
    fun `multi touch never opens caregiver screen`() {
        val tracker = tracker()

        tracker.onEvent(TouchEvent.Down(10f, 10f, 0L))
        tracker.onEvent(TouchEvent.PointerDown)
        tracker.onEvent(TouchEvent.PointerUp)
        assertEquals(TouchAction.SPEAK, tracker.onEvent(TouchEvent.Up(5000L)))
    }

    @Test
    fun `cancel produces no action`() {
        val tracker = tracker()

        tracker.onEvent(TouchEvent.Down(10f, 10f, 0L))
        tracker.onEvent(TouchEvent.Cancel)
        assertNull(tracker.onEvent(TouchEvent.Up(5000L)))
    }

    @Test
    fun `cancel does not leak multi touch into the next gesture`() {
        val tracker = tracker()

        tracker.onEvent(TouchEvent.Down(10f, 10f, 0L))
        tracker.onEvent(TouchEvent.PointerDown)
        tracker.onEvent(TouchEvent.Cancel)

        tracker.onEvent(TouchEvent.Down(10f, 10f, 10_000L))
        assertEquals(TouchAction.OPEN_ADMIN, tracker.onEvent(TouchEvent.Up(13_000L)))
    }

    @Test
    fun `pointer events before down are harmless`() {
        val tracker = tracker()

        assertNull(tracker.onEvent(TouchEvent.PointerDown))
        assertNull(tracker.onEvent(TouchEvent.Move(10f, 10f)))
        assertFalse(tracker.isSwiped)
        assertNull(tracker.onEvent(TouchEvent.Cancel))
        assertNull(tracker.onEvent(TouchEvent.Up(1000L)))
    }

    @Test
    fun `up without a down is ignored`() {
        assertNull(tracker().onEvent(TouchEvent.Up(1000L)))
    }

    @Test
    fun `swipe state follows the current gesture`() {
        val tracker = tracker()

        tracker.onEvent(TouchEvent.Down(300f, 300f, 0L))
        assertFalse(tracker.isSwiped)

        tracker.onEvent(TouchEvent.Move(320f, 300f))
        assertFalse(tracker.isSwiped)

        tracker.onEvent(TouchEvent.Move(360f, 300f))
        assertTrue(tracker.isSwiped)

        tracker.onEvent(TouchEvent.Move(380f, 300f))
        assertTrue(tracker.isSwiped)

        tracker.onEvent(TouchEvent.Up(1000L))
        assertFalse(tracker.isSwiped)
    }
}
