package com.dementia.whatsnext

import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import java.util.Locale
import java.util.UUID

private const val TAG = "WhatsNext"
private const val TTS_INIT_TIMEOUT_MS = 8_000L
private const val SENTENCE_PAUSE_MS = 500L

/**
 * Thin wrapper around Android's native TextToSpeech service.
 *
 * Only **offline** voices for the active [LanguagePack] are accepted. If the
 * device has no installed offline voice for that language, [setupRequired]
 * becomes true and the UI shows a setup dialog instead of silently falling back
 * to a network voice.
 *
 * The caregiver can choose a preferred offline voice and rate through
 * [SpeechSettings]; [updateSettings] applies them live or stores them for the
 * next initialization.
 *
 * A spoken paragraph is split into sentences and queued with a short silent
 * utterance between them so it does not run together.
 */
class TtsController(
    context: Context,
    private val pack: LanguagePack,
    private val onReady: (Boolean) -> Unit
) {

    private var tts: TextToSpeech? = null
    private val initHandler = Handler(Looper.getMainLooper())
    private val initGate = TtsInitGate()
    private val utteranceState = UtteranceState()
    private val audioManager: AudioManager? =
        context.applicationContext.getSystemService(AudioManager::class.java)

    @Volatile
    private var speechSettings: SpeechSettings = SpeechSettingsStore.read(context)

    /**
     * Offline voices for the active language exposed for the caregiver screen.
     * Empty until the engine is initialized; entries are ranked by
     * [VoiceRanking].
     */
    @Volatile
    var availableVoices: List<VoiceInfo> = emptyList()
        private set

    /** The voice actually in use; may differ from the preferred voice on fallback. */
    @Volatile
    var activeVoice: VoiceInfo? = null
        private set

    @Volatile
    var isReady: Boolean = false
        private set

    /**
     * True when TTS cannot speak because the engine failed, the active language
     * is missing, or no installed offline voice was found. The UI should open
     * the Android text-to-speech settings.
     */
    @Volatile
    var setupRequired: Boolean = false
        private set

    @Volatile
    private var doneCallback: (() -> Unit)? = null

    @Volatile
    private var errorCallback: ((String) -> Unit)? = null

    @Volatile
    private var finalUtteranceId: String? = null

    init {
        Log.i(TAG, "Creating TextToSpeech")
        initHandler.postDelayed(
            {
                if (initGate.onTimeout()) {
                    Log.e(TAG, "TextToSpeech init timed out after ${TTS_INIT_TIMEOUT_MS}ms")
                    markSetupRequired("TextToSpeech init timed out")
                }
            },
            TTS_INIT_TIMEOUT_MS
        )

        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                initHandler.post {
                    if (!initGate.onCallback()) {
                        Log.w(TAG, "TTS init callback after timeout or shutdown; ignoring")
                        tts?.shutdown()
                        tts = null
                        return@post
                    }
                    initHandler.removeCallbacksAndMessages(null)
                    try {
                        handleInit(status)
                    } catch (e: Exception) {
                        Log.e(TAG, "TextToSpeech init failed", e)
                        markSetupRequired("TextToSpeech init failed: ${e.message}")
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "TextToSpeech construction failed", e)
            initHandler.post {
                if (initGate.onCallback()) {
                    initHandler.removeCallbacksAndMessages(null)
                    markSetupRequired("TextToSpeech construction failed: ${e.message}")
                }
            }
        }
    }

    private fun handleInit(status: Int) {
        Log.i(TAG, "TextToSpeech init status=$status")
        if (status != TextToSpeech.SUCCESS) {
            markSetupRequired("TextToSpeech init failed with status=$status")
            return
        }

        val engine = tts
        if (engine == null) {
            markSetupRequired("TextToSpeech engine is null after init")
            return
        }

        Log.i(TAG, "defaultEngine=${engine.defaultEngine}")

        val baseLocale = Locale.forLanguageTag(pack.language.code)
        val languageResult = engine.setLanguage(baseLocale)
        Log.i(
            TAG,
            "setLanguage($baseLocale) -> $languageResult (${languageResultName(languageResult)})"
        )
        if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
            languageResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            markSetupRequired("Language data for ${pack.language.code} is missing or unsupported")
            return
        }

        availableVoices = discoverOfflineVoices(engine, pack.language.code)
        if (availableVoices.isEmpty()) {
            markSetupRequired("No usable offline voice found for ${pack.language.code}")
            return
        }

        val voice = selectOfflineVoice(
            engine,
            availableVoices,
            speechSettings.voiceName,
            pack.language.code
        )
        if (voice == null) {
            markSetupRequired("No usable offline voice found for ${pack.language.code}")
            return
        }

        engine.setSpeechRate(speechSettings.rate)
        engine.setPitch(1.0f)
        activeVoice = voice.toVoiceInfo()
        Log.i(
            TAG,
            "selected voice='${voice.name}' locale=${voice.locale} " +
                "quality=${voice.quality} latency=${voice.latency} " +
                "network=${voice.isNetworkConnectionRequired}"
        )
        Log.i(
            TAG,
            "speechRate=${speechSettings.ratePercent}% pitch=1.0 " +
                "preferredVoice=${speechSettings.voiceName}"
        )

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                Log.i(TAG, "speech started ($utteranceId)")
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceState.isStale(utteranceId)) {
                    Log.d(TAG, "ignoring done for stale utterance ($utteranceId)")
                    return
                }
                if (utteranceId != finalUtteranceId) {
                    Log.d(TAG, "ignoring done for intermediate utterance ($utteranceId)")
                    return
                }
                Log.i(TAG, "speech done ($utteranceId)")
                finalUtteranceId = null
                utteranceState.clear()
                doneCallback?.invoke()
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceState.isStale(utteranceId)) {
                    Log.d(TAG, "ignoring error for stale utterance ($utteranceId)")
                    return
                }
                Log.e(TAG, "speech error ($utteranceId): unknown")
                finalUtteranceId = null
                utteranceState.clear()
                errorCallback?.invoke("unknown TTS error")
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceState.isStale(utteranceId)) {
                    Log.d(TAG, "ignoring error for stale utterance ($utteranceId)")
                    return
                }
                Log.e(TAG, "speech error ($utteranceId): ${errorName(errorCode)}")
                finalUtteranceId = null
                utteranceState.clear()
                errorCallback?.invoke(errorName(errorCode))
            }
        })

        setupRequired = false
        isReady = true
        Log.i(TAG, "TTS ready")
        onReady(true)
    }

    fun speak(
        text: String,
        onDone: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val engine = tts
        if (engine == null) {
            Log.e(TAG, "speak() called but engine is null")
            return
        }
        if (!isReady) {
            Log.e(TAG, "speak() called but TTS is not ready (setupRequired=$setupRequired)")
            return
        }

        doneCallback = onDone
        errorCallback = onError

        val sentences = SpeechText.sentences(text)
        if (sentences.isEmpty()) {
            Log.e(TAG, "speak() called without any sentences")
            errorCallback?.invoke("empty speech")
            return
        }

        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }

        val sequenceId = UUID.randomUUID().toString()
        val sentenceIds = sentences.indices.map { "$sequenceId:$it" }
        val silenceIds = (1 until sentences.size).map { "$sequenceId:s$it" }
        utteranceState.start(sentenceIds + silenceIds)
        finalUtteranceId = sentenceIds.last()

        var failure: Int? = null
        for (index in sentences.indices) {
            if (index > 0) {
                val silenceResult = engine.playSilentUtterance(
                    SENTENCE_PAUSE_MS,
                    TextToSpeech.QUEUE_ADD,
                    silenceIds[index - 1]
                )
                if (silenceResult != TextToSpeech.SUCCESS) {
                    failure = silenceResult
                    break
                }
            }
            val result = engine.speak(
                sentences[index],
                if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                params,
                sentenceIds[index]
            )
            if (result != TextToSpeech.SUCCESS) {
                failure = result
                break
            }
        }

        if (failure != null) {
            Log.e(TAG, "speak() failed with result=$failure")
            finalUtteranceId = null
            utteranceState.clear()
            engine.stop()
            errorCallback?.invoke("speak returned $failure")
        } else {
            Log.i(
                TAG,
                "speak queued (sequenceId=$sequenceId, sentences=${sentences.size}, " +
                    "pauseMs=$SENTENCE_PAUSE_MS, chars=${text.length})"
            )
        }
    }

    /**
     * Applies caregiver speech settings immediately when ready, or stores them
     * for the next initialization. A preferred voice that is no longer
     * available falls back to the offline German ranking.
     */
    fun updateSettings(settings: SpeechSettings) {
        speechSettings = settings.sanitized()
        val engine = tts
        if (!isReady || engine == null) return

        val voice = selectOfflineVoice(
            engine,
            availableVoices,
            speechSettings.voiceName,
            pack.language.code
        )
        activeVoice = voice?.toVoiceInfo()
        engine.setSpeechRate(speechSettings.rate)
        engine.setPitch(1.0f)
        Log.i(
            TAG,
            "updated speechRate=${speechSettings.ratePercent}% " +
                "preferredVoice=${speechSettings.voiceName} " +
                "activeVoice=${activeVoice?.name}"
        )
    }

    /**
     * True when the stream used for speech has volume and is not muted. The
     * engine still reports success for a silent utterance, so this must be
     * checked before speaking or the user gets no sound and no error.
     */
    fun isOutputAudible(): Boolean {
        val manager = audioManager ?: return true
        return try {
            AudioAudibility.isAudible(
                manager.getStreamVolume(AudioManager.STREAM_MUSIC),
                manager.isStreamMute(AudioManager.STREAM_MUSIC)
            )
        } catch (e: Exception) {
            Log.w(TAG, "could not read media volume", e)
            true
        }
    }

    fun stop() {
        Log.i(TAG, "stop()")
        finalUtteranceId = null
        utteranceState.clear()
        doneCallback = null
        errorCallback = null
        tts?.stop()
    }

    fun shutdown() {
        Log.i(TAG, "shutdown()")
        initHandler.removeCallbacksAndMessages(null)
        initGate.onShutdown()
        finalUtteranceId = null
        utteranceState.clear()
        doneCallback = null
        errorCallback = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
    }

    private fun markSetupRequired(reason: String) {
        Log.e(TAG, "$reason; setup required")
        setupRequired = true
        isReady = false
        onReady(false)
    }

    private fun discoverOfflineVoices(engine: TextToSpeech, language: String): List<VoiceInfo> {
        val allVoices = engine.voices
        Log.i(TAG, "engine voices=${allVoices?.size ?: 0}")

        allVoices
            ?.sortedBy { it.name }
            ?.forEach { voice ->
                Log.d(
                    TAG,
                    "voice name='${voice.name}' locale=${voice.locale} " +
                        "quality=${voice.quality} latency=${voice.latency} " +
                        "network=${voice.isNetworkConnectionRequired} " +
                        "features=${voice.features.joinToString(",")}"
                )
            }

        val voices = allVoices?.map { it.toVoiceInfo() }.orEmpty()
        val languageVoices = voices.filter { it.language == language }
        val offlineVoices = languageVoices.filterNot { it.networkRequired }
        Log.i(TAG, "$language voices=${languageVoices.size}, offline=${offlineVoices.size}")

        val candidates = VoiceRanking.candidates(voices, language)
        if (candidates.isNotEmpty()) return candidates

        // Some engines do not enumerate voices. If setLanguage already picked
        // an offline voice for this language, expose and accept that one.
        val current = engine.voice?.takeIf {
            it.locale.language == language && !it.isNetworkConnectionRequired
        }
        Log.i(
            TAG,
            "default voice after setLanguage: name='${current?.name}' " +
                "locale=${current?.locale} network=${current?.isNetworkConnectionRequired}"
        )
        return listOfNotNull(current?.toVoiceInfo())
    }

    private fun selectOfflineVoice(
        engine: TextToSpeech,
        candidates: List<VoiceInfo>,
        preferredName: String?,
        language: String
    ): Voice? {
        val voicesByName = engine.voices?.associateBy { it.name }.orEmpty()
        for (candidate in VoiceRanking.orderedCandidates(candidates, preferredName, language)) {
            val voice = voicesByName[candidate.name] ?: continue
            val result = engine.setVoice(voice)
            Log.i(
                TAG,
                "setVoice '${voice.name}' -> " +
                    if (result == TextToSpeech.SUCCESS) "SUCCESS" else "ERROR($result)"
            )
            if (result == TextToSpeech.SUCCESS) {
                return voice
            }
        }

        // Some engines do not enumerate voices. If setLanguage already picked
        // an offline voice for this language, accept that one.
        val current = engine.voice
        Log.i(
            TAG,
            "default voice after setLanguage: name='${current?.name}' " +
                "locale=${current?.locale} network=${current?.isNetworkConnectionRequired}"
        )
        return current?.takeIf {
            it.locale.language == language && !it.isNetworkConnectionRequired
        }
    }

    private fun Voice.toVoiceInfo(): VoiceInfo = VoiceInfo(
        name = name,
        language = locale.language,
        country = locale.country,
        quality = quality,
        latency = latency,
        networkRequired = isNetworkConnectionRequired
    )

    private fun languageResultName(result: Int): String = when (result) {
        TextToSpeech.LANG_AVAILABLE -> "LANG_AVAILABLE"
        TextToSpeech.LANG_COUNTRY_AVAILABLE -> "LANG_COUNTRY_AVAILABLE"
        TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE -> "LANG_COUNTRY_VAR_AVAILABLE"
        TextToSpeech.LANG_MISSING_DATA -> "LANG_MISSING_DATA"
        TextToSpeech.LANG_NOT_SUPPORTED -> "LANG_NOT_SUPPORTED"
        else -> "LANG_$result"
    }

    private fun errorName(code: Int): String = when (code) {
        TextToSpeech.ERROR_SYNTHESIS -> "ERROR_SYNTHESIS"
        TextToSpeech.ERROR_SERVICE -> "ERROR_SERVICE"
        TextToSpeech.ERROR_OUTPUT -> "ERROR_OUTPUT"
        TextToSpeech.ERROR_NETWORK -> "ERROR_NETWORK"
        TextToSpeech.ERROR_NETWORK_TIMEOUT -> "ERROR_NETWORK_TIMEOUT"
        TextToSpeech.ERROR_INVALID_REQUEST -> "ERROR_INVALID_REQUEST"
        else -> "ERROR_$code"
    }
}
