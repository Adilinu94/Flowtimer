package com.flowtimer.app

import android.app.Application
import android.content.pm.ApplicationInfo
import android.util.Log
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.data.db.DebugDump
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.data.recording.SessionRecorder
import com.flowtimer.app.service.MotionDetector
import com.flowtimer.app.service.TimerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FlowtimerApp : Application() {
    val timerPreferences: TimerPreferences by lazy { TimerPreferences(this) }
    val timerEngine: TimerEngine by lazy { TimerEngine(this) }

    /** Single Room instance for the whole process (05-02). */
    val database: FlowtimerDatabase by lazy { FlowtimerDatabase.build(this) }

    /** Single-writer session recorder (05-02) — the only sessionEvents consumer. */
    val sessionRecorder: SessionRecorder by lazy {
        SessionRecorder(
            dao = database.sessionDao(),
            isDebugBuild = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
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

    override fun onCreate() {
        super.onCreate()
        // Eagerly wire the sensor pipeline so session start/end can control it
        // regardless of UI access order.
        motionDetector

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
                    DebugDump.dump(database.sessionDao())
                } catch (t: Throwable) {
                    Log.d("SessionDb", "debug boot check FAILED", t)
                }
            }
            timerEngine.sessionEvents.collect { sessionRecorder.onEvent(it) }
        }
    }
}
