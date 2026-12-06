package com.dementia.whatsnext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsSelectionTest {

    @Test
    fun `voice ranking keeps only offline German voices and prefers de_DE`() {
        val voices = listOf(
            VoiceInfo("en", "en", "US", 400, 200, networkRequired = false),
            VoiceInfo("de-net", "de", "DE", 500, 100, networkRequired = true),
            VoiceInfo("de-at", "de", "AT", 400, 100, networkRequired = false),
            VoiceInfo("de-de-low", "de", "DE", 300, 100, networkRequired = false),
            VoiceInfo("de-de-high", "de", "DE", 400, 200, networkRequired = false)
        )

        assertEquals(
            listOf("de-de-high", "de-de-low", "de-at"),
            VoiceRanking.candidates(voices).map { it.name }
        )
    }

    @Test
    fun `english ranking prefers en_GB and keeps only offline voices`() {
        val voices = listOf(
            VoiceInfo("en-us", "en", "US", 500, 100, networkRequired = false),
            VoiceInfo("en-gb", "en", "GB", 300, 200, networkRequired = false),
            VoiceInfo("de", "de", "DE", 500, 100, networkRequired = false),
            VoiceInfo("en-net", "en", "GB", 500, 100, networkRequired = true)
        )

        assertEquals(
            listOf("en-gb", "en-us"),
            VoiceRanking.candidates(voices, "en").map { it.name }
        )
    }

    @Test
    fun `voice ranking is empty without a usable voice`() {
        assertEquals(
            emptyList<VoiceInfo>(),
            VoiceRanking.candidates(
                listOf(
                    VoiceInfo("en", "en", "US", 400, 100, networkRequired = false),
                    VoiceInfo("de-net", "de", "DE", 400, 100, networkRequired = true)
                )
            )
        )
    }

    @Test
    fun `preferred offline voice is first when available`() {
        val voices = listOf(
            VoiceInfo("de-de-high", "de", "DE", 400, 200, networkRequired = false),
            VoiceInfo("de-at", "de", "AT", 400, 100, networkRequired = false)
        )

        assertEquals(
            listOf("de-at", "de-de-high"),
            VoiceRanking.orderedCandidates(voices, "de-at").map { it.name }
        )
    }

    @Test
    fun `network or unknown preferred voice falls back to the ranking`() {
        val voices = listOf(
            VoiceInfo("de-net", "de", "DE", 500, 100, networkRequired = true),
            VoiceInfo("de-de", "de", "DE", 400, 100, networkRequired = false)
        )

        assertEquals(
            listOf("de-de"),
            VoiceRanking.orderedCandidates(voices, "de-net").map { it.name }
        )
        assertEquals(
            listOf("de-de"),
            VoiceRanking.orderedCandidates(voices, "missing").map { it.name }
        )
    }

    @Test
    fun `init callback wins over the timeout`() {
        val gate = TtsInitGate()

        assertTrue(gate.onCallback())
        assertFalse(gate.onTimeout())
        assertFalse(gate.onCallback())
        assertTrue(gate.isFinished())
    }

    @Test
    fun `timeout wins over a late callback`() {
        val gate = TtsInitGate()

        assertTrue(gate.onTimeout())
        assertFalse(gate.onCallback())
        assertFalse(gate.onTimeout())
    }

    @Test
    fun `shutdown blocks both callback and timeout`() {
        val gate = TtsInitGate()

        gate.onShutdown()

        assertFalse(gate.onCallback())
        assertFalse(gate.onTimeout())
        assertTrue(gate.isFinished())
    }

    @Test
    fun `speech text keeps sentence boundaries`() {
        assertEquals(
            listOf(
                "Hallo Mama, hallo Papa.",
                "Heute ist Donnerstag, der 4. Dezember.",
                "Es ist Abend, sechs Uhr."
            ),
            SpeechText.sentences(
                "Hallo Mama, hallo Papa. Heute ist Donnerstag, der 4. Dezember. " +
                    "Es ist Abend, sechs Uhr."
            )
        )
        assertEquals(emptyList<String>(), SpeechText.sentences("  "))
        assertEquals(listOf("Ein Satz ohne Punkt"), SpeechText.sentences("Ein Satz ohne Punkt"))
    }

    @Test
    fun `utterance state ignores stale callbacks and resets on clear`() {
        val state = UtteranceState()

        state.start("a")
        assertFalse(state.isStale(null))
        assertFalse(state.isStale("a"))
        assertTrue(state.isStale("b"))

        state.start(listOf("b", "pause"))
        assertTrue(state.isStale("a"))
        assertFalse(state.isStale("b"))
        assertFalse(state.isStale("pause"))
        assertTrue(state.isStale("c"))

        state.clear()
        assertTrue(state.isStale("b"))
    }

    @Test
    fun `an unsupported language keeps its offline voice without country priority`() {
        val french = VoiceInfo("fr", "fr", "FR", 400, 100, networkRequired = false)

        assertEquals(100, french.latency)
        assertEquals(
            listOf("fr"),
            VoiceRanking.candidates(listOf(french), "fr").map { it.name }
        )
    }
}
