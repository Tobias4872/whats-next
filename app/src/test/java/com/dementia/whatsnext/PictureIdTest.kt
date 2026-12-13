package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PictureIdTest {

    private val custom = "8f14e45f-ceea-467f-a8f5-6a4b3c2d1e00.webp"

    @Test
    fun `a uuid file name round-trips through a custom id`() {
        val id = PictureId.custom(custom)

        assertEquals("custom:$custom", id)
        assertEquals(custom, PictureId.customFileName(id))
        assertEquals(id, PictureId.displayableOrNull(id))
    }

    @Test
    fun `bundled ids pass through and unknown ids do not`() {
        assertEquals("calendar", PictureId.displayableOrNull("calendar"))
        assertEquals(
            ButtonImageCatalog.NIGHT_ID,
            PictureId.displayableOrNull(ButtonImageCatalog.NIGHT_ID)
        )
        assertNull(PictureId.displayableOrNull(null))
        assertNull(PictureId.displayableOrNull("missing"))
        assertNull(PictureId.displayableOrNull(""))
    }

    @Test
    fun `custom ids cannot point outside the pictures directory`() {
        listOf(
            "custom:",
            "custom:../secret.webp",
            "custom:..%2Fsecret.webp",
            "custom:folder/secret.webp",
            "custom:UPPER.webp",
            "custom:photo.PNG",
            "custom:photo.webp/../x",
            "custom:" + "a".repeat(80) + ".webp"
        ).forEach { id ->
            assertNull("must reject $id", PictureId.displayableOrNull(id))
            assertNull("must reject $id as a file name", PictureId.customFileName(id))
        }
    }
}
