package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class ResourceParityTest {

    @Test
    fun `german and english resources define the same keys and format arguments`() {
        val german = resources("src/main/res/values/strings.xml")
        val english = resources("src/main/res/values-en/strings.xml")

        assertEquals(german.keys, english.keys)
        german.keys.forEach { key ->
            assertEquals("format arguments for $key", german[key], english[key])
        }
    }

    private fun resources(path: String): Map<String, List<String>> {
        val file = listOf(File(path), File("app/$path")).firstOrNull { it.exists() }
            ?: error("resource file not found: $path")
        val document = DocumentBuilderFactory.newInstance()
            .newDocumentBuilder()
            .parse(file)
        val result = mutableMapOf<String, List<String>>()
        val strings = document.getElementsByTagName("string")
        for (index in 0 until strings.length) {
            val element = strings.item(index) as Element
            result[element.getAttribute("name")] = formatArguments(element.textContent)
        }
        return result
    }

    private fun formatArguments(value: String): List<String> =
        Regex("""%(\d+\$)?[sd%]""")
            .findAll(value)
            .map { it.value }
            .sorted()
            .toList()
}
