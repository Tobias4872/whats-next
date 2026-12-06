package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ButtonImageCatalogTest {

    @Test
    fun `calendar is the default and unknown ids fall back to it`() {
        assertEquals("calendar", ButtonImageCatalog.DEFAULT_ID)
        assertEquals("calendar", ButtonImageCatalog.normalizedId(null))
        assertEquals("calendar", ButtonImageCatalog.normalizedId("missing"))
        assertEquals("Kalender", ButtonImageCatalog.labelFor(null))
        assertEquals("Kalender", ButtonImageCatalog.labelFor("missing"))
    }

    @Test
    fun `calendar is the bundled default picture`() {
        val choice = ButtonImageCatalog.choiceFor(ButtonImageCatalog.DEFAULT_ID)

        assertNotNull(choice)
        assertEquals("calendar", ButtonImageCatalog.normalizedId("calendar"))
        assertEquals("Kalender", ButtonImageCatalog.labelFor("calendar"))
        assertEquals("Calendar", ButtonImageCatalog.labelFor("calendar", EnglishLanguagePack))
    }

    @Test
    fun `bundled images are labelled in both languages`() {
        assertEquals("Blauer Vogel", ButtonImageCatalog.labelFor("blue_bird"))
        assertEquals("Blue bird", ButtonImageCatalog.labelFor("blue_bird", EnglishLanguagePack))
        assertEquals("Rote Rosen", ButtonImageCatalog.labelFor("red_roses"))
        assertEquals("Red roses", ButtonImageCatalog.labelFor("red_roses", EnglishLanguagePack))
        assertEquals("Frühstück", ButtonImageCatalog.labelFor("breakfast"))
        assertEquals("Breakfast", ButtonImageCatalog.labelFor("breakfast", EnglishLanguagePack))
        assertEquals("Mittagessen", ButtonImageCatalog.labelFor("lunch"))
        assertEquals("Lunch", ButtonImageCatalog.labelFor("lunch", EnglishLanguagePack))
        assertEquals("Abendessen", ButtonImageCatalog.labelFor("dinner"))
        assertEquals("Dinner", ButtonImageCatalog.labelFor("dinner", EnglishLanguagePack))
        assertEquals("Lesen", ButtonImageCatalog.labelFor("reading"))
        assertEquals("Reading", ButtonImageCatalog.labelFor("reading", EnglishLanguagePack))
        assertEquals("Singen", ButtonImageCatalog.labelFor("sing"))
        assertEquals("Singing", ButtonImageCatalog.labelFor("sing", EnglishLanguagePack))
        assertEquals("Fußpflege", ButtonImageCatalog.labelFor("footcare"))
        assertEquals("Foot care", ButtonImageCatalog.labelFor("footcare", EnglishLanguagePack))
        assertEquals("Friseur", ButtonImageCatalog.labelFor("hair_dresser"))
        assertEquals("Hairdresser", ButtonImageCatalog.labelFor("hair_dresser", EnglishLanguagePack))
    }

    @Test
    fun `every choice carries a picture and day and night frame colours`() {
        assertTrue(ButtonImageCatalog.choices.isNotEmpty())
        ButtonImageCatalog.choices.forEach { choice ->
            assertTrue("id must not be blank", choice.id.isNotBlank())
            assertTrue("picture for ${choice.id}", choice.resId != 0)
            assertTrue("day frame for ${choice.id}", choice.dayFrameRes != 0)
            assertTrue("day pressed frame for ${choice.id}", choice.dayFramePressedRes != 0)
            assertTrue("night frame for ${choice.id}", choice.nightFrameRes != 0)
            assertTrue("night pressed frame for ${choice.id}", choice.nightFramePressedRes != 0)
        }
    }

    @Test
    fun `the evening picture is bundled but not selectable`() {
        val night = requireNotNull(
            ButtonImageCatalog.choiceFor(ButtonImageCatalog.NIGHT_ID)
        )

        assertEquals("night_calendar", ButtonImageCatalog.NIGHT_ID)
        assertTrue(night.dayFrameRes != 0)
        assertTrue(night.dayFramePressedRes != 0)
        assertTrue(night.nightFrameRes != 0)
        assertTrue(night.nightFramePressedRes != 0)
        assertTrue(
            "the caregiver picker must not offer the evening picture",
            ButtonImageCatalog.choices.none { it.id == ButtonImageCatalog.NIGHT_ID }
        )
    }

    @Test
    fun `the night picture keeps its id and labels`() {
        assertEquals(
            "night_calendar",
            ButtonImageCatalog.normalizedId(ButtonImageCatalog.NIGHT_ID)
        )
        assertEquals(
            "Nachtkalender",
            ButtonImageCatalog.labelFor(ButtonImageCatalog.NIGHT_ID)
        )
        assertEquals(
            "Night calendar",
            ButtonImageCatalog.labelFor(ButtonImageCatalog.NIGHT_ID, EnglishLanguagePack)
        )
    }
}
