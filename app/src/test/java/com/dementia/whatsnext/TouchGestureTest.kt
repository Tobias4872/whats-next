package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchGestureTest {

    @Test
    fun `a quick tap speaks`() {
        assertEquals(TouchAction.SPEAK, TouchGesture.action(100L, inAdminCorner = false))
    }

    @Test
    fun `a slow press outside the caregiver corner speaks`() {
        // Regression: 1-3 seconds used to do nothing at all.
        assertEquals(TouchAction.SPEAK, TouchGesture.action(1_500L, inAdminCorner = false))
        assertEquals(TouchAction.SPEAK, TouchGesture.action(5_000L, inAdminCorner = false))
    }

    @Test
    fun `a quick tap in the caregiver corner speaks`() {
        assertEquals(TouchAction.SPEAK, TouchGesture.action(100L, inAdminCorner = true))
        assertEquals(TouchAction.SPEAK, TouchGesture.action(2_999L, inAdminCorner = true))
    }

    @Test
    fun `a three second hold in the caregiver corner opens the caregiver screen`() {
        assertEquals(TouchAction.OPEN_ADMIN, TouchGesture.action(3_000L, inAdminCorner = true))
        assertEquals(TouchAction.OPEN_ADMIN, TouchGesture.action(5_000L, inAdminCorner = true))
    }

    @Test
    fun `a swipe does not speak`() {
        assertEquals(
            TouchAction.NONE,
            TouchGesture.action(100L, inAdminCorner = false, swiped = true)
        )
    }

    @Test
    fun `a swipe in the caregiver corner does not open admin`() {
        assertEquals(
            TouchAction.NONE,
            TouchGesture.action(5_000L, inAdminCorner = true, swiped = true)
        )
    }

    @Test
    fun `multi touch never opens the caregiver screen`() {
        assertEquals(
            TouchAction.SPEAK,
            TouchGesture.action(100L, inAdminCorner = true, multiTouch = true)
        )
        assertEquals(
            TouchAction.SPEAK,
            TouchGesture.action(5_000L, inAdminCorner = true, multiTouch = true)
        )
    }

    @Test
    fun `corner detection uses a strict boundary`() {
        assertTrue(TouchGesture.isInAdminCorner(0f, 0f, 220f))
        assertTrue(TouchGesture.isInAdminCorner(219f, 219f, 220f))
        assertFalse(TouchGesture.isInAdminCorner(220f, 219f, 220f))
        assertFalse(TouchGesture.isInAdminCorner(219f, 220f, 220f))
    }
}
