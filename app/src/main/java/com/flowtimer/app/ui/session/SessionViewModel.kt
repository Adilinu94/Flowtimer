package com.flowtimer.app.ui.session

import android.app.Application
import androidx.lifecycle.ViewModel
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.service.TimerEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Owner of the live training session.
 *
 * The [SessionController] used to be `remember`ed inside [SessionScreen], which
 * tied a process-wide session to a composable's lifetime. Two things broke with
 * that:
 *
 * 1. Activity recreation (rotation, unfolding, split-screen — all of them
 *    possible on large screens since Android 16 ignores the portrait lock for
 *    apps targeting API 36) created a SECOND controller, and the outgoing one
 *    was disposed -> `finish()` -> the still-running session was finalized as
 *    COMPLETED while the sensors and foreground service kept running.
 * 2. Between the old controller's death and the new one's prefill the stage
 *    rendered as "no session", i.e. the user was dropped onto a running engine
 *    with no UI.
 *
 * The view model outlives configuration changes, so the controller (and with it
 * the pure [com.flowtimer.app.domain.SessionState], the recorder listener and
 * the rest-end observer) is created exactly once per session and survives the
 * recreation untouched. It is deliberately NOT restored from saved state: a
 * process death also destroys the app-scoped [TimerEngine], so there is no
 * session left to re-attach to — the write-ahead recorder marks the open row
 * RECOVERED and the app correctly starts at Home.
 */
class SessionViewModel(
    private val db: FlowtimerDatabase,
    private val engine: TimerEngine,
    private val preferences: TimerPreferences,
    // Typed as Application, not Context: a view model outlives the activity, so
    // holding an activity context here would leak it. SessionController only
    // ever needs it for system services (RestFeedback), i.e. the app context.
    private val application: Application,
    private val repCounter: com.flowtimer.app.sensor.RepCounterCommands? = null,
) : ViewModel() {

    private val _controller = MutableStateFlow<SessionController?>(null)

    /** The running session, or null when the stage should be closed. */
    val controller: StateFlow<SessionController?> = _controller.asStateFlow()

    /**
     * Start a session. Idempotent while one is running: a start request that
     * arrives from a stale callback must never orphan the controller that owns
     * the engine listener.
     */
    /**
     * [preview] is what the caller already knows about the exercises (name,
     * set count, muscle). It lets the stage paint the workout on the first frame
     * instead of waiting for the prefill query (V4 §2.7).
     */
    fun start(
        exerciseIds: List<String>,
        name: String,
        preview: List<com.flowtimer.app.domain.SessionItem> = emptyList(),
    ) {
        if (exerciseIds.isEmpty()) return
        if (_controller.value != null) return
        _controller.value = SessionController(
            exerciseIds = exerciseIds,
            sessionName = name,
            db = db,
            engine = engine,
            preferences = preferences,
            context = application,
            previewItems = preview,
            repCounter = repCounter,
        )
    }

    /**
     * Close the stage. Backing out mid-session finalizes it as COMPLETED with
     * the recorded sets ([SessionController.dispose] -> `finish()`); a killed
     * process falls back to RECOVERED in the recorder.
     */
    fun end() {
        val running = _controller.value ?: return
        if (!running.finish()) return
        _controller.value = null
        running.dispose()
    }

    /** Explicit discard choice for the pending-close dialog in group 3C. */
    fun discardPendingAndEnd() {
        _controller.value?.discardPending()
        end()
    }

    /**
     * Activity teardown: the session must not outlive its only owner. Note that
     * a configuration change does **not** clear this view model — that is the
     * whole point of owning the controller here (V4 §2.1).
     */
    override fun onCleared() {
        _controller.value?.dispose()
        _controller.value = null
    }
}
