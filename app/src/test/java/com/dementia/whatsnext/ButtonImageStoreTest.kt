package com.dementia.whatsnext

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The default picture setting must accept a caregiver photo, not just ids. */
@RunWith(RobolectricTestRunner::class)
class ButtonImageStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val custom = PictureId.custom("8f14e45f-ceea-467f-a8f5-6a4b3c2d1e00.webp")

    @Before
    fun reset() {
        TestState.reset(context)
    }

    @After
    fun clear() {
        TestState.reset(context)
    }

    @Test
    fun `a bundled id round-trips`() {
        assertTrue(ButtonImageStore.write(context, "reading"))

        assertEquals("reading", ButtonImageStore.read(context))
    }

    @Test
    fun `a caregiver photo round-trips`() {
        assertTrue(ButtonImageStore.write(context, custom))

        assertEquals(custom, ButtonImageStore.read(context))
    }

    @Test
    fun `malformed ids fall back to the bundled calendar`() {
        assertTrue(ButtonImageStore.write(context, "custom:../secret.webp"))

        assertEquals(ButtonImageCatalog.DEFAULT_ID, ButtonImageStore.read(context))
    }
}
