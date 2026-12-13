package com.dementia.whatsnext

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the `testCoverage` allowlist in `app/build.gradle.kts`.
 *
 * `testCoverage` reports only the units named in that allowlist, so a pure unit
 * missing from it is silently absent from the report and the percentage stays
 * flatteringly high. That is how `ScreenVisualPolicy`, `NightWindow`,
 * `DisplaySettings`, `AppointmentSummary`, `AdminBreadcrumb`, `AdminPage`,
 * `AdminCrumb` and `mergeEdit` were all tested and still invisible.
 *
 * The rule: a source file that does not `import android.` holds pure logic, so
 * every type it declares belongs in the allowlist. A file that is deliberately
 * left out is named in [notCovered] with the reason, so leaving one out is a
 * visible decision rather than an omission.
 *
 * The rule is a floor, not a ceiling: `AppointmentStore.kt` imports
 * `android.content.Context` and is skipped here, so its entry is still
 * maintained by hand.
 */
class CoverageScopeTest {

    /**
     * Pure sources that are deliberately not covered. Each needs a reason; an
     * unexplained entry is how the allowlist rots again.
     */
    private val notCovered = mapOf(
        "AnalogClock.kt" to "no production caller; only its own test uses it",
        "AppTime.kt" to "the app's clock; production always reads the system clock"
    )

    @Test
    fun `every pure unit is in the coverage allowlist`() {
        val patterns = coveragePatterns()
        assertTrue(
            "could not parse the include list from app/build.gradle.kts",
            patterns.size > 40
        )

        val missing = mutableListOf<String>()
        sourceFiles().forEach { file ->
            if (file.name in notCovered) return@forEach
            val text = file.readText()
            if (ANDROID_IMPORT.containsMatchIn(text)) return@forEach

            requiredNames(file, text).forEach { name ->
                if (patterns.none { it.matches(PACKAGE + name + ".class") }) {
                    missing += "  $name in ${file.name}: add " +
                        "\"com/dementia/whatsnext/$name*.class\""
                }
            }
        }

        assertTrue(
            "These pure units are missing from the testCoverage allowlist in " +
                "app/build.gradle.kts, so the report hides them. Add the patterns, " +
                "or name the file in CoverageScopeTest.notCovered with a reason:\n" +
                missing.joinToString("\n"),
            missing.isEmpty()
        )
    }

    /** A stale entry must not keep excusing a file that was renamed or deleted. */
    @Test
    fun `the deliberately uncovered files still exist`() {
        val names = sourceFiles().map { it.name }.toSet()
        notCovered.keys.forEach { name ->
            assertTrue(
                "$name is listed in CoverageScopeTest.notCovered but no longer " +
                    "exists; remove the entry",
                name in names
            )
        }
    }

    /** Top-level types, plus the file class Kotlin generates for top-level functions. */
    private fun requiredNames(file: File, text: String): List<String> =
        buildSet {
            DECLARATION.findAll(text).forEach { add(it.groupValues[1]) }
            if (TOP_LEVEL_FUNCTION.containsMatchIn(text)) {
                add(file.nameWithoutExtension + "Kt")
            }
        }.toList()

    private fun sourceFiles(): List<File> {
        val directory = findUp(SOURCES)
        return directory.listFiles { file -> file.extension == "kt" }
            ?.sortedBy { it.name }
            ?: throw AssertionError("no Kotlin sources in $directory")
    }

    private fun coveragePatterns(): List<Regex> {
        // Slice before `dependencies` so a later task's includes cannot leak in.
        val block = findUp(GRADLE).readText()
            .substringAfter("val testCoverage")
            .substringBefore("dependencies {")
        return ENTRY.findAll(block).map { glob(it.groupValues[1]) }.toList()
    }

    /** `AdminScreenState*.class` matches literal text, with `*` as the wildcard. */
    private fun glob(pattern: String): Regex =
        Regex(pattern.split("*").joinToString(".*") { Regex.escape(it) })

    /**
     * Gradle runs unit tests with the module directory as the working directory,
     * an IDE may use the repository root; walking up covers both.
     */
    private fun findUp(relativePath: String): File {
        val start = File(System.getProperty("user.dir") ?: ".")
        var dir: File? = start
        while (dir != null) {
            val candidate = File(dir, relativePath)
            if (candidate.exists()) return candidate
            dir = dir.parentFile
        }
        throw AssertionError("$relativePath not found from $start")
    }

    private companion object {
        private const val PACKAGE = "com/dementia/whatsnext/"
        private const val GRADLE = "app/build.gradle.kts"
        private const val SOURCES = "app/src/main/java/com/dementia/whatsnext"

        private val ANDROID_IMPORT = Regex("""(?m)^import android\.""")

        private val ENTRY = Regex("\"(com/dementia/whatsnext/[^\"]+\\.class)\"")

        private val DECLARATION = Regex(
            """(?m)^(?:internal |private |public |abstract |sealed |data |enum |fun )*""" +
                """(?:object|class|interface)\s+(\w+)"""
        )

        private val TOP_LEVEL_FUNCTION =
            Regex("""(?m)^(?:internal |private |public )?fun\s+(?!interface\b)\w+""")
    }
}
