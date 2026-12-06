package com.dementia.whatsnext

import java.util.Locale

/**
 * Engine-side fake: it answers exactly the questions [TtsController] asks and
 * records what reached the engine. Voice policy, sentence splitting, pause
 * insertion and utterance bookkeeping stay in the real controller.
 */
internal class FakeTtsEngine : TtsEngine {

    data class Spoken(val text: String, val queueMode: Int, val utteranceId: String)

    /** `null` never calls back, which is the "engine hangs" case. */
    var initStatus: Int? = TtsEngine.SUCCESS
    var languageResult: Int = TtsEngine.LANG_AVAILABLE
    var voices: List<VoiceInfo> = listOf(offlineVoice())
    var current: VoiceInfo? = null
    var speakResult: Int = TtsEngine.SUCCESS
    var silenceResult: Int = TtsEngine.SUCCESS

    val spoken = mutableListOf<Spoken>()
    val silentPauses = mutableListOf<Spoken>()

    var progressListener: TtsUtteranceListener? = null
    var rate: Float? = null
    var selectedVoice: String? = null
    var stopCalls: Int = 0
    var shutDown: Boolean = false

    lateinit var lastLanguage: Locale

    override fun initialize(onInit: (status: Int) -> Unit) {
        initStatus?.let(onInit)
    }

    override fun setLanguage(locale: Locale): Int {
        lastLanguage = locale
        return languageResult
    }

    override fun voices(): List<VoiceInfo> = voices

    override fun currentVoice(): VoiceInfo? = current

    override fun setVoice(name: String): Int {
        if (voices.none { it.name == name }) return TtsEngine.ERROR
        selectedVoice = name
        return TtsEngine.SUCCESS
    }

    override fun setSpeechRate(rate: Float) {
        this.rate = rate
    }

    override fun setPitch(pitch: Float) = Unit

    override fun setListener(listener: TtsUtteranceListener) {
        this.progressListener = listener
    }

    override fun speak(text: String, queueMode: Int, utteranceId: String): Int {
        if (speakResult != TtsEngine.SUCCESS) return speakResult
        spoken += Spoken(text, queueMode, utteranceId)
        return TtsEngine.SUCCESS
    }

    override fun playSilence(durationMs: Long, queueMode: Int, utteranceId: String): Int {
        if (silenceResult != TtsEngine.SUCCESS) return silenceResult
        silentPauses += Spoken("silence:$durationMs", queueMode, utteranceId)
        return TtsEngine.SUCCESS
    }

    override fun stop() {
        stopCalls++
    }

    override fun shutdown() {
        shutDown = true
    }

    override val defaultEngine: String = "fake"

    companion object {
        fun offlineVoice(
            name: String = "de-de-offline",
            country: String = "DE",
            quality: Int = 400
        ): VoiceInfo = VoiceInfo(
            name = name,
            language = "de",
            country = country,
            quality = quality,
            latency = 100,
            networkRequired = false
        )

        fun networkVoice(): VoiceInfo = VoiceInfo(
            name = "de-network",
            language = "de",
            country = "DE",
            quality = 500,
            latency = 100,
            networkRequired = true
        )
    }
}
