package com.dementia.whatsnext

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import java.io.File

/**
 * Decodes a [PictureSource] for drawing or previewing.
 *
 * Bundled pictures are already sized for the screen, so they are decoded as
 * they are. A caregiver photo is normalised on import, but the file can also be
 * placed by hand, so the file path samples down to [MAX_SIDE] defensively: a
 * full-resolution photo is roughly 48 MB decoded and would be an OOM.
 */
internal object PictureBitmaps {

    const val MAX_SIDE = 1024

    fun decode(
        context: Context,
        source: PictureSource?,
        maxSide: Int = MAX_SIDE
    ): Bitmap? = when (source) {
        null -> null
        is PictureSource.Bundled -> try {
            BitmapFactory.decodeResource(
                context.resources,
                source.resId,
                BitmapFactory.Options().apply { inScaled = false }
            )
        } catch (e: Exception) {
            Log.w("WhatsNext", "could not decode image resource ${source.resId}", e)
            null
        }

        is PictureSource.CachedFile -> decodeFile(source.file, maxSide)
    }

    fun decodeFile(file: File, maxSide: Int = MAX_SIDE): Bitmap? {
        if (!file.isFile) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val options = BitmapFactory.Options().apply {
                inScaled = false
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxSide)
            }
            BitmapFactory.decodeFile(file.absolutePath, options)
        } catch (e: Exception) {
            Log.w("WhatsNext", "could not decode image file ${file.name}", e)
            null
        }
    }

    /**
     * The largest power-of-two subsample that still leaves more than [maxSide]
     * pixels on the long edge, so the follow-up scale is a downsample and not
     * an upsample.
     */
    fun sampleSize(width: Int, height: Int, maxSide: Int): Int {
        if (width <= 0 || height <= 0 || maxSide <= 0) return 1
        var sample = 1
        while (maxOf(width, height) / (sample * 2) >= maxSide) {
            sample *= 2
        }
        return sample
    }
}
