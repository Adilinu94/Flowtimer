package com.flowtimer.app.service

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.flowtimer.app.data.TimerPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.ceil

class TimerEngine(private val context: Context) {

    companion object {
        const val ACTION_START = "com.flowtimer.app.action.START"
        const val ACTION_PAUSE = "com.flowtimer.app.action.PAUSE"
        const val ACTION_RESUME = "com.flowtimer.app.action.RESUME"
        const val ACTION_RESET = "com.flowtimer.app.action.RESET"
        const val ACTION_SKIP = "com.flowtimer.app.action.SKIP"
        const val ACTION_NEXT_SET = "com.flowtimer.app.action.NEXT_SET"
        const val ACTION_STOP = "com.flowtimer.app.action.STOP"
    }

    private val preferences = TimerPreferences(context)

    private val _state = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    private val _soundUri = MutableStateFlow("")
    val soundUri: StateFlow<String> = _soundUri.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var tickJob: Job? = null

    init {
        scope.launch {
            preferences.selectedPreset.collect { preset ->
                _state.update { current ->
                    if (current.phase == TimerPhase.Idle) {
                        current.copy(selectedPreset = preset, remainingSeconds = preset)
                    } else {
                        current.copy(selectedPreset = preset)
                    }
                }
            }
        }
        scope.launch {
            preferences.soundUri.collect { uri -> _soundUri.value = uri }
        }
    }

    fun start() {
        val current = _state.value
        if (current.phase == TimerPhase.Idle || current.phase == TimerPhase.Paused) {
            resume()
        }
    }

    fun resume() {
        val current = _state.value
        if (current.phase == TimerPhase.Running) return
        val remainingMs = current.remainingSeconds * 1000L
        _state.update {
            it.copy(
                phase = TimerPhase.Running,
                overtimeSeconds = 0,
                targetEndElapsed = SystemClock.elapsedRealtime() + remainingMs,
            )
        }
        startService(ACTION_START)
        startTick()
    }

    fun pause() {
        tickJob?.cancel()
        val current = _state.value
        if (current.phase != TimerPhase.Running) return
        _state.update {
            it.copy(
                phase = TimerPhase.Paused,
                remainingSeconds = computeRemaining(it),
                targetEndElapsed = null,
            )
        }
    }

    fun reset() {
        tickJob?.cancel()
        val current = _state.value
        _state.update {
            it.copy(
                phase = TimerPhase.Idle,
                remainingSeconds = current.selectedPreset,
                overtimeSeconds = 0,
                targetEndElapsed = null,
            )
        }
    }

    fun skip() {
        reset()
    }

    fun nextSet() {
        tickJob?.cancel()
        val current = _state.value
        _state.update {
            it.copy(
                currentSet = current.currentSet + 1,
                phase = TimerPhase.Idle,
                remainingSeconds = current.selectedPreset,
                overtimeSeconds = 0,
                targetEndElapsed = null,
            )
        }
    }

    fun selectPreset(seconds: Int) {
        scope.launch { preferences.saveSelectedPreset(seconds) }
        _state.update { current ->
            current.copy(
                selectedPreset = seconds,
                remainingSeconds = if (current.phase == TimerPhase.Idle) seconds else current.remainingSeconds,
            )
        }
    }

    fun selectSound(uri: String) {
        scope.launch { preferences.saveSoundUri(uri) }
        _soundUri.value = uri
    }

    fun stop() {
        tickJob?.cancel()
        _state.update { it.copy(phase = TimerPhase.Idle, overtimeSeconds = 0, targetEndElapsed = null) }
    }

    private fun startTick() {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (isActive) {
                delay(200L)
                val current = _state.value
                if (current.phase != TimerPhase.Running || current.targetEndElapsed == null) return@launch
                val remaining = computeRemaining(current)
                if (remaining > 0) {
                    _state.update { it.copy(remainingSeconds = remaining) }
                } else {
                    _state.update {
                        it.copy(
                            phase = TimerPhase.Overtime,
                            remainingSeconds = 0,
                            overtimeSeconds = computeOvertime(it),
                            targetEndElapsed = null,
                        )
                    }
                }
            }
        }
    }

    private fun computeRemaining(state: TimerState): Int {
        val end = state.targetEndElapsed ?: return state.remainingSeconds
        val remainingMs = end - SystemClock.elapsedRealtime()
        return if (remainingMs <= 0) 0 else ceil(remainingMs / 1000.0).toInt()
    }

    private fun computeOvertime(state: TimerState): Int {
        val end = state.targetEndElapsed ?: return 0
        val overMs = SystemClock.elapsedRealtime() - end
        return (overMs / 1000L).toInt()
    }

    private fun startService(action: String) {
        context.startForegroundService(Intent(context, TimerService::class.java).setAction(action))
    }
}
