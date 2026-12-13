package com.dementia.whatsnext

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenVisualPolicyTest {

    private fun appointment(
        imageId: String? = null,
        start: LocalDateTime = LocalDateTime.of(2026, 12, 5, 18, 0)
    ): Appointment = Appointment(
        start = start,
        title = "Hausarzt",
        durationMinutes = 60,
        imageId = imageId
    )

    private fun plan(
        appointment: Appointment?,
        hadAppointmentsToday: Boolean = appointment != null,
        now: LocalDateTime = LocalDateTime.of(2026, 12, 5, 12, 0),
        whenKind: AppointmentWhen = AppointmentWhen.AT
    ): AnnouncementPlan {
        val planned = appointment?.let {
            PlannedAppointment(it, whenKind, it.start)
        }
        return AnnouncementPlan(
            now = now.atZone(ZoneId.systemDefault()),
            appointment = planned,
            hadAppointmentsToday = hadAppointmentsToday
        )
    }

    @Test
    fun `an appointment with its own picture wins`() {
        val imageId = ScreenVisualPolicy.resolve(
            plan = plan(appointment(imageId = "reading")),
            loadFailed = false,
            defaultImageId = "sing"
        )

        assertEquals("reading", imageId)
    }

    @Test
    fun `an appointment without a picture uses the caregiver default`() {
        val imageId = ScreenVisualPolicy.resolve(
            plan = plan(appointment()),
            loadFailed = false,
            defaultImageId = "sing"
        )

        assertEquals("sing", imageId)
    }

    @Test
    fun `an unknown appointment picture falls back to the default`() {
        val imageId = ScreenVisualPolicy.resolve(
            plan = plan(appointment(imageId = "gone")),
            loadFailed = false,
            defaultImageId = "reading"
        )

        assertEquals("reading", imageId)
    }

    @Test
    fun `an unknown default picture falls back to the catalog default`() {
        val imageId = ScreenVisualPolicy.resolve(
            plan = plan(null, hadAppointmentsToday = false),
            loadFailed = false,
            defaultImageId = "gone"
        )

        assertEquals(ButtonImageCatalog.DEFAULT_ID, imageId)
    }

    @Test
    fun `no relevant appointment shows the default picture`() {
        val imageId = ScreenVisualPolicy.resolve(
            plan = plan(null, hadAppointmentsToday = true),
            loadFailed = false,
            defaultImageId = "calendar"
        )

        assertEquals("calendar", imageId)
    }

    @Test
    fun `unreadable appointments keep the default picture`() {
        val imageId = ScreenVisualPolicy.resolve(
            plan = plan(appointment(imageId = "reading")),
            loadFailed = true,
            defaultImageId = "calendar"
        )

        assertEquals("calendar", imageId)
    }

    @Test
    fun `the evening picture appears from 18 00 when nothing is left today`() {
        val imageId = ScreenVisualPolicy.resolve(
            plan = plan(
                appointment = null,
                hadAppointmentsToday = true,
                now = LocalDateTime.of(2026, 12, 5, 19, 0)
            ),
            loadFailed = false,
            defaultImageId = "sing"
        )

        assertEquals(ButtonImageCatalog.NIGHT_ID, imageId)
    }

    @Test
    fun `an evening without any appointment also shows the evening picture`() {
        val imageId = ScreenVisualPolicy.resolve(
            plan = plan(
                appointment = null,
                hadAppointmentsToday = false,
                now = LocalDateTime.of(2026, 12, 5, 19, 0)
            ),
            loadFailed = false,
            defaultImageId = "calendar"
        )

        assertEquals(ButtonImageCatalog.NIGHT_ID, imageId)
    }

    @Test
    fun `the evening picture wins over tomorrow's preview`() {
        val imageId = ScreenVisualPolicy.resolve(
            plan = plan(
                appointment = appointment(
                    imageId = "hair_dresser",
                    start = LocalDateTime.of(2026, 12, 6, 9, 0)
                ),
                now = LocalDateTime.of(2026, 12, 5, 19, 0),
                whenKind = AppointmentWhen.TOMORROW
            ),
            loadFailed = false,
            defaultImageId = "calendar"
        )

        assertEquals(ButtonImageCatalog.NIGHT_ID, imageId)
    }

    @Test
    fun `an appointment later today still wins in the evening`() {
        val imageId = ScreenVisualPolicy.resolve(
            plan = plan(
                appointment = appointment(
                    imageId = "reading",
                    start = LocalDateTime.of(2026, 12, 5, 19, 30)
                ),
                now = LocalDateTime.of(2026, 12, 5, 19, 0)
            ),
            loadFailed = false,
            defaultImageId = "calendar"
        )

        assertEquals("reading", imageId)
    }

    @Test
    fun `before 18 00 nothing relevant keeps the default picture`() {
        val imageId = ScreenVisualPolicy.resolve(
            plan = plan(
                appointment = null,
                hadAppointmentsToday = false,
                now = LocalDateTime.of(2026, 12, 5, 17, 59)
            ),
            loadFailed = false,
            defaultImageId = "calendar"
        )

        assertEquals("calendar", imageId)
    }

    @Test
    fun `after midnight an appointment shows its picture again`() {
        val imageId = ScreenVisualPolicy.resolve(
            plan = plan(
                appointment = appointment(
                    imageId = "breakfast",
                    start = LocalDateTime.of(2026, 12, 6, 9, 0)
                ),
                now = LocalDateTime.of(2026, 12, 6, 0, 30)
            ),
            loadFailed = false,
            defaultImageId = "calendar"
        )

        assertEquals("breakfast", imageId)
    }

    @Test
    fun `after midnight without an appointment shows the default picture`() {
        val imageId = ScreenVisualPolicy.resolve(
            plan = plan(
                appointment = null,
                hadAppointmentsToday = false,
                now = LocalDateTime.of(2026, 12, 6, 0, 30)
            ),
            loadFailed = false,
            defaultImageId = "calendar"
        )

        assertEquals("calendar", imageId)
    }

    @Test
    fun `unreadable appointments keep the default picture in the evening`() {
        val imageId = ScreenVisualPolicy.resolve(
            plan = plan(
                appointment = null,
                hadAppointmentsToday = false,
                now = LocalDateTime.of(2026, 12, 5, 19, 0)
            ),
            loadFailed = true,
            defaultImageId = "sing"
        )

        assertEquals("sing", imageId)
    }

    @Test
    fun `a caregiver photo on the appointment wins over the default`() {
        val custom = "custom:8f14e45f-ceea-467f-a8f5-6a4b3c2d1e00.webp"
        val imageId = ScreenVisualPolicy.resolve(
            plan = plan(appointment(imageId = custom)),
            loadFailed = false,
            defaultImageId = "sing"
        )

        assertEquals(custom, imageId)
    }

    @Test
    fun `a caregiver photo as the default is kept`() {
        val custom = "custom:8f14e45f-ceea-467f-a8f5-6a4b3c2d1e00.webp"
        val imageId = ScreenVisualPolicy.resolve(
            plan = plan(null, hadAppointmentsToday = false),
            loadFailed = false,
            defaultImageId = custom
        )

        assertEquals(custom, imageId)
    }

    @Test
    fun `a malformed custom id falls back to the default`() {
        val imageId = ScreenVisualPolicy.resolve(
            plan = plan(appointment(imageId = "custom:../secret.webp")),
            loadFailed = false,
            defaultImageId = "reading"
        )

        assertEquals("reading", imageId)
    }
}
