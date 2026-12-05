package com.dementia.whatsnext

/**
 * Inputs to [TouchTracker]. [MainActivity] maps MotionEvent to these so the
 * gesture state machine can be tested without Android.
 */
sealed interface TouchEvent {
    data class Down(val x: Float, val y: Float, val atMs: Long) : TouchEvent
    data class Move(val x: Float, val y: Float) : TouchEvent
    object PointerDown : TouchEvent
    object PointerUp : TouchEvent
    object Cancel : TouchEvent
    data class Up(val atMs: Long) : TouchEvent
}

/**
 * Stateful tap/long-press tracker. [onEvent] returns an action on release and
 * null for the intermediate events. Multi-touch never opens the caregiver
 * screen, and a movement beyond the swipe threshold suppresses both actions;
 * see [TouchGesture].
 */
class TouchTracker(
    private val adminCornerPx: Float,
    private val swipeSlopPx: Float
) {

    private var tracking = false
    private var multiTouch = false
    private var downAt = 0L
    private var downX = 0f
    private var downY = 0f

    /** True once the current gesture moved beyond the swipe threshold. */
    var isSwiped: Boolean = false
        private set

    fun onEvent(event: TouchEvent): TouchAction? =
        when (event) {
            is TouchEvent.Down -> {
                tracking = true
                multiTouch = false
                isSwiped = false
                downAt = event.atMs
                downX = event.x
                downY = event.y
                null
            }

            is TouchEvent.Move -> {
                if (tracking && !isSwiped) {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    isSwiped = dx * dx + dy * dy > swipeSlopPx * swipeSlopPx
                }
                null
            }

            TouchEvent.PointerDown,
            TouchEvent.PointerUp -> {
                if (tracking) multiTouch = true
                null
            }

            TouchEvent.Cancel -> {
                tracking = false
                multiTouch = false
                isSwiped = false
                null
            }

            is TouchEvent.Up -> {
                val action = if (tracking) {
                    TouchGesture.action(
                        elapsedMs = event.atMs - downAt,
                        inAdminCorner = TouchGesture.isInAdminCorner(
                            downX,
                            downY,
                            adminCornerPx
                        ),
                        multiTouch = multiTouch,
                        swiped = isSwiped
                    )
                } else {
                    null
                }
                tracking = false
                multiTouch = false
                isSwiped = false
                action
            }
        }
}
