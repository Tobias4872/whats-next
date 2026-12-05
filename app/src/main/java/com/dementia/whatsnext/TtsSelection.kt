package com.dementia.whatsnext

/** Sentence boundaries for adding pauses between spoken sentences. */
object SpeechText {
    /**
     * Split after sentence punctuation, but not after an ordinal such as the
     * "4." in "der 4. Dezember".
     */
    private val sentenceEnd = Regex("""(?<=[.!?])(?<![0-9][.!?])\s+""")

    fun sentences(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        return text.trim()
            .split(sentenceEnd)
            .map(String::trim)
            .filter(String::isNotEmpty)
    }
}

/** Engine-neutral voice facts used for ranking; avoids Android's Voice type. */
data class VoiceInfo(
    val name: String,
    val language: String,
    val country: String,
    val quality: Int,
    val latency: Int,
    val networkRequired: Boolean
)

object VoiceRanking {
    /**
     * Offline voices for the active language, preferring a familiar country,
     * then higher quality, then lower latency. Name is a deterministic
     * tie-breaker.
     */
    fun candidates(voices: List<VoiceInfo>, language: String = "de"): List<VoiceInfo> {
        val countries = countryPriority(language)
        return voices
            .filter { it.language == language && !it.networkRequired }
            .sortedWith(
                compareBy<VoiceInfo> {
                    val index = countries.indexOf(it.country)
                    if (index < 0) countries.size else index
                }
                    .thenByDescending { it.quality }
                    .thenBy { it.latency }
                    .thenBy { it.name }
            )
    }

    /**
     * Ranked offline voices with a preferred voice first. A missing or
     * network-required preferred voice is ignored, so the automatic ranking
     * remains the safe fallback.
     */
    fun orderedCandidates(
        voices: List<VoiceInfo>,
        preferredName: String?,
        language: String = "de"
    ): List<VoiceInfo> {
        val ranked = candidates(voices, language)
        val preferred = ranked.firstOrNull { it.name == preferredName } ?: return ranked
        return listOf(preferred) + ranked.filterNot { it.name == preferred.name }
    }

    private fun countryPriority(language: String): List<String> = when (language) {
        "de" -> listOf("DE", "AT", "CH")
        "en" -> listOf("GB", "US", "AU", "CA", "IE", "NZ")
        else -> emptyList()
    }
}

/**
 * Guards the TTS initialization callback against the timeout and shutdown.
 * Exactly one of callback/timeout may win.
 */
internal class TtsInitGate {
    private var finished = false

    fun onCallback(): Boolean {
        if (finished) return false
        finished = true
        return true
    }

    fun onTimeout(): Boolean {
        if (finished) return false
        finished = true
        return true
    }

    fun onShutdown() {
        finished = true
    }

    fun isFinished(): Boolean = finished
}

/** Tracks which utterances are current so stale callbacks can be ignored. */
internal class UtteranceState {
    @Volatile
    private var current: Set<String> = emptySet()

    fun start(utteranceId: String) {
        start(listOf(utteranceId))
    }

    fun start(utteranceIds: Collection<String>) {
        current = utteranceIds.toSet()
    }

    fun isStale(utteranceId: String?): Boolean =
        utteranceId != null && utteranceId !in current

    fun clear() {
        current = emptySet()
    }
}
