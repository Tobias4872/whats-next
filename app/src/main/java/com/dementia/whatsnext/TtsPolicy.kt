package com.dementia.whatsnext

/** What a tap on the clock should do, given the current TTS state. */
sealed interface TapOutcome {
    /** Tap happened before the controller was constructed. */
    object Ignore : TapOutcome

    /** No offline voice for the chosen language / engine failure: show setup. */
    object ShowSetup : TapOutcome

    /** Initialization is still running: show "Einen Moment" and speak later. */
    object WaitForReady : TapOutcome

    /** Ready, but the media stream is muted: show the "Kein Ton" dialog. */
    object ShowMuted : TapOutcome

    object Speak : TapOutcome
}

object TtsTapPolicy {
    fun decideTap(
        initialized: Boolean,
        ready: Boolean,
        setupRequired: Boolean,
        audible: Boolean
    ): TapOutcome = when {
        !initialized -> TapOutcome.Ignore
        !ready && setupRequired -> TapOutcome.ShowSetup
        !ready -> TapOutcome.WaitForReady
        !audible -> TapOutcome.ShowMuted
        else -> TapOutcome.Speak
    }
}

object AudioAudibility {
    fun isAudible(volume: Int, muted: Boolean): Boolean = volume > 0 && !muted
}
