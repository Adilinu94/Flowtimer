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
)
