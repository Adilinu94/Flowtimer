package com.flowtimer.app

import android.app.Application
import android.content.pm.ApplicationInfo
import android.util.Log
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.data.db.SmokeDatabase
import com.flowtimer.app.data.db.SmokeTestEntity
import com.flowtimer.app.service.MotionDetector
import com.flowtimer.app.service.TimerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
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

        // Room codegen smoke test (04-05): debug-only insert/read roundtrip.
        // Release instances skip this completely — no DB access, no log.
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val db = SmokeDatabase.build(this@FlowtimerApp)
                    db.smokeTestDao().insert(
                        SmokeTestEntity(label = "smoke", createdAt = System.currentTimeMillis()),
                    )
                    val rows = db.smokeTestDao().observeAll().first()
                    Log.d("SmokeTest", "Room smoke test OK: ${rows.size} row(s)")
                } catch (t: Throwable) {
                    Log.d("SmokeTest", "Room smoke test FAILED", t)
                }
            }
        }
    }
}
