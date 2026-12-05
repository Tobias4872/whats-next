package com.dementia.whatsnext

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.Log
import android.util.TypedValue
import android.view.View
import java.time.ZonedDateTime

/**
 * The whole main screen is drawn here: date, clock, time-of-day and the
 * tap target. Kept deliberately free of layout XML and animations.
 */
class ClockView(context: Context) : View(context) {

    private var now: ZonedDateTime = ZonedDateTime.now()
    private var night: Boolean = false
    private var buttonPressed: Boolean = false

    private val density = resources.displayMetrics.density

    private val colorDayBackground = context.getColor(R.color.day_background)
    private val colorNightBackground = context.getColor(R.color.night_background)
    private val colorDayForeground = context.getColor(R.color.day_foreground)
    private val colorNightForeground = context.getColor(R.color.night_foreground)
    private val colorDayMuted = context.getColor(R.color.day_muted)
    private val colorNightMuted = context.getColor(R.color.night_muted)
    private val colorDayButtonPressedFill = context.getColor(R.color.day_button_pressed_fill)
    private val colorButtonLabel = context.getColor(R.color.button_label)
    private val colorDayRing = context.getColor(R.color.day_ring)
    private val colorNightRing = context.getColor(R.color.night_ring)
    private val colorNightRingPressed = context.getColor(R.color.night_ring_pressed)
    private val colorDayButtonHint = context.getColor(R.color.day_button_hint)
    private val colorNightHint = context.getColor(R.color.night_hint)

