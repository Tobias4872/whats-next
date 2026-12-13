package com.dementia.whatsnext

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * The resolver is the only place that turns an id into a picture and checks the
 * file system. The fallback chain must always end on the bundled calendar.
 */
@RunWith(RobolectricTestRunner::class)
class PictureResolverTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun reset() {
        TestState.reset(context)
        CustomPictureStore.dir(context).deleteRecursively()
    }

    @After
    fun clear() {
        TestState.reset(context)
        CustomPictureStore.dir(context).deleteRecursively()
    }

    @Test
    fun `a bundled id resolves to its catalog entry`() {
        val choice = PictureResolver.resolve(context, "reading")

        assertEquals("reading", choice?.id)
        assertTrue(choice?.source is PictureSource.Bundled)
    }

    @Test
    fun `an existing caregiver photo resolves to its file`() {
        val id = createPhoto()

        val choice = PictureResolver.resolve(context, id)

        assertEquals(id, choice?.id)
        assertTrue(choice?.source is PictureSource.CachedFile)
    }

    @Test
    fun `a missing or invalid caregiver photo does not resolve`() {
        assertNull(PictureResolver.resolve(context, PictureId.custom("gone.webp")))
        assertNull(PictureResolver.resolve(context, "custom:../secret.webp"))
        assertNull(PictureResolver.resolve(context, null))
    }

    @Test
    fun `the fallback chain uses the caregiver default when a photo is gone`() {
        val choice = PictureResolver.resolveWithFallback(
            context,
            id = PictureId.custom("gone.webp"),
            defaultId = "sing"
        )

        assertEquals("sing", choice.id)
    }

    @Test
    fun `the fallback chain ends on the bundled calendar`() {
        val choice = PictureResolver.resolveWithFallback(
            context,
            id = PictureId.custom("gone.webp"),
            defaultId = PictureId.custom("also-gone.webp")
        )

        assertEquals(ButtonImageCatalog.DEFAULT_ID, choice.id)
    }

    private fun createPhoto(
        name: String = "8f14e45f-ceea-467f-a8f5-6a4b3c2d1e00.webp"
    ): String {
        val dir = CustomPictureStore.dir(context)
        assertTrue(dir.isDirectory || dir.mkdirs())
        File(dir, name).writeBytes(byteArrayOf(1, 2, 3))
        return PictureId.custom(name)
    }
}
