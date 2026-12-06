package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Test

class SpokenTemplatesTest {

    private val sample = SpokenTemplates(
        salutation = "salutation",
        date = "date",
        time = "time",
        appointment = "appointment",
        noMoreToday = "no-more-today",
        noToday = "no-today",
        unavailable = "unavailable"
    )

    @Test
    fun `every key reads its own property`() {
        val expected = mapOf(
            SpokenTemplateKey.SALUTATION to "salutation",
            SpokenTemplateKey.DATE to "date",
            SpokenTemplateKey.TIME to "time",
            SpokenTemplateKey.APPOINTMENT to "appointment",
            SpokenTemplateKey.NO_MORE_TODAY to "no-more-today",
            SpokenTemplateKey.NO_TODAY to "no-today",
            SpokenTemplateKey.UNAVAILABLE to "unavailable"
        )

        assertEquals(SpokenTemplateKey.entries.toSet(), expected.keys)
        expected.forEach { (key, value) ->
            assertEquals("value for $key", value, sample.value(key))
        }
    }

    @Test
    fun `with changes only the selected sentence`() {
        SpokenTemplateKey.entries.forEach { key ->
            val updated = sample.with(key, "changed")

            assertEquals("changed", updated.value(key))
            SpokenTemplateKey.entries
                .filterNot { it == key }
                .forEach { other ->
                    assertEquals(
                        "unrelated value for $other after changing $key",
                        sample.value(other),
                        updated.value(other)
                    )
                }
        }
    }

    @Test
    fun `storage keys are stable and unique`() {
        val expected = mapOf(
            SpokenTemplateKey.SALUTATION to "spoken_salutation",
            SpokenTemplateKey.DATE to "spoken_date",
            SpokenTemplateKey.TIME to "spoken_time",
            SpokenTemplateKey.APPOINTMENT to "spoken_appointment",
            SpokenTemplateKey.NO_MORE_TODAY to "spoken_no_more_today",
            SpokenTemplateKey.NO_TODAY to "spoken_no_today",
            SpokenTemplateKey.UNAVAILABLE to "spoken_unavailable"
        )

        assertEquals(7, SpokenTemplateKey.entries.size)
        assertEquals(
            expected,
            SpokenTemplateKey.entries.associate { it to it.storageKey }
        )
    }
}
