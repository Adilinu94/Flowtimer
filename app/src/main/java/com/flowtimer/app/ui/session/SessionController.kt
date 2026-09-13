package com.flowtimer.app.ui.session

import android.content.Context
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.data.recording.SessionEnded
import com.flowtimer.app.data.recording.SessionStarted
import com.flowtimer.app.data.recording.SetCompleted
import com.flowtimer.app.data.recording.TriggerSource
import com.flowtimer.app.domain.Phase
import com.flowtimer.app.domain.SessionItem
import com.flowtimer.app.domain.SessionState
import com.flowtimer.app.domain.addSet
import com.flowtimer.app.domain.advanceFromRest
import com.flowtimer.app.domain.adjustR
import com.flowtimer.app.domain.adjustW
import com.flowtimer.app.domain.bestForLogs
import com.flowtimer.app.domain.doneSet
import com.flowtimer.app.domain.setRest
import com.flowtimer.app.domain.startSession
import com.flowtimer.app.service.RestFeedback
import com.flowtimer.app.service.TimerEngine
import com.flowtimer.app.service.TimerPhase
import com.flowtimer.app.service.TimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.round

/**
 * Phase 13 orchestrator: owns the pure [SessionState] (which exercise/set/
 * weight/reps, PR detection) and bridges it to the existing [TimerEngine]
 * (rest countdown + motion detection + foreground-service/notification) and
 * the write-ahead [SessionRecorder] (via [TimerEngine.emitTrainingEvent]).
 *
 * The engine keeps running its own countdown and sensor pipeline; this class
 * only re-points the *semantics* of set-completion and rest-skip through
 * [TimerEngine.TrainingListener], so the legacy standalone flow is untouched.
 */
