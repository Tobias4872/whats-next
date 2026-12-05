package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppointmentLoadGuardTest {

    @Test
    fun `missing storage is empty`() {
        assertEquals(
            AppointmentLoadResult.Empty,
            parseStoredAppointments(null)
        )
    }

    @Test
    fun `old schema without duration is failed not empty`() {
        val raw = """[{"id":1,"start":"2026-12-03T14:00","title":"Hausarzt"}]"""

        val result = parseStoredAppointments(raw)

        assertTrue(
            "old data must be a parse failure, not an empty list",
            result is AppointmentLoadResult.Failed
        )
    }

    @Test
    fun `malformed data is failed not empty`() {
        val result = parseStoredAppointments("not json")

        assertTrue(
            "malformed data must be a parse failure, not an empty list",
            result is AppointmentLoadResult.Failed
        )
    }

    @Test
    fun `valid storage is successful`() {
        val raw = """[{"id":1,"start":"2026-12-03T14:00","title":"Hausarzt","duration":60}]"""

        val result = parseStoredAppointments(raw)

        assertTrue("valid data must load", result is AppointmentLoadResult.Success)
        assertEquals(
            "Hausarzt",
            (result as AppointmentLoadResult.Success).appointments.single().title
        )
    }
}
