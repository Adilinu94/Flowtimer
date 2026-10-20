package com.flowtimer.app.service

enum class TimerPhase {
    Idle,
    Running,
    Paused,
    Overtime,
}

/** Physical motion signal emitted by the active session sensor pipeline. */
enum class SensorSignal {
    PutDown,
    PickUp,
}

data class TimerState(
    val phase: TimerPhase = TimerPhase.Idle,
    val remainingSeconds: Int = 90,
    val overtimeSeconds: Int = 0,
    val selectedPreset: Int = 90,
    val currentSet: Int = 1,
    val targetEndElapsed: Long? = null,
    // True while the phone is put down and a set is considered in progress (D-41).
    // Parallel state, NOT a TimerPhase value.
    val setInProgress: Boolean = false,
    // True while a session with motion detection is active (APP-02, full wiring in 03-03).
    val sessionActive: Boolean = false,
    // Phase 13: human label for the current rest (exercise name) shown in the
    // notification while a training session rests; null in the legacy flow.
    val restLabel: String? = null,
    // V4 §3.7: total length of the rest that is currently counting down. The
    // progress notification (Live Update) needs a whole to draw a fraction of;
    // the countdown itself only knows what is left. 0 = no rest known (idle or
    // the legacy flow) and the notification falls back to the plain chronometer.
    val restTargetSeconds: Int = 0,
    // What the notification needs during the work stage: which exercise is
    // next, how many sets it has, and the two values the user can type
    // straight into the notification (weight and reps). Without them the
    // notification could only say "something is running".
    val exerciseName: String? = null,
    val totalSets: Int = 0,
    val pendingWeightKg: Double? = null,
    val pendingReps: Int? = null,
)
