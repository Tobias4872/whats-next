package com.dementia.whatsnext

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.util.Log

private const val TAG = "WhatsNext"

/** Framework request code for the system image picker; no AndroidX needed. */
private const val REQUEST_PICTURE = 1001

/**
 * Owns the system document-picker round trip and the import thread.
 *
 * The choice is copied into the app's private storage, so no persistable URI
 * permission is needed and a moved or deleted source file cannot blank the
 * patient screen. Normalising a photo off the main thread keeps the dialog
 * responsive on an old tablet; a result that arrives after the activity is gone
 * is dropped, and the file is then collected on the next refresh.
 *
 * Lock-task kiosk blocks other packages: the picker cannot be launched there,
 * and silently doing nothing would look like a broken dialog.
 */
class PicturePickerLauncher(
    private val activity: Activity,
    private val onMessage: (String) -> Unit
) {

    private var pending: ((String) -> Unit)? = null
    private var importing = false

    fun launch(onPicked: (String) -> Unit) {
        if (AndroidKioskPolicy(activity).isInLockTask()) {
            DividerAlertDialogBuilder(activity)
                .setTitle(R.string.image_kiosk_title)
                .setMessage(R.string.image_kiosk_message)
                .setPositiveButton(R.string.close, null)
                .show()
            return
        }
        if (importing) return
        pending = onPicked
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        try {
            @Suppress("DEPRECATION")
            activity.startActivityForResult(intent, REQUEST_PICTURE)
        } catch (e: Exception) {
            pending = null
            Log.e(TAG, "no image picker available", e)
            onMessage(activity.getString(R.string.image_picker_missing))
        }
    }

    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != REQUEST_PICTURE) return
        val onPicked = pending ?: return
        pending = null
        val uri = data?.data
        if (resultCode != Activity.RESULT_OK || uri == null) return
        import(uri, onPicked)
    }

    /** The dialog that asked for the photo is gone; drop its callback. */
    fun clear() {
        pending = null
    }

    private fun import(uri: Uri, onPicked: (String) -> Unit) {
        importing = true
        onMessage(activity.getString(R.string.image_importing))
        val appContext = activity.applicationContext
        Thread {
            val result = try {
                activity.contentResolver.openInputStream(uri)?.use { input ->
                    CustomPictureStore.import(appContext, input)
                } ?: PictureImportResult.Unreadable
            } catch (e: Exception) {
                Log.e(TAG, "could not read the picked image", e)
                PictureImportResult.Unreadable
            }
            activity.runOnUiThread {
                importing = false
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                when (result) {
                    is PictureImportResult.Success -> onPicked(result.id)
                    PictureImportResult.TooLarge ->
                        onMessage(activity.getString(R.string.image_too_large))
                    PictureImportResult.Unreadable ->
                        onMessage(activity.getString(R.string.image_import_failed))
                    PictureImportResult.WriteFailed ->
                        onMessage(activity.getString(R.string.image_save_error))
                }
            }
        }.start()
    }
}
