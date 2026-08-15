package com.flowtimer.app

import android.app.Application
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.service.MotionDetector
import com.flowtimer.app.service.TimerEngine

class FlowtimerApp : Application() {
    val timerPreferences: TimerPreferences by lazy { TimerPreferences(this) }
    val timerEngine: TimerEngine by lazy { TimerEngine(this) }

    /** Sensor pipeline singleton; started/stopped by the session flow (03-03). */
    val motionDetector: MotionDetector by lazy {
        MotionDetector(this, timerEngine).also { it.listener = timerEngine }
    }
}
