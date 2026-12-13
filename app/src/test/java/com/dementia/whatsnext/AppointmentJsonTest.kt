package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class AppointmentJsonTest {

    @Test
    fun `old schema without duration is rejected`() {
        val raw = """[{"id":1,"start":"2026-12-03T14:00","title":"Hausarzt"}]"""

        val error = runCatching { AppointmentJson.decode(raw) }.exceptionOrNull()

        assertTrue("an appointment without duration must not decode", error != null)
    }

    @Test
    fun `valid appointment round trips`() {
        val appointment = Appointment(
            id = 7L,
            start = LocalDateTime.of(2026, 12, 3, 14, 30),
            title = "Hausarzt",
            durationMinutes = 60
        )

        val decoded = AppointmentJson.decode(
            AppointmentJson.encode(listOf(appointment))
        )

        assertEquals(listOf(appointment), decoded)
    }

    @Test
    fun `old one-time data defaults to once with no exceptions`() {
        val raw = """[{"id":1,"start":"2026-12-03T14:00","title":"Hausarzt","duration":60}]"""

        val decoded = AppointmentJson.decode(raw).single()

        assertEquals(Recurrence.ONCE, decoded.recurrence)
        assertTrue(decoded.excludedDates.isEmpty())
    }

    @Test
    fun `daily and weekly recurrences round trip`() {
        val daily = Appointment(
            id = 1L,
            start = LocalDateTime.of(2026, 12, 3, 8, 0),
            title = "Frühstück",
            durationMinutes = 30,
            recurrence = Recurrence.DAILY
        )
        val weekly = Appointment(
            id = 2L,
            start = LocalDateTime.of(2026, 12, 1, 14, 0),
            title = "Physiotherapie",
            durationMinutes = 60,
            recurrence = Recurrence.WEEKLY,
            excludedDates = setOf(LocalDate.of(2026, 12, 8))
        )

        val decoded = AppointmentJson.decode(
            AppointmentJson.encode(listOf(daily, weekly))
        )

        assertEquals(listOf(daily, weekly), decoded)
    }

    @Test
    fun `spoken template round trips`() {
        val appointment = Appointment(
            id = 8L,
            start = LocalDateTime.of(2026, 12, 3, 18, 0),
            title = "Abendessen",
            durationMinutes = 60,
            spokenTemplate = "\$when gibt es Abendessen."
        )

        val decoded = AppointmentJson.decode(
            AppointmentJson.encode(listOf(appointment))
        )

        assertEquals(listOf(appointment), decoded)
    }

    @Test
    fun `old data without spoken template decodes as null`() {
        val raw = """[{"id":1,"start":"2026-12-03T14:00","title":"Hausarzt","duration":60}]"""

        val decoded = AppointmentJson.decode(raw).single()

        assertEquals(null, decoded.spokenTemplate)
    }

    @Test
    fun `old data without an image choice decodes as null`() {
        val raw = """[{"id":1,"start":"2026-12-03T14:00","title":"Hausarzt","duration":60}]"""

        val decoded = AppointmentJson.decode(raw).single()

        assertEquals(null, decoded.imageId)
    }

    @Test
    fun `image choice round trips`() {
        val appointment = Appointment(
            id = 9L,
            start = LocalDateTime.of(2026, 12, 3, 14, 0),
            title = "Hausarzt",
            durationMinutes = 60,
            imageId = "reading"
        )

        val decoded = AppointmentJson.decode(
            AppointmentJson.encode(listOf(appointment))
        )

        assertEquals(listOf(appointment), decoded)
    }

    @Test
    fun `an unknown image id survives decoding for the screen policy to resolve`() {
        val raw = """[{"id":1,"start":"2026-12-03T14:00","title":"Hausarzt","duration":60,"imageId":"gone"}]"""

        assertEquals("gone", AppointmentJson.decode(raw).single().imageId)
    }

    @Test
    fun `a caregiver photo id round trips`() {
        val appointment = Appointment(
            id = 9L,
            start = LocalDateTime.of(2026, 12, 3, 14, 0),
            title = "Hausarzt",
            durationMinutes = 60,
            imageId = "custom:8f14e45f-ceea-467f-a8f5-6a4b3c2d1e00.webp"
        )

        val decoded = AppointmentJson.decode(
            AppointmentJson.encode(listOf(appointment))
        )

        assertEquals(listOf(appointment), decoded)
    }

    @Test
    fun `unknown recurrence is rejected`() {
        val raw = """[{"id":1,"start":"2026-12-03T14:00","title":"Hausarzt","duration":60,"recurrence":"monthly"}]"""

        val error = runCatching { AppointmentJson.decode(raw) }.exceptionOrNull()

        assertTrue("an unknown recurrence must not decode", error != null)
    }

    @Test
    fun `missing start is rejected`() {
        val raw = """[{"id":1,"title":"Hausarzt","duration":60}]"""

        val error = runCatching { AppointmentJson.decode(raw) }.exceptionOrNull()

        assertTrue("an appointment without start must not decode", error != null)
    }

    @Test
    fun `malformed json is rejected`() {
        val error = runCatching { AppointmentJson.decode("not json") }.exceptionOrNull()

        assertTrue("malformed JSON must not decode", error != null)
    }

    @Test
    fun `empty array is valid`() {
        assertEquals(emptyList<Appointment>(), AppointmentJson.decode("[]"))
    }
}
