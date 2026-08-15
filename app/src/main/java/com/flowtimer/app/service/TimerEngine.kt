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

class TimerEngine(private val context: Context) : MotionDetector.Listener {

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

    // Motion detection sensitivity (0 = low/conservative, 1 = medium, 2 = high). See D-44.
    private val _sensitivity = MutableStateFlow(0)
    val sensitivity: StateFlow<Int> = _sensitivity.asStateFlow()

    // Minimum set duration in seconds before a pick-up counts (0 = no minimum). See D-40.
    private val _minSetDurationSec = MutableStateFlow(0)
    val minSetDurationSec: StateFlow<Int> = _minSetDurationSec.asStateFlow()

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
        scope.launch {
            preferences.sensitivity.collect { level -> _sensitivity.value = level.coerceIn(0, 2) }
        }
        scope.launch {
            preferences.minSetDurationSec.collect { seconds ->
                _minSetDurationSec.value = seconds.coerceIn(0, 600)
            }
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
                setInProgress = false,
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

    /** Selects the motion sensitivity level (0 = low, 1 = medium, 2 = high) and persists it. */
    fun selectSensitivity(level: Int) {
        val clamped = level.coerceIn(0, 2)
        scope.launch { preferences.saveSensitivity(clamped) }
        _sensitivity.value = clamped
    }

    /** Selects the minimum set duration in seconds (0..600) and persists it. */
    fun selectMinSetDuration(seconds: Int) {
        val clamped = seconds.coerceIn(0, 600)
        scope.launch { preferences.saveMinSetDurationSec(clamped) }
        _minSetDurationSec.value = clamped
    }

    /** Marks the set as running (phone put down). See D-41. */
    fun onSetStarted() {
        _state.update { it.copy(setInProgress = true) }
    }

    /**
     * Marks the set as finished (phone picked up). While a session is active the
     * rest timer auto-starts: set counter +1, timer reset to the selected preset
     * and started — equivalent to "Nächster Satz" + "Start" without a tap (D-42).
     */
    fun onSetFinished() {
        _state.update { it.copy(setInProgress = false) }
        if (_state.value.sessionActive) {
            nextSet()
            start()
        }
    }

    override fun onPutDown() = onSetStarted()

    override fun onPickUp() = onSetFinished()

    /**
     * Starts a workout session (D-38): activates motion detection. The rest timer
     * itself still starts manually or automatically on the first pick-up after a set.
     */
    fun startSession() {
        if (_state.value.sessionActive) return
        _state.update { it.copy(sessionActive = true, setInProgress = false) }
        motionDetector?.start()
    }

    /**
     * Ends the session (D-38): stops sensors and the foreground service, resets the
     * set counter to 1, overtime to 0 and the timer to Idle — no idle battery drain.
     * Idempotent: safe to call when no session is active.
     */
    fun endSession() {
        motionDetector?.stop()
        tickJob?.cancel()
        _state.update {
            it.copy(
                sessionActive = false,
                setInProgress = false,
                phase = TimerPhase.Idle,
                currentSet = 1,
                overtimeSeconds = 0,
                remainingSeconds = it.selectedPreset,
                targetEndElapsed = null,
            )
        }
        // D-38: stop the foreground service via its self-stop path. A direct
        // Context.stopService() does not reliably match the running foreground
        // service (silent no-op, UAT 03-03 test 7) — ACTION_STOP runs
        // stopForeground + stopSelf, the same path the notification stop
        // button uses. Plain startService is safe here: endSession is only
        // invoked from the UI (app in foreground).
        context.startService(
            Intent(context, TimerService::class.java).setAction(ACTION_STOP),
        )
    }

    /** Sensor pipeline controlled by the session flow; wired from FlowtimerApp. */
    internal var motionDetector: MotionDetector? = null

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
