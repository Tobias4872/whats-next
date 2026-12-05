package com.dementia.whatsnext

import android.app.Activity
import android.app.AlertDialog
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Every app dialog gets the same header: the title, then a rule between the
 * header and the content. Platform dialogs (date and time pickers) keep their
 * own header.
 */
class DividerAlertDialogBuilder(
    private val activity: Activity
) : AlertDialog.Builder(activity) {

    override fun setTitle(title: CharSequence): AlertDialog.Builder {
        super.setTitle(title)
        setCustomTitle(dialogHeader(activity, title))
        return this
    }

    override fun setTitle(titleRes: Int): AlertDialog.Builder {
        super.setTitle(titleRes)
        setCustomTitle(dialogHeader(activity, activity.getString(titleRes)))
        return this
    }
}

private fun dialogHeader(activity: Activity, title: CharSequence): View {
    val side = activity.resources.getDimensionPixelSize(R.dimen.space_l)
    val bottom = activity.resources.getDimensionPixelSize(R.dimen.space_m)
    val dividerHeight =
        (activity.resources.displayMetrics.density).toInt().coerceAtLeast(1)

    return LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        addView(TextView(activity).apply {
            text = title
            textSize = 22f
            setTextColor(activity.getColor(R.color.day_foreground))
            setPadding(side, side, side, bottom)
        })
        addView(View(activity).apply {
            setBackgroundColor(activity.getColor(R.color.day_divider))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dividerHeight
            )
        })
    }
}
