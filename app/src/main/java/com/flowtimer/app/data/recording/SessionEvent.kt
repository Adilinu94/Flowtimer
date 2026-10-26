package com.flowtimer.app.data.recording

/**
 * Recording events fired at the exact branch points of the session flow
 * (05-02 pattern, extended for v2 training tracking). Trigger attribution
 * happens at the branch — sensor pick-up vs. manual next-set — never
 * heuristically in the recorder.
 *
 * All timestamps are epoch ms (System.currentTimeMillis); elapsedRealtime
 * never crosses the persistence boundary (Pitfall P-5-5). The monotonic
 * [SessionStarted.monotonicMs]/[SessionEnded.monotonicMs] values ride along
 * purely as an in-process delta source (a DST jump or clock sync between
 * start and end used to be able to fabricate or swallow a whole session),
 * and are never written to the database.
 */
sealed interface SessionEvent {
    val timestamp: Long
}

data class SessionStarted(
    override val timestamp: Long,
    val presetSeconds: Int,
    val name: String = FREE_TRAINING,
    /** SystemClock.elapsedRealtime() at start — delta source only, not persisted. */
    val monotonicMs: Long? = null,
    val sessionToken: String? = null,
) : SessionEvent

/**
 * A set was completed and logged. Convention: the rest fields describe the
 * rest that PRECEDED this set — target/actual/overtime of the previous
 * rest, zeros for the first set of a session (no rest ran before it).
 * exerciseId is blank for a plain rest-timer session without an exercise
 * bound (legacy standalone flow) — those sets are not added to set_logs.
 */
data class SetCompleted(
    override val timestamp: Long,
    val setIndex: Int,
    val setStartedAt: Long,
    val restTargetSeconds: Int,
    val restActualSeconds: Int,
    val overtimeSeconds: Int,
    val trigger: TriggerSource,
    val exerciseId: String = "",
    val exerciseName: String = "",
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val isPr: Boolean = false,
    val repSource: String = "MANUAL",
    val sensorReps: Int? = null,
    /** Stable phone-owned set identity; never allocated by BLE callbacks. */
    val setToken: String? = null,
    val learning: com.flowtimer.app.sensor.ConfirmedSetLearning? = null,
    val sessionToken: String? = null,
) : SessionEvent

data class SessionEnded(
    override val timestamp: Long,
    /** SystemClock.elapsedRealtime() at end — delta source only, not persisted. */
    val monotonicMs: Long? = null,
) : SessionEvent

/**
 * "Alle Daten löschen": clears the training tables. It travels the same
 * ordered channel as the recording events so the wipe can never overtake a
 * SessionStarted/SetCompleted that is still queued — a wipe that ran first
 * left the recorder holding a session id whose row no longer existed, and
 * every following set insert failed silently on the foreign key.
 */
data class TrainingDataWiped(
    override val timestamp: Long,
) : SessionEvent

enum class TriggerSource { SENSOR, MANUAL }

const val FREE_TRAINING = "Freies Training"
