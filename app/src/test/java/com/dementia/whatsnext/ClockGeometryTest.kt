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
        spPeriod: Float = 60f
    ) = ClockGeometry.layout(
        width = width,
        height = height,
        density = density,
        lineHeightFactor = lineHeightFactor,
        uiScale = uiScale,
        spDate = spDate,
        spTime = spTime,
        spPeriod = spPeriod
    )

    @Test
    fun `clock text stacks in the left pane and the picture sits in the right one`() {
        val layout = layout()

        assertEquals(250f, layout.clockCenterX, 0.01f)

        assertEquals(30f, layout.dateTextSize, 0.01f)
        assertEquals(145f, layout.timeTextSize, 0.01f)
        assertEquals(60f, layout.periodTextSize, 0.01f)

        // Three lines separated by a 0.035 * height gap, centred on the picture
        // itself, so both panes read as one row.
        assertEquals(302f, layout.dateY, 0.01f)
        assertEquals(442f, layout.timeY, 0.01f)
        assertEquals(600f, layout.periodY, 0.01f)

        // The picture is square, centred in the right pane. The side gap is
        // raised to the picture's vertical gap (260 px) but capped at a quarter
        // of the 500 px pane, so the picture is 250 px wide at x = 625.
        assertEquals(625f, layout.imageLeft, 0.01f)
        assertEquals(250f, layout.imageSide, 0.01f)
        assertEquals(335f, layout.imageTop, 0.01f)
        assertEquals(16f, layout.frameStrokeWidth, 0.01f)
    }

    @Test
    fun `portrait stacks the clock above the picture`() {
        val layout = layout(width = 1000f, height = 1600f)

        assertEquals(500f, layout.clockCenterX, 0.01f)
        assertEquals(186.48f, layout.dateY, 0.01f)
        assertEquals(318f, layout.timeY, 0.01f)
        assertEquals(467.52f, layout.periodY, 0.01f)

        assertEquals(228f, layout.imageLeft, 0.01f)
        assertEquals(544f, layout.imageSide, 0.01f)
        assertEquals(736f, layout.imageTop, 0.01f)

        val clockBottom = layout.periodY + layout.periodTextSize * 1.2f / 2f
        assertTrue(clockBottom < layout.imageTop)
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
    fun `the picture keeps its margin inside the pane`() {
        // Landscape: the side gap is raised to the vertical gap, capped at a
        // quarter of the pane. On this 500 px pane the effective gap is 125 px.
        val layout = layout()
        val paneLeft = 1000f * ClockGeometry.CLOCK_PANE_FRACTION

        assertEquals(125f, layout.imageLeft - paneLeft, 0.01f)

        // Portrait: the picture is height-constrained on a tall pane, so its
        // side gap is already the vertical gap; it must still fit inside the
        // pane above the subtitle reserve.
        val portrait = layout(width = 1000f, height = 1600f)
        val contentHeight = 1600f * (1f - ClockGeometry.PORTRAIT_SUBTITLE_RESERVE_FRACTION)
        assertTrue(portrait.imageTop >= contentHeight / 2f)
        assertTrue(portrait.imageTop + portrait.imageSide <= contentHeight)
    }

    @Test
    fun `the side gap grows to the vertical gap on a tall pane`() {
        // 640 x 736 px content area: at the 32 px base margin the picture would
        // be 576 px wide with an 80 px vertical gap. The side gap becomes that
        // 80 px, so the picture shrinks to 480 px and stays centred.
        val layout = layout(width = 1280f, height = 800f, density = 1f)

        assertEquals(480f, layout.imageSide, 0.01f)
        assertEquals(80f, layout.imageLeft - 640f, 0.01f)
        assertEquals(128f, layout.imageTop, 0.01f)
    }

    @Test
    fun `the landscape clock block is centred on the picture`() {
        val layout = layout()
        val blockTop = layout.dateY - layout.dateTextSize * 1.2f / 2f
        val blockBottom = layout.periodY + layout.periodTextSize * 1.2f / 2f
        val pictureCentre = layout.imageTop + layout.imageSide / 2f

        assertEquals((blockTop + blockBottom) / 2f, pictureCentre, 0.01f)
    }

    @Test
    fun `the picture is centred in its pane`() {
        val landscape = layout()
        val portrait = layout(width = 1000f, height = 1600f)

        // Landscape: the picture is centred in the area above the reserve.
        assertEquals(
            1000f * (1f - ClockGeometry.SUBTITLE_RESERVE_FRACTION) / 2f,
            landscape.imageTop + landscape.imageSide / 2f,
            0.01f
        )
        // Portrait: it is centred in the lower pane (672..1344).
        assertEquals(
            672f + 336f,
            portrait.imageTop + portrait.imageSide / 2f,
            0.01f
        )
    }

    @Test
    fun `the patient scale multiplies the text sizes`() {
        val base = layout(
            width = 4000f,
            height = 1200f,
            spDate = 40f,
            spTime = 200f,
            spPeriod = 100f
        )
        val scaled = layout(
            width = 4000f,
            height = 1200f,
            uiScale = ClockGeometry.PATIENT_UI_SCALE,
            spDate = 40f * ClockGeometry.PATIENT_UI_SCALE,
            spTime = 200f * ClockGeometry.PATIENT_UI_SCALE,
            spPeriod = 100f * ClockGeometry.PATIENT_UI_SCALE
        )

        val scale = ClockGeometry.PATIENT_UI_SCALE
        assertEquals(base.dateTextSize * scale, scaled.dateTextSize, 0.01f)
        assertEquals(base.timeTextSize * scale, scaled.timeTextSize, 0.01f)
        assertEquals(base.periodTextSize * scale, scaled.periodTextSize, 0.01f)
    }

    @Test
    fun `the picture keeps a 32 dp margin from the pane at any scale`() {
        // The margin is what stops the frame from crowding the screen edge, so
        // it must not shrink when the patient scale grows.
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
                val paneWidth = width * (1f - ClockGeometry.CLOCK_PANE_FRACTION)
                val paneSide = minOf(paneWidth, height)
                val margin = minOf(32f * density, paneSide * 0.10f)
                val contentBottom =
                    height * (1f - ClockGeometry.SUBTITLE_RESERVE_FRACTION)

                assertTrue(
                    "horizontal margin at ${width}x$height @$density x$uiScale",
                    layout.imageLeft - width * ClockGeometry.CLOCK_PANE_FRACTION >= margin - 0.01f
                )
                assertTrue(
                    "picture fits its pane at ${width}x$height @$density x$uiScale",
                    layout.imageSide <= paneSide - 2f * margin + 0.01f
                )
                assertTrue(
                    "picture stays above the reserve at " +
                        "${width}x$height @$density x$uiScale",
                    layout.imageTop + layout.imageSide <= contentBottom + 0.01f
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
        // fallback caps it at 20 px and the picture still gets a size.
        val squeezed = layout(
            width = 400f,
            height = 200f,
            uiScale = ClockGeometry.PATIENT_UI_SCALE
        )

        assertEquals(160f, squeezed.imageSide, 0.01f)
        assertEquals(24f, squeezed.frameStrokeWidth, 0.01f)
        assertTrue(squeezed.imageSide > 0f)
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
    fun `the frame straddles the picture edge and shrinks with it when pressed`() {
        // The stroke width has to come from the layout: it is scaled with the
        // picture, and a paint created once at the unscaled width would leave
        // the frame detached from the image edge.
        for (uiScale in listOf(1f, ClockGeometry.PATIENT_UI_SCALE)) {
            val layout = layout(uiScale = uiScale)
            val expected = ClockGeometry.FRAME_STROKE_DP * 2f * uiScale

            assertEquals("stroke width at x$uiScale", expected, layout.frameStrokeWidth, 0.01f)
        }

        assertEquals(1f, ClockGeometry.pressScale(pressed = false), 0.0001f)
        assertEquals(0.97f, ClockGeometry.pressScale(pressed = true), 0.0001f)
    }

    @Test
    fun `baseline centers text on its visual middle`() {
        assertEquals(100f, ClockGeometry.baseline(100f, -10f, 10f), 0.01f)
        assertEquals(105f, ClockGeometry.baseline(100f, -20f, 10f), 0.01f)
    }
}
