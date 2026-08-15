package com.flowtimer.app.ui.timer

data class TimerUiState(
    val phase: TimerPhase = TimerPhase.Idle,
    val remainingSeconds: Int = 90,
    val overtimeSeconds: Int = 0,
    val selectedPreset: Int = 90,
    val currentSet: Int = 1,
)

enum class TimerPhase {
    Idle,
    Running,
    Paused,
    Overtime,
}
