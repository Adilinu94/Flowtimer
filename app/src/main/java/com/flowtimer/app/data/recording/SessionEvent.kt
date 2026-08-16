package com.flowtimer.app.data.recording

/**
 * Recording events fired by TimerEngine at its exact branch points
 * (05-02, Research Pattern 2). Trigger attribution happens at the
 * engine branch — sensor pick-up vs. manual next-set — never
 * heuristically in the recorder.
 *
 * All timestamps are epoch ms (System.currentTimeMillis); elapsedRealtime
 * never crosses the persistence boundary (Pitfall P-5-5).
 */
sealed interface SessionEvent {
    val timestamp: Long
}

data class SessionStarted(
    override val timestamp: Long,
    val presetSeconds: Int,
) : SessionEvent

/**
 * A set was completed. Convention: the rest fields describe the rest that
 * PRECEDED this set — target/actual/overtime of the previous rest, zeros
 * for the first set of a session (no rest ran before it). setStartedAt
 * marks the put-down; manual completions without a put-down fall back to
 * the rest start (zero-duration marker).
 */
data class SetCompleted(
    override val timestamp: Long,
    val setIndex: Int,
    val setStartedAt: Long,
    val restTargetSeconds: Int,
    val restActualSeconds: Int,
    val overtimeSeconds: Int,
    val trigger: TriggerSource,
) : SessionEvent

data class SessionEnded(
    override val timestamp: Long,
) : SessionEvent

enum class TriggerSource { SENSOR, MANUAL }
