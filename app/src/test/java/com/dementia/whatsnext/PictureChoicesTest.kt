package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The picture picker's entry rules. Both the default-picture dialog and the
 * appointment editor share these, so a bundled choice must never appear twice
 * and a caregiver photo must stay selectable after it was imported.
 */
class PictureChoicesTest {

    private val bundled = listOf("calendar", "dinner")
    private val labelFor: (String) -> String = { "label:$it" }

    @Test
    fun `default picture offers the bundled pictures and selects the stored one`() {
        val choices = PictureChoices.forDefault(
            bundled = bundled,
            customId = null,
            storedId = "dinner",
            labelFor = labelFor
        )

        assertEquals(bundled, choices.ids)
        assertEquals(listOf("label:calendar", "label:dinner"), choices.labels)
        assertEquals(1, choices.selectedIndex)
    }

    @Test
    fun `default picture appends the caregiver photo and selects it`() {
        val choices = PictureChoices.forDefault(
            bundled = bundled,
            customId = "custom:photo.webp",
            storedId = "custom:photo.webp",
            labelFor = labelFor
        )

        assertEquals(bundled + "custom:photo.webp", choices.ids)
        assertEquals("label:custom:photo.webp", choices.labels.last())
        assertEquals(2, choices.selectedIndex)
    }

    @Test
    fun `default picture falls back to the first entry for an unknown stored id`() {
        val choices = PictureChoices.forDefault(
            bundled = bundled,
            customId = null,
            storedId = "not-a-picture",
            labelFor = labelFor
        )

        assertEquals(0, choices.selectedIndex)
    }

    @Test
    fun `appointment starts with the standard entry`() {
        val choices = PictureChoices.forAppointment(
            bundled = bundled,
            imageId = null,
            noneLabel = "Standard",
            labelFor = labelFor
        )

        assertEquals(listOf(null, "calendar", "dinner"), choices.ids)
        assertEquals(listOf("Standard", "label:calendar", "label:dinner"), choices.labels)
        assertEquals(0, choices.selectedIndex)
    }

    @Test
    fun `appointment selects a bundled picture without duplicating it`() {
        val choices = PictureChoices.forAppointment(
            bundled = bundled,
            imageId = "dinner",
            noneLabel = "Standard",
            labelFor = labelFor
        )

        assertEquals(listOf(null, "calendar", "dinner"), choices.ids)
        assertEquals(2, choices.selectedIndex)
        assertTrue(choices.ids.count { it == "dinner" } == 1)
    }

    @Test
    fun `appointment appends one extra entry for a caregiver photo`() {
        val choices = PictureChoices.forAppointment(
            bundled = bundled,
            imageId = "custom:photo.webp",
            noneLabel = "Standard",
            labelFor = labelFor
        )

        assertEquals(listOf(null, "calendar", "dinner", "custom:photo.webp"), choices.ids)
        assertEquals("label:custom:photo.webp", choices.labels.last())
        assertEquals(3, choices.selectedIndex)
    }

    @Test
    fun `appointment keeps an older unknown id selectable`() {
        val choices = PictureChoices.forAppointment(
            bundled = bundled,
            imageId = "night_calendar",
            noneLabel = "Standard",
            labelFor = labelFor
        )

        assertEquals(3, choices.selectedIndex)
        assertEquals("night_calendar", choices.idAt(3))
    }

    @Test
    fun `idAt returns null outside the list`() {
        val choices = PictureChoices.forDefault(
            bundled = bundled,
            customId = null,
            storedId = "calendar",
            labelFor = labelFor
        )

        assertNull(choices.idAt(-1))
        assertNull(choices.idAt(choices.ids.size))
    }
}
