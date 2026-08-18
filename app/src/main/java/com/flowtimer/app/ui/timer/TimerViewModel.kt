package com.flowtimer.app.ui.timer

import androidx.lifecycle.ViewModel
import com.flowtimer.app.service.TimerEngine
import com.flowtimer.app.service.TimerState
import kotlinx.coroutines.flow.StateFlow

class TimerViewModel(
    private val engine: TimerEngine,
) : ViewModel() {

    val uiState: StateFlow<TimerState> = engine.state
    val sensitivity: StateFlow<Int> = engine.sensitivity
    val minSetDurationSec: StateFlow<Int> = engine.minSetDurationSec
    val restStartsOnPutDown: StateFlow<Boolean> = engine.restStartsOnPutDown
    val soundVolume: StateFlow<Float> = engine.soundVolume
    val vibrationDurationMs: StateFlow<Int> = engine.vibrationDurationMs
    val soundEnabled: StateFlow<Boolean> = engine.soundEnabled
    val duckAudio: StateFlow<Boolean> = engine.duckAudio

    fun start() = engine.start()

    fun pause() = engine.pause()

    fun reset() = engine.reset()

    fun skip() = engine.skip()

    fun nextSet() = engine.nextSet()

    fun selectPreset(seconds: Int) = engine.selectPreset(seconds)

    fun selectSound(uri: String) = engine.selectSound(uri)

    fun selectSensitivity(level: Int) = engine.selectSensitivity(level)

    fun selectMinSetDuration(seconds: Int) = engine.selectMinSetDuration(seconds)

    fun selectRestStartsOnPutDown(value: Boolean) = engine.selectRestStartsOnPutDown(value)

    fun selectSoundVolume(volume: Float) = engine.selectSoundVolume(volume)

    fun selectVibrationDuration(durationMs: Int) = engine.selectVibrationDuration(durationMs)

    fun selectSoundEnabled(enabled: Boolean) = engine.selectSoundEnabled(enabled)

    fun selectDuckAudio(enabled: Boolean) = engine.selectDuckAudio(enabled)

    fun startSession() = engine.startSession()

    fun endSession() = engine.endSession()
}
