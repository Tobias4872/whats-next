package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockGeometryTest {

    private fun layout(
        width: Float = 1000f,
        height: Float = 1000f,
        density: Float = 2f,
        lineHeightFactor: Float = 1.2f,
        uiScale: Float = 1f,
        spDate: Float = 30f,
        spTime: Float = 150f,
        spPeriod: Float = 60f,
        spButton: Float = 40f,
        spHint: Float = 20f
    ) = ClockGeometry.layout(
        width = width,
        height = height,
        density = density,
        lineHeightFactor = lineHeightFactor,
        uiScale = uiScale,
        spDate = spDate,
        spTime = spTime,
        spPeriod = spPeriod,
        spButton = spButton,
        spHint = spHint
    )

    @Test
    fun `clock text stacks in the left pane and the button sits in the right one`() {
        val layout = layout()

        assertEquals(250f, layout.clockCenterX, 0.01f)
        assertEquals(750f, layout.buttonCenterX, 0.01f)
        assertEquals(460f, layout.buttonCenterY, 0.01f)

        assertEquals(30f, layout.dateTextSize, 0.01f)
        assertEquals(145f, layout.timeTextSize, 0.01f)
        assertEquals(60f, layout.periodTextSize, 0.01f)

        // Three lines separated by a 0.035 * height gap, centred as one block
        // in the area above the subtitle reserve.
        assertEquals(302f, layout.dateY, 0.01f)
        assertEquals(442f, layout.timeY, 0.01f)
        assertEquals(600f, layout.periodY, 0.01f)
    }

    @Test
    fun `portrait stacks the clock above the button`() {
        val layout = layout(width = 1000f, height = 1600f)

        assertEquals(500f, layout.clockCenterX, 0.01f)
        assertEquals(500f, layout.buttonCenterX, 0.01f)
        assertEquals(1008f, layout.buttonCenterY, 0.01f)

        assertEquals(186.48f, layout.dateY, 0.01f)
        assertEquals(318f, layout.timeY, 0.01f)
        assertEquals(467.52f, layout.periodY, 0.01f)

        val clockBottom = layout.periodY + layout.periodTextSize * 1.2f / 2f
        val buttonTop =
            layout.buttonCenterY - layout.ringRadius - layout.ringStrokeWidth / 2f
        assertEquals(736f, buttonTop, 0.01f)
        assertTrue(clockBottom < buttonTop)
    }

    @Test
    fun `portrait centres the clock in the top pane`() {
        val layout = layout(width = 1000f, height = 1600f)
        val topPane = 1600f * (1f - ClockGeometry.PORTRAIT_SUBTITLE_RESERVE_FRACTION) / 2f
        val blockTop = layout.dateY - layout.dateTextSize * 1.2f / 2f
        val blockBottom = layout.periodY + layout.periodTextSize * 1.2f / 2f

        assertEquals(blockTop, topPane - blockBottom, 0.01f)
    }

    @Test
    fun `portrait text is capped by the top pane instead of the half width`() {
        val layout = layout(width = 1000f, height = 1600f, spTime = 1000f)
        val topPane = 1600f * (1f - ClockGeometry.PORTRAIT_SUBTITLE_RESERVE_FRACTION) / 2f

        assertEquals(topPane * 0.30f, layout.timeTextSize, 0.01f)
    }

    @Test
    fun `portrait keeps the button margin`() {
        val width = 1000f
        val height = 1600f
        val density = 2f
        val layout = layout(width = width, height = height, density = density)
        val paneSide = minOf(
            width,
            height * (1f - ClockGeometry.PORTRAIT_SUBTITLE_RESERVE_FRACTION) *
                ClockGeometry.CLOCK_PANE_FRACTION
        )
        val margin = paneSide / 2f - layout.radius - layout.ringStrokeWidth

        assertEquals(32f * density, margin, 0.01f)
    }

    @Test
    fun `the landscape block is centred above the subtitle reserve`() {
        val layout = layout()
        val blockTop = layout.dateY - layout.dateTextSize * 1.2f / 2f
        val blockBottom = layout.periodY + layout.periodTextSize * 1.2f / 2f
        val contentHeight = 1000f * (1f - ClockGeometry.SUBTITLE_RESERVE_FRACTION)

        assertEquals(blockTop, contentHeight - blockBottom, 0.01f)
    }

    @Test
    fun `the patient scale multiplies the text sizes`() {
        val base = layout(
            width = 4000f,
            height = 1200f,
            spDate = 40f,
            spTime = 200f,
            spPeriod = 100f,
            spButton = 40f,
            spHint = 20f
        )
        val scaled = layout(
            width = 4000f,
            height = 1200f,
            uiScale = ClockGeometry.PATIENT_UI_SCALE,
            spDate = 40f * ClockGeometry.PATIENT_UI_SCALE,
            spTime = 200f * ClockGeometry.PATIENT_UI_SCALE,
            spPeriod = 100f * ClockGeometry.PATIENT_UI_SCALE,
            spButton = 40f * ClockGeometry.PATIENT_UI_SCALE,
            spHint = 20f * ClockGeometry.PATIENT_UI_SCALE
        )

        val scale = ClockGeometry.PATIENT_UI_SCALE
        assertEquals(base.dateTextSize * scale, scaled.dateTextSize, 0.01f)
        assertEquals(base.timeTextSize * scale, scaled.timeTextSize, 0.01f)
        assertEquals(base.periodTextSize * scale, scaled.periodTextSize, 0.01f)
        assertEquals(base.buttonTextSize * scale, scaled.buttonTextSize, 0.01f)
        assertEquals(base.hintTextSize * scale, scaled.hintTextSize, 0.01f)
    }

    @Test
    fun `the button keeps a 32 dp margin from the pane at any scale`() {
        // The margin is what stops the rim from crowding the screen edge, so it
        // must not shrink when the patient scale grows.
        val cases = listOf(
            Triple(2560f, 1600f, 2f),
            Triple(1280f, 800f, 1f),
            Triple(4000f, 1200f, 2f)
        )
        for ((width, height, density) in cases) {
            for (uiScale in listOf(1f, ClockGeometry.PATIENT_UI_SCALE)) {
                val layout = layout(
                    width = width,
                    height = height,
                    density = density,
                    uiScale = uiScale
                )
                val paneSide = minOf(width * (1f - ClockGeometry.CLOCK_PANE_FRACTION), height)
                val margin = paneSide / 2f - layout.radius - layout.ringStrokeWidth

                assertEquals(
                    "margin at ${width}x$height @$density x$uiScale",
                    32f * density,
                    margin,
                    0.01f
                )
            }
        }
    }

    @Test
    fun `fit caps are not scaled with the patient scale`() {
        // Huge sp values: only the measured fit caps may decide the size, and
        // they stay put so 1.5x text still lands inside the pane.
        val layout = layout(
            spDate = 1000f,
            spTime = 1000f,
            spPeriod = 1000f,
            uiScale = ClockGeometry.PATIENT_UI_SCALE
        )

        // "Donnerstag, 24. Dezember", "12:59", "nachmittags" at 0.068/0.29/0.147
        // of the 500 px clock pane.
        assertEquals(34f, layout.dateTextSize, 0.01f)
        assertEquals(145f, layout.timeTextSize, 0.01f)
        assertEquals(73.5f, layout.periodTextSize, 0.01f)
    }

    @Test
    fun `the time cap leaves room for a five glyph 12 hour value`() {
        // "12:59" is 3.18 em wide in a bold sans; the cap must cover that wider
        // string, not "6:05", so the time may use at most 0.29 of the pane.
        val narrow = layout(width = 400f, height = 200f, spTime = 1000f)

        assertEquals(100f, narrow.clockCenterX, 0.01f)
        assertEquals(58f, narrow.timeTextSize, 0.01f)
    }

    @Test
    fun `a pane too small for the margin falls back to a tenth of the pane`() {
        // 200 px side: a 32 dp margin at density 2 would be 64 px, so the
        // fallback caps it at 20 px and the button still gets a radius.
        val squeezed = layout(
            width = 400f,
            height = 200f,
            uiScale = ClockGeometry.PATIENT_UI_SCALE
        )

        assertEquals(56f, squeezed.radius, 0.01f)
        assertEquals(68f, squeezed.ringRadius, 0.01f)
        assertTrue(squeezed.radius > 0f)
    }

    @Test
    fun `short views keep the clock block below the top edge`() {
        val layout = layout(height = 200f)

        assertTrue(layout.dateY > layout.dateTextSize * 1.2f / 2f)
        assertEquals(20f, layout.dateTextSize, 0.01f)
        assertEquals(60f, layout.timeTextSize, 0.01f)
        assertEquals(147f, layout.periodY, 0.01f)
    }

    @Test
    fun `the rim is flush with the fill and the whole button shrinks when pressed`() {
        // The rim straddles the fill edge, so its centre sits half a stroke
        // width outside the fill and its inner edge touches it exactly. The
        // stroke width has to come from the layout: it is scaled with the
        // button, and a paint created once at the unscaled width leaves a gap.
        for (uiScale in listOf(1f, ClockGeometry.PATIENT_UI_SCALE)) {
            val layout = layout(uiScale = uiScale)
            val expected = ClockGeometry.RING_STROKE_DP * 2f * uiScale

            assertEquals("stroke width at x$uiScale", expected, layout.ringStrokeWidth, 0.01f)
            assertEquals(
                "inner rim edge at x$uiScale",
                layout.radius,
                layout.ringRadius - layout.ringStrokeWidth / 2f,
                0.01f
            )
        }

        assertEquals(1f, ClockGeometry.pressScale(pressed = false), 0.0001f)
        assertEquals(0.97f, ClockGeometry.pressScale(pressed = true), 0.0001f)

        // Rim and fill scale by the same factor, so the rim stays flush.
        val layout = layout()
        val scale = ClockGeometry.pressScale(pressed = true)
        assertEquals(
            layout.radius * scale,
            layout.ringRadius * scale - layout.ringStrokeWidth * scale / 2f,
            0.01f
        )
    }

    @Test
    fun `baseline centers text on its visual middle`() {
        assertEquals(100f, ClockGeometry.baseline(100f, -10f, 10f), 0.01f)
        assertEquals(105f, ClockGeometry.baseline(100f, -20f, 10f), 0.01f)
    }
}
