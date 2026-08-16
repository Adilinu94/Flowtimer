package com.flowtimer.app

import android.app.Application
import android.content.pm.ApplicationInfo
import android.util.Log
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.data.db.DebugDump
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.service.MotionDetector
import com.flowtimer.app.service.TimerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FlowtimerApp : Application() {
    val timerPreferences: TimerPreferences by lazy { TimerPreferences(this) }
    val timerEngine: TimerEngine by lazy { TimerEngine(this) }

    /** Sensor pipeline singleton; the engine controls it via the session flow (03-03). */
    val motionDetector: MotionDetector by lazy {
        MotionDetector(this, timerEngine).also { detector ->
            detector.listener = timerEngine
            timerEngine.motionDetector = detector
        }
    }

    override fun onCreate() {
        super.onCreate()
        // Eagerly wire the sensor pipeline so session start/end can control it
        // regardless of UI access order.
        motionDetector

        // Debug boot check (05-01): proves Room codegen on device and dumps
        // the session store so phase verifications can read it from logcat.
        // Release instances skip this completely — no DB access, no log.
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val db = FlowtimerDatabase.build(this@FlowtimerApp)
                    DebugDump.dump(db.sessionDao())
                } catch (t: Throwable) {
                    Log.d("SessionDb", "debug boot check FAILED", t)
                }
            }
        }
    }
}
