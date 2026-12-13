package com.dementia.whatsnext

import android.content.Context
import android.util.Log
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.UUID

/** Why an import did or did not produce a picture. */
sealed interface PictureImportResult {
    data class Success(val id: String) : PictureImportResult

    /** The picked file is larger than [PictureImporter.MAX_INPUT_BYTES]. */
    object TooLarge : PictureImportResult

    /** The file is empty, not an image, or unreadable. */
    object Unreadable : PictureImportResult

    /** The app's private pictures directory could not be written. */
    object WriteFailed : PictureImportResult
}

/**
 * Owns the caregiver's imported pictures in `filesDir/pictures`.
 *
 * A file is referenced by exactly one `custom:` id, which an appointment or the
 * default setting stores. Unreferenced files are collected on the caregiver
 * screen's refresh; the collection is skipped while the appointment list is
 * unreadable, so a transient read failure cannot delete every picture.
 */
internal object CustomPictureStore {

    private const val TAG = "WhatsNext"
    private const val DIR = "pictures"
    private const val IMPORT_TEMP = "import.tmp"
    private const val EXTENSION = ".webp"

    fun dir(context: Context): File = File(context.filesDir, DIR)

    /** The existing file for [id], or `null` when the id is invalid or gone. */
    fun fileFor(context: Context, id: String?): File? {
        val name = PictureId.customFileName(id) ?: return null
        return File(dir(context), name).takeIf { it.isFile }
    }

    fun import(
        context: Context,
        input: InputStream,
        limit: Long = PictureImporter.MAX_INPUT_BYTES
    ): PictureImportResult {
        val folder = dir(context)
        if (!folder.isDirectory && !folder.mkdirs()) {
            Log.e(TAG, "could not create the picture directory")
            return PictureImportResult.WriteFailed
        }
        val temp = File(folder, IMPORT_TEMP)
        return try {
            val bytes = PictureImporter.copy(input, temp, limit)
            when {
                bytes < 0 -> PictureImportResult.TooLarge
                bytes == 0L -> PictureImportResult.Unreadable
                else -> store(folder, temp)
            }
        } catch (e: Exception) {
            Log.e(TAG, "could not import picture", e)
            PictureImportResult.Unreadable
        } finally {
            temp.delete()
        }
    }

    /**
     * Deletes pictures that neither an appointment nor the default picture
     * references. A `null` list means the appointments are unreadable and
     * nothing may be deleted.
     */
    fun deleteUnreferenced(
        context: Context,
        appointments: List<Appointment>?,
        defaultId: String?
    ) {
        if (appointments == null) {
            Log.w(TAG, "keeping pictures: appointments are unreadable")
            return
        }
        val keep = buildSet {
            appointments.forEach { appointment ->
                PictureId.customFileName(appointment.imageId)?.let(::add)
            }
            PictureId.customFileName(defaultId)?.let(::add)
        }
        dir(context).listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach
            if (file.name == IMPORT_TEMP) return@forEach
            if (!file.name.endsWith(EXTENSION) && !file.name.endsWith(".part")) return@forEach
            if (file.name in keep) return@forEach
            if (!file.delete()) {
                Log.w(TAG, "could not delete unused picture ${file.name}")
            }
        }
    }

    private fun store(folder: File, temp: File): PictureImportResult {
        val decoded = PictureBitmaps.decodeFile(temp, PictureImporter.MAX_SIDE)
            ?: return PictureImportResult.Unreadable
        val upright = PictureImporter.upright(temp, decoded)
        val square = PictureImporter.square(upright)
        if (upright !== decoded) decoded.recycle()
        upright.recycle()

        val name = UUID.randomUUID().toString().lowercase(Locale.ROOT) + EXTENSION
        val target = File(folder, name)
        val written = PictureImporter.encode(square, target)
        square.recycle()
        if (!written) {
            target.delete()
            return PictureImportResult.WriteFailed
        }
        return PictureImportResult.Success(PictureId.custom(name))
    }
}