class SessionController(
    private val exerciseIds: List<String>,
    val sessionName: String, // public: the DONE subtitle renders it
    private val db: FlowtimerDatabase,
    private val engine: TimerEngine,
    private val preferences: TimerPreferences,
    private val context: Context,
) {

    /** Own scope: the controller lives exactly as long as the session screen. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val exerciseDao = db.exerciseDao()
    private val setLogDao = db.setLogDao()

    private val _sessionState = MutableStateFlow<SessionState?>(null)
    val sessionState: StateFlow<SessionState?> = _sessionState.asStateFlow()

    /** Rest countdown / motion state, surfaced to the UI unchanged. */
    val engineState: StateFlow<TimerState> = engine.state

    /** One-shot physical motion signals for the sensor-trust animation. */
    val sensorSignals = engine.sensorSignals

    /** Wall-clock session start for the DONE duration stat (null until started). */
    private val _startedAt = MutableStateFlow<Long?>(null)
    val startedAt: StateFlow<Long?> = _startedAt.asStateFlow()

    /** Auto-Modus (pick-up logs the set); read once at start (toggle is Phase 15). */
    private val _autoMode = MutableStateFlow(true)
    val autoMode: StateFlow<Boolean> = _autoMode.asStateFlow()

    // Rest bookkeeping for the recording — the rest that PRECEDED the next set.
    private var restPerExercise: Map<String, Int> = emptyMap()
    private var lastRestStartedAt: Long? = null
    private var lastRestTarget = 0
    private var setStartedAt: Long? = null
    private var finished = false

    private val trainingListener = object : TimerEngine.TrainingListener {
        override fun onSetStarted() {
            setStartedAt = System.currentTimeMillis()
        }

        override fun onSetCompleted(trigger: TriggerSource) {
            // Sensor pick-up only logs when Auto-Modus is on; the manual
            // button path is unconditional (it is the explicit user action).
            if (trigger == TriggerSource.SENSOR && !_autoMode.value) return
            logSet(trigger)
        }

        override fun onSkipRest() {
            doSkipRest()
        }
    }

    init {
        scope.launch {
            _autoMode.value = preferences.autoMode.first()
            restPerExercise = preferences.restPerExercise.first()
            start()
        }
        observeRestEnd()
    }

    /**
     * When the rest countdown crosses zero (Running → Overtime) the engine
     * fires the rest-end feedback (FlowtimerApp collector); here the session
     * advances to the next WORK state — the ring is only a countdown during
     * rest, never a source of set semantics.
     */
    private fun observeRestEnd() {
        scope.launch {
            var previous: TimerPhase? = null
            engine.state.collect { s ->
                val st = _sessionState.value
                if (st != null && st.phase == Phase.REST &&
                    previous == TimerPhase.Running && s.phase == TimerPhase.Overtime
                ) {
                    advanceToNext(st)
                }
                previous = s.phase
            }
        }
    }

    /** Build the initial state from the exercises + last logged sets (prefill). */
    private suspend fun start() {
        val exercises = exerciseDao.byIds(exerciseIds)
        if (exercises.isEmpty()) return

        val preBest = mutableMapOf<String, Pair<Double, Int>>()
        val items = exercises.map { ex ->
            val sets = setLogDao.forExercise(ex.id)
            val best = bestForLogs(sets)
            if (best != null) preBest[ex.id] = best.weightKg to best.reps
            val last = sets.maxByOrNull { it.dateMs }
            SessionItem(
                id = ex.id,
                name = ex.name,
                muscle = ex.muscle,
                sets = DEFAULT_SETS,
                reps = (last?.reps ?: DEFAULT_REPS).toString(),
                suggestW = last?.weightKg ?: 0.0,
            )
        }

        val restDefault = restPerExercise[exercises.first().id]
            ?: engine.state.value.selectedPreset
        _sessionState.value = startSession(items, restDefault, preBest)
        _startedAt.value = System.currentTimeMillis()

        // Attach the listener BEFORE starting the engine session so the
        // engine's own SessionStarted is suppressed; this class emits its own
        // (with the workout name) through the same recording channel.
        engine.trainingListener = trainingListener
        engine.emitTrainingEvent(
            SessionStarted(
                timestamp = System.currentTimeMillis(),
                presetSeconds = engine.state.value.selectedPreset,
                name = sessionName,
            ),
        )
        engine.startSession()
    }

    /** Log the current set (manual button or auto sensor pick-up). */
    private fun logSet(trigger: TriggerSource) {
        val st = _sessionState.value ?: return
        if (st.phase != Phase.WORK) return
        val item = st.current
        val done = doneSet(st)
        _sessionState.value = done.state

        val now = System.currentTimeMillis()
        val restActualSeconds = when (trigger) {
            TriggerSource.SENSOR -> {
                val setStart = setStartedAt
                val restStart = lastRestStartedAt
                if (setStart != null && restStart != null) ((setStart - restStart) / 1000L).toInt() else 0
            }
            TriggerSource.MANUAL -> lastRestStartedAt?.let { ((now - it) / 1000L).toInt() } ?: 0
        }

        // Haptic punctuation: manual logging gets the single confirm tick; a
        // sensor pick-up already fired the distinctive double-tick in the
        // engine (RestFeedback.sensorTrigger) — firing both would triple-pulse.
        if (trigger == TriggerSource.MANUAL) RestFeedback.tick(context)

        engine.emitTrainingEvent(
            SetCompleted(
                timestamp = now,
                setIndex = done.state.completedSets,
                setStartedAt = setStartedAt ?: lastRestStartedAt ?: now,
                restTargetSeconds = lastRestTarget,
                restActualSeconds = restActualSeconds,
                overtimeSeconds = max(0, restActualSeconds - lastRestTarget),
                trigger = trigger,
                exerciseId = item.id,
                exerciseName = item.name,
                weightKg = st.curW,
                reps = st.curR,
                isPr = done.pr,
            ),
        )

        setStartedAt = null

        if (done.state.phase == Phase.DONE) {
            // Session over: the summary renders from the in-memory state; the
            // open session row is finalized when the user taps "Fertig" (or
            // backs out — onCleared) so a killed process still recovers.
            engine.stop()
        } else {
            rememberRest(item.id, done.state.restTotal)
            lastRestStartedAt = now
            lastRestTarget = done.state.restTotal
            engine.startRest(done.state.restTotal, item.name)
        }
    }

    /** Skip the current rest (notification action or in-app button). */
    private fun doSkipRest() {
        val st = _sessionState.value ?: return
        if (st.phase != Phase.REST) return
        advanceToNext(st)
    }

    /** Rest finished (countdown → overtime) or skipped: enter the next WORK. */
    private fun advanceToNext(st: SessionState) {
        val next = advanceFromRest(st)
        val withRest = next.copy(restTotal = restPerExercise[next.current.id] ?: next.restTotal)
        _sessionState.value = withRest
        engine.stop() // no countdown while working
    }

    private fun rememberRest(exerciseId: String, seconds: Int) {
        restPerExercise = restPerExercise + (exerciseId to seconds.coerceAtLeast(5))
        scope.launch { preferences.saveRestForExercise(exerciseId, seconds) }
    }

    /** Manual set logging (the "Satz loggen" button in WORK). */
    fun logSet() = logSet(TriggerSource.MANUAL)

    /** Skip the current rest from the UI. */
    fun skipRest() = doSkipRest()

    fun adjustWeight(dir: Int) = update { adjustW(it, dir) }

    fun adjustReps(dir: Int) = update { adjustR(it, dir) }

    /** Add another set to the current exercise after the session finished. */
    fun addSet() = update { addSet(it) }

    fun setWeight(kg: Double) = update { it.copy(curW = round(kg * 100) / 100.0) }

    fun setReps(reps: Int) = update { it.copy(curR = reps.coerceAtLeast(1)) }

    /** Change the rest duration while resting (restarts the countdown). */
    fun selectRest(seconds: Int) {
        val st = _sessionState.value ?: return
        val updated = setRest(st, seconds)
        if (updated.phase != Phase.REST) return
        _sessionState.value = updated
        lastRestTarget = updated.restTotal
        rememberRest(updated.current.id, updated.restTotal)
        engine.startRest(updated.restTotal, updated.current.name)
    }

    /**
     * In-flight correction (V2.1 transport row): shift the RUNNING countdown
     * by ±seconds around its current remaining time. Unlike [selectRest] this
     * does not persist the result as the exercise's default — a nudge is a
     * one-off correction, not a new preference.
     */
    fun nudgeRest(deltaSeconds: Int) {
        val st = _sessionState.value ?: return
        if (st.phase != Phase.REST) return
        val remaining = engine.state.value.remainingSeconds
        val next = (remaining + deltaSeconds).coerceIn(5, 15 * 60)
        val updated = setRest(st, next)
        _sessionState.value = updated
        lastRestTarget = updated.restTotal
        engine.startRest(updated.restTotal, updated.current.name)
    }

    /** Finalize the session (the "Fertig" button on the summary). */
    fun finish() {
        if (finished) return
        finished = true
        RestFeedback.tick(context)
        engine.emitTrainingEvent(SessionEnded(timestamp = System.currentTimeMillis()))
        engine.endSession()
        detachListener()
    }

    /**
     * Only clear the engine's listener when it is still ours. A replaced
     * controller (session key change) can attach itself before the outgoing one
     * is disposed — unconditionally nulling here would silently detach the new
     * session from the engine.
     */
    private fun detachListener() {
        if (engine.trainingListener === trainingListener) {
            engine.trainingListener = null
        }
    }

    /**
     * Backing out mid-session (or the screen leaving composition) finalizes
     * the session as COMPLETED with the recorded sets (write-ahead already
     * preserved them); a killed process falls back to RECOVERED in
     * SessionRecorder.recoverOpenSessions(). Cancels the controller scope so
     * the rest-end observer stops.
     */
    fun dispose() {
        finish()
        detachListener()
        scope.cancel()
    }

    private inline fun update(transform: (SessionState) -> SessionState) {
        _sessionState.value = _sessionState.value?.let(transform)
    }

    private companion object {
        const val DEFAULT_SETS = 3
        const val DEFAULT_REPS = 10
    }
}
