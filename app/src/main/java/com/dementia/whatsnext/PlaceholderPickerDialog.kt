package com.dementia.whatsnext

import android.app.Activity
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Inserts one `$placeholder` into a spoken-template field. Shared by the
 * "Gesprochener Text" page and the appointment editor, so both offer the same
 * list and the same example values.
 */
object PlaceholderPickerDialog {

    fun show(activity: Activity, pack: LanguagePack, target: EditText) {
        val names = SpokenTemplateEngine.allPlaceholders
        val (plan, planned) = spokenPreviewPlan(activity)
        val examples = pack.values(plan, planned, planned.appointment.title)
        val adapter = object : BaseAdapter() {
            override fun getCount(): Int = names.size

            override fun getItem(position: Int): Any = names[position]

            override fun getItemId(position: Int): Long = position.toLong()

            override fun getView(
                position: Int,
                convertView: View?,
                parent: ViewGroup?
            ): View {
                val name = names[position]
                val example = activity.getString(
                    R.string.placeholder_example,
                    examples[name].orEmpty()
                )
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = activity.dp(48)
                    setPadding(
                        activity.dimen(R.dimen.space_l),
                        activity.dimen(R.dimen.space_s),
                        activity.dimen(R.dimen.space_l),
                        activity.dimen(R.dimen.space_s)
                    )
                    contentDescription = "$name, $example"
                }
                row.addView(TextView(activity).apply {
                    text = name
                    textSize = 18f
                    setTextColor(activity.getColor(R.color.day_foreground))
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1f
                    )
                })
                row.addView(TextView(activity).apply {
                    text = example
                    textSize = 16f
                    setTextColor(activity.getColor(R.color.day_muted))
                    gravity = Gravity.END
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                })
                return row
            }
        }

        DividerAlertDialogBuilder(activity)
            .setTitle(R.string.placeholders)
            .setAdapter(adapter) { _, which ->
                val token = "$" + names[which]
                val start = target.selectionStart.coerceAtLeast(0)
                val end = target.selectionEnd.coerceAtLeast(0)
                val insertAt = minOf(start, end)
                target.text.replace(insertAt, maxOf(start, end), token)
                target.setSelection(insertAt + token.length)
                target.requestFocus()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
