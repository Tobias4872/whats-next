package com.dementia.whatsnext

import android.graphics.Bitmap
import android.graphics.Color
import android.media.ExifInterface
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.File
import java.util.UUID

/**
 * Normalising a picked photo is the part that keeps the patient screen's
 * decode bounded and the picture upright. The bitmap work needs real graphics,
 * so these tests run with Robolectric's native renderer.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PictureImporterTest {

    private val dir = File(
        System.getProperty("java.io.tmpdir"),
        "whatsnext-importer-${UUID.randomUUID()}"
    )

    @Before
    fun createDir() {
        assertTrue(dir.mkdirs())
    }

    @After
    fun deleteDir() {
        dir.deleteRecursively()
    }

    @Test
    fun `samples a large photo before it is decoded`() {
        assertEquals(2, PictureBitmaps.sampleSize(4000, 3000, 1024))
        assertEquals(1, PictureBitmaps.sampleSize(1000, 800, 1024))
        assertEquals(8, PictureBitmaps.sampleSize(12000, 9000, 1024))
        assertEquals(1, PictureBitmaps.sampleSize(0, 0, 1024))
    }

    @Test
    fun `centre-crops a landscape photo to a square`() {
        val square = PictureImporter.square(bitmap(200, 100))

        assertEquals(100, square.width)
        assertEquals(100, square.height)
    }

    @Test
    fun `scales a large square down to the cap`() {
        val square = PictureImporter.square(bitmap(2048, 1536))

        assertEquals(PictureImporter.MAX_SIDE, square.width)
        assertEquals(PictureImporter.MAX_SIDE, square.height)
    }

    @Test
    fun `writes a webp that decodes back`() {
        val target = File(dir, "photo.webp")

        assertTrue(PictureImporter.encode(bitmap(32, 24), target))
        assertTrue(target.isFile)

        val decoded = PictureBitmaps.decodeFile(target)
        assertEquals(32, decoded?.width)
        assertEquals(24, decoded?.height)
    }

    @Test
    fun `stops copying a source over the byte limit`() {
        val target = File(dir, "copy.bin")

        assertEquals(
            -1L,
            PictureImporter.copy(ByteArrayInputStream(ByteArray(64)), target, limit = 32)
        )
        assertEquals(
            16L,
            PictureImporter.copy(ByteArrayInputStream(ByteArray(16)), target, limit = 32)
        )
    }

    @Test
    fun `rotating matrices turn a portrait photo upright`() {
        val point = floatArrayOf(1f, 0f)

        PictureImporter.orientationMatrix(
            ExifInterface.ORIENTATION_ROTATE_90,
            width = 10,
            height = 20
        )!!.mapPoints(point)

        assertEquals(0f, point[0], 0.01f)
        assertEquals(1f, point[1], 0.01f)
        assertNull(
            PictureImporter.orientationMatrix(
                ExifInterface.ORIENTATION_NORMAL,
                width = 10,
                height = 20
            )
        )
    }

    private fun bitmap(width: Int, height: Int): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.RED)
        }
}
