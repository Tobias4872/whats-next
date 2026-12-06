package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class AdminPresentationTest {

    private fun appointment(
        id: Long = 0L,
        start: LocalDateTime,
        title: String = "Test",
        duration: Int = 60,
        recurrence: Recurrence = Recurrence.ONCE,
        excluded: Set<LocalDate> = emptySet()
    ): Appointment = Appointment(
        id = id,
        start = start,
        title = title,
        durationMinutes = duration,
        recurrence = recurrence,
        excludedDates = excluded
    )

    @Test
    fun `list order puts recurring first and sorts each group`() {
        val dailyLate = appointment(
            start = LocalDateTime.of(2026, 12, 1, 9, 0),
            recurrence = Recurrence.DAILY,
            title = "B"
        )
        val weeklyEarly = appointment(
            start = LocalDateTime.of(2026, 12, 7, 8, 0),
            recurrence = Recurrence.WEEKLY,
            title = "A"
        )
        val onceLate = appointment(
            start = LocalDateTime.of(2026, 12, 10, 12, 0),
            title = "OnceLate"
        )
        val onceEarly = appointment(
            start = LocalDateTime.of(2026, 12, 2, 7, 0),
            title = "OnceEarly"
        )

        val ordered = AppointmentListOrder.forDisplay(
            listOf(onceLate, dailyLate, onceEarly, weeklyEarly)
        )

        assertEquals(listOf(weeklyEarly, dailyLate, onceEarly, onceLate), ordered)
    }

    @Test
    fun `schedule labels cover once daily and weekly`() {
        val once = appointment(
            start = LocalDateTime.of(2026, 12, 3, 14, 0),
            title = "Hausarzt"
        )
        val daily = appointment(
            start = LocalDateTime.of(2026, 12, 1, 8, 0),
            title = "Frühstück",
            duration = 30,
            recurrence = Recurrence.DAILY
        )
        val weekly = appointment(
            start = LocalDateTime.of(2026, 12, 7, 14, 0),
            title = "Physiotherapie",
            recurrence = Recurrence.WEEKLY
        )

        assertEquals("Donnerstag, 3. Dezember 2026", AppointmentLabels.dateLabel(once.start.toLocalDate()))
        assertEquals("14:00", AppointmentLabels.timeLabel(once.start.toLocalTime()))
        assertEquals(
            "Donnerstag, 3. Dezember 2026, 14:00–15:00 — Hausarzt",
            AppointmentLabels.scheduleLabel(once)
        )
        assertEquals("Täglich, 08:00–08:30 — Frühstück", AppointmentLabels.scheduleLabel(daily))
        assertEquals(
            "Jeden Montag, 14:00–15:00 — Physiotherapie",
            AppointmentLabels.scheduleLabel(weekly)
        )
    }

    @Test
    fun `delete labels distinguish series from one-time`() {
        val once = appointment(
            start = LocalDateTime.of(2026, 12, 3, 14, 0),
            title = "Hausarzt"
        )
        val series = appointment(
            start = LocalDateTime.of(2026, 12, 7, 14, 0),
            title = "Physiotherapie",
            recurrence = Recurrence.WEEKLY
        )

        assertEquals("Termin löschen?", AppointmentLabels.deleteTitle(once))
        assertEquals("Hausarzt", AppointmentLabels.deleteMessage(once))
        assertEquals("Terminserie löschen?", AppointmentLabels.deleteTitle(series))
        assertTrue(AppointmentLabels.deleteMessage(series).contains("Alle Termine dieser Serie"))
    }

    @Test
    fun `exception badge and description`() {
        assertNull(AppointmentLabels.exceptionBadge(0))
        assertEquals("1", AppointmentLabels.exceptionBadge(1))
        assertEquals("9", AppointmentLabels.exceptionBadge(9))
        assertEquals("9+", AppointmentLabels.exceptionBadge(10))
        assertEquals("Ausnahmen verwalten", AppointmentLabels.exceptionDescription(0))
        assertEquals(
            "Ausnahmen verwalten, 2 gesetzt",
            AppointmentLabels.exceptionDescription(2)
        )

        val once = appointment(
            start = LocalDateTime.of(2026, 12, 1, 9, 0),
            recurrence = Recurrence.ONCE
        )
        val series = appointment(
            start = LocalDateTime.of(2026, 12, 7, 9, 0),
            recurrence = Recurrence.WEEKLY,
            excluded = setOf(LocalDate.of(2026, 12, 14))
        )
        assertEquals(
            "Ausnahmen nur für wiederkehrende Termine",
            AppointmentLabels.exceptionDescription(once)
        )
        assertEquals(
            "Ausnahmen verwalten, 1 gesetzt",
            AppointmentLabels.exceptionDescription(series)
        )
    }

    @Test
    fun `duration choices keep the fixed list and append legacy values`() {
        assertEquals(DurationChoices.fixed, DurationChoices.forExisting(null))
        assertEquals(3, DurationChoices.selectedIndex(null))

        val legacy = appointment(
            start = LocalDateTime.of(2026, 12, 3, 14, 0),
            duration = 20
        )
        assertEquals(listOf(15, 20, 30, 45, 60, 90, 120), DurationChoices.forExisting(legacy))
        assertEquals(1, DurationChoices.selectedIndex(legacy))

        val unusual = appointment(
            start = LocalDateTime.of(2026, 12, 3, 14, 0),
            duration = 200
        )
        assertEquals(listOf(15, 30, 45, 60, 90, 120, 200), DurationChoices.forExisting(unusual))
        assertEquals(6, DurationChoices.selectedIndex(unusual))
    }

    @Test
    fun `duration choices leave a standard duration unchanged`() {
        val standard = appointment(
            start = LocalDateTime.of(2026, 12, 3, 14, 0),
            duration = 60
        )

        assertEquals(DurationChoices.fixed, DurationChoices.forExisting(standard))
        assertEquals(3, DurationChoices.selectedIndex(standard))
    }

    @Test
    fun `new appointment starts at the next full hour`() {
        assertEquals(
            LocalDateTime.of(2026, 12, 3, 11, 0),
            AppointmentDefaults.newAppointmentStart(
                LocalDateTime.of(2026, 12, 3, 10, 5, 30, 123_000_000)
            )
        )
        assertEquals(
            LocalDateTime.of(2026, 12, 4, 0, 0),
            AppointmentDefaults.newAppointmentStart(
                LocalDateTime.of(2026, 12, 3, 23, 30)
            )
        )
    }

    @Test
    fun `past warning only for one-time appointments outside the now window`() {
        val start = LocalDateTime.of(2026, 12, 3, 14, 0)

        assertFalse(
            AppointmentValidation.needsPastWarning(
                Recurrence.ONCE,
                start,
                60,
                LocalDateTime.of(2026, 12, 3, 14, 14)
            )
        )
        assertTrue(
            AppointmentValidation.needsPastWarning(
                Recurrence.ONCE,
                start,
                60,
                LocalDateTime.of(2026, 12, 3, 14, 15)
            )
        )
        assertFalse(
            AppointmentValidation.needsPastWarning(
                Recurrence.DAILY,
                start,
                60,
                LocalDateTime.of(2026, 12, 3, 20, 0)
            )
        )
    }

    @Test
    fun `appointment summary counts each recurrence and uses singular forms`() {
        val items = listOf(
            appointment(
                start = LocalDateTime.of(2026, 12, 1, 9, 0),
                recurrence = Recurrence.ONCE
            ),
            appointment(
                start = LocalDateTime.of(2026, 12, 1, 10, 0),
                recurrence = Recurrence.DAILY
            ),
            appointment(
                start = LocalDateTime.of(2026, 12, 7, 11, 0),
                recurrence = Recurrence.WEEKLY
            ),
            appointment(
                start = LocalDateTime.of(2026, 12, 8, 12, 0),
                recurrence = Recurrence.WEEKLY
            )
        )

        assertEquals(
            "1 einmaliger Termin, 1 täglicher Termin, 2 wöchentliche Termine",
            AppointmentSummary.text(items)
        )
    }

    @Test
    fun `appointment summary reports empty and zero categories`() {
        assertEquals("Keine Termine", AppointmentSummary.text(emptyList()))

        val once = listOf(
            appointment(
                start = LocalDateTime.of(2026, 12, 1, 9, 0),
                recurrence = Recurrence.ONCE
            )
        )
        assertEquals(
            "1 einmaliger Termin, 0 tägliche Termine, 0 wöchentliche Termine",
            AppointmentSummary.text(once)
        )
    }

    @Test
    fun `admin screen state disables adding only on load failure`() {
        val success = AdminScreenState.from(AppointmentLoadResult.Success(emptyList()))
        assertTrue(success.canAdd)
        assertNull(success.error)

        val empty = AdminScreenState.from(AppointmentLoadResult.Empty)
        assertTrue(empty.canAdd)
        assertNull(empty.error)

        val failed = AdminScreenState.from(AppointmentLoadResult.Failed("broken"))
        assertFalse(failed.canAdd)
        assertEquals("broken", failed.error)
    }

    @Test
    fun `kiosk button state depends on owner and disabled flag`() {
        assertEquals(KioskUiMode.HIDDEN, KioskUiState.from(false, false))
        assertEquals(KioskUiMode.HIDDEN, KioskUiState.from(false, true))
        assertEquals(KioskUiMode.SHOW_REENABLE, KioskUiState.from(true, true))
        assertEquals(KioskUiMode.SHOW_END, KioskUiState.from(true, false))
    }

    @Test
    fun `breadcrumb trails follow the page hierarchy`() {
        assertEquals(
            listOf(AdminCrumb.HOME, AdminCrumb.SETTINGS),
            AdminBreadcrumb.trail(AdminPage.SETTINGS)
        )
        assertEquals(
            listOf(AdminCrumb.HOME, AdminCrumb.SETTINGS, AdminCrumb.APPOINTMENTS),
            AdminBreadcrumb.trail(AdminPage.APPOINTMENTS)
        )
        assertEquals(
            listOf(AdminCrumb.HOME, AdminCrumb.SETTINGS, AdminCrumb.SPOKEN_TEXT),
            AdminBreadcrumb.trail(AdminPage.SPOKEN_TEXT)
        )

        AdminPage.entries.forEach { page ->
            val trail = AdminBreadcrumb.trail(page)
            assertEquals(AdminCrumb.HOME, trail.first())
            assertEquals(AdminCrumb.valueOf(page.name), trail.last())
        }
    }

    @Test
    fun `recurring appointments at the same time are ordered by title`() {
        val b = appointment(
            start = LocalDateTime.of(2026, 12, 7, 9, 0),
            title = "B",
            recurrence = Recurrence.DAILY
        )
        val a = appointment(
            start = LocalDateTime.of(2026, 12, 7, 9, 0),
            title = "A",
            recurrence = Recurrence.WEEKLY
        )

        assertEquals(listOf(a, b), AppointmentListOrder.forDisplay(listOf(b, a)))
    }
}
