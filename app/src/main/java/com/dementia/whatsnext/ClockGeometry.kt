package com.dementia.whatsnext

/**
 * Pure layout math for [ClockView]. Text sizes and positions are computed here
 * from already-converted sp values so they can be unit-tested without Canvas.
 *
 * The screen is split into a clock pane (date, time, time of day, stacked and
 * centred) and a button pane holding the tap target. Landscape places them side
 * by side; portrait stacks the clock above the button.
 */
data class ClockLayout(
    val clockCenterX: Float,
    val dateY: Float,
    val timeY: Float,
    val periodY: Float,
    val dateTextSize: Float,
    val timeTextSize: Float,
    val periodTextSize: Float,
    val buttonCenterX: Float,
    val buttonCenterY: Float,
    val radius: Float,
    val ringRadius: Float,
    val ringStrokeWidth: Float,
    val buttonTextSize: Float,
    val hintTextSize: Float
)

object ClockGeometry {

    /**
     * How much larger the patient-facing screen is drawn than the nominal
     * sizes. Applied to the sp values in [ClockView] and to the proportional
     * parts of the layout (rim stroke, line gap); the fit caps below and the
     * button margin are left unscaled on purpose, because they exist to keep
     * text and the button inside their pane at any scale.
     *
     * Note the button radius is no longer multiplied by this: the button is
     * limited by [BUTTON_MARGIN_DP], so it is already as large as its pane
     * allows.
     */
    const val PATIENT_UI_SCALE = 1.5f

    /**
     * Stroke width of the rim that frames the button, in dp, before scaling.
     *
     * The rim is the only static signal that the disc is something you press,
     * so it is drawn wide enough to survive reduced contrast sensitivity: 8 dp
     * is 12 dp at [PATIENT_UI_SCALE], about 2 mm on an 11" tablet, which reads
     * as a moulded lip rather than a hairline outline. It is scaled with the
     * button, so it is also given in unscaled dp here.
     */
    const val RING_STROKE_DP = 8f

    /**
     * Share of the split axis given to date/time; the rest holds the button.
     * Landscape splits the width, portrait the usable height.
     */
    const val CLOCK_PANE_FRACTION = 0.50f

    /** How far the whole button shrinks while a finger is down. */
    private const val PRESSED_SCALE = 0.97f

    /**
     * Bottom part of the landscape screen kept free for the spoken
     * announcement. The clock block and button are centred in the remaining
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
     * Breathing room between the rim and the edge of the button pane, in dp.
     * This is a margin against the screen edge, not a size, so it is not scaled
     * with [PATIENT_UI_SCALE]; without it the button grew until its rim sat
     * 16 dp from the edge while the clock text kept a much wider inset.
     * On a pane too small for it, the margin falls back to a tenth of the pane.
     */
    private const val BUTTON_MARGIN_DP = 32f

    /** The button may never take more than this share of its pane as margin. */
    private const val MAX_BUTTON_MARGIN_FRACTION = 0.10f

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
        spPeriod: Float,
        spButton: Float,
        spHint: Float
    ): ClockLayout {
        val portrait = height > width
        val reserve = if (portrait) {
            PORTRAIT_SUBTITLE_RESERVE_FRACTION
        } else {
            SUBTITLE_RESERVE_FRACTION
        }
        val contentHeight = height * (1f - reserve)

        // Landscape keeps the original side-by-side split. Portrait stacks the
        // same two panes vertically: clock on top, button below.
        val clockPaneWidth = if (portrait) width else width * CLOCK_PANE_FRACTION
        val clockPaneHeight = if (portrait) {
            contentHeight * CLOCK_PANE_FRACTION
        } else {
            height
        }
        val buttonPaneWidth = if (portrait) width else width - clockPaneWidth
        val buttonPaneHeight = if (portrait) {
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

        val gap = clockPaneHeight * LINE_GAP_FRACTION * uiScale
        val dateLine = dateTextSize * lineHeightFactor
        val timeLine = timeTextSize * lineHeightFactor
        val periodLine = periodTextSize * lineHeightFactor
        val blockHeight = dateLine + gap + timeLine + gap + periodLine
        val clockAreaHeight = if (portrait) clockPaneHeight else contentHeight
        // Clamped so a very short view loses the bottom margin instead of
        // pushing the date off the top edge.
        val top = maxOf(0f, (clockAreaHeight - blockHeight) / 2f)

        val clockCenterX = if (portrait) width / 2f else clockPaneWidth / 2f
        val dateY = top + dateLine / 2f
        val timeY = dateY + dateLine / 2f + gap + timeLine / 2f
        val periodY = timeY + timeLine / 2f + gap + periodLine / 2f

        val ringStroke = RING_STROKE_DP * density * uiScale
        val paneSide = minOf(buttonPaneWidth, buttonPaneHeight)
        val buttonMargin = minOf(
            BUTTON_MARGIN_DP * density,
            paneSide * MAX_BUTTON_MARGIN_FRACTION
        )
        val radius = maxOf(0f, paneSide / 2f - ringStroke - buttonMargin)

        return ClockLayout(
            clockCenterX = clockCenterX,
            dateY = dateY,
            timeY = timeY,
            periodY = periodY,
            dateTextSize = dateTextSize,
            timeTextSize = timeTextSize,
            periodTextSize = periodTextSize,
            buttonCenterX = if (portrait) {
                width / 2f
            } else {
                clockPaneWidth + buttonPaneWidth / 2f
            },
            buttonCenterY = if (portrait) {
                clockPaneHeight + buttonPaneHeight / 2f
            } else {
                contentHeight / 2f
            },
            radius = radius,
            ringRadius = radius + ringStroke / 2f,
            ringStrokeWidth = ringStroke,
            buttonTextSize = minOf(spButton, radius * 0.30f),
            hintTextSize = minOf(spHint, radius * 0.18f)
        )
    }

    /**
     * Scale for the whole button while a finger is down. Rim, fill and labels
     * shrink together, so the rim stays flush and the press reads as the button
     * being pushed rather than as a gap opening around it.
     */
    fun pressScale(pressed: Boolean): Float =
        if (pressed) PRESSED_SCALE else 1f

    fun baseline(centerY: Float, ascent: Float, descent: Float): Float =
        centerY - (ascent + descent) / 2f
}
