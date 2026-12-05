package com.dementia.whatsnext

import android.content.Context
import android.content.SharedPreferences
import android.util.Log

/**
 * Stores the selected bundled [ButtonImageChoice] id. Uses the same
 * `whatsnext` preferences as the other caregiver settings and commits
 * synchronously so a failed save cannot look successful.
 */
internal object ButtonImageStore {

    private const val TAG = "WhatsNext"
    private const val PREFS = "whatsnext"
    private const val KEY_BUTTON_IMAGE_ID = "button_image_id"

    fun read(context: Context): String {
        val stored = prefs(context).getString(
            KEY_BUTTON_IMAGE_ID,
            ButtonImageCatalog.DEFAULT_ID
        )
        val normalized = ButtonImageCatalog.normalizedId(stored)
        if (stored != normalized) {
            Log.w(TAG, "unknown button image '$stored', using '$normalized'")
        }
        return normalized
    }

    fun write(context: Context, imageId: String): Boolean {
        val prefs = prefs(context)
        val previous = read(context)
        val clean = ButtonImageCatalog.normalizedId(imageId)
        if (commit(prefs, clean)) {
            Log.i(TAG, "button image '$clean'")
            return true
        }
        commit(prefs, previous)
        Log.e(TAG, "could not persist button image '$clean'")
        return false
    }

    private fun commit(prefs: SharedPreferences, imageId: String): Boolean =
        prefs.edit().putString(KEY_BUTTON_IMAGE_ID, imageId).commit()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
