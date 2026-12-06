package com.dementia.whatsnext

/**
 * Caregiver-configurable TTS delivery settings.
 *
 * [voiceName] is a preferred offline voice for the active language; null means
 * automatic ranking.
 * [ratePercent] is a percentage of the engine's normal rate, kept in 5 % steps
 * so the slider and persisted value cannot drift apart.
 */
data class SpeechSettings(
    val ratePercent: Int = DEFAULT_RATE_PERCENT,
    val voiceName: String? = null
) {
    fun sanitized(): SpeechSettings {
        val clamped = ratePercent.coerceIn(MIN_RATE_PERCENT, MAX_RATE_PERCENT)
        val snapped = MIN_RATE_PERCENT +
            ((clamped - MIN_RATE_PERCENT + STEP_PERCENT / 2) / STEP_PERCENT) * STEP_PERCENT
        val voice = voiceName?.let { name ->
            name.trim().takeIf { it.isNotEmpty() }
        }
        return copy(ratePercent = snapped, voiceName = voice)
    }

    val rate: Float
        get() = ratePercent / 100f

    companion object {
        const val DEFAULT_RATE_PERCENT = 85
        const val MIN_RATE_PERCENT = 70
        const val MAX_RATE_PERCENT = 115
        const val STEP_PERCENT = 5
        const val MAX_PROGRESS = (MAX_RATE_PERCENT - MIN_RATE_PERCENT) / STEP_PERCENT

        fun progressForRate(ratePercent: Int): Int =
            ((ratePercent.coerceIn(MIN_RATE_PERCENT, MAX_RATE_PERCENT) - MIN_RATE_PERCENT) /
                STEP_PERCENT)

        fun rateForProgress(progress: Int): Int =
            MIN_RATE_PERCENT + progress.coerceIn(0, MAX_PROGRESS) * STEP_PERCENT
    }
}
