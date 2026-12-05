package com.dementia.whatsnext

/**
 * Pure layout math for [ClockView]. Text sizes and positions are computed here
 * from already-converted sp values so they can be unit-tested without Canvas.
 *
 * The screen is split into a clock pane (date, time, time of day, stacked and
 * centred) and a picture pane holding a square image. Landscape places them
 * side by side; portrait stacks the clock above the picture.
 */
data class ClockLayout(
    val clockCenterX: Float,
    val dateY: Float,
    val timeY: Float,
    val periodY: Float,
    val dateTextSize: Float,
    val timeTextSize: Float,
    val periodTextSize: Float,
    val imageLeft: Float,
    val imageTop: Float,
    val imageSide: Float,
    val frameStrokeWidth: Float
)

object ClockGeometry {

    /**
     * How much larger the patient-facing screen is drawn than the nominal
     * sizes. Applied to the sp values in [ClockView] and to the proportional
     * parts of the layout (frame stroke, line gap); the fit caps below and the
     * image margin are left unscaled on purpose, because they exist to keep
     * text and the picture inside their pane at any scale.
     */
    const val PATIENT_UI_SCALE = 1.5f

    /**
     * Stroke width of the square frame around the picture, in dp, before
     * scaling.
     *
     * The frame is the only static signal that the picture is the signpost, so
     * it is drawn wide enough to survive reduced contrast sensitivity: 8 dp is
     * 12 dp at [PATIENT_UI_SCALE]. It is scaled with the picture.
     */
    const val FRAME_STROKE_DP = 8f

    /**
     * Share of the split axis given to date/time; the rest holds the picture.
     * Landscape splits the width, portrait the usable height.
     */
    const val CLOCK_PANE_FRACTION = 0.50f

    /** How far the whole picture shrinks while a finger is down. */
    private const val PRESSED_SCALE = 0.97f

    /**
     * Bottom part of the landscape screen kept free for the spoken
     * announcement. The clock block and picture are centred in the remaining
     * area, so a multi-line subtitle does not cover either of them.
     */
    const val SUBTITLE_RESERVE_FRACTION = 0.08f

    /**
     * Bottom part of the portrait screen kept free for the spoken
     * announcement. The narrower column wraps the same sentence into more
     * lines, so portrait needs a taller band than landscape.
     */
    const val PORTRAIT_SUBTITLE_RESERVE_FRACTION = 0.16f

    /** Gap between stacked lines in the clock pane, as a share of its height. */
    private const val LINE_GAP_FRACTION = 0.035f

    /**
     * Breathing room between the picture pane edge and the picture/frame, in dp.
     * This is a margin against the screen edge, not a size, so it is not
     * scaled with [PATIENT_UI_SCALE].
     */
    private const val IMAGE_MARGIN_DP = 32f

    /** The picture may never take more than this share of its pane as margin. */
    private const val MAX_IMAGE_MARGIN_FRACTION = 0.10f

    /**
     * The side gap may never exceed this share of the picture pane, so a very
     * tall pane cannot shrink the picture below half the pane width.
     */
    private const val MAX_SIDE_MARGIN_FRACTION = 0.25f

    /**
     * Width caps, as a share of the clock pane. These are measured fit limits,
     * not size choices: they must not be scaled with [PATIENT_UI_SCALE] or the
     * guarantee that text stays inside its pane is lost. Each is 0.92 / the
     * string's width in em, measured with DejaVu Sans, which is ~5% wider than
     * the Roboto face the app actually draws, so these are upper bounds:
     *   date   "Donnerstag, 24. Dezember"  13.56 em -> 0.068
     *   time   "12:59" (not "6:05")         3.18 em -> 0.289
     *   period "nachmittags"                6.23 em -> 0.147
     */
    private const val DATE_WIDTH_CAP = 0.068f
    private const val TIME_WIDTH_CAP = 0.29f
    private const val PERIOD_WIDTH_CAP = 0.147f

    /** Height caps, as a share of the clock pane height, for the same reason. */
    private const val DATE_HEIGHT_CAP = 0.10f
    private const val TIME_HEIGHT_CAP = 0.30f
    private const val PERIOD_HEIGHT_CAP = 0.16f

