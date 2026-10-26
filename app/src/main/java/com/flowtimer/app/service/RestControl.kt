package com.flowtimer.app.service

import com.flowtimer.app.data.RestTrigger
import com.flowtimer.app.data.recording.SessionEvent
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The part of [TimerEngine] that a training session actually needs (V4 §2.8).
 *
 * The orchestrator used to take the concrete engine — a 760-line, `Context`,
 * sensor, service and notification machine — so the session cycle (work, rest,
 * pause, skip, finish) could not be tested without an Android device. Narrowing
 * the dependency to this interface is what makes `SessionControllerTest`
 * possible; the engine is the only production implementation.
 */
interface RestControl {
    val repCounterView: com.flowtimer.app.sensor.RepCounterView
        get() = com.flowtimer.app.sensor.NoRepCounterView

    /** Countdown / motion state, surfaced to the UI unchanged. */
    val state: StateFlow<TimerState>

    /** One-shot physical motion signals for the sensor-trust animation. */
    val sensorSignals: SharedFlow<SensorSignal>

    /** True when the system rejected the foreground-service start. */
    val backgroundAnchorFailed: StateFlow<Boolean>

    /**
     * Which event starts the rest countdown (or MANUAL for buttons only).
     * The stage needs it live: in MANUAL mode neither the "Set läuft" card
     * nor the sensor-armed indicator may appear.
     */
    val restTrigger: StateFlow<RestTrigger>

    /**
     * The session's set semantics. Null means the engine runs its own legacy
     * standalone flow (no workout, just the countdown).
     */
    var trainingListener: TrainingListener?

    /** Activates motion detection for a session. */
    fun startSession()

    /** Ends the session: sensors off, service torn down. */
    fun endSession()

    /** Starts a rest countdown without touching the saved preset. */
    fun startRest(seconds: Int, label: String? = null)

    /** Cancels the countdown (no rest while working). */
    fun stop()

    /** Freezes a running countdown. */
    fun pause()

    /** Continues a frozen countdown. */
    fun resume()

    /** Emits a recording event through the single session event channel. */
    fun emitTrainingEvent(event: SessionEvent)

    /**
     * Publishes what the notification shows during the work stage: the
     * exercise, its set count and the two values the user can type into the
     * notification.
     *
     * The notification reads only from the engine (the one app-scoped place),
     * so the session state has to be pushed there.
     */
    fun updateSessionInfo(
        exerciseName: String?,
        totalSets: Int,
        weightKg: Double?,
        reps: Int?,
    ) {}

    /** A weight was typed into the notification. */
    fun setPendingWeight(kg: Double) {}

    /** A rep count was typed into the notification. */
    fun setPendingReps(reps: Int) {}

    /**
     * The notification's "Satz loggen" button: log the set with the entered
     * values and start the rest.
     */
    fun logSetFromNotification() {}
}

/**
 * Callbacks the engine raises at the branch points that carry set semantics.
 * Extracted from [TimerEngine] so a fake can drive the orchestrator in a test.
 */
interface TrainingListener {
    fun onSetStarted()
    fun onSetCompleted(trigger: com.flowtimer.app.data.recording.TriggerSource)
    fun onSkipRest()

    /**
     * The notification asked to log the set with the values typed into it.
     *
     * The notification cannot log a set itself: the session state (the
     * exercise, the set counter, the PR bookkeeping) lives in the session
     * controller. So the engine forwards the request and the controller does
     * the work — the same split as every other set semantic.
     */
    fun onLogSetFromNotification() {}

    /**
     * One of the two values typed into the notification changed.
     *
     * The stage shows the same values, so a weight entered in the
     * notification and one entered on the screen are the same number.
     */
    fun onPendingValuesChanged(weightKg: Double?, reps: Int?) {}
}
