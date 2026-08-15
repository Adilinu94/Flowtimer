package com.flowtimer.app.ui.timer

import androidx.lifecycle.ViewModel
import com.flowtimer.app.service.TimerEngine
import com.flowtimer.app.service.TimerState
import kotlinx.coroutines.flow.StateFlow

class TimerViewModel(
    private val engine: TimerEngine,
) : ViewModel() {

    val uiState: StateFlow<TimerState> = engine.state

    fun start() = engine.start()

    fun pause() = engine.pause()

    fun reset() = engine.reset()

    fun skip() = engine.skip()

    fun nextSet() = engine.nextSet()

    fun selectPreset(seconds: Int) = engine.selectPreset(seconds)

    fun selectSound(uri: String) = engine.selectSound(uri)
}
