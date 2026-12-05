package com.flowtimer.app

import android.app.Application
import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.flowtimer.app.data.LaunchTheme
import com.flowtimer.app.data.SoundMode
import com.flowtimer.app.data.SoundStore
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.data.db.DebugDump
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.data.recording.SessionRecorder
import com.flowtimer.app.data.recording.TrainingDataWiped
import com.flowtimer.app.domain.SoundAnnouncement
import com.flowtimer.app.restmusic.ExoRestMusicPlayer
import com.flowtimer.app.restmusic.MediaCodecTrackAnalyzer
import com.flowtimer.app.restmusic.MediaMetadataProbe
import com.flowtimer.app.restmusic.RestMusicAnalysisRunner
import com.flowtimer.app.restmusic.RestMusicMeasurement
import com.flowtimer.app.restmusic.RestMusicOrchestrator
import com.flowtimer.app.restmusic.RestMusicPlayer
import com.flowtimer.app.restmusic.RestMusicSettings
import com.flowtimer.app.restmusic.RestTrackRepository
import com.flowtimer.app.restmusic.TrackAnalyzer
import com.flowtimer.app.sensor.AppSensorDispatchers
import com.flowtimer.app.sensor.BlePermissionPolicy
import com.flowtimer.app.sensor.CounterAvailability
import com.flowtimer.app.sensor.ForegroundNeeds
import com.flowtimer.app.sensor.ProfileLearner
import com.flowtimer.app.sensor.RepCounterController
import com.flowtimer.app.sensor.RepCounterPhase
import com.flowtimer.app.sensor.TraceStore
import com.flowtimer.app.sensor.ble.BleSensorProvider
import com.flowtimer.app.sensor.ble.FakeSensorProvider
import com.flowtimer.app.sensor.ble.SwitchingSensorProvider
import com.flowtimer.sensor.domain.SetAbortReason
import com.flowtimer.app.sensor.data.RoomCalibrationProfileRepository
import com.flowtimer.app.service.MotionDetector
import com.flowtimer.app.service.RestFeedback
import com.flowtimer.app.service.TimerEngine
import com.flowtimer.app.service.TimerPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FlowtimerApp : Application() {
    val timerPreferences: TimerPreferences by lazy { TimerPreferences(this) }
    val timerEngine: TimerEngine by lazy {
        TimerEngine(this).also { it.repCounterView = repCounterController }
    }

    /** Single Room instance for the whole process (05-02). */
    val database: FlowtimerDatabase by lazy { FlowtimerDatabase.build(this) }

    /** Room repo for calibration profiles (B-11). Braucht die Datenbank selbst,
     *  weil jede Schreibaktion in einer Room-Write-Transaction laufen muss (261026-2A). */
    val calibrationRepository: RoomCalibrationProfileRepository by lazy {
        RoomCalibrationProfileRepository(database)
    }

    /** BLE provider wiring — SwitchingSensorProvider over BLE + Fake (B-9, INV-6). */
    val sensorProvider: com.flowtimer.sensor.domain.SensorProvider by lazy {
        val ble = BleSensorProvider(this, AppSensorDispatchers)
        val fake = FakeSensorProvider()
        SwitchingSensorProvider(ble, fake)
    }

    /** Bounded trace hand-off counter → shadow learner (plan §8.5). */
    val traceStore: TraceStore by lazy { TraceStore() }

    /** Raw-trace recorder: JSONL writer in debug builds, no-op in release. */
    val sensorTraceRecorder: com.flowtimer.app.sensor.diag.SensorTraceRecorder by lazy {
        com.flowtimer.app.sensor.diag.SensorTraceRecorders.create(this)
    }

    /** Shadow-only learner (plan §9.1): reports candidates, persists nothing. */
    val profileLearner: ProfileLearner by lazy {
        ProfileLearner.withRepository(
            scope = appScope,
            traceStore = traceStore,
            repository = calibrationRepository,
        )
    }

    /** App-scoped rep counter — owns the ActiveSetController lifecycle (B-19, TF-4). */
    val repCounterController: RepCounterController by lazy {
        RepCounterController(
            sensorProvider = sensorProvider,
            profileFor = { exId, devId ->
                (calibrationRepository.load(exId, devId) as? com.flowtimer.sensor.domain.SensorResult.Success)?.value
            },
            clock = object : com.flowtimer.sensor.domain.SensorClock {
                override fun elapsedRealtimeMs(): Long = android.os.SystemClock.elapsedRealtime()
                override fun epochMillis(): Long = System.currentTimeMillis()
            },
            scope = appScope,
            workerDispatcher = Dispatchers.Default,
            profiles = calibrationRepository::observeActive,
            traceStore = traceStore,
            counterEnabled = { timerPreferences.repCounterEnabled.first() },
            traceRecorder = sensorTraceRecorder,
        )
    }

    /**
     * Calibration wizard collecting right now (set by its ViewModel) —
     * one input of [foregroundNeeds]. Kept here so the FGS decision has
     * exactly one owner (plan §5.6).
     */
    val calibrationCollecting = MutableStateFlow(false)

    /**
     * Central foreground-service needs (plan §5.6): engine session, rest
     * music playback, counter streaming/calibration and BLE rights combined.
     * `TimerService` observes this flow; no screen derives its own truth.
     */
    val foregroundNeeds: StateFlow<ForegroundNeeds> by lazy {
        combine(
            timerEngine.state,
            restMusicOrchestrator.uiState,
            repCounterController.availability,
            repCounterController.phase,
            calibrationCollecting,
        ) { state, musicUi, availability, phase, calibrating ->
            ForegroundNeeds(
                timerSessionActive = state.sessionActive,
                mediaPlaybackActive = musicUi is com.flowtimer.app.restmusic.RestMusicUiState.Playing,
                counterStreaming =
                    availability == CounterAvailability.ACTIVE || phase == RepCounterPhase.COUNTING,
                calibrationActive = calibrating,
                blePermissionsGranted = BlePermissionPolicy.canConnect(this@FlowtimerApp),
                sdkInt = android.os.Build.VERSION.SDK_INT,
            )
        }
            .distinctUntilChanged()
            .stateIn(appScope, SharingStarted.Eagerly, ForegroundNeeds())
    }

    /** Single-writer session recorder (05-02, v2 model) — the only sessionEvents consumer. */
    val sessionRecorder: SessionRecorder by lazy {
        SessionRecorder(
            db = database,
            isDebugBuild = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
            learningSink = profileLearner,
        )
    }

    /** v4.0 Rest-Musik: library rows plus the copied audio under filesDir/resttracks (Phase 22). */
    val restTrackRepository: RestTrackRepository by lazy {
        RestTrackRepository(
            context = this,
            dao = database.restTrackDao(),
            probe = MediaMetadataProbe(this),
        )
    }

    /** v4.0 Phase 23: der MediaCodec-Pfad, der importierte Songs analysiert. */
    val trackAnalyzer: TrackAnalyzer by lazy { MediaCodecTrackAnalyzer() }

    /**
     * v4.0 Phase 23: Hintergrund-Analyse je Song. Einziger Einstiegspunkt —
     * die Bibliothek reiht nach dem Import ein und der Editor liest nur die
     * fertige Zeile.
     */
    val restMusicAnalysisRunner: RestMusicAnalysisRunner by lazy {
        RestMusicAnalysisRunner(
            dao = database.restTrackDao(),
            fileFor = restTrackRepository::fileFor,
            analyzer = trackAnalyzer,
            scope = appScope,
        )
    }

    /** v4.0 Phase 24: Modus, Song, Latenz-Offset und zuletzt gespielter Song. */
    val restMusicSettings: RestMusicSettings by lazy { RestMusicSettings(this) }

    /** v4.0 Phase 24: ExoPlayer hinter der Orchestrator-Schnittstelle. */
    val restMusicPlayer: RestMusicPlayer by lazy { ExoRestMusicPlayer(this) }

    /**
     * v4.0 Phase 24: waehlt den Song und richtet ihn auf das Restende aus.
     * Bekommt jeden Timer-Tick aus [onCreate]; die Rest-Karte, die den Zustand
     * anzeigt, folgt in Phase 25.
     */
    val restMusicOrchestrator: RestMusicOrchestrator by lazy {
        RestMusicOrchestrator(
            player = restMusicPlayer,
            library = restTrackRepository,
            settings = restMusicSettings,
            scope = appScope,
            onMeasurement = ::logRestMusicMeasurement,
        )
    }

    /**
     * Debug-only timing sample (Bauplan §12). Numbers only, no title and no
     * path: the log is meant for `adb logcat -s RESTMUSIC` during calibration.
     */
    private fun logRestMusicMeasurement(measurement: RestMusicMeasurement) {
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        Log.d(
            "RESTMUSIC",
            "drop=${measurement.dropMs} " +
                "deadline=${measurement.deadlineElapsedMs} " +
                "seek=${measurement.startMs} " +
                "positionAtDeadline=${measurement.positionAtDeadlineMs} " +
                "deltaMs=${measurement.deltaMs} " +
                "offset=${measurement.offsetMs} " +
                "audibleDelta=${measurement.audibleDeltaMs}",
        )
    }

    /** Sensor pipeline singleton; the engine controls it via the session flow (03-03). */
    val motionDetector: MotionDetector by lazy {
        MotionDetector(this, timerEngine).also { detector ->
            detector.listener = timerEngine
            timerEngine.motionDetector = detector
        }
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Phase 8: persists the onboarding-done flag off the UI thread. */
    fun completeOnboarding() {
        appScope.launch {
            timerPreferences.saveOnboardingDone()
        }
    }

    /** Dark mode toggle (Settings) — persisted off the UI thread. */
    fun setDarkMode(enabled: Boolean) {
        // Mirror synchronously for the NEXT launch's window background, then
        // persist. The mirror is what MainActivity can read before Compose (V4 §3.5).
        LaunchTheme.setDark(this, enabled)
        appScope.launch {
            timerPreferences.saveDarkMode(enabled)
        }
    }

    /** Phase 15: Auto-Modus toggle (Settings). */
    fun setAutoMode(enabled: Boolean) {
        appScope.launch {
            timerPreferences.saveAutoMode(enabled)
        }
    }

    /**
     * Phase 15: two-tap "Alle Daten löschen" — wipes the training-tracking
     * tables (exercises, set_logs, sessions + session_sets via CASCADE,
     * targets) back to the empty library (Bauplan §Phase 15.3).
     */
    fun deleteAllTrainingData() {
        // Plan §6.4: counter, trace store and shadow queue stop FIRST, so no
        // learner can write a trace/profile object back after the wipe.
        repCounterController.abort(SetAbortReason.CLEARED)
        profileLearner.clearQueue()
        appScope.launch {
            // Strictly ordered through the engine's recording channel:
            // endSession() first (it emits SessionEnded if a session is still
            // live), then the wipe. The wipe also clears the recorder's open
            // session id — wiping the tables alone left SessionRecorder
            // pointing at a row that no longer existed, so every later set
            // insert failed on the foreign key and the failure disappeared in
            // the recorder's catch. The DB write itself stays in the
            // recorder, the single writer (05-02).
            timerEngine.endSession()
            timerEngine.emitTrainingEvent(TrainingDataWiped(timestamp = System.currentTimeMillis()))
            // The persisted plan draft references exercises; reset it too.
            timerPreferences.savePlanDraft("", "")
        }
    }

    override fun onCreate() {
        super.onCreate()
        // Eagerly wire the sensor pipeline so session start/end can control it
        // regardless of UI access order.
        motionDetector

        // Plan §4.1: switching the counter off mid-set aborts only the
        // counter; session and rest continue untouched. The controller's
        // own counterEnabled gate covers starts; this covers the live set.
        appScope.launch {
            timerPreferences.repCounterEnabled.collect { enabled ->
                if (!enabled && repCounterController.phase.value != RepCounterPhase.IDLE) {
                    repCounterController.abort(SetAbortReason.CLEARED)
                }
            }
        }

        // Materialise the central FGS needs flow (TimerService collects it).
        foregroundNeeds

        // 06-03: notification only in the background. The process-wide
        // lifecycle observer flips the engine's foreground flag; the engine
        // then decides when the TimerService (and its notification) runs.
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                timerEngine.onAppBackgrounded()
            }

            override fun onStart(owner: LifecycleOwner) {
                timerEngine.onAppForegrounded()
            }
        })

        // 06-03: the rest-end feedback must fire even without a running
        // TimerService (foreground runs have none) — so the app-scope
        // collector owns it, and the service sticks to notification duty.
        appScope.launch {
            var previousPhase: TimerPhase? = null
            var previousRemaining = 0
            timerEngine.state.collect { state ->
                if (previousPhase == TimerPhase.Running && state.phase == TimerPhase.Overtime) {
                    // In announcement mode the spoken countdown from ten IS
                    // the end signal — so the chime is replaced, the
                    // vibration stays.
                    val announcementMode = timerEngine.soundMode.value == SoundMode.ANNOUNCEMENT
                    RestFeedback.play(
                        this@FlowtimerApp,
                        timerEngine.soundUri.value,
                        timerEngine.soundVolume.value,
                        timerEngine.vibrationDurationMs.value.toLong(),
                        soundEnabled = timerEngine.soundEnabled.value && !announcementMode,
                        duckAudio = timerEngine.duckAudio.value,
                    )
                }
                // UAT (tone ~1 s late): MediaPlayer.prepare() of the chime is
                // paid while the countdown runs, so the end-of-rest start is
                // immediate.
                if (state.phase == TimerPhase.Running && previousPhase != TimerPhase.Running) {
                    if (timerEngine.soundMode.value != SoundMode.ANNOUNCEMENT) {
                        RestFeedback.prepare(
                            this@FlowtimerApp,
                            timerEngine.soundUri.value,
                            timerEngine.soundVolume.value,
                        )
                    }
                }
                // The spoken announcement: one minute, thirty seconds, a
                // countdown from ten. Only while a rest is actually counting
                // down, and only when the sound is on.
                if (state.phase == TimerPhase.Running &&
                    timerEngine.soundEnabled.value &&
                    timerEngine.soundMode.value == SoundMode.ANNOUNCEMENT
                ) {
                    SoundAnnouncement.thresholdCrossed(previousRemaining, state.remainingSeconds)
                        ?.let { threshold ->
                            RestFeedback.announce(
                                this@FlowtimerApp,
                                threshold,
                                timerEngine.soundVolume.value,
                            )
                        }
                }
                previousPhase = state.phase
                previousRemaining = state.remainingSeconds
            }
        }

        // v4.0 Phase 24: the rest music follows every timer tick. Its own
        // collector on purpose — the orchestrator is thread-agnostic and the
        // chime/announcement path above must stay untouched. The app scope is
        // the whole lifetime of the process, so there is nothing to cancel.
        appScope.launch {
            timerEngine.state.collect { restMusicOrchestrator.onTimerState(it) }
        }

        // Rows from an older analysis are unplayable until re-analysed; do it
        // in the background instead of leaving the user to find the button.
        appScope.launch {
            try {
                restMusicAnalysisRunner.enqueueOutdated()
            } catch (_: Throwable) {
                // Best-effort; the library still offers "Erneut analysieren".
            }
        }

        // POL-02: every start removes orphaned custom chimes — only the
        // file the active preference points at survives.
        appScope.launch {
            try {
                SoundStore.cleanup(this@FlowtimerApp, timerPreferences.soundUri.first())
            } catch (_: Throwable) {
                // Best-effort; a cleanup failure must never block the app.
            }
        }

        // V4 §3.5: seed the synchronous launch-theme mirror from the
        // authoritative DataStore value. This is what corrects a user who
        // switched to light mode before the mirror existed, and what keeps the
        // mirror honest if it ever drifts.
        appScope.launch {
            try {
                LaunchTheme.seed(this@FlowtimerApp, timerPreferences.darkMode.first())
            } catch (_: Throwable) {
                // Best-effort: the mirror's own default (dark) is the app default.
            }
        }

        // 05-02/05-03: recovery first (production behavior — NOT debug
        // only), then the debug dump, then exactly one session-events
        // collector per process. Sequenced in a single coroutine so a
        // freshly started session can never be finalized as RECOVERED and
        // the dump deterministically reflects the post-recovery state.
        appScope.launch {
            try {
                sessionRecorder.recoverOpenSessions()
            } catch (t: Throwable) {
                Log.w("FlowtimerApp", "session recovery failed", t)
            }
            // Debug boot check: proves Room codegen on device and dumps the
            // session store so phase verifications can read it from logcat.
            // Release instances skip this completely — no DB access, no log.
            if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                try {
                    DebugDump.dump(database)
                } catch (t: Throwable) {
                    Log.d("SessionDb", "debug boot check FAILED", t)
                }
            }
            timerEngine.sessionEvents.collect { sessionRecorder.onEvent(it) }
        }
    }
}
