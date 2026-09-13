package com.flowtimer.app.service

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.data.recording.SessionEnded
import com.flowtimer.app.data.recording.SessionEvent
import com.flowtimer.app.data.recording.SessionStarted
import com.flowtimer.app.data.recording.SetCompleted
import com.flowtimer.app.data.recording.TriggerSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.max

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

    /**
     * Phase 13: when a training-session controller is attached, the engine
     * delegates set-completion / rest-skip semantics to it instead of firing
     * its own legacy (exercise-less) recording events. The engine keeps the
     * rest countdown, motion detection and the foreground-service/notification;
     * the controller owns exercise/weight/reps/PR and emits the write-ahead
     * recording itself via [emitTrainingEvent].
     */
    interface TrainingListener {
        /** Phone put down — auto-mode "Set läuft". */
        fun onSetStarted()

        /** A set completed: sensor pick-up (auto) or manual next-set. */
        fun onSetCompleted(trigger: TriggerSource)

        /** Rest skipped (notification "Nächster Satz"/"Skip" during rest). */
        fun onSkipRest()
    }

    var trainingListener: TrainingListener? = null

    private val preferences = TimerPreferences(context)

    private val _state = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    /** One-shot physical signals for the visible session stage. */
    private val _sensorSignals = MutableSharedFlow<SensorSignal>(
        replay = 0,
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val sensorSignals: SharedFlow<SensorSignal> = _sensorSignals.asSharedFlow()

    private val _soundUri = MutableStateFlow("")
    val soundUri: StateFlow<String> = _soundUri.asStateFlow()

    // Motion detection sensitivity (0 = low/conservative, 1 = medium, 2 = high). See D-44.
    private val _sensitivity = MutableStateFlow(0)
    val sensitivity: StateFlow<Int> = _sensitivity.asStateFlow()

    // Minimum set duration in seconds before a pick-up counts (0 = no minimum). See D-40.
    private val _minSetDurationSec = MutableStateFlow(0)
    val minSetDurationSec: StateFlow<Int> = _minSetDurationSec.asStateFlow()

    // Which motion event starts the rest countdown (UAT): false = pick-up
    // (zero-tap default), true = put-down.
    private val _restStartsOnPutDown = MutableStateFlow(false)
    val restStartsOnPutDown: StateFlow<Boolean> = _restStartsOnPutDown.asStateFlow()

    // Chime volume 0..1 (UAT).
    private val _soundVolume = MutableStateFlow(1f)
    val soundVolume: StateFlow<Float> = _soundVolume.asStateFlow()

    // End-of-rest vibration duration in ms (UAT).
    private val _vibrationDurationMs = MutableStateFlow(1000)
    val vibrationDurationMs: StateFlow<Int> = _vibrationDurationMs.asStateFlow()

    // Whether the rest chime plays at all (false = vibration only). UAT.
    private val _soundEnabled = MutableStateFlow(true)
    val soundEnabled: StateFlow<Boolean> = _soundEnabled.asStateFlow()

    // Whether other audio is briefly ducked while the chime plays. UAT.
    private val _duckAudio = MutableStateFlow(true)
    val duckAudio: StateFlow<Boolean> = _duckAudio.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var tickJob: Job? = null

    // --- Session recording (05-02) -----------------------------------------
    // Emit-only event channel: the hooks below add NO behavior, they only
    // observe branch points and fire events. The single consumer is the
    // SessionRecorder wired in FlowtimerApp. DROP_OLDEST keeps tryEmit
    // non-blocking — a dropped event is preferable to a stalled core loop.
    private val _sessionEvents = MutableSharedFlow<SessionEvent>(
        replay = 0,
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val sessionEvents: SharedFlow<SessionEvent> = _sessionEvents.asSharedFlow()

    // Timestamps feeding SetCompleted fields. Wall clock (epoch ms) because
    // they cross the persistence boundary (P-5-5); elapsedRealtime stays
    // engine-internal.
    private var lastSetStartedAt: Long? = null
    private var lastRestStartedAt: Long? = null
    private var lastRestTarget: Int = 0
    private var suppressNextSetEmit = false

    private fun emit(event: SessionEvent) {
        _sessionEvents.tryEmit(event)
    }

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
        scope.launch {
            preferences.restStartsOnPutDown.collect { _restStartsOnPutDown.value = it }
        }
        scope.launch {
            preferences.soundVolume.collect { _soundVolume.value = it.coerceIn(0f, 1f) }
        }
        scope.launch {
            preferences.vibrationDurationMs.collect { _vibrationDurationMs.value = it.coerceIn(100, 2000) }
        }
        scope.launch {
            preferences.soundEnabled.collect { _soundEnabled.value = it }
        }
        scope.launch {
            preferences.duckAudio.collect { _duckAudio.value = it }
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
        // 06-03: while the app is visible the tick runs in the engine scope
        // alone — no service, no notification. The service (and its
        // notification) only comes up when the app actually goes to the
        // background with a live timer.
        startServiceIfBackground(ACTION_START)
        startTick()
    }

    /** 06-03: app lifecycle coupling — see FlowtimerApp's ProcessLifecycleOwner. */
    @Volatile
    internal var appInForeground: Boolean = true

    /** Called by the app when the UI leaves the foreground. */
    fun onAppBackgrounded() {
        appInForeground = false
        val state = _state.value
        // The service must also anchor a running SET, not just a running rest
        // countdown: while the phone lies on the bench the timer phase is Idle,
        // and without a foreground service sensor delivery is not guaranteed —
        // the pick-up trigger (the core value) could be missed. Any active
        // session therefore keeps the service alive.
        val needsService = state.sessionActive ||
            state.phase == TimerPhase.Running ||
            state.phase == TimerPhase.Overtime
        if (needsService) {
            // Foreground-service start right after leaving the visible UI;
            // guarded because some OEMs reject background FGS starts.
            startServiceIfBackground(ACTION_START)
        }
    }

    /** Called by the app when the UI returns to the foreground. */
    fun onAppForegrounded() {
        appInForeground = true
        val state = _state.value
        if (state.phase != TimerPhase.Idle || state.sessionActive) {
            // Drop notification + service; the engine tick keeps running —
            // startService on a stopped service is a harmless no-op cycle.
            try {
                context.startService(
                    Intent(context, TimerService::class.java).setAction(ACTION_STOP),
                )
            } catch (_: IllegalStateException) {
                // Extremely defensive: only reachable if called while the
                // app were somehow backgrounded again mid-transition.
            }
        }
    }

    private fun startServiceIfBackground(action: String) {
        if (appInForeground) return
        try {
            context.startForegroundService(Intent(context, TimerService::class.java).setAction(action))
            _backgroundAnchorFailed.value = false
        } catch (_: Exception) {
            // ForegroundServiceStartNotAllowedException on exotic OEMs: the
            // timer keeps ticking in-process; only the background notification
            // is lost. Surfaced through backgroundAnchorFailed so the UI can
            // warn instead of failing silently (auto-detection may miss the
            // pick-up while the screen is off).
            _backgroundAnchorFailed.value = true
        }
    }

    /**
     * True after a foreground-service start was rejected by the system. In that
     * state the countdown only survives as an in-process coroutine and motion
     * detection is not reliable with the screen off — the UI shows a hint.
     */
    private val _backgroundAnchorFailed = MutableStateFlow(false)
    val backgroundAnchorFailed: StateFlow<Boolean> = _backgroundAnchorFailed.asStateFlow()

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
        if (trainingListener != null) {
            trainingListener?.onSkipRest()
        } else {
            reset()
        }
    }

    fun nextSet() {
        tickJob?.cancel()
        val current = _state.value
        // Phase 13: in a training session the notification "Nächster Satz"
        // means "skip the rest" — the controller owns the set semantics.
        if (current.sessionActive && trainingListener != null) {
            trainingListener?.onSkipRest()
            return
        }
        // Recording: manual set completion (rest skipped / no put-down for
        // this set index). Suppressed when invoked from the sensor path.
        if (current.sessionActive && !suppressNextSetEmit) {
            emitSetCompleted(TriggerSource.MANUAL)
        }
        _state.update {
            it.copy(
                currentSet = current.currentSet + 1,
                phase = TimerPhase.Idle,
                remainingSeconds = current.selectedPreset,
                overtimeSeconds = 0,
                targetEndElapsed = null,
            )
        }
        // Recording: with the incremented set a new rest begins.
        if (current.sessionActive) {
            lastRestStartedAt = System.currentTimeMillis()
            lastRestTarget = current.selectedPreset
        }
    }

    fun selectPreset(seconds: Int) {
        scope.launch { preferences.saveSelectedPreset(seconds) }
        _state.update { current ->
            val updated = current.copy(selectedPreset = seconds)
            when (current.phase) {
                TimerPhase.Idle -> updated.copy(remainingSeconds = seconds)
                TimerPhase.Running -> {
                    // Recompute target end so the countdown reflects the new
                    // preset mid-run. Any time already elapsed is lost.
                    val now = SystemClock.elapsedRealtime()
                    updated.copy(
                        remainingSeconds = seconds,
                        targetEndElapsed = now + seconds * 1000L,
                    )
                }
                TimerPhase.Paused -> updated.copy(remainingSeconds = seconds)
                TimerPhase.Overtime -> updated
            }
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

    /** Selects which motion event starts the rest countdown (UAT) and persists it. */
    fun selectRestStartsOnPutDown(value: Boolean) {
        scope.launch { preferences.saveRestStartsOnPutDown(value) }
        _restStartsOnPutDown.value = value
    }

    /** Selects the chime volume 0..1 (UAT) and persists it. */
    fun selectSoundVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        scope.launch { preferences.saveSoundVolume(clamped) }
        _soundVolume.value = clamped
    }

    /** Selects the vibration duration 100..2000 ms (UAT) and persists it. */
    fun selectVibrationDuration(durationMs: Int) {
        val clamped = durationMs.coerceIn(100, 2000)
        scope.launch { preferences.saveVibrationDuration(clamped) }
        _vibrationDurationMs.value = clamped
    }

    /** Toggles the rest chime on/off (off = vibration only) and persists it. UAT. */
    fun selectSoundEnabled(enabled: Boolean) {
        scope.launch { preferences.saveSoundEnabled(enabled) }
        _soundEnabled.value = enabled
    }

    /** Toggles audio ducking for the chime and persists it. UAT. */
    fun selectDuckAudio(enabled: Boolean) {
        scope.launch { preferences.saveDuckAudio(enabled) }
        _duckAudio.value = enabled
    }

    /** Marks the set as running (phone put down). See D-41. */
    fun onSetStarted() {
        // Recording: the set start timestamp feeds SetCompleted.
        lastSetStartedAt = System.currentTimeMillis()
        _state.update { it.copy(setInProgress = true) }
        trainingListener?.onSetStarted()
    }

    /**
     * Marks the set as finished (phone picked up). While a session is active the
     * rest timer auto-starts: set counter +1, timer reset to the selected preset
     * and started — equivalent to "Nächster Satz" + "Start" without a tap (D-42).
     */
    fun onSetFinished() {
        _state.update { it.copy(setInProgress = false) }
        if (_state.value.sessionActive) {
            if (trainingListener != null) {
                // Phase 13: the training controller owns set semantics.
                trainingListener?.onSetCompleted(TriggerSource.SENSOR)
            } else {
                // Recording: sensor-completed set fires before nextSet() resets
                // anything; the suppress flag stops nextSet() from double-firing
                // the same completion as MANUAL.
                emitSetCompleted(TriggerSource.SENSOR)
                suppressNextSetEmit = true
                nextSet()
                suppressNextSetEmit = false
                start()
            }
        }
    }

    override fun onPutDown() {
        _sensorSignals.tryEmit(SensorSignal.PutDown)
        if (_restStartsOnPutDown.value) RestFeedback.sensorTrigger(context)
        // UAT: the roles of the two motion events simply swap when the rest
        // should start on put-down — symmetric to the zero-tap default, the
        // recording hooks keep firing at the same branch points.
        if (_restStartsOnPutDown.value) {
            onSetFinished()
        } else {
            onSetStarted()
        }
    }

    override fun onPickUp() {
        _sensorSignals.tryEmit(SensorSignal.PickUp)
        if (!_restStartsOnPutDown.value) RestFeedback.sensorTrigger(context)
        if (_restStartsOnPutDown.value) {
            onSetStarted()
        } else {
            onSetFinished()
        }
    }

    /**
     * Starts a workout session (D-38): activates motion detection. The rest timer
     * itself still starts manually or automatically on the first pick-up after a set.
     */
    fun startSession() {
        if (_state.value.sessionActive) return
        // Phase 13: a training controller emits its own SessionStarted (with
        // the workout name) via emitTrainingEvent — skip the legacy one.
        if (trainingListener == null) {
            emit(
                SessionStarted(
                    timestamp = System.currentTimeMillis(),
                    presetSeconds = _state.value.selectedPreset,
                ),
            )
        }
        lastSetStartedAt = null
        lastRestStartedAt = null
        lastRestTarget = 0
        _state.update { it.copy(sessionActive = true, setInProgress = false) }
        motionDetector?.start()
    }

    /**
     * Ends the session (D-38): stops sensors and the foreground service, resets the
     * set counter to 1, overtime to 0 and the timer to Idle — no idle battery drain.
     * Idempotent: safe to call when no session is active.
     */
    fun endSession() {
        // Recording: FINALIZE before any state reset (P-5-3). endSession is
        // idempotent — the guard keeps a stray second call from finalizing
        // nothing; the recorder drops events without an open session anyway.
        // Phase 13: a training controller emits its own SessionEnded.
        if (_state.value.sessionActive && trainingListener == null) {
            emit(SessionEnded(timestamp = System.currentTimeMillis()))
        }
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
                restLabel = null,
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
        _state.update {
            it.copy(phase = TimerPhase.Idle, overtimeSeconds = 0, targetEndElapsed = null, restLabel = null)
        }
    }

    /**
     * Phase 13: start a rest countdown of [seconds] without changing the saved
     * preset. [label] (exercise name) is shown in the notification while this
     * rest runs. The engine's own tick + background service/notification path
     * is reused unchanged.
     */
    fun startRest(seconds: Int, label: String? = null) {
        tickJob?.cancel()
        _state.update {
            it.copy(
                phase = TimerPhase.Idle,
                remainingSeconds = seconds,
                overtimeSeconds = 0,
                // Note: selectedPreset stays untouched so the global saved
                // preset (legacy Timer tab) is not polluted by a session's
                // per-exercise rest value.
                targetEndElapsed = null,
                restLabel = label,
            )
        }
        resume()
    }

    /**
     * Phase 13: emit a training recording event through the same session
     * channel the SessionRecorder consumes — the single write path stays in
     * FlowtimerApp, so training events reach the recorder identically to the
     * legacy flow.
     */
    fun emitTrainingEvent(event: SessionEvent) {
        emit(event)
    }

    /**
     * Recording helper (05-02): builds and fires the SetCompleted event.
     * Field convention — the rest fields describe the rest that PRECEDED
     * the completed set: sensor path actual = put-down minus rest start;
     * manual path (no put-down for this set index) actual = now minus
     * rest start. Overtime is derived as actual minus target because the
     * engine's state.overtimeSeconds is a transition snapshot (the v1.0
     * tick exits at the Overtime phase change and never grows it).
     */
    private fun emitSetCompleted(trigger: TriggerSource) {
        val state = _state.value
        val setStartedAt = lastSetStartedAt
        val restStartedAt = lastRestStartedAt
        val restActualSeconds = when (trigger) {
            TriggerSource.SENSOR ->
                if (setStartedAt != null && restStartedAt != null) {
                    ((setStartedAt - restStartedAt) / 1000L).toInt()
                } else {
                    0
                }

            TriggerSource.MANUAL ->
                if (restStartedAt != null) {
                    ((System.currentTimeMillis() - restStartedAt) / 1000L).toInt()
                } else {
                    0
                }
        }
        _sessionEvents.tryEmit(
            SetCompleted(
                timestamp = System.currentTimeMillis(),
                setIndex = state.currentSet,
                setStartedAt = when {
                    trigger == TriggerSource.SENSOR && setStartedAt != null -> setStartedAt
                    restStartedAt != null -> restStartedAt
                    else -> System.currentTimeMillis()
                },
                restTargetSeconds = lastRestTarget,
                restActualSeconds = restActualSeconds,
                overtimeSeconds = max(0, restActualSeconds - lastRestTarget),
                trigger = trigger,
            ),
        )
    }

    private fun startTick() {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (isActive) {
                delay(200L)
                val current = _state.value
                // Keep ticking during Overtime to count up. Only exit when
                // no target (paused/reset) or idle.
                if (current.phase == TimerPhase.Idle
                    || current.phase == TimerPhase.Paused
                    || current.targetEndElapsed == null
                ) return@launch
                if (current.phase == TimerPhase.Overtime) {
                    _state.update { it.copy(overtimeSeconds = computeOvertime(it)) }
                } else {
                    val remaining = computeRemaining(current)
                    if (remaining > 0) {
                        _state.update { it.copy(remainingSeconds = remaining) }
                    } else {
                        _state.update {
                            it.copy(
                                phase = TimerPhase.Overtime,
                                remainingSeconds = 0,
                                overtimeSeconds = 0,
                                // Keep targetEndElapsed so the overtime tick
                                // can compute growing overtimeSeconds.
                            )
                        }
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
}
