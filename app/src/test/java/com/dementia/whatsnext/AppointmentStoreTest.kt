package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class AppointmentStoreTest {

    private class FakePersistence(
        var raw: String? = null,
        var failWrites: Boolean = false,
        var failClears: Boolean = false
    ) : AppointmentPersistence {
        var writeCount = 0

        override fun read(): String? = raw

        override fun write(raw: String): Boolean {
            // SharedPreferences updates memory before the disk write.
            this.raw = raw
            writeCount++
            return !failWrites
        }

        override fun clear(): Boolean {
            raw = null
            return !failClears
        }
    }

    private fun once(
        id: Long = 0L,
        title: String = "Hausarzt",
        start: LocalDateTime = LocalDateTime.of(2026, 12, 3, 14, 0)
    ): Appointment = Appointment(
        id = id,
        start = start,
        title = title,
        durationMinutes = 60
    )

    private fun daily(
        id: Long = 0L,
        title: String = "Frühstück",
        start: LocalDateTime = LocalDateTime.of(2026, 12, 1, 8, 0),
        excluded: Set<LocalDate> = emptySet()
    ): Appointment = Appointment(
        id = id,
        start = start,
        title = title,
        durationMinutes = 30,
        recurrence = Recurrence.DAILY,
        excludedDates = excluded
    )

    @Test
    fun `empty storage loads empty`() {
        assertEquals(AppointmentLoadResult.Empty, AppointmentStore(FakePersistence()).load())
    }

    @Test
    fun `add assigns ids and persists`() {
        val fake = FakePersistence()
        val store = AppointmentStore(fake)

        val first = store.add(once(title = "A"))
        val second = store.add(once(title = "B"))

        assertEquals(1L, first.id)
        assertEquals(2L, second.id)
        val loaded = store.load() as AppointmentLoadResult.Success
        assertEquals(listOf("A", "B"), loaded.appointments.map { it.title })
    }

    @Test
    fun `delete persists`() {
        val store = AppointmentStore(FakePersistence())
        val first = store.add(once(title = "A"))
        store.add(once(title = "B"))

        store.delete(first.id)

        val loaded = store.load() as AppointmentLoadResult.Success
        assertEquals(listOf("B"), loaded.appointments.map { it.title })
    }

    @Test
    fun `update keeps id and skipped dates`() {
        val excluded = setOf(LocalDate.of(2026, 12, 8))
        val store = AppointmentStore(FakePersistence())
        val stored = store.add(daily(excluded = excluded))

        store.update(
            daily(
                id = stored.id,
                start = LocalDateTime.of(2026, 12, 2, 9, 0)
            )
        )

        val loaded = store.load() as AppointmentLoadResult.Success
        val updated = loaded.appointments.single()
        assertEquals(stored.id, updated.id)
        assertEquals(LocalDateTime.of(2026, 12, 2, 9, 0), updated.start)
        assertEquals(excluded, updated.excludedDates)
    }

    @Test
    fun `rejected exception does not write`() {
        val fake = FakePersistence()
        val store = AppointmentStore(fake)
        val stored = store.add(once())
        fake.writeCount = 0

        assertThrows(IllegalStateException::class.java) {
            store.addException(stored.id, LocalDate.of(2026, 12, 3))
        }

        assertEquals(0, fake.writeCount)
    }

    @Test
    fun `write failure restores previous data and throws`() {
        val fake = FakePersistence()
        val store = AppointmentStore(fake)
        store.add(once(title = "A"))
        val previous = fake.raw

        fake.failWrites = true

        assertThrows(AppointmentWriteException::class.java) {
            store.add(once(title = "B"))
        }

        assertEquals(previous, fake.raw)
        val loaded = store.load() as AppointmentLoadResult.Success
        assertEquals(listOf("A"), loaded.appointments.map { it.title })
    }

    @Test
    fun `a write failure on empty storage leaves nothing stored`() {
        val fake = FakePersistence(failWrites = true)
        val store = AppointmentStore(fake)

        assertThrows(AppointmentWriteException::class.java) {
            store.add(once())
        }

        // Nothing was stored before, so the restore has nothing to put back.
        assertEquals(null, fake.raw)
        assertEquals(AppointmentLoadResult.Empty, store.load())
    }

    @Test
    fun `clear failure restores previous data and throws`() {
        val fake = FakePersistence(raw = "not json", failClears = true)
        val store = AppointmentStore(fake)

        assertThrows(AppointmentWriteException::class.java) { store.clear() }

        assertEquals("not json", fake.raw)
        assertTrue(store.load() is AppointmentLoadResult.Failed)
    }

    @Test
    fun `unreadable data is never overwritten`() {
        val fake = FakePersistence(raw = "not json")
        val store = AppointmentStore(fake)

        // The dedicated type is what lets the editor keep the draft and offer
        // the reset instead of treating this like a rejected change.
        assertThrows(AppointmentUnreadableException::class.java) {
            store.add(once())
        }
        assertThrows(AppointmentUnreadableException::class.java) {
            store.update(once(id = 1))
        }

        assertEquals(0, fake.writeCount)
        assertEquals("not json", fake.raw)
    }

    @Test
    fun `find returns the matching appointment`() {
        val store = AppointmentStore(FakePersistence())
        val first = store.add(once(title = "A"))
        store.add(once(title = "B"))

        assertEquals("A", store.find(first.id)?.title)
        assertEquals(null, store.find(999L))
    }

    @Test
    fun `find returns null for an unknown id or unreadable data`() {
        assertEquals(null, AppointmentStore(FakePersistence()).find(42L))
        assertEquals(null, AppointmentStore(FakePersistence(raw = "not json")).find(42L))
    }

    @Test
    fun `exception round trip persists`() {
        val store = AppointmentStore(FakePersistence())
        val stored = store.add(daily())
        val date = LocalDate.of(2026, 12, 8)

        store.addException(stored.id, date)
        val withException = store.load() as AppointmentLoadResult.Success
        assertEquals(setOf(date), withException.appointments.single().excludedDates)

        store.removeException(stored.id, date)
        val withoutException = store.load() as AppointmentLoadResult.Success
        assertTrue(withoutException.appointments.single().excludedDates.isEmpty())
    }

    @Test
    fun `rejected update does not write`() {
        val fake = FakePersistence()
        val store = AppointmentStore(fake)
        store.add(daily())
        fake.writeCount = 0

        assertThrows(IllegalStateException::class.java) {
            store.update(daily(id = 99))
        }

        assertEquals(0, fake.writeCount)
    }

    @Test
    fun `clear removes stored data`() {
        val fake = FakePersistence()
        val store = AppointmentStore(fake)
        store.add(once())

        store.clear()

        assertEquals(null, fake.raw)
        assertEquals(AppointmentLoadResult.Empty, store.load())
    }
}
