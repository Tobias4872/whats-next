package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpokenTemplateEngineTest {

    @Test
    fun `known placeholders are replaced`() {
        val text = SpokenTemplateEngine.render(
            "At \$when, \$title.",
            mapOf("when" to "six in the evening", "title" to "dinner is served")
        )

        assertEquals("At six in the evening, dinner is served.", text)
    }

    @Test
    fun `double dollar is a literal dollar sign`() {
        assertEquals("Cost \$5.", SpokenTemplateEngine.render("Cost \$\$5.", emptyMap()))
    }

    @Test
    fun `unknown placeholders are rejected`() {
        assertEquals(setOf("name"), SpokenTemplateEngine.unknownPlaceholders("Hello \$name."))
        assertFalse(SpokenTemplateEngine.isValid("Hello \$name."))
    }

    @Test
    fun `known placeholders are valid`() {
        assertTrue(SpokenTemplateEngine.isValid("\$when \$title."))
        assertTrue(SpokenTemplateEngine.isValid("No placeholders here."))
    }

    @Test
    fun `missing values do not leak the placeholder`() {
        assertEquals("Hello .", SpokenTemplateEngine.render("Hello \$title.", emptyMap()))
    }

    @Test
    fun `long templates are rejected`() {
        val tooLong = "a".repeat(SpokenTemplateEngine.MAX_TEMPLATE_CHARS + 1)
        assertFalse(SpokenTemplateEngine.isValid(tooLong))
    }
}