    fun layout(
        width: Float,
        height: Float,
        density: Float,
        lineHeightFactor: Float,
        uiScale: Float,
        spDate: Float,
        spTime: Float,
        spPeriod: Float
    ): ClockLayout {
        val portrait = height > width
        val reserve = if (portrait) {
            PORTRAIT_SUBTITLE_RESERVE_FRACTION
        } else {
            SUBTITLE_RESERVE_FRACTION
        }
        val contentHeight = height * (1f - reserve)

        // Landscape keeps the original side-by-side split. Portrait stacks the
        // same two panes vertically: clock on top, picture below.
        val clockPaneWidth = if (portrait) width else width * CLOCK_PANE_FRACTION
        val clockPaneHeight = if (portrait) {
            contentHeight * CLOCK_PANE_FRACTION
        } else {
            height
        }
        val picturePaneWidth = if (portrait) width else width - clockPaneWidth
        val picturePaneHeight = if (portrait) {
            contentHeight - clockPaneHeight
        } else {
            height
        }

        // Every size is capped by the pane it has to fit in, not just by its sp
        // value, so a resized window cannot push text out of its own pane.
        val dateTextSize = minOf(
            spDate,
            clockPaneWidth * DATE_WIDTH_CAP,
            clockPaneHeight * DATE_HEIGHT_CAP
        )
        val timeTextSize = minOf(
            spTime,
            clockPaneWidth * TIME_WIDTH_CAP,
            clockPaneHeight * TIME_HEIGHT_CAP
        )
        val periodTextSize = minOf(
            spPeriod,
            clockPaneWidth * PERIOD_WIDTH_CAP,
            clockPaneHeight * PERIOD_HEIGHT_CAP
        )

        // The picture pane holds one square image, as large as its pane and
        // margins allow. The picture is centred, so on a tall pane its vertical
        // gap is larger than its side gap; the side gap is raised to that
        // vertical gap (capped at a quarter of the pane width) so the picture
        // does not hug the right edge. The picture gets a little smaller and
        // the vertical gap grows, but it stays centred.
        val frameStroke = FRAME_STROKE_DP * density * uiScale
        val paneSide = minOf(picturePaneWidth, picturePaneHeight)
        val baseMargin = minOf(IMAGE_MARGIN_DP * density, paneSide * MAX_IMAGE_MARGIN_FRACTION)
        val provisionalSide = maxOf(
            0f,
            minOf(picturePaneWidth - 2f * baseMargin, picturePaneHeight - 2f * baseMargin)
        )
        val areaHeight = if (portrait) picturePaneHeight else contentHeight
        val verticalGap = maxOf(0f, (areaHeight - provisionalSide) / 2f)
        val sideMargin = minOf(verticalGap, picturePaneWidth * MAX_SIDE_MARGIN_FRACTION)
        val margin = maxOf(baseMargin, sideMargin)
        val imageSide = maxOf(
            0f,
            minOf(picturePaneWidth - 2f * margin, picturePaneHeight - 2f * margin)
        )

        val paneLeft = if (portrait) 0f else clockPaneWidth
        val paneTop = if (portrait) clockPaneHeight else 0f
        val imageLeft = paneLeft + (picturePaneWidth - imageSide) / 2f
        // Landscape centres the picture in the area above the subtitle reserve;
        // portrait centres it inside the lower pane.
        val imageTop = if (portrait) {
            paneTop + maxOf(0f, (picturePaneHeight - imageSide) / 2f)
        } else {
            maxOf(0f, (contentHeight - imageSide) / 2f)
        }

        val gap = clockPaneHeight * LINE_GAP_FRACTION * uiScale
        val dateLine = dateTextSize * lineHeightFactor
        val timeLine = timeTextSize * lineHeightFactor
        val periodLine = periodTextSize * lineHeightFactor
        val blockHeight = dateLine + gap + timeLine + gap + periodLine
        // Landscape centres the date/time block on the picture itself, so both
        // panes read as one row. Portrait centres it in the upper pane. Clamped
        // so a very short view loses the bottom margin instead of pushing the
        // date off the top edge.
        val top = if (portrait) {
            maxOf(0f, (clockPaneHeight - blockHeight) / 2f)
        } else {
            maxOf(0f, (imageTop + imageSide / 2f) - blockHeight / 2f)
        }

        val clockCenterX = if (portrait) width / 2f else clockPaneWidth / 2f
        val dateY = top + dateLine / 2f
        val timeY = dateY + dateLine / 2f + gap + timeLine / 2f
        val periodY = timeY + timeLine / 2f + gap + periodLine / 2f

        return ClockLayout(
            clockCenterX = clockCenterX,
            dateY = dateY,
            timeY = timeY,
            periodY = periodY,
            dateTextSize = dateTextSize,
            timeTextSize = timeTextSize,
            periodTextSize = periodTextSize,
            imageLeft = imageLeft,
            imageTop = imageTop,
            imageSide = imageSide,
            frameStrokeWidth = frameStroke
        )
    }

    /**
     * Scale for the picture while a finger is down. Frame and image shrink
     * together, so the frame stays flush with the image edge.
     */
    fun pressScale(pressed: Boolean): Float =
        if (pressed) PRESSED_SCALE else 1f

    fun baseline(centerY: Float, ascent: Float, descent: Float): Float =
        centerY - (ascent + descent) / 2f
}
