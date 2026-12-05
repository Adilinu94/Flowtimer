package com.flowtimer.app.ui.session

import android.content.Context
import android.os.SystemClock
import com.flowtimer.app.data.RestTrigger
import com.flowtimer.app.data.SessionPreferences
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.data.recording.SessionEnded
import com.flowtimer.app.data.recording.SessionStarted
import com.flowtimer.app.data.recording.SetCompleted
import com.flowtimer.app.data.recording.TriggerSource
import com.flowtimer.app.domain.DEFAULT_SESSION_REPS
import com.flowtimer.app.domain.DEFAULT_SESSION_SETS
import com.flowtimer.app.domain.Phase
import com.flowtimer.app.domain.RestTiming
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
import com.flowtimer.app.sensor.*
import com.flowtimer.sensor.domain.SetAbortReason
import kotlinx.coroutines.Job
import java.util.UUID
import com.flowtimer.app.service.RestControl
import com.flowtimer.app.service.RestFeedback
import com.flowtimer.app.service.TimerPhase
import com.flowtimer.app.service.TrainingListener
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
import kotlin.math.round

/**
 * Phase 13 orchestrator: owns the pure [SessionState] (which exercise/set/
 * weight/reps, PR detection) and bridges it to the existing [TimerEngine]
 * (rest countdown + motion detection + foreground-service/notification) and
 * the write-ahead [SessionRecorder] (via [TimerEngine.emitTrainingEvent]).
 *
 * The engine keeps running its own countdown and sensor pipeline; this class
 * only re-points the *semantics* of set-completion and rest-skip through
 * [TrainingListener], so the legacy standalone flow is untouched.
 *
 * It talks to the engine through [RestControl] rather than the concrete class
 * (V4 §2.8): the whole work/rest/pause/finish cycle is then a plain JVM test
 * against a fake, instead of needing a device, sensors and a foreground service.
 */
