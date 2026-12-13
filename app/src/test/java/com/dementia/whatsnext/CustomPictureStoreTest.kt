package com.dementia.whatsnext

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime

/**
 * The private photo store: import, lookup, and the collection of unreferenced
 * files. The last one must never delete anything while the appointment list is
 * unreadable.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CustomPictureStoreTest {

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
    fun `import writes an upright square webp and returns its id`() {
        val result = CustomPictureStore.import(context, ByteArrayInputStream(png(200, 100)))

        assertTrue("expected success but was $result", result is PictureImportResult.Success)
        val id = (result as PictureImportResult.Success).id
        assertNotNull(PictureId.customFileName(id))

        val file = CustomPictureStore.fileFor(context, id)
        assertNotNull(file)
        assertTrue(file!!.name.endsWith(".webp"))

        val decoded = PictureBitmaps.decodeFile(file)
        assertEquals(100, decoded?.width)
        assertEquals(100, decoded?.height)
    }

    @Test
    fun `an imported photo decodes through its cached-file source`() {
        val id = importId()
        val file = CustomPictureStore.fileFor(context, id)

        assertNotNull(file)
        val decoded = PictureBitmaps.decode(context, PictureSource.CachedFile(file!!))

        assertEquals(40, decoded?.width)
        assertEquals(40, decoded?.height)
    }

    @Test
    fun `an unreadable file is rejected without leaving anything behind`() {
        val result = CustomPictureStore.import(
            context,
            ByteArrayInputStream("not an image".toByteArray())
        )

        assertEquals(PictureImportResult.Unreadable, result)
        assertTrue(CustomPictureStore.dir(context).listFiles().isNullOrEmpty())
    }

    @Test
    fun `a file over the limit is rejected`() {
        val result = CustomPictureStore.import(
            context,
            ByteArrayInputStream(ByteArray(1024)),
            limit = 16
        )

        assertEquals(PictureImportResult.TooLarge, result)
        assertTrue(CustomPictureStore.dir(context).listFiles().isNullOrEmpty())
    }

    @Test
    fun `cleanup keeps referenced photos and deletes the rest`() {
        val appointmentPhoto = importId()
        val defaultPhoto = importId()
        val orphan = importId()
        val appointment = Appointment(
            start = LocalDateTime.of(2026, 12, 5, 18, 0),
            title = "Hausarzt",
            durationMinutes = 60,
            imageId = appointmentPhoto
        )

        CustomPictureStore.deleteUnreferenced(
            context,
            appointments = listOf(appointment),
            defaultId = defaultPhoto
        )

        assertNotNull(CustomPictureStore.fileFor(context, appointmentPhoto))
        assertNotNull(CustomPictureStore.fileFor(context, defaultPhoto))
        assertNull(CustomPictureStore.fileFor(context, orphan))
    }

    @Test
    fun `cleanup deletes nothing when the appointments are unreadable`() {
        val photo = importId()

        CustomPictureStore.deleteUnreferenced(context, appointments = null, defaultId = null)

        assertNotNull(CustomPictureStore.fileFor(context, photo))
    }

    @Test
    fun `an invalid id never resolves to a file`() {
        assertNull(CustomPictureStore.fileFor(context, "custom:../secret.webp"))
        assertNull(CustomPictureStore.fileFor(context, "calendar"))
    }

    private fun importId(): String {
        val result = CustomPictureStore.import(context, ByteArrayInputStream(png(40, 40)))
        return (result as PictureImportResult.Success).id
    }

    private fun png(width: Int, height: Int): ByteArray =
        ByteArrayOutputStream().also { out ->
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                .apply { eraseColor(Color.RED) }
                .compress(Bitmap.CompressFormat.PNG, 100, out)
        }.toByteArray()
}
