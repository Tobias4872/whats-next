package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ButtonImageCatalogTest {

    @Test
    fun `calendar is the default and unknown ids fall back to it`() {
        assertEquals("calendar", ButtonImageCatalog.DEFAULT_ID)
        assertEquals("calendar", PictureId.displayableOrNull(null) ?: ButtonImageCatalog.DEFAULT_ID)
        assertEquals(
            "calendar",
            PictureId.displayableOrNull("missing") ?: ButtonImageCatalog.DEFAULT_ID
        )
        assertEquals("Kalender", ButtonImageCatalog.labelFor(null))
        assertEquals("Kalender", ButtonImageCatalog.labelFor("missing"))
    }

    @Test
    fun `calendar is the bundled default picture`() {
        val choice = ButtonImageCatalog.choiceFor(ButtonImageCatalog.DEFAULT_ID)

        assertNotNull(choice)
        assertEquals("calendar", PictureId.displayableOrNull("calendar"))
        assertEquals("Kalender", ButtonImageCatalog.labelFor("calendar"))
        assertEquals("Calendar", ButtonImageCatalog.labelFor("calendar", EnglishLanguagePack))
    }

    @Test
    fun `bundled images are labelled in both languages`() {
        assertEquals("Frühstück", ButtonImageCatalog.labelFor("breakfast"))
        assertEquals("Breakfast", ButtonImageCatalog.labelFor("breakfast", EnglishLanguagePack))
        assertEquals("Mittagessen", ButtonImageCatalog.labelFor("lunch"))
        assertEquals("Lunch", ButtonImageCatalog.labelFor("lunch", EnglishLanguagePack))
        assertEquals("Abendessen", ButtonImageCatalog.labelFor("dinner"))
        assertEquals("Dinner", ButtonImageCatalog.labelFor("dinner", EnglishLanguagePack))
        assertEquals("Kaffee und Kuchen", ButtonImageCatalog.labelFor("cake_and_coffee"))
        assertEquals(
            "Coffee and cake",
            ButtonImageCatalog.labelFor("cake_and_coffee", EnglishLanguagePack)
        )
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
            val source = choice.source
            assertTrue(
                "picture for ${choice.id}",
                source is PictureSource.Bundled && source.resId != 0
            )
            assertTrue("day frame for ${choice.id}", choice.dayFrameRes != 0)
            assertTrue("day pressed frame for ${choice.id}", choice.dayFramePressedRes != 0)
            assertTrue("night frame for ${choice.id}", choice.nightFrameRes != 0)
            assertTrue("night pressed frame for ${choice.id}", choice.nightFramePressedRes != 0)
        }
    }

    @Test
    fun `a caregiver photo uses one shared frame set and its own label`() {
        val file = File("8f14e45f-ceea-467f-a8f5-6a4b3c2d1e00.webp")
        val choice = ButtonImageCatalog.customChoice(file)

        assertEquals("custom:${file.name}", choice.id)
        assertEquals(file, (choice.source as PictureSource.CachedFile).file)
        assertEquals(R.color.custom_picture_frame_day, choice.dayFrameRes)
        assertEquals(R.color.custom_picture_frame_day_pressed, choice.dayFramePressedRes)
        assertEquals(R.color.custom_picture_frame_night, choice.nightFrameRes)
        assertEquals(R.color.custom_picture_frame_night_pressed, choice.nightFramePressedRes)
        assertEquals("Eigenes Bild", ButtonImageCatalog.labelFor(choice.id))
        assertEquals(
            "Custom picture",
            ButtonImageCatalog.labelFor(choice.id, EnglishLanguagePack)
        )
    }

    @Test
    fun `the evening picture is bundled but not selectable`() {
        val night = ButtonImageCatalog.nightChoice

        assertEquals("night_calendar", ButtonImageCatalog.NIGHT_ID)
        assertEquals(ButtonImageCatalog.NIGHT_ID, night.id)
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
            PictureId.displayableOrNull(ButtonImageCatalog.NIGHT_ID)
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