class SessionController(
    private val exerciseIds: List<String>,
    val sessionName: String, // public: the DONE subtitle renders it
    private val db: FlowtimerDatabase,
    private val engine: RestControl,
    private val preferences: SessionPreferences,
    private val context: Context,
    /**
     * Optionaler Zähler (BLE). Null = kein Chip / deaktiviert — INV-6:
     * der Controller ist ohne ihn vollständig bedienbar.
     */
    private val repCounter: RepCounterCommands? = null,
    /**
     * What the caller already knows about the exercises (V4 §2.7). Previewed
     * immediately, replaced by the database read a moment later — the stage used
     * to render nothing at all until that read returned, which is the exact
     * moment a workout starts.
     */
    private val previewItems: List<SessionItem> = emptyList(),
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

    /**
     * True after the system rejected the foreground-service start. Motion
     * detection cannot be guaranteed with the screen off in that state, so the
     * stage shows a warning instead of pretending everything is fine (V4 §3.1).
     */
    val backgroundAnchorFailed: StateFlow<Boolean> = engine.backgroundAnchorFailed

    /**
     * Monotonic session start (elapsedRealtime) for the DONE duration stat —
     * null until started. Wall clock is the wrong clock for a duration: a DST
     * switch or a clock sync mid-session shifted the reported duration.
     */
    private val _sessionStartedElapsed = MutableStateFlow<Long?>(null)
    val sessionStartedElapsed: StateFlow<Long?> = _sessionStartedElapsed.asStateFlow()

    /**
     * Auto-Modus (pick-up logs the set). Collected live, not read once: the
     * toggle in Settings used to have no effect on a session that was already
     * running — the new value only arrived with the next session.
     */
    private val _autoMode = MutableStateFlow(true)
    val autoMode: StateFlow<Boolean> = _autoMode.asStateFlow()

    /**
     * Rest-start trigger, surfaced unchanged from the engine (same live
     * rationale as [autoMode] — a mid-session switch to MANUAL must hide the
     * sensor UI immediately).
     */
    val restTrigger: StateFlow<RestTrigger> get() = engine.restTrigger

    /**
     * Rest bookkeeping for the recording — the rest that PRECEDED the next set.
     * Shared with the engine (V4 §2.6); previously this class carried its own
     * copy of the same five fields and the same formulas, which is how two
     * answers to one question happen.
     */
    private val timing = RestTiming(
        wallClockMs = { System.currentTimeMillis() },
        elapsedMs = { SystemClock.elapsedRealtime() },
    )
    private var restPerExercise: Map<String, Int> = emptyMap()
    private var finished = false
    private val sessionToken = UUID.randomUUID().toString()
    private var setToken = UUID.randomUUID().toString()
    private val sourceTracker = RepSourceTracker()
    private var counterStart: Job? = null
    private var pendingTraceExpiry: Job? = null
    private var counterEngaged = false
    private var pendingState: SessionState? = null
    private val _pendingProposal = MutableStateFlow<PendingRepProposal?>(null)
    val pendingProposal = _pendingProposal.asStateFlow()
    private val _closeNeedsConfirmation = MutableStateFlow(false)
    val closeNeedsConfirmation = _closeNeedsConfirmation.asStateFlow()
    val repCounterView: RepCounterView get() = repCounter ?: engine.repCounterView

    private fun setKey() = CounterSetKey(sessionToken, setToken, _sessionState.value!!.current.id)

    private val trainingListener = object : TrainingListener {
        override fun onSetStarted() {
            if (_pendingProposal.value != null || _sessionState.value?.phase != Phase.WORK) return
            if (counterEngaged || counterStart?.isActive == true) return
            timing.onSetStarted()
            startCounter()
        }

        override fun onSetCompleted(trigger: TriggerSource) {
            // Sensor pick-up only logs when Auto-Modus is on; the manual
            // button path is unconditional (it is the explicit user action).
            if (trigger == TriggerSource.SENSOR && !_autoMode.value) {
                val key = _sessionState.value?.let { setKey() } ?: return
                scope.launch { repCounter?.finish(key) }
                return
            }
            logSet(trigger)
        }

        override fun onSkipRest() {
            doSkipRest()
        }

        /**
         * The notification's "Satz loggen" button: log the set with the
         * values typed into the notification and start the rest.
         */
        override fun onLogSetFromNotification() {
            logSet(TriggerSource.MANUAL)
        }

        /**
         * A value typed into the notification belongs to the same set as one
         * typed on the stage — so it lands in the session state and the stage
         * shows it too.
         */
        override fun onPendingValuesChanged(weightKg: Double?, reps: Int?) {
            if (_pendingProposal.value != null) {
                if (reps != null) editPendingReps(reps)
                return
            }
            // Live count was visible during a counted set (WORK panel) —
            // such edits are assisted corrections, never blind truth (§8.2).
            if (reps != null) sourceTracker.noteUserEdit(afterLiveVisible = counterEngaged)
            update { st ->
                var next = st
                if (weightKg != null) next = next.copy(curW = round(weightKg * 100) / 100.0)
                if (reps != null) next = next.copy(curR = reps.coerceAtLeast(1))
                next
            }
        }
    }

    init {
        // Optimistic first frame (V4 §2.7): the names/sets are known the moment
        // the user taps "start", so the stage never opens empty.
        if (previewItems.isNotEmpty()) {
            _sessionState.value = startSession(
                items = previewItems,
                restDefault = engine.state.value.selectedPreset,
                preBest = emptyMap(),
            )
            _sessionStartedElapsed.value = SystemClock.elapsedRealtime()
        }
        scope.launch {
            restPerExercise = preferences.restPerExercise.first()
            start()
        }
        scope.launch {
            preferences.autoMode.collect { _autoMode.value = it }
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
                    if (_pendingProposal.value != null) deferAdvance() else advanceToNext(st)
                }
                previous = s.phase
            }
        }
    }

    /** Build the initial state from the exercises + last logged sets (prefill). */
    private suspend fun start() {
        val exercises = exerciseDao.byIds(exerciseIds)
        if (exercises.isEmpty()) return

        // The set count the caller already knows (§3.4 "repeat this workout"
        // passes the number of sets actually performed) must survive the
        // prefill — hardcoding the default here would quietly turn a repeated
        // 5-set workout back into a 3-set one.
        val previewById = previewItems.associateBy { it.id }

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
                sets = previewById[ex.id]?.sets ?: DEFAULT_SESSION_SETS,
                reps = (last?.reps ?: DEFAULT_SESSION_REPS).toString(),
                suggestW = last?.weightKg ?: 0.0,
            )
        }

        val restDefault = restPerExercise[exercises.first().id]
            ?: engine.state.value.selectedPreset
        _sessionState.value = startSession(items, restDefault, preBest)
        publishToEngine()
        // Only set when the optimistic frame did not already start the clock.
        if (_sessionStartedElapsed.value == null) {
            _sessionStartedElapsed.value = SystemClock.elapsedRealtime()
        }
        timing.reset()

        // Attach the listener BEFORE starting the engine session so the
        // engine's own SessionStarted is suppressed; this class emits its own
        // (with the workout name) through the same recording channel.
        engine.trainingListener = trainingListener
        engine.emitTrainingEvent(
            SessionStarted(
                timestamp = System.currentTimeMillis(),
                presetSeconds = engine.state.value.selectedPreset,
                name = sessionName,
                monotonicMs = SystemClock.elapsedRealtime(),
                sessionToken = sessionToken,
            ),
        )
        engine.startSession()
    }

    /** Log the current set (manual button or auto sensor pick-up). */
    private fun logSet(trigger: TriggerSource) {
        val st = _sessionState.value ?: return
        if (st.phase != Phase.WORK || _pendingProposal.value != null || finished) return
        val item = st.current
        val key = setKey()
        val snapshot = timing.snapshot(fromSensor = trigger == TriggerSource.SENSOR)
        val engaged = counterEngaged || counterStart?.isActive == true ||
            repCounter?.lastResult?.value?.key?.set == key
        if (engaged) {
            val finalSet = st.setNum >= item.sets && st.idx == st.items.lastIndex
            pendingState = st
            _pendingProposal.value = PendingRepProposal(key, item.name, st.curW, st.curR, st.curR,
                snapshot, trigger, System.currentTimeMillis(), finalSet,
                userEdited = sourceTracker.edited,
                origin = if (sourceTracker.edited) RepConfirmationOrigin.MANUAL_ENTRY else RepConfirmationOrigin.PLANNED_FALLBACK)
            // Display-only phase. No doneSet/log/PR/volume until explicit confirmation.
            _sessionState.value = st.copy(phase = if (finalSet) Phase.DONE else Phase.REST)
            timing.onSetLogged()
            if (finalSet) engine.stop() else {
                rememberRest(item.id, st.restTotal)
                timing.onRestStarted(st.restTotal)
                engine.startRest(st.restTotal, item.name)
            }
            scope.launch {
                val result = repCounter?.finish(key)?.takeIf { it.key.set == key }
                counterStart?.join()
                val pending = _pendingProposal.value?.takeIf { it.set == key } ?: return@launch
                // Plan §8.3 default selection (pre-fill only, never a save):
                // pre-boundary edit wins; else usable live; else HIGH recount;
                // else planned. Edits made while PREPARING are preserved.
                val withDefault =
                    if (pending.userEdited) {
                        pending
                    } else when {
                        result?.usable == true ->
                            pending.copy(confirmedReps = result.countedReps, origin = RepConfirmationOrigin.LIVE_ACCEPTED)

                        result?.recount?.isSuggestion == true && result.recount.count > 0 ->
                            pending.copy(confirmedReps = result.recount.count, origin = RepConfirmationOrigin.RECOUNT_ACCEPTED)

                        else -> pending
                    }
                _pendingProposal.value = withDefault.copy(result = result, ready = true)
                pendingTraceExpiry?.cancel()
                pendingTraceExpiry = scope.launch {
                    kotlinx.coroutines.delay(RepCounterController.RESULT_RETENTION_MS)
                    val current = _pendingProposal.value?.takeIf { it.set == key } ?: return@launch
                    _pendingProposal.value = current.copy(result = current.result?.copy(trace = null))
                }
                if (!counterEngaged && result == null) {
                    // A delayed lookup found no counter. Preserve the existing
                    // manual path without an impossible sensor confirmation gate.
                    commitPending(_pendingProposal.value!!, engaged = false)
                }
            }
            return
        }
        val done = doneSet(st)
        _sessionState.value = done.state

        // One snapshot for both numbers — see RestTiming for the convention.
        // Paused time is already excluded from restActualSeconds (V4 §2.2).

        // Haptic punctuation: manual logging gets the single confirm tick; a
        // sensor pick-up already fired the distinctive double-tick in the
        // engine (RestFeedback.sensorTrigger) — firing both would triple-pulse.
        if (trigger == TriggerSource.MANUAL) RestFeedback.tick(context)

        engine.emitTrainingEvent(
            SetCompleted(
                timestamp = System.currentTimeMillis(),
                setIndex = done.state.completedSets,
                setStartedAt = snapshot.setStartedAt,
                restTargetSeconds = snapshot.restTargetSeconds,
                restActualSeconds = snapshot.restActualSeconds,
                overtimeSeconds = snapshot.overtimeSeconds,
                trigger = trigger,
                exerciseId = item.id,
                exerciseName = item.name,
                weightKg = st.curW,
                reps = st.curR,
                isPr = done.pr,
                repSource = RepSource.MANUAL.name,
                setToken = key.setToken,
                sessionToken = sessionToken,
            ),
        )

        timing.onSetLogged()

        if (done.state.phase == Phase.DONE) {
            // Session over: the summary renders from the in-memory state; the
            // open session row is finalized when the user taps "Fertig" (or
            // backs out — onCleared) so a killed process still recovers.
            engine.stop()
        } else {
            rememberRest(item.id, done.state.restTotal)
            timing.onRestStarted(done.state.restTotal)
            engine.startRest(done.state.restTotal, item.name)
        }
    }

    /** Skip the current rest (notification action or in-app button). */
    private fun doSkipRest() {
        val st = _sessionState.value ?: return
        if (st.phase != Phase.REST) return
        if (_pendingProposal.value != null) deferAdvance() else advanceToNext(st)
    }

    /** Rest finished (countdown → overtime) or skipped: enter the next WORK. */
    private fun advanceToNext(st: SessionState) {
        val next = advanceFromRest(st)
        val withRest = next.copy(restTotal = restPerExercise[next.current.id] ?: next.restTotal)
        _sessionState.value = withRest
        setToken = UUID.randomUUID().toString()
        sourceTracker.reset()
        counterEngaged = false
        counterStart = null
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

    fun adjustWeight(dir: Int) {
        if (_pendingProposal.value != null) return
        update { adjustW(it, dir) }
    }

    fun adjustReps(dir: Int) {
        if (_pendingProposal.value != null) { editPendingReps(_pendingProposal.value!!.confirmedReps + dir); return }
        sourceTracker.noteUserEdit(afterLiveVisible = counterEngaged)
        update { adjustR(it, dir) }
    }

    /** Add another set to the current exercise after the session finished. */
    fun addSet() {
        if (_pendingProposal.value != null) return
        setToken = UUID.randomUUID().toString()
        sourceTracker.reset()
        counterEngaged = false
        counterStart = null
        update { addSet(it) }
    }

    fun setWeight(kg: Double) {
        if (_pendingProposal.value != null) return // weight belongs to the physical boundary
        update { it.copy(curW = round(kg * 100) / 100.0) }
    }

    fun setReps(reps: Int) {
        if (_pendingProposal.value != null) { editPendingReps(reps); return }
        sourceTracker.noteUserEdit(afterLiveVisible = counterEngaged)
        update { it.copy(curR = reps.coerceAtLeast(1)) }
    }

    fun startCounter() {
        if (_pendingProposal.value != null || _sessionState.value?.phase != Phase.WORK ||
            counterStart?.isActive == true || (counterEngaged && repCounter?.phase?.value != RepCounterPhase.STOPPED)) return
        val key = setKey()
        counterStart = scope.launch {
            val started = repCounter?.start(key) == true
            counterEngaged = counterEngaged || started
        }
    }

    fun stopCounter() {
        val key = _sessionState.value?.let { setKey() } ?: return
        scope.launch { repCounter?.stopCounting(key) }
    }

    private fun deferAdvance() {
        _pendingProposal.value = _pendingProposal.value?.copy(advanceDeferred = true)
    }

    fun editPendingReps(reps: Int, setToken: String? = _pendingProposal.value?.set?.setToken) {
        val p = _pendingProposal.value?.takeIf { it.set.setToken == setToken } ?: return
        // Pending only exists after an engaged counter whose live value was
        // visible during WORK — pending edits are assisted by definition.
        sourceTracker.noteUserEdit(afterLiveVisible = true)
        _pendingProposal.value = p.copy(confirmedReps = reps.coerceAtLeast(1),
            origin = RepConfirmationOrigin.MANUAL_ENTRY, userEdited = true)
    }

    /** Selection is explicit; merely receiving a result never overwrites typed reps. */
    fun choosePending(origin: RepConfirmationOrigin, setToken: String? = _pendingProposal.value?.set?.setToken): Boolean {
        val p = _pendingProposal.value?.takeIf { it.set.setToken == setToken } ?: return false
        if (!p.ready) return false
        val count = when (origin) {
            RepConfirmationOrigin.MANUAL_ENTRY -> if (p.userEdited) p.confirmedReps else return false
            RepConfirmationOrigin.PLANNED_FALLBACK -> p.plannedReps
            RepConfirmationOrigin.LIVE_ACCEPTED -> p.result?.takeIf { it.usable }?.countedReps ?: return false
            RepConfirmationOrigin.RECOUNT_ACCEPTED -> p.result?.takeIf { it.usable }?.recount
                ?.takeIf { it.isSuggestion && it.count > 0 }?.count ?: return false
        }
        _pendingProposal.value = p.copy(confirmedReps = count, origin = origin,
            userEdited = origin == RepConfirmationOrigin.MANUAL_ENTRY)
        return true
    }

    /** Keyed idempotent save API for group 3C. Only this owner emits training truth. */
    fun confirmPending(setToken: String): Boolean {
        val p = _pendingProposal.value?.takeIf { it.set.setToken == setToken && it.ready } ?: return false
        return commitPending(p, engaged = true)
    }

    private fun commitPending(p: PendingRepProposal, engaged: Boolean): Boolean {
        val st = pendingState ?: return false
        val done = doneSet(st.copy(curR = p.confirmedReps, curW = p.weightKg))
        val source = sourceTracker.source(engaged, p.origin)
        _pendingProposal.value = null
        pendingTraceExpiry?.cancel()
        _closeNeedsConfirmation.value = false
        pendingState = null
        _sessionState.value = done.state
        val result = p.result
        val truthQuality = sourceTracker.truthQuality(engaged, p.origin)
        engine.emitTrainingEvent(SetCompleted(p.completedAt, done.state.completedSets,
            p.timing.setStartedAt, p.timing.restTargetSeconds, p.timing.restActualSeconds,
            p.timing.overtimeSeconds, p.trigger, p.set.exerciseId, p.exerciseName, p.weightKg,
            p.confirmedReps, done.pr, source.name, result?.countedReps, p.set.setToken,
            // Plan §8.5: the queue payload is trace-free; the trace itself
            // is already in the TraceStore (put there by the controller at
            // stop time) and the learner takes it by RepResultKey.
            if (engaged) ConfirmedSetLearning(p.set, p.confirmedReps, source, p.origin,
                independentlyConfirmed = truthQuality == TruthQuality.BLIND_MANUAL,
                result = result?.copy(trace = null), truthQuality = truthQuality) else null,
            sessionToken = sessionToken))
        result?.let { repCounter?.consume(it.key) }
        counterEngaged = false
        if (p.trigger == TriggerSource.MANUAL) RestFeedback.tick(context)
        if (p.advanceDeferred && !p.finalSet) advanceToNext(done.state)
        publishToEngine()
        return true
    }

    fun discardPending() {
        pendingTraceExpiry?.cancel()
        _closeNeedsConfirmation.value = false
        _pendingProposal.value?.result?.let {
            repCounter?.consume(it.key)
            repCounter?.forgetTrace(it.key)
        }
        _pendingProposal.value = null
        pendingState = null
        _sessionState.value?.let { repCounter?.abortSet(setKey(), SetAbortReason.CLEARED) }
    }

    /** Change the rest duration while resting (restarts the countdown). */
    fun selectRest(seconds: Int) {
        if (_pendingProposal.value != null) return
        val st = _sessionState.value ?: return
        val updated = setRest(st, seconds)
        if (updated.phase != Phase.REST) return
        _sessionState.value = updated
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
        if (_pendingProposal.value != null) return
        val st = _sessionState.value ?: return
        if (st.phase != Phase.REST) return
        val remaining = engine.state.value.remainingSeconds
        val next = (remaining + deltaSeconds).coerceIn(5, 15 * 60)
        val updated = setRest(st, next)
        _sessionState.value = updated
        timing.retargetRest(updated.restTotal)
        engine.startRest(updated.restTotal, updated.current.name)
    }

    /**
     * Freeze the running countdown (V4 §2.2). Until now pause/resume existed
     * only as notification actions, which is the wrong place for the standard
     * "I have to step away for a moment" case.
     *
     * The pause is registered with [timing] before the engine state flips, so
     * the frozen stretch can never be billed as rest when the set is logged.
     */
    fun pauseRest() {
        // Plan §4.4: pause/resume stay available during pending — they do
        // not touch the frozen boundary or the deferred advance target.
        val st = _sessionState.value ?: return
        if (st.phase != Phase.REST) return
        if (engine.state.value.phase != TimerPhase.Running) return
        timing.onPaused()
        engine.pause()
    }

    /** Continue a frozen countdown. */
    fun resumeRest() {
        // Exception from the pending guard, as in pauseRest (plan §4.4).
        val st = _sessionState.value ?: return
        if (st.phase != Phase.REST) return
        if (engine.state.value.phase != TimerPhase.Paused) return
        timing.onResumed()
        engine.resume()
    }

    /** Finalize the session (the "Fertig" button on the summary). */
    fun finish(): Boolean {
        if (_pendingProposal.value != null) { _closeNeedsConfirmation.value = true; return false }
        if (finished) return true
        finished = true
        RestFeedback.tick(context)
        engine.emitTrainingEvent(
            SessionEnded(
                timestamp = System.currentTimeMillis(),
                monotonicMs = SystemClock.elapsedRealtime(),
            ),
        )
        engine.endSession()
        detachListener()
        _sessionState.value?.let { repCounter?.abortSet(setKey(), SetAbortReason.EXERCISE_FINISHED) }
        return true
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
        discardPending() // teardown cannot show a dialog; committed sets still finalize
        finish()
        detachListener()
        scope.cancel()
    }

    private inline fun update(transform: (SessionState) -> SessionState) {
        _sessionState.value = _sessionState.value?.let(transform)
        publishToEngine()
    }

    /**
     * What the notification needs to show the work stage: the exercise, its
     * set count and the two values the user can type into the notification.
     *
     * The engine is app-scoped and the notification reads only from it, so
     * the session state has to be published there. Every state change goes
     * through [update], so the notification can never show a stale value.
     */
    private fun publishToEngine() {
        val st = _sessionState.value ?: return
        engine.updateSessionInfo(
            exerciseName = st.current.name,
            totalSets = st.totalSets,
            weightKg = st.curW,
            reps = st.curR,
        )
    }


}
