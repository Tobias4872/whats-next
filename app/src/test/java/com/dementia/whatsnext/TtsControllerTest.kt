package com.dementia.whatsnext

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.TimeUnit

/**
 * Engine-boundary tests for the controller that owns the offline-voice
 * invariant, voice ranking, sentence pauses and utterance bookkeeping.
 */
@RunWith(AndroidJUnit4::class)
class TtsControllerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var engine: FakeTtsEngine

    @Before
    fun setUp() {
        TestState.reset(context)
        engine = FakeTtsEngine()
    }

    @After
    fun tearDown() {
        TestState.reset(context)
    }

    private fun controller(onReady: (Boolean) -> Unit = {}): TtsController {
        val controller = TtsController(
            context,
            GermanLanguagePack,
            engineFactory = { engine },
            onReady = onReady
        )
        idleMainLooper()
        return controller
    }

    @Test
    fun `initializes with an offline voice and applies the stored rate`() {
        val controller = controller()

        assertTrue(controller.isReady)
        assertFalse(controller.setupRequired)
        assertEquals(listOf("de-de-offline"), controller.availableVoices.map { it.name })
        assertEquals("de-de-offline", controller.activeVoice?.name)
        assertEquals("de-de-offline", engine.selectedVoice)
        assertEquals(SpeechSettings().rate, engine.rate)
        assertEquals("de", engine.lastLanguage.language)
    }

    @Test
    fun `network-only voices keep setup required`() {
        engine.voices = listOf(FakeTtsEngine.networkVoice())
        val ready = mutableListOf<Boolean>()

        val controller = controller { ready += it }

        assertFalse(controller.isReady)
        assertTrue(controller.setupRequired)
        assertTrue(controller.availableVoices.isEmpty())
        assertEquals(listOf(false), ready)
    }

    @Test
    fun `missing language data keeps setup required`() {
        engine.languageResult = TtsEngine.LANG_MISSING_DATA

        val controller = controller()

        assertFalse(controller.isReady)
        assertTrue(controller.setupRequired)
    }

    @Test
    fun `an engine that does not enumerate voices accepts its current offline voice`() {
        engine.voices = emptyList()
        engine.current = FakeTtsEngine.offlineVoice(name = "engine-default")

        val controller = controller()

        assertTrue(controller.isReady)
        assertEquals(listOf("engine-default"), controller.availableVoices.map { it.name })
    }

    @Test
    fun `an engine that never calls back becomes visible after the timeout`() {
        engine.initStatus = null
        val ready = mutableListOf<Boolean>()

        val controller = controller { ready += it }
        assertFalse(controller.setupRequired)

        shadowOf(Looper.getMainLooper()).idleFor(8, TimeUnit.SECONDS)

        assertTrue(controller.setupRequired)
        assertFalse(controller.isReady)
        assertEquals(listOf(false), ready)
    }

    @Test
    fun `a failed init status becomes setup required`() {
        engine.initStatus = TtsEngine.ERROR

        val controller = controller()

        assertTrue(controller.setupRequired)
    }

    @Test
    fun `speech is queued per sentence with a silent pause between them`() {
        val controller = controller()

        controller.speak("Hallo. Wie geht es dir?")

        assertEquals(listOf("Hallo.", "Wie geht es dir?"), engine.spoken.map { it.text })
        assertEquals(
            listOf(TtsEngine.QUEUE_FLUSH, TtsEngine.QUEUE_ADD),
            engine.spoken.map { it.queueMode }
        )
        assertEquals(1, engine.silentPauses.size)
        assertEquals("silence:500", engine.silentPauses.single().text)
        assertTrue(engine.spoken.map { it.utteranceId }.toSet().size == 2)
    }

    @Test
    fun `only the final sentence completes the announcement`() {
        val controller = controller()
        val events = mutableListOf<String>()

        controller.speak("Hallo. Wie geht es dir?", onDone = { events += "done" })
        val first = engine.spoken.first().utteranceId
        val last = engine.spoken.last().utteranceId

        engine.progressListener?.onDone(first)
        assertTrue(events.isEmpty())

        engine.progressListener?.onDone(last)
        assertEquals(listOf("done"), events)
    }

    @Test
    fun `a replaced announcement ignores its predecessor's completion`() {
        val controller = controller()
        val events = mutableListOf<String>()

        controller.speak("Hallo.", onDone = { events += "first" })
        val stale = engine.spoken.last().utteranceId
        controller.speak("Tschüss.", onDone = { events += "second" })

        engine.progressListener?.onDone(stale)
        assertTrue(events.isEmpty())

        engine.progressListener?.onDone(engine.spoken.last().utteranceId)
        assertEquals(listOf("second"), events)
    }

    @Test
    fun `a speak failure stops the engine and surfaces the error`() {
        val controller = controller()
        engine.speakResult = TtsEngine.ERROR
        val errors = mutableListOf<String>()

        controller.speak("Hallo.", onError = { errors += it })

        assertEquals(listOf("speak returned -1"), errors)
        assertEquals(1, engine.stopCalls)
    }

    @Test
    fun `a failed pause is reported like a failed sentence`() {
        val controller = controller()
        engine.silenceResult = TtsEngine.ERROR
        val errors = mutableListOf<String>()

        controller.speak("Hallo. Tschüss.", onError = { errors += it })

        assertEquals(listOf("speak returned -1"), errors)
        assertEquals(1, engine.spoken.size)
        assertEquals(1, engine.stopCalls)
    }

    @Test
    fun `an engine error reaches the callback`() {
        val controller = controller()
        val errors = mutableListOf<String>()
        controller.speak("Hallo.", onError = { errors += it })

        engine.progressListener?.onError(engine.spoken.last().utteranceId, TtsEngine.ERROR_SYNTHESIS)

        assertEquals(listOf("ERROR_SYNTHESIS"), errors)
    }

    @Test
    fun `a preferred voice that is gone falls back to the ranking`() {
        SpeechSettingsStore.write(
            context,
            SpeechSettings(ratePercent = 90, voiceName = "uninstalled-voice")
        )

        val controller = controller()

        assertTrue(controller.isReady)
        assertEquals("de-de-offline", controller.activeVoice?.name)
        assertEquals(0.9f, engine.rate)
    }

    @Test
    fun `updateSettings applies a new rate immediately`() {
        val controller = controller()

        controller.updateSettings(SpeechSettings(ratePercent = 110, voiceName = null))

        assertEquals(1.1f, engine.rate)
        assertEquals("de-de-offline", controller.activeVoice?.name)
    }

    @Test
    fun `shutdown releases the engine`() {
        val controller = controller()

        controller.shutdown()

        assertTrue(engine.shutDown)
        assertFalse(controller.isReady)
    }

    @Test
    fun `speaking before the engine is ready is ignored`() {
        engine.initStatus = TtsEngine.ERROR
        val controller = controller()

        controller.speak("Hallo.")

        assertTrue(engine.spoken.isEmpty())
    }
}
