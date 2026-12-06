package com.dementia.whatsnext

import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Progress callbacks for queued utterances, free of Android's listener type. */
interface TtsUtteranceListener {
    fun onStart(utteranceId: String?)

    fun onDone(utteranceId: String?)

    fun onError(utteranceId: String?, errorCode: Int)
}

/**
 * The slice of Android's `TextToSpeech` that [TtsController] uses.
 *
 * The seam sits at the engine boundary, not at the "speak this paragraph"
 * boundary: voice discovery, language support, speech rate, utterance
 * identifiers and progress callbacks all stay in [TtsController] and are
 * therefore still exercised by the offline-voice policy. [AndroidTtsEngine] is
 * the only production implementation; tests substitute a fake engine and need
 * no installed offline voice.
 *
 * The constants mirror `TextToSpeech` so the adapter can pass Android's values
 * through unchanged.
 */
interface TtsEngine {

    fun initialize(onInit: (status: Int) -> Unit)

    fun setLanguage(locale: Locale): Int

    fun voices(): List<VoiceInfo>

    /** The voice selected by [setLanguage], for engines that do not enumerate voices. */
    fun currentVoice(): VoiceInfo?

    fun setVoice(name: String): Int

    fun setSpeechRate(rate: Float)

    fun setPitch(pitch: Float)

    fun setListener(listener: TtsUtteranceListener)

    fun speak(text: String, queueMode: Int, utteranceId: String): Int

    fun playSilence(durationMs: Long, queueMode: Int, utteranceId: String): Int

    fun stop()

    fun shutdown()

    val defaultEngine: String?

    companion object {
        const val SUCCESS = 0
        const val ERROR = -1

        const val QUEUE_FLUSH = 0
        const val QUEUE_ADD = 1

        const val LANG_AVAILABLE = 0
        const val LANG_COUNTRY_AVAILABLE = 1
        const val LANG_COUNTRY_VAR_AVAILABLE = 2
        const val LANG_MISSING_DATA = -1
        const val LANG_NOT_SUPPORTED = -2

        const val ERROR_SYNTHESIS = -3
        const val ERROR_SERVICE = -4
        const val ERROR_OUTPUT = -5
        const val ERROR_NETWORK = -6
        const val ERROR_NETWORK_TIMEOUT = -7
        const val ERROR_INVALID_REQUEST = -8
    }
}

/**
 * Production adapter. All Android specifics — the `TextToSpeech` constructor,
 * `Voice` objects, the speaking parameters bundle and the progress listener
 * type — stay in this class.
 */
internal class AndroidTtsEngine(context: Context) : TtsEngine {

    private val context = context.applicationContext
    private var engine: TextToSpeech? = null

    override fun initialize(onInit: (status: Int) -> Unit) {
        engine = TextToSpeech(context) { status -> onInit(status) }
    }

    override fun setLanguage(locale: Locale): Int =
        engine?.setLanguage(locale) ?: TtsEngine.LANG_NOT_SUPPORTED

    override fun voices(): List<VoiceInfo> =
        engine?.voices.orEmpty().map { it.toVoiceInfo() }

    override fun currentVoice(): VoiceInfo? = engine?.voice?.toVoiceInfo()

    override fun setVoice(name: String): Int {
        val engine = engine ?: return TtsEngine.ERROR
        val voice = engine.voices?.firstOrNull { it.name == name } ?: return TtsEngine.ERROR
        return engine.setVoice(voice)
    }

    override fun setSpeechRate(rate: Float) {
        engine?.setSpeechRate(rate)
    }

    override fun setPitch(pitch: Float) {
        engine?.setPitch(pitch)
    }

    override fun setListener(listener: TtsUtteranceListener) {
        engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                listener.onStart(utteranceId)
            }

            override fun onDone(utteranceId: String?) {
                listener.onDone(utteranceId)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                listener.onError(utteranceId, TextToSpeech.ERROR)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                listener.onError(utteranceId, errorCode)
            }
        })
    }

    override fun speak(text: String, queueMode: Int, utteranceId: String): Int {
        val engine = engine ?: return TtsEngine.ERROR
        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        return engine.speak(text, queueMode, params, utteranceId)
    }

    override fun playSilence(durationMs: Long, queueMode: Int, utteranceId: String): Int =
        engine?.playSilentUtterance(durationMs, queueMode, utteranceId) ?: TtsEngine.ERROR

    override fun stop() {
        engine?.stop()
    }

    override fun shutdown() {
        engine?.stop()
        engine?.shutdown()
        engine = null
    }

    override val defaultEngine: String?
        get() = engine?.defaultEngine

    private fun android.speech.tts.Voice.toVoiceInfo(): VoiceInfo = VoiceInfo(
        name = name,
        language = locale.language,
        country = locale.country,
        quality = quality,
        latency = latency,
        networkRequired = isNetworkConnectionRequired
    )
}
