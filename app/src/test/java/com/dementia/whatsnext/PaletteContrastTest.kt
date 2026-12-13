package com.dementia.whatsnext

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contrast floors for the patient-facing palette.
 *
 * The picture has to be found and read by someone with reduced contrast
 * sensitivity, so its floors are asserted against the real `colors.xml` rather
 * than remembered. Two WCAG thresholds matter here:
 *
 *   3:1    a shape must be distinguishable from what is behind it (non-text)
 *   4.5:1  text must be readable at normal size
 *
 * A colour may change; failing one of these may not. The 1.4:1 floor is local,
 * not WCAG: it is the smallest step between resting and pressed that still
 * reads as a change on a wide frame.
 */
class PaletteContrastTest {

    private data class Rgb(val red: Int, val green: Int, val blue: Int) {
        fun luminance(): Double {
            fun channel(value: Int): Double {
                val c = value / 255.0
                return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
            }
            return 0.2126 * channel(red) + 0.7152 * channel(green) + 0.0722 * channel(blue)
        }
    }

    private val palette: Map<String, Rgb> by lazy { readPalette() }

    @Test
    fun `the clock text keeps its floors`() {
        assertContrast("day_foreground", "day_background", 7.0)
        assertContrast("night_foreground", "night_background", 7.0)
        assertContrast("day_muted", "day_background", 4.5)
        assertContrast("night_muted", "night_background", 4.5)
    }

    /**
     * Every bundled picture carries its own frame set. A new picture whose
     * colours miss these floors fails here rather than on the tablet.
     */
    @Test
    fun `every picture frame keeps its contrast floors`() {
        val pictures = listOf(
            "calendar",
            "breakfast",
            "lunch",
            "dinner",
            "cake_and_coffee",
            "reading",
            "sing",
            "footcare",
            "hair_dresser",
            "night_calendar",
            "custom_picture"
        )
        pictures.forEach { picture ->
            assertContrast("${picture}_frame_day", "day_background", 3.0)
            assertContrast("${picture}_frame_day_pressed", "day_background", 3.0)
            assertContrast("${picture}_frame_night", "night_background", 3.0)
            assertContrast("${picture}_frame_night_pressed", "night_background", 3.0)
            assertContrast("${picture}_frame_day_pressed", "${picture}_frame_day", 1.4)
            assertContrast("${picture}_frame_night_pressed", "${picture}_frame_night", 1.4)
            assertTrue(
                "$picture day press must lighten the frame",
                luminance("${picture}_frame_day_pressed") > luminance("${picture}_frame_day")
            )
            assertTrue(
                "$picture night press must brighten the frame",
                luminance("${picture}_frame_night_pressed") > luminance("${picture}_frame_night")
            )
        }
    }

    /** Caregiver-screen validation text, not a patient-facing element. */
    @Test
    fun `the caregiver warnings stay readable`() {
        assertContrast("warning", "day_background", 4.5)
    }

    @Test
    fun `the caregiver back button stays readable`() {
        assertContrast("accent", "day_background", 4.5)
        assertContrast("accent", "back_button_pressed_fill", 4.5)
    }

    private fun assertContrast(foreground: String, background: String, atLeast: Double) {
        val ratio = contrast(foreground, background)
        assertTrue(
            "$foreground on $background is %.2f:1, needs %.1f:1".format(ratio, atLeast),
            ratio >= atLeast
        )
    }

    private fun luminance(name: String): Double =
        (palette[name] ?: throw AssertionError("colors.xml has no colour named $name")).luminance()

    private fun contrast(first: String, second: String): Double {
        val a = palette[first] ?: throw AssertionError("colors.xml has no colour named $first")
        val b = palette[second] ?: throw AssertionError("colors.xml has no colour named $second")
        val la = a.luminance()
        val lb = b.luminance()
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun readPalette(): Map<String, Rgb> {
        val text = colorsXml().readText()
        val entry = Regex("""<color name="([A-Za-z0-9_]+)">#([0-9A-Fa-f]{6})</color>""")
        return entry.findAll(text).associate { match ->
            val hex = match.groupValues[2]
            match.groupValues[1] to Rgb(
                red = hex.substring(0, 2).toInt(16),
                green = hex.substring(2, 4).toInt(16),
                blue = hex.substring(4, 6).toInt(16)
            )
        }
    }

    /**
     * Gradle runs unit tests with the module directory as the working directory,
     * an IDE may use the repository root; walking up covers both.
     */
    private fun colorsXml(): File {
        val start = File(System.getProperty("user.dir") ?: ".")
        var dir: File? = start
        while (dir != null) {
            for (path in listOf("src/main/res/values/colors.xml", "app/src/main/res/values/colors.xml")) {
                val candidate = File(dir, path)
                if (candidate.isFile) return candidate
            }
            dir = dir.parentFile
        }
        throw AssertionError("colors.xml not found from $start")
    }
}
