package com.flowtimer.app.service

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.flowtimer.app.data.RestTrigger
import com.flowtimer.app.data.SoundMode
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.data.recording.SessionEnded
import com.flowtimer.app.data.recording.SessionEvent
import com.flowtimer.app.data.recording.SessionStarted
import com.flowtimer.app.data.recording.SetCompleted
import com.flowtimer.app.data.recording.TriggerSource
import com.flowtimer.app.domain.RestTiming
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.ceil

class TimerEngine(private val context: Context) : MotionDetector.Listener, RestControl {
    override var repCounterView: com.flowtimer.app.sensor.RepCounterView =
        com.flowtimer.app.sensor.NoRepCounterView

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
     *
     * The type lives in [RestControl] (V4 §2.8) so it can be faked in a test.
     */
    override var trainingListener: TrainingListener? = null

    private val preferences = TimerPreferences(context)

    private val _state = MutableStateFlow(TimerState())
    override val state: StateFlow<TimerState> = _state.asStateFlow()

    /** One-shot physical signals for the visible session stage. */
    private val _sensorSignals = MutableSharedFlow<SensorSignal>(
        replay = 0,
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val sensorSignals: SharedFlow<SensorSignal> = _sensorSignals.asSharedFlow()

    private val _soundUri = MutableStateFlow("")
    val soundUri: StateFlow<String> = _soundUri.asStateFlow()

    /**
     * Where the rest signal comes from: the picked system sound or the spoken
     * time announcement. See [com.flowtimer.app.data.SoundMode].
     */
    private val _soundMode = MutableStateFlow(SoundMode.SYSTEM)
    val soundMode: StateFlow<SoundMode> = _soundMode.asStateFlow()

    // Motion detection sensitivity (0 = low/conservative, 1 = medium, 2 = high). See D-44.
    private val _sensitivity = MutableStateFlow(0)
    val sensitivity: StateFlow<Int> = _sensitivity.asStateFlow()

    // Minimum set duration in seconds before a pick-up counts (0 = no minimum). See D-40.
    private val _minSetDurationSec = MutableStateFlow(0)
    val minSetDurationSec: StateFlow<Int> = _minSetDurationSec.asStateFlow()

    // Which event starts the rest countdown: pick-up (zero-tap default),
    // put-down, or MANUAL (buttons only — sensors stay off, see startSession).
    private val _restTrigger = MutableStateFlow(RestTrigger.PICK_UP)
    override val restTrigger: StateFlow<RestTrigger> = _restTrigger.asStateFlow()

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
    // SessionRecorder wired in FlowtimerApp.
    //
    // An UNLIMITED channel (the same shape SessionRecorder already uses for its
    // write queue), not a SharedFlow: events are rare, and the channel is the
    // only truth path into the database. The previous
    // SharedFlow(DROP_OLDEST, 16) silently discarded a SetCompleted when the
    // buffer was momentarily full — i.e. a logged set vanished from the
    // history. A channel also buffers events emitted before the single
    // collector (wired in FlowtimerApp.onCreate) has subscribed, which the
    // replay-less SharedFlow dropped on the floor.
    private val sessionEventChannel = Channel<SessionEvent>(Channel.UNLIMITED)
    val sessionEvents: Flow<SessionEvent> = sessionEventChannel.receiveAsFlow()

    // Timestamps feeding SetCompleted fields. Every value that crosses the
    // persistence boundary is wall clock (epoch ms, P-5-5); the deltas that
    // only serve the session in progress come from the monotonic clock, so a
    // time-zone/DST jump or an NTP correction can no longer fabricate a
    // multi-hour rest.
    /**
     * Rest/set bookkeeping (V4 §2.6). One shared value type instead of five
     * loose fields: the same arithmetic also runs in SessionController, and
     * having it twice meant fixing every change twice.
     */
    private val timing = RestTiming(
        wallClockMs = { System.currentTimeMillis() },
        elapsedMs = { SystemClock.elapsedRealtime() },
    )
    private var suppressNextSetEmit = false

    private fun emit(event: SessionEvent) {
        sessionEventChannel.trySend(event)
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
            preferences.soundMode.collect { mode -> _soundMode.value = mode }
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
            preferences.restTrigger.collect { mode ->
                _restTrigger.value = mode
                // Live switch (settings are reachable with a docked session):
                // MANUAL needs no sensors at all, so stop them — no wake-ups,
                // no wake lock, no battery cost. Switching back to a sensor
                // mode re-arms them. start()/stop() are idempotent (running
                // guard), so a redundant collect is a no-op.
                if (_state.value.sessionActive) {
                    if (mode == RestTrigger.MANUAL) motionDetector?.stop()
                    else motionDetector?.start()
                }
            }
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

    override fun resume() {
        val current = _state.value
        if (current.phase == TimerPhase.Running) return
        // V4 §2.2: closing the pause; the frozen stretch is added to the offset.
        timing.onResumed()
        val remainingMs = current.remainingSeconds * 1000L
        _state.update {
            it.copy(
                phase = TimerPhase.Running,
                overtimeSeconds = 0,
                setInProgress = false,
                targetEndElapsed = SystemClock.elapsedRealtime() + remainingMs,
                // Legacy standalone flow: there is no exercise-bound rest, so
                // the whole is whatever the countdown started from.
                restTargetSeconds = if (it.restTargetSeconds > 0) {
                    it.restTargetSeconds
                } else {
                    it.remainingSeconds.coerceAtLeast(1)
                },
            )
        }
        // V4 §1.2: anchor the service while the app is still visible.
        // Android 17 only grants a foreground service while-in-use (WIU)
        // capabilities — which the audio framework requires for playback and
        // focus requests in the background — when it was started while the app
        // was visible. Starting it in onAppBackgrounded() (as this used to)
        // relies on the post-foreground grace period, and a service without WIU
        // has its chime and ducking silently suppressed. See anchorService().
        anchorService(ACTION_START)
        startTick()
    }

    /** 06-03: app lifecycle coupling — see FlowtimerApp's ProcessLifecycleOwner. */
    @Volatile
    internal var appInForeground: Boolean = true

    /**
     * Whether this engine has promoted [TimerService] to the foreground.
     *
     * Only our belief about the service; it is deliberately reset whenever the
     * engine itself tears the service down. A stale `true` is harmless because
     * TimerService only stops itself when nothing needs it (idle timeout).
     */
    @Volatile
    private var serviceAnchored = false

    /** True while the given state needs a foreground service to stay reliable. */
    private fun needsService(state: TimerState): Boolean =
        state.sessionActive || state.phase == TimerPhase.Running || state.phase == TimerPhase.Overtime

    /** Called by the app when the UI leaves the foreground. */
    fun onAppBackgrounded() {
        appInForeground = false
        // The service must also anchor a running SET, not just a running rest
        // countdown: while the phone lies on the bench the timer phase is Idle,
        // and without a foreground service sensor delivery is not guaranteed —
        // the pick-up trigger (the core value) could be missed. Any active
        // session therefore keeps the service alive.
        //
        // This is now a backstop only: the normal path anchors the service
        // earlier, while an activity is still visible (V4 §1.2).
        if (needsService(_state.value)) anchorService(ACTION_START)
    }

    /** Called by the app when the UI returns to the foreground. */
    fun onAppForegrounded() {
        appInForeground = true
        // The service is NOT dropped on re-entering the foreground any more.
        // An FGS cannot survive being stopped and restarted around every
        // background trip without losing its while-in-use capability, and the
        // product promise is a timer that stays visible ("your rest timer lives
        // where you can see it"). It is torn down by endSession(), by the
        // engine when nothing is running, or by TimerService's idle timeout.
        if (!needsService(_state.value)) stopService()
    }

    /**
     * Promotes [TimerService] to the foreground. Called while an activity is
     * visible so the service is granted while-in-use capabilities; the guard
     * makes repeat calls free.
     */
    private fun anchorService(action: String) {
        if (serviceAnchored) return
        try {
            context.startForegroundService(
                Intent(context, TimerService::class.java).setAction(action),
            )
            serviceAnchored = true
            _backgroundAnchorFailed.value = false
        } catch (_: Exception) {
            // ForegroundServiceStartNotAllowedException on exotic OEMs: the
            // timer keeps ticking in-process; only the background notification
            // is lost. Surfaced through backgroundAnchorFailed so the UI can
            // warn instead of failing silently (auto-detection may miss the
            // pick-up while the screen is off).
            serviceAnchored = false
            _backgroundAnchorFailed.value = true
        }
    }

    /**
     * Told by [TimerService] when it has actually gone away (self-stop, idle
     * timeout, ACTION_STOP). Without this the engine would believe a service
     * was still anchored after the system tore it down and would skip the next
     * necessary start — losing the background anchor for a later rest.
     */
    internal fun onServiceStopped() {
        serviceAnchored = false
    }

    /** Tears the foreground service down via its own self-stop path. */
    private fun stopService() {
        serviceAnchored = false
        try {
            context.startService(
                Intent(context, TimerService::class.java).setAction(ACTION_STOP),
            )
        } catch (_: IllegalStateException) {
            // Extremely defensive: only reachable if called while the app were
            // somehow backgrounded again mid-transition.
        }
    }

    /**
     * True after a foreground-service start was rejected by the system. In that
     * state the countdown only survives as an in-process coroutine and motion
     * detection is not reliable with the screen off — the UI shows a hint.
     */
    private val _backgroundAnchorFailed = MutableStateFlow(false)
    override val backgroundAnchorFailed: StateFlow<Boolean> = _backgroundAnchorFailed.asStateFlow()

    override fun pause() {
        tickJob?.cancel()
        val current = _state.value
        if (current.phase != TimerPhase.Running) return
        // V4 §2.2: a paused countdown must not appear in the history as rest.
        timing.onPaused()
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
                restLabel = null,
                restTargetSeconds = 0,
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
            timing.onRestStarted(current.selectedPreset)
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

    /** Switches between the picked system sound and the spoken announcement. */
    fun selectSoundMode(mode: SoundMode) {
        scope.launch { preferences.saveSoundMode(mode) }
        _soundMode.value = mode
    }

    /**
     * What the notification shows during the work stage: the exercise, its
     * set count and the two values the user can type into the notification.
     *
     * The session controller owns this information (it is the one that knows
     * which exercise comes next), so it pushes it here — the engine is the
     * only app-scoped place the notification can read from.
     */
    override fun updateSessionInfo(
        exerciseName: String?,
        totalSets: Int,
        weightKg: Double?,
        reps: Int?,
    ) {
        _state.update { current ->
            current.copy(
                exerciseName = exerciseName,
                totalSets = totalSets,
                pendingWeightKg = weightKg,
                pendingReps = reps,
            )
        }
    }

    /** A weight was typed into the notification. */
    override fun setPendingWeight(kg: Double) {
        _state.update { it.copy(pendingWeightKg = kg) }
    }

    /** A rep count was typed into the notification. */
    override fun setPendingReps(reps: Int) {
        _state.update { it.copy(pendingReps = reps) }
    }

    /**
     * The notification's "Satz loggen" button: log the set with the entered
     * values and start the rest. The session controller does the work — it
     * owns the session state.
     */
    override fun logSetFromNotification() {
        val listener = trainingListener ?: return
        listener.onPendingValuesChanged(_state.value.pendingWeightKg, _state.value.pendingReps)
        listener.onLogSetFromNotification()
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

    /** Selects which event starts the rest countdown (or MANUAL) and persists it. */
    fun selectRestTrigger(mode: RestTrigger) {
        scope.launch { preferences.saveRestTrigger(mode) }
        _restTrigger.value = mode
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
        timing.onSetStarted()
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
        // MANUAL: motion never drives the cycle — the log button does. The
        // early return also guards a stray queued event after a mid-session
        // switch to MANUAL (the detector is stopped, but a signal may
        // already be in flight).
        if (_restTrigger.value == RestTrigger.MANUAL) return
        if (_restTrigger.value == RestTrigger.PUT_DOWN) RestFeedback.sensorTrigger(context)
        // UAT: the roles of the two motion events simply swap when the rest
        // should start on put-down — symmetric to the zero-tap default, the
        // recording hooks keep firing at the same branch points.
        if (_restTrigger.value == RestTrigger.PUT_DOWN) {
            onSetFinished()
        } else {
            onSetStarted()
        }
    }

    override fun onPickUp() {
        _sensorSignals.tryEmit(SensorSignal.PickUp)
        if (_restTrigger.value == RestTrigger.MANUAL) return
        if (_restTrigger.value == RestTrigger.PICK_UP) RestFeedback.sensorTrigger(context)
        if (_restTrigger.value == RestTrigger.PUT_DOWN) {
            onSetStarted()
        } else {
            onSetFinished()
        }
    }

    /**
     * Starts a workout session (D-38): activates motion detection. The rest timer
     * itself still starts manually or automatically on the first pick-up after a set.
     */
    override fun startSession() {
        if (_state.value.sessionActive) return
        // Phase 13: a training controller emits its own SessionStarted (with
        // the workout name) via emitTrainingEvent — skip the legacy one.
        if (trainingListener == null) {
            emit(
                SessionStarted(
                    timestamp = System.currentTimeMillis(),
                    presetSeconds = _state.value.selectedPreset,
                    monotonicMs = SystemClock.elapsedRealtime(),
                ),
            )
        }
        timing.reset()
        _state.update { it.copy(sessionActive = true, setInProgress = false) }
        // MANUAL sessions need no motion data at all — skipping the detector
        // keeps the sensors (and the wake lock the fallback would claim)
        // off for the whole session.
        if (_restTrigger.value != RestTrigger.MANUAL) motionDetector?.start()
        // V4 §1.2: a session is user-initiated and this runs with a visible
        // activity, so this is the moment to claim while-in-use capabilities
        // for the whole session — through the rest countdowns, which are where
        // the chime has to fire while the screen is off.
        anchorService(ACTION_START)
    }

    /**
     * Ends the session (D-38): stops sensors and the foreground service, resets the
     * set counter to 1, overtime to 0 and the timer to Idle — no idle battery drain.
     * Idempotent: safe to call when no session is active.
     */
    override fun endSession() {
        // Recording: FINALIZE before any state reset (P-5-3). endSession is
        // idempotent — the guard keeps a stray second call from finalizing
        // nothing; the recorder drops events without an open session anyway.
        // Phase 13: a training controller emits its own SessionEnded.
        if (_state.value.sessionActive && trainingListener == null) {
            emit(
                SessionEnded(
                    timestamp = System.currentTimeMillis(),
                    monotonicMs = SystemClock.elapsedRealtime(),
                ),
            )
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
                restTargetSeconds = 0,
            )
        }
        // D-38: stop the foreground service via its self-stop path. A direct
        // Context.stopService() does not reliably match the running foreground
        // service (silent no-op, UAT 03-03 test 7) — ACTION_STOP runs
        // stopForeground + stopSelf, the same path the notification stop
        // button uses. Plain startService is safe here: endSession is only
        // invoked from the UI (app in foreground).
        stopService()
    }

    /**
     * Which sensor pipeline is live, mirrored from the detector so consumers
     * (TimerService's wake-lock decision, the settings diagnostics row) can
     * observe it as part of the engine state without reaching into the
     * detector.
     */
    private val _sensorPipeline = MutableStateFlow(MotionDetector.SensorPipeline.OFF)
    val sensorPipeline: StateFlow<MotionDetector.SensorPipeline> = _sensorPipeline.asStateFlow()

    /** Sensor pipeline controlled by the session flow; wired from FlowtimerApp. */
    internal var motionDetector: MotionDetector? = null
        set(value) {
            field = value
            if (value == null) {
                _sensorPipeline.value = MotionDetector.SensorPipeline.OFF
            } else {
                // Mirror instead of delegating: a state reader must not swap the
                // flow instance it is collecting when the pipeline changes.
                scope.launch { value.pipeline.collect { _sensorPipeline.value = it } }
            }
        }

    override fun stop() {
        tickJob?.cancel()
        _state.update {
            it.copy(
                phase = TimerPhase.Idle,
                overtimeSeconds = 0,
                targetEndElapsed = null,
                restLabel = null,
                restTargetSeconds = 0,
            )
        }
    }

    /**
     * Phase 13: start a rest countdown of [seconds] without changing the saved
     * preset. [label] (exercise name) is shown in the notification while this
     * rest runs. The engine's own tick + background service/notification path
     * is reused unchanged.
     */
    override fun startRest(seconds: Int, label: String?) {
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
                // V4 §3.7: the progress notification draws elapsed/total.
                restTargetSeconds = seconds,
            )
        }
        timing.onRestStarted(seconds)
        resume()
    }

    /**
     * Phase 13: emit a training recording event through the same session
     * channel the SessionRecorder consumes — the single write path stays in
     * FlowtimerApp, so training events reach the recorder identically to the
     * legacy flow.
     */
    override fun emitTrainingEvent(event: SessionEvent) {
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
        val snapshot = timing.snapshot(fromSensor = trigger == TriggerSource.SENSOR)
        emit(
            SetCompleted(
                timestamp = System.currentTimeMillis(),
                setIndex = state.currentSet,
                setStartedAt = snapshot.setStartedAt,
                restTargetSeconds = snapshot.restTargetSeconds,
                restActualSeconds = snapshot.restActualSeconds,
                overtimeSeconds = snapshot.overtimeSeconds,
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
