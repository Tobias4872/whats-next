package com.dementia.whatsnext

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.util.Log
import android.util.TypedValue
import android.view.View
import java.time.ZonedDateTime
import kotlin.math.roundToInt

/**
 * The whole main screen is drawn here: date, clock, time-of-day, the square
 * picture, and the tap target. Kept deliberately free of layout XML and
 * animations. There is no caption under the picture: the artwork carries the
 * message on its own.
 */
class ClockView(context: Context) : View(context) {

    private var now: ZonedDateTime = AppTime.now()
    private var night: Boolean = false
    private var buttonPressed: Boolean = false

    private val density = resources.displayMetrics.density
    private val pack = AppLanguageResolver.pack(context)

    private val colorDayBackground = context.getColor(R.color.day_background)
    private val colorNightBackground = context.getColor(R.color.night_background)
    private val colorDayForeground = context.getColor(R.color.day_foreground)
    private val colorNightForeground = context.getColor(R.color.night_foreground)
    private val colorDayMuted = context.getColor(R.color.day_muted)
    private val colorNightMuted = context.getColor(R.color.night_muted)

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
     * lines and needs their boxes, not a Canvas.
     */
    private val lineHeightFactor: Float = run {
        val probe = 100f
        periodPaint.textSize = probe
        val metrics = periodPaint.fontMetrics
        (metrics.descent - metrics.ascent) / probe
    }

    /**
     * The frame is the picture's edge, so it is drawn at the width the layout
     * reserved for it (see [ClockLayout.frameStrokeWidth]); its stroke width is
     * set from the layout on every draw because it scales with the picture.
     */
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val imageRect = RectF()
    private val sourceRect = Rect()

    private var imageChoice: ButtonImageChoice? = null
    private var image: Bitmap? = null
    private var frameDay: Int = 0
    private var frameDayPressed: Int = 0
    private var frameNight: Int = 0
    private var frameNightPressed: Int = 0

    fun setNow(value: ZonedDateTime) {
        now = value
        invalidate()
    }

    /** The date text [onDraw] paints; exposed to the JVM UI test. */
    internal fun dateText(): String = ClockText.date(now, pack)

    /** The clock time [onDraw] paints; exposed to the JVM UI test. */
    internal fun timeText(): String = ClockText.time(now, pack)

    /** The time-of-day label [onDraw] paints; exposed to the JVM UI test. */
    internal fun periodText(): String = pack.period(now.hour)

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
     * Replaces the square picture. `null` leaves the frame empty; the caller
     * normally passes a catalog entry. The image may also supply day/night and
     * pressed frame colours; otherwise the frame is not drawn.
     */
    fun setImage(choice: ButtonImageChoice?) {
        if (choice == imageChoice) return
        imageChoice = choice
        val previous = image
        image = choice?.let { decodeImage(it.resId) }
        frameDay = choice?.let { getContext().getColor(it.dayFrameRes) } ?: 0
        frameDayPressed = choice?.let { getContext().getColor(it.dayFramePressedRes) } ?: 0
        frameNight = choice?.let { getContext().getColor(it.nightFrameRes) } ?: 0
        frameNightPressed = choice?.let { getContext().getColor(it.nightFramePressedRes) } ?: 0
        previous?.recycle()
        invalidate()
    }

    private fun decodeImage(resId: Int): Bitmap? =
        try {
            BitmapFactory.decodeResource(
                resources,
                resId,
                BitmapFactory.Options().apply { inScaled = false }
            )
        } catch (e: Exception) {
            Log.w("WhatsNext", "could not decode image resource $resId", e)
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

        canvas.drawColor(background)

        val layout = ClockGeometry.layout(
            width = w,
            height = h,
            density = density,
            lineHeightFactor = lineHeightFactor,
            uiScale = ClockGeometry.PATIENT_UI_SCALE,
            spDate = sp(32f * ClockGeometry.PATIENT_UI_SCALE),
            spTime = sp(150f * ClockGeometry.PATIENT_UI_SCALE),
            spPeriod = sp(60f * ClockGeometry.PATIENT_UI_SCALE)
        )

        datePaint.color = muted
        datePaint.textSize = layout.dateTextSize
        drawCentered(canvas, dateText(), layout.clockCenterX, layout.dateY, datePaint)

        timePaint.color = foreground
        timePaint.textSize = layout.timeTextSize
        drawCentered(canvas, timeText(), layout.clockCenterX, layout.timeY, timePaint)

        periodPaint.color = muted
        periodPaint.textSize = layout.periodTextSize
        drawCentered(
            canvas,
            periodText(),
            layout.clockCenterX,
            layout.periodY,
            periodPaint
        )

        if (layout.imageSide > 0f) {
            drawPicture(canvas, layout)
        }
    }

    private fun drawPicture(canvas: Canvas, layout: ClockLayout) {
        // The frame and picture shrink together on press, so the frame stays
        // flush with the picture edge.
        val scale = ClockGeometry.pressScale(buttonPressed)
        val half = layout.imageSide / 2f * scale
        val centerX = layout.imageLeft + layout.imageSide / 2f
        val centerY = layout.imageTop + layout.imageSide / 2f
        imageRect.set(centerX - half, centerY - half, centerX + half, centerY + half)

        image?.let { drawCropped(canvas, it, imageRect) }

        framePaint.color = frameColor()
        framePaint.strokeWidth = layout.frameStrokeWidth * scale
        canvas.drawRect(imageRect, framePaint)
    }

    private fun frameColor(): Int = when {
        imageChoice == null -> 0
        night && buttonPressed -> frameNightPressed
        night -> frameNight
        buttonPressed -> frameDayPressed
        else -> frameDay
    }

    /**
     * Draws the (square) artwork into the square target without distortion:
     * a centred source crop fills the target exactly.
     */
    private fun drawCropped(canvas: Canvas, bitmap: Bitmap, target: RectF) {
        val bitmapWidth = bitmap.width.toFloat()
        val bitmapHeight = bitmap.height.toFloat()
        if (bitmapWidth <= 0f || bitmapHeight <= 0f) return

        val scale = maxOf(target.width() / bitmapWidth, target.height() / bitmapHeight)
        val sourceWidth = target.width() / scale
        val sourceHeight = target.height() / scale
        sourceRect.set(
            ((bitmapWidth - sourceWidth) / 2f).roundToInt(),
            ((bitmapHeight - sourceHeight) / 2f).roundToInt(),
            ((bitmapWidth + sourceWidth) / 2f).roundToInt(),
            ((bitmapHeight + sourceHeight) / 2f).roundToInt()
        )
        canvas.drawBitmap(bitmap, sourceRect, target, imagePaint)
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
