package com.flowtimer.app

import android.app.Application
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.service.MotionDetector
import com.flowtimer.app.service.TimerEngine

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
    }
}
