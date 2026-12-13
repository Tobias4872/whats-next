package com.dementia.whatsnext

import android.app.Activity
import android.app.AlertDialog
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Selects the default picture: a bundled picture or a caregiver's own photo.
 * The preview decodes the same source the patient screen draws, so the centre
 * crop is visible before saving.
 */
class ButtonImageDialog(
    private val activity: Activity,
    private val pack: LanguagePack,
    private val requestPicture: ((String) -> Unit) -> Unit,
    private val onSaved: () -> Unit
) {

    fun show() {
        val storedId = ButtonImageStore.read(activity)
        val customId = PictureResolver.resolve(activity, storedId)?.id
            ?.takeIf { PictureId.customFileName(it) != null }
        val bundledIds = ButtonImageCatalog.choices.map { it.id }

        val content = activity.dialogContent()

        val preview = ImageView(activity).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(activity.dp(220), activity.dp(220)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        }
        content.addView(preview)

        val previewLabel = TextView(activity).apply {
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(
                0,
                activity.dimen(R.dimen.space_s),
                0,
                activity.dimen(R.dimen.space_m)
            )
            setTextColor(activity.getColor(R.color.day_muted))
        }
        content.addView(previewLabel)

        content.addView(
            activity.dialogLabel(R.string.selection, activity.dimen(R.dimen.space_s))
        )

        val picker = PicturePicker(
            activity = activity,
            choicesFor = { id ->
                PictureChoices.forDefault(
                    bundled = bundledIds,
                    customId = id?.takeIf { PictureId.customFileName(it) != null },
                    storedId = id ?: storedId,
                    labelFor = { ButtonImageCatalog.labelFor(it, pack) }
                )
            },
            initialId = customId ?: storedId,
            thumbnailDp = 0,
            onAddPhoto = requestPicture,
            onSelectionChanged = { id ->
                preview.setImageBitmap(null)
                PictureBitmaps.decode(activity, PictureResolver.resolve(activity, id)?.source)
                    ?.let(preview::setImageBitmap)
                previewLabel.text = ButtonImageCatalog.labelFor(id, pack)
            }
        )
        content.addView(picker.view)

        val dialog = DividerAlertDialogBuilder(activity)
            .setTitle(R.string.button_image_title)
            .setView(ScrollView(activity).apply { addView(content) })
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val chosen = picker.selectedId ?: ButtonImageCatalog.DEFAULT_ID
                if (ButtonImageStore.write(activity, chosen)) {
                    onSaved()
                    dialog.dismiss()
                } else {
                    activity.toast(activity.getString(R.string.image_save_error))
                }
            }
        }
        dialog.show()
    }
}
