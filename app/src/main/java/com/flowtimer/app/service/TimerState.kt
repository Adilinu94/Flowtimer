package com.flowtimer.app.service

enum class TimerPhase {
    Idle,
    Running,
    Paused,
    Overtime,
}

data class TimerState(
    val phase: TimerPhase = TimerPhase.Idle,
    val remainingSeconds: Int = 90,
    val overtimeSeconds: Int = 0,
    val selectedPreset: Int = 90,
    val currentSet: Int = 1,
    val targetEndElapsed: Long? = null,
)
