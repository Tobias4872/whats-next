package com.dementia.whatsnext

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.os.Build
import android.util.Log
import java.io.File
import java.io.InputStream

/**
 * Turns a picked image file into the square, upright, bounded WebP the patient
 * screen draws.
 *
 * The import copies, it never keeps a content URI: a persisted grant can be
 * revoked, the source file can be deleted or live on a removed SD card, and the
 * failure would surface as a blank picture on the patient's screen. The copy
 * also bounds decode memory and makes HEIC a one-time import problem instead of
 * a lifetime one.
 *
 * Every function is granular so the normalisation can be tested without a
 * document picker.
 */
internal object PictureImporter {

    private const val QUALITY = 85
    private const val TAG = "WhatsNext"
    const val MAX_SIDE = PictureBitmaps.MAX_SIDE
    const val MAX_INPUT_BYTES = 40L * 1024L * 1024L

    /**
     * Copies at most [limit] bytes from [input] into [target].
     *
     * @return the number of bytes copied, or `-1` when the source is larger
     *   than [limit]. The caller deletes the partial [target].
     */
    fun copy(input: InputStream, target: File, limit: Long = MAX_INPUT_BYTES): Long {
        var total = 0L
        target.outputStream().use { out ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > limit) return -1
                out.write(buffer, 0, read)
            }
        }
        return total
    }

    /** Applies the EXIF orientation so a portrait photo is not drawn sideways. */
    fun upright(file: File, bitmap: Bitmap): Bitmap =
        try {
            val matrix = orientationMatrix(readOrientation(file), bitmap.width, bitmap.height)
            if (matrix == null) {
                bitmap
            } else {
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            }
        } catch (e: Exception) {
            Log.w(TAG, "could not apply orientation", e)
            bitmap
        }

    /**
     * Centre-crops to a square and scales it down to at most [MAX_SIDE]. The
     * crop is what the caregiver previews; the clock draws the same centre crop.
     */
    fun square(bitmap: Bitmap): Bitmap {
        val side = minOf(bitmap.width, bitmap.height)
        if (side <= 0) return bitmap
        val outSide = minOf(side, MAX_SIDE)
        val left = (bitmap.width - side) / 2
        val top = (bitmap.height - side) / 2
        val output = Bitmap.createBitmap(outSide, outSide, Bitmap.Config.ARGB_8888)
        Canvas(output).drawBitmap(
            bitmap,
            Rect(left, top, left + side, top + side),
            Rect(0, 0, outSide, outSide),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
        return output
    }

    /** Writes [bitmap] through a `.part` file so a crash leaves no half image. */
    fun encode(bitmap: Bitmap, target: File): Boolean {
        val parent = target.parentFile ?: return false
        val part = File(parent, target.name + ".part")
        return try {
            val written = part.outputStream().use { out ->
                bitmap.compress(compressionFormat(), QUALITY, out)
            }
            if (!written) {
                part.delete()
                false
            } else if (!part.renameTo(target)) {
                part.delete()
                false
            } else {
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "could not encode picture", e)
            part.delete()
            false
        }
    }

    /**
     * The matrix for an EXIF orientation, or `null` for the normal case.
     * [Bitmap.createBitmap] translates the result back into view.
     */
    fun orientationMatrix(orientation: Int, width: Int, height: Int): Matrix? {
        if (width <= 0 || height <= 0) return null
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return null
        }
        return matrix
    }

    private fun readOrientation(file: File): Int =
        try {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (e: Exception) {
            Log.w(TAG, "could not read EXIF orientation", e)
            ExifInterface.ORIENTATION_NORMAL
        }

    private fun compressionFormat(): Bitmap.CompressFormat =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
}
