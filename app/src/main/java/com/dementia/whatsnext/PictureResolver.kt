package com.dementia.whatsnext

import android.content.Context
import android.util.Log

/**
 * Maps a stored picture id to something the screen can draw. This is the only
 * place that checks the file system: [ScreenVisualPolicy] and [PictureId] stay
 * pure, so a custom id is valid there even before the file exists.
 */
internal object PictureResolver {

    private const val TAG = "WhatsNext"

    /** The bundled entry or an existing caregiver photo; `null` when unusable. */
    fun resolve(context: Context, id: String?): ButtonImageChoice? {
        val value = id ?: return null
        if (PictureId.customFileName(value) != null) {
            val file = CustomPictureStore.fileFor(context, value)
            if (file == null) {
                Log.w(TAG, "caregiver picture '$value' is missing, using the fallback")
                return null
            }
            return ButtonImageCatalog.customChoice(file)
        }
        return ButtonImageCatalog.choiceFor(value)
    }

    /**
     * The chain the patient screen uses: the appointment's picture, then the
     * caregiver's default, then the bundled calendar. The last step cannot miss,
     * so the patient screen always has a frame and a picture.
     */
    fun resolveWithFallback(
        context: Context,
        id: String?,
        defaultId: String?
    ): ButtonImageChoice = resolve(context, id)
        ?: resolve(context, defaultId)
        ?: requireNotNull(ButtonImageCatalog.choiceFor(ButtonImageCatalog.DEFAULT_ID)) {
            "the bundled default picture must exist"
        }
}