    private val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }

    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }

    private val periodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }

    /**
     * Line height of this face per unit of text size. The layout stacks three
     * lines and needs their boxes, not a Canvas; one probe is enough because
     * all three share the same typeface.
     */
    private val lineHeightFactor: Float = run {
        val probe = 100f
        periodPaint.textSize = probe
        val metrics = periodPaint.fontMetrics
        (metrics.descent - metrics.ascent) / probe
    }

    /**
     * The rim is the button's edge, so it is drawn at the width the layout
     * reserved for it (see [ClockLayout.ringStrokeWidth]); its stroke width is
     * set from the layout on every draw because it scales with the button.
     */
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val buttonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }

    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }

    private val buttonLabel = context.getString(R.string.tap_to_hear)
    private val buttonHint = context.getString(R.string.tap_to_hear_hint)

    private var buttonImageChoice: ButtonImageChoice? = null
    private var buttonImage: Bitmap? = null
    private var imageDayRing: Int? = null
    private var imageDayRingPressed: Int? = null
    private var imageNightRing: Int? = null
    private var imageNightRingPressed: Int? = null
    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val imageClipPath = Path()
    private val imageRect = RectF()

    fun setNow(value: ZonedDateTime) {
        now = value
        invalidate()
    }

    fun setNight(value: Boolean) {
        night = value
        invalidate()
    }

    /**
     * Not named `setPressed`: [View.setPressed] already exists and drives the
     * framework's own state, which this view does not use.
     */
    fun setButtonPressed(value: Boolean) {
        if (buttonPressed == value) return
        buttonPressed = value
        invalidate()
    }

    /**
     * Replaces the text inside the tap circle. `null` restores the default
     * "Tippen um zu hören" drawing. The image may also supply day/night and
     * pressed rim colours; otherwise the normal rim palette is used.
     */
    fun setButtonImage(choice: ButtonImageChoice?) {
        if (choice == buttonImageChoice) return
        buttonImageChoice = choice
        val previous = buttonImage
        buttonImage = choice?.let { decodeButtonImage(it.resId) }
        imageDayRing = choice?.dayRingRes?.let { getContext().getColor(it) }
        imageDayRingPressed = choice?.dayRingPressedRes?.let { getContext().getColor(it) }
        imageNightRing = choice?.nightRingRes?.let { getContext().getColor(it) }
        imageNightRingPressed = choice?.nightRingPressedRes?.let { getContext().getColor(it) }
        previous?.recycle()
        invalidate()
    }

    private fun decodeButtonImage(resId: Int): Bitmap? =
        try {
            BitmapFactory.decodeResource(
                resources,
                resId,
                BitmapFactory.Options().apply { inScaled = false }
            )
        } catch (e: Exception) {
            Log.w("WhatsNext", "could not decode button image resource $resId", e)
            null
        }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val background = if (night) colorNightBackground else colorDayBackground
        val foreground = if (night) colorNightForeground else colorDayForeground
        val muted = if (night) colorNightMuted else colorDayMuted

        // The button fill is the page background in both modes; the rim marks
        // the button. By day the fill darkens on press, while at night the rim
        // brightens because the dark fill has no headroom. See PaletteContrastTest.
        val buttonFill = when {
            night -> colorNightBackground
            buttonPressed -> colorDayButtonPressedFill
            else -> colorDayBackground
        }
        val ring = when {
            buttonImage != null && night && buttonPressed ->
                imageNightRingPressed ?: imageNightRing ?: colorNightRingPressed
            buttonImage != null && night -> imageNightRing ?: colorNightRing
            buttonImage != null && !night && buttonPressed ->
                imageDayRingPressed ?: imageDayRing ?: colorDayRing
            buttonImage != null && !night -> imageDayRing ?: colorDayRing
            night && buttonPressed -> colorNightRingPressed
            night -> colorNightRing
            else -> colorDayRing
        }

        canvas.drawColor(background)

        val layout = ClockGeometry.layout(
            width = w,
            height = h,
            density = density,
            lineHeightFactor = lineHeightFactor,
            uiScale = ClockGeometry.PATIENT_UI_SCALE,
            spDate = sp(32f * ClockGeometry.PATIENT_UI_SCALE),
            spTime = sp(150f * ClockGeometry.PATIENT_UI_SCALE),
            spPeriod = sp(60f * ClockGeometry.PATIENT_UI_SCALE),
            spButton = sp(44f * ClockGeometry.PATIENT_UI_SCALE),
            spHint = sp(26f * ClockGeometry.PATIENT_UI_SCALE)
        )

        datePaint.color = muted
        datePaint.textSize = layout.dateTextSize
        drawCentered(canvas, ClockText.date(now), layout.clockCenterX, layout.dateY, datePaint)

        timePaint.color = foreground
        timePaint.textSize = layout.timeTextSize
        drawCentered(canvas, ClockText.time(now), layout.clockCenterX, layout.timeY, timePaint)

        periodPaint.color = muted
        periodPaint.textSize = layout.periodTextSize
        drawCentered(
            canvas,
            AnnouncementBuilder.period(now.hour),
            layout.clockCenterX,
            layout.periodY,
            periodPaint
        )

        val cx = layout.buttonCenterX
        val cy = layout.buttonCenterY
        val scale = ClockGeometry.pressScale(buttonPressed)
        val radius = layout.radius * scale

        ringPaint.color = ring
        ringPaint.strokeWidth = layout.ringStrokeWidth * scale
        canvas.drawCircle(cx, cy, layout.ringRadius * scale, ringPaint)

        circlePaint.color = buttonFill
        canvas.drawCircle(cx, cy, radius, circlePaint)

        val image = buttonImage
        if (image != null) {
            imageRect.set(cx - radius, cy - radius, cx + radius, cy + radius)
            imageClipPath.reset()
            imageClipPath.addCircle(cx, cy, radius, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(imageClipPath)
            canvas.drawBitmap(image, null, imageRect, imagePaint)
            canvas.restore()
        } else {
            buttonPaint.color = if (night) colorButtonLabel else colorDayForeground
            buttonPaint.textSize = layout.buttonTextSize * scale
            drawCentered(canvas, buttonLabel, cx, cy - radius * 0.17f, buttonPaint)

            hintPaint.color = if (night) colorNightHint else colorDayButtonHint
            hintPaint.textSize = layout.hintTextSize * scale
            drawCentered(canvas, buttonHint, cx, cy + radius * 0.17f, hintPaint)
        }
    }

    /**
     * sp to px. `DisplayMetrics.scaledDensity` is deprecated; applyDimension also
     * applies the non-linear font scaling introduced in API 34.
     */
    private fun sp(value: Float): Float =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            value,
            resources.displayMetrics
        )

    private fun drawCentered(canvas: Canvas, text: String, x: Float, centerY: Float, paint: Paint) {
        val metrics = paint.fontMetrics
        val baseline = ClockGeometry.baseline(centerY, metrics.ascent, metrics.descent)
        canvas.drawText(text, x, baseline, paint)
    }
}
