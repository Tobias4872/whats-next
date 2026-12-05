package com.dementia.whatsnext

enum class TouchAction {
    SPEAK,
    OPEN_ADMIN,
    NONE
}

/**
 * Pure tap policy, kept out of the Activity so it can be unit-tested.
 *
 * Every release speaks unless it is a swipe beyond [SWIPE_SLOP_DP] or a
 * deliberate single-pointer 3-second long-press in the top-left caregiver
 * corner. Multi-touch never opens the caregiver screen.
 */
object TouchGesture {
    const val ADMIN_LONG_PRESS_MS = 3_000L
    const val ADMIN_CORNER_DP = 220

    /**
     * Movement that turns a touch into a swipe. This is larger than Android's
     * normal touch slop so a slightly unsteady tap still speaks.
     */
    const val SWIPE_SLOP_DP = 24

    fun action(
        elapsedMs: Long,
        inAdminCorner: Boolean,
        multiTouch: Boolean = false,
        swiped: Boolean = false
    ): TouchAction =
        when {
            swiped -> TouchAction.NONE
            !multiTouch && inAdminCorner && elapsedMs >= ADMIN_LONG_PRESS_MS ->
                TouchAction.OPEN_ADMIN
            else -> TouchAction.SPEAK
        }

    fun isInAdminCorner(x: Float, y: Float, cornerPx: Float): Boolean =
        x < cornerPx && y < cornerPx
}
