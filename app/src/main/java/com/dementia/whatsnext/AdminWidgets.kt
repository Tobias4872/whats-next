package com.dementia.whatsnext

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Shared view wiring for the caregiver screens and their dialogs. The activities
 * and dialogs stay adapters; this file only builds widgets, it decides nothing.
 */

/** Density-independent pixels, for sizes that are not on the spacing scale. */
fun Activity.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

/** A pixel size from `res/values/dimens.xml`. */
fun Activity.dimen(id: Int): Int = resources.getDimensionPixelSize(id)

fun Activity.toast(message: CharSequence) {
    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}

/** 1 dp rule between settings rows and inside the caregiver dialogs. */
fun Activity.divider(): View =
    View(this).apply {
        setBackgroundColor(getColor(R.color.day_divider))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
    }

fun Activity.button(label: String, onClick: () -> Unit): Button =
    filledButton(label, R.color.accent, R.color.accent_pressed, onClick)

/** Destructive action (reset data, end kiosk); never green. */
fun Activity.dangerButton(label: String, onClick: () -> Unit): Button =
    filledButton(label, R.color.delete, R.color.delete_pressed, onClick)

fun Activity.filledButton(
    label: String,
    normalColor: Int,
    pressedColor: Int,
    onClick: () -> Unit
): Button =
    Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 18f
        setTextColor(getColor(R.color.button_label))
        backgroundTintList = null
        background = actionButtonBackground(
            getColor(normalColor),
            getColor(pressedColor)
        )
        minHeight = dimen(R.dimen.action_button_height)
        stateListAnimator = null
        setPadding(
            dimen(R.dimen.space_m),
            dimen(R.dimen.space_s),
            dimen(R.dimen.space_m),
            dimen(R.dimen.space_s)
        )
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dimen(R.dimen.space_s) }
        setOnClickListener { onClick() }
    }

private fun Activity.actionButtonBackground(
    normal: Int,
    pressed: Int
): Drawable {
    val radius = dp(12).toFloat()

    fun rounded(color: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radius
        setColor(color)
    }

    return StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), rounded(pressed))
        addState(intArrayOf(), rounded(normal))
    }
}

fun Activity.appointmentRowBackground(): Drawable =
    GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(12).toFloat()
        setColor(getColor(R.color.day_surface))
        setStroke(dp(1), getColor(R.color.day_surface_stroke))
    }

/**
 * Square, icon-only action for an appointment row. The FrameLayout itself is
 * the touch target so a tap on an [attachCountBadge] bubble still counts.
 * A disabled action keeps its space and icon but loses the ripple and touch
 * handling.
 */
fun Activity.iconAction(
    icon: Int,
    tint: Int,
    description: String,
    enabled: Boolean = true,
    onClick: () -> Unit
): FrameLayout {
    val size = dimen(R.dimen.icon_action_size)
    val container = FrameLayout(this).apply {
        layoutParams = LinearLayout.LayoutParams(size, size).apply {
            marginStart = dimen(R.dimen.space_xs)
        }
        background = if (enabled) selectableBackground() else null
        contentDescription = description
        isEnabled = enabled
        isClickable = enabled
        isFocusable = enabled
        if (enabled) setOnClickListener { onClick() }
    }
    container.addView(ImageView(this).apply {
        setImageResource(icon)
        imageTintList = ColorStateList.valueOf(tint)
        layoutParams = FrameLayout.LayoutParams(dp(26), dp(26)).apply {
            gravity = Gravity.CENTER
        }
        isClickable = false
        isFocusable = false
    })
    return container
}

/**
 * Count bubble in the top-right corner of an [iconAction]. Sized to stay
 * inside the 56 dp container so rows never need clipChildren=false.
 */
fun Activity.attachCountBadge(container: FrameLayout, badgeText: String?) {
    if (badgeText == null) return
    val badgeSize = dp(18)
    container.addView(TextView(this).apply {
        text = badgeText
        textSize = 11f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(getColor(R.color.button_label))
        includeFontPadding = false
        gravity = Gravity.CENTER
        setPadding(dp(2), 0, dp(2), 0)
        minWidth = badgeSize
        minHeight = badgeSize
        background = getDrawable(R.drawable.badge_background)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        isClickable = false
        isFocusable = false
        layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            badgeSize
        ).apply {
            gravity = Gravity.TOP or Gravity.END
        }
    })
}

fun Activity.selectableBackground(): Drawable? {
    val value = TypedValue()
    val resolved = theme.resolveAttribute(
        android.R.attr.selectableItemBackgroundBorderless,
        value,
        true
    )
    return if (resolved) getDrawable(value.resourceId) else null
}

/** Bounded ripple for full-width settings rows. */
fun Activity.rowBackground(): Drawable? {
    val value = TypedValue()
    val resolved = theme.resolveAttribute(
        android.R.attr.selectableItemBackground,
        value,
        true
    )
    return if (resolved) getDrawable(value.resourceId) else null
}

/** A dialog body on the caregiver spacing grid. */
fun Activity.dialogContent(): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        clipToPadding = false
        setPadding(
            dimen(R.dimen.space_l),
            dimen(R.dimen.space_s),
            dimen(R.dimen.space_l),
            dimen(R.dimen.space_s)
        )
    }

/** A field label above an input; [top] keeps sections apart. */
fun Activity.dialogLabel(textRes: Int, top: Int = 0): TextView =
    TextView(this).apply {
        text = getString(textRes)
        textSize = 18f
        setPadding(0, top, 0, dimen(R.dimen.space_xs))
    }

/** A label with its action on the right, used by the display and editor dialogs. */
fun Activity.dialogRow(labelRes: Int, action: View): LinearLayout =
    dialogRow(getString(labelRes), action)

fun Activity.dialogRow(label: CharSequence, action: View): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(TextView(this@dialogRow).apply {
            text = label
            textSize = 18f
            setTextColor(getColor(R.color.day_foreground))
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        })
        addView(action)
    }
