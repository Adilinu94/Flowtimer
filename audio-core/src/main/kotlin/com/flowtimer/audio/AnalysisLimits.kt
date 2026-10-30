package com.flowtimer.audio

/**
 * Hard limits for an import. Below [MIN_DURATION_MS] a song cannot carry a drop
 * worth aligning to; above [MAX_DURATION_MS] it is a set, not a song, and the
 * analysis buffer would grow past what a phone should hold.
 *
 * The reason codes are stable identifiers, not UI text — the wording lives in
 * `:app` so it can be translated (Bauplan §8).
 */
object AnalysisLimits {

    const val MIN_DURATION_MS = 25_000L
    const val MAX_DURATION_MS = 720_000L

    const val TOO_SHORT = "too_short"
    const val TOO_LONG = "too_long"

    fun rejectReason(durationMs: Long): String? = when {
        durationMs < MIN_DURATION_MS -> TOO_SHORT
        durationMs > MAX_DURATION_MS -> TOO_LONG
        else -> null
    }
}
