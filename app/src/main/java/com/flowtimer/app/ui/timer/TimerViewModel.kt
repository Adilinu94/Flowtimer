package com.flowtimer.app.ui.timer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowtimer.app.data.TimerPreferences
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TimerViewModel(
    private val timerPreferences: TimerPreferences,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimerUiState())
    val uiState: StateFlow<TimerUiState> = _uiState.asStateFlow()

    private var countdownJob: Job? = null

    init {
        viewModelScope.launch {
            timerPreferences.selectedPreset.collect { preset ->
                _uiState.update { current ->
                    current.copy(
                        selectedPreset = preset,
                        remainingSeconds = if (current.phase == TimerPhase.Idle) preset else current.remainingSeconds,
                    )
                }
            }
        }
    }

    fun start() {
        val state = _uiState.value
        if (state.phase == TimerPhase.Idle || state.phase == TimerPhase.Paused) {
            _uiState.update { it.copy(phase = TimerPhase.Running) }
            startCountdown()
        }
    }

    fun pause() {
        countdownJob?.cancel()
        _uiState.update { it.copy(phase = TimerPhase.Paused) }
    }

    fun reset() {
        countdownJob?.cancel()
        _uiState.update { current ->
            current.copy(
                phase = TimerPhase.Idle,
                remainingSeconds = current.selectedPreset,
                overtimeSeconds = 0,
            )
        }
    }

    fun skip() {
        countdownJob?.cancel()
        reset()
    }

    fun nextSet() {
        countdownJob?.cancel()
        _uiState.update { current ->
            current.copy(
                currentSet = current.currentSet + 1,
                remainingSeconds = current.selectedPreset,
                overtimeSeconds = 0,
                phase = TimerPhase.Idle,
            )
        }
    }

    fun selectPreset(seconds: Int) {
        viewModelScope.launch { timerPreferences.saveSelectedPreset(seconds) }
        _uiState.update { current ->
            current.copy(
                selectedPreset = seconds,
                remainingSeconds = seconds,
            )
        }
    }

    private fun startCountdown() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                _uiState.update { current ->
                    if (current.remainingSeconds > 0) {
                        current.copy(remainingSeconds = current.remainingSeconds - 1)
                    } else {
                        current.copy(
                            phase = TimerPhase.Overtime,
                            overtimeSeconds = current.overtimeSeconds + 1,
                        )
                    }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        countdownJob?.cancel()
    }
}
