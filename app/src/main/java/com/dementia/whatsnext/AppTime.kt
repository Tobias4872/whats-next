package com.dementia.whatsnext

import java.time.ZonedDateTime

/** Source of "now" for the screens; replaceable so tests are deterministic. */
fun interface TimeProvider {
    fun now(): ZonedDateTime
}

/**
 * The app's single clock.
 *
 * Screens read [now] instead of calling `ZonedDateTime.now()` directly, so a
 * test can pin the date and time and assert a spoken paragraph, a day/night
 * decision, or a past-appointment warning without waiting for the wall clock.
 *
 * Production never replaces the provider; the normal app path always uses the
 * system clock.
 */
internal object AppTime {

    @Volatile
    private var provider: TimeProvider = TimeProvider { ZonedDateTime.now() }

    fun now(): ZonedDateTime = provider.now()

    /** Test hook: pin the clock. Always paired with [reset] in teardown. */
    fun override(provider: TimeProvider) {
        this.provider = provider
    }

    fun reset() {
        provider = TimeProvider { ZonedDateTime.now() }
    }
}
