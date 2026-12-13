package com.dementia.whatsnext

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner

/**
 * The spinner, optional thumbnail and "add photo" action shared by the default
 * picture dialog and the appointment editor.
 *
 * The entry list and the starting selection come from [PictureChoices], so the
 * two callers cannot drift apart. Picking a photo replaces the caregiver's
 * previous one; this class only rebuilds the list, it does not save anything.
 */
class PicturePicker(
    private val activity: Activity,
    private val choicesFor: (String?) -> PictureChoices,
    initialId: String?,
    thumbnailDp: Int,
    private val onAddPhoto: ((String) -> Unit) -> Unit,
    private val onSelectionChanged: (String?) -> Unit = {}
) {

    /** Small inline preview for the editor; the default dialog draws its own. */
    private val thumbnail: ImageView? =
        if (thumbnailDp <= 0) {
            null
        } else {
            ImageView(activity).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = LinearLayout.LayoutParams(
                    activity.dp(thumbnailDp),
                    activity.dp(thumbnailDp)
                ).apply { rightMargin = activity.dimen(R.dimen.space_m) }
            }
        }

    private val spinner = Spinner(activity)
    private var choices = choicesFor(initialId)
    private var rebuilding = false

    /** The chosen id; `null` only for the appointment's "standard" entry. */
    val selectedId: String?
        get() = choices.idAt(spinner.selectedItemPosition)

    val view: LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        thumbnail?.let { addView(it) }
        addView(
            spinner,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        addView(
            activity.iconAction(
                icon = R.drawable.ic_add_photo,
                tint = activity.getColor(R.color.accent),
                description = activity.getString(R.string.pick_image_description)
            ) {
                onAddPhoto { picked -> select(picked) }
            }
        )
    }

    init {
        spinner.adapter = adapter()
        spinner.setSelection(choices.selectedIndex)
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (rebuilding) return
                render()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        render()
    }

    /** Rebuilds the list around a freshly picked photo, keeping it selected. */
    fun select(id: String?) {
        choices = choicesFor(id)
        rebuilding = true
        spinner.adapter = adapter()
        spinner.setSelection(choices.selectedIndex)
        rebuilding = false
        render()
    }

    private fun adapter(): ArrayAdapter<String> =
        ArrayAdapter(
            activity,
            android.R.layout.simple_spinner_item,
            choices.labels
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }

    private fun render() {
        val id = selectedId
        thumbnail?.let { image ->
            image.setImageBitmap(null)
            PictureBitmaps.decode(
                activity,
                PictureResolver.resolveWithFallback(
                    activity,
                    id,
                    ButtonImageStore.read(activity)
                ).source
            )?.let(image::setImageBitmap)
        }
        onSelectionChanged(id)
    }
}
