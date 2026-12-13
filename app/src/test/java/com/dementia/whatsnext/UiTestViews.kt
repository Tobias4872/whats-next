package com.dementia.whatsnext

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView

/**
 * The caregiver screens are programmatic, so they have no ids for their rows and
 * actions. UI tests find them by the label a caregiver sees.
 */

internal fun Activity.viewByDescription(label: String): View? =
    findByDescription(findViewById(android.R.id.content), label)

internal fun Activity.buttonByText(label: String): Button? =
    findButton(findViewById(android.R.id.content), label)

internal fun Activity.hasText(text: String): Boolean =
    containsText(findViewById(android.R.id.content), text)

private fun findByDescription(view: View?, label: String): View? {
    val description = view?.contentDescription?.toString()
    if (description == label || description?.startsWith("$label, ") == true) return view
    if (view is ViewGroup) {
        for (index in 0 until view.childCount) {
            findByDescription(view.getChildAt(index), label)?.let { return it }
        }
    }
    return null
}

private fun findButton(view: View?, label: String): Button? {
    if (view is Button && view.text.toString() == label) return view
    if (view is ViewGroup) {
        for (index in 0 until view.childCount) {
            findButton(view.getChildAt(index), label)?.let { return it }
        }
    }
    return null
}

private fun containsText(view: View?, text: String): Boolean {
    if (view is TextView && view.text.contains(text)) return true
    if (view is ViewGroup) {
        for (index in 0 until view.childCount) {
            if (containsText(view.getChildAt(index), text)) return true
        }
    }
    return false
}
