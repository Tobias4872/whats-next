package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ButtonImageCatalogTest {

    @Test
    fun `default and unknown ids fall back to the default label`() {
        assertEquals(ButtonImageCatalog.DEFAULT_ID, ButtonImageCatalog.normalizedId(null))
        assertEquals(ButtonImageCatalog.DEFAULT_ID, ButtonImageCatalog.normalizedId("missing"))
        assertEquals(ButtonImageCatalog.DEFAULT_LABEL, ButtonImageCatalog.labelFor(null))
        assertEquals(ButtonImageCatalog.DEFAULT_LABEL, ButtonImageCatalog.labelFor("missing"))
    }

    @Test
    fun `known bundled image is selectable`() {
        val choice = ButtonImageCatalog.choiceFor("blue_bird")

        assertNotNull(choice)
        assertEquals("Blauer Vogel", choice?.label)
        assertNotNull(choice?.dayRingRes)
        assertNotNull(choice?.dayRingPressedRes)
        assertNotNull(choice?.nightRingRes)
        assertNotNull(choice?.nightRingPressedRes)
        assertEquals("blue_bird", ButtonImageCatalog.normalizedId("blue_bird"))
        assertEquals("Blauer Vogel", ButtonImageCatalog.labelFor("blue_bird"))
    }

    @Test
    fun `red roses is selectable with day and night rim colors`() {
        val choice = ButtonImageCatalog.choiceFor("red_roses")

        assertNotNull(choice)
        assertEquals("Rote Rosen", choice?.label)
        assertNotNull(choice?.dayRingRes)
        assertNotNull(choice?.dayRingPressedRes)
        assertNotNull(choice?.nightRingRes)
        assertNotNull(choice?.nightRingPressedRes)
        assertEquals("Rote Rosen", ButtonImageCatalog.labelFor("red_roses"))
    }
}
