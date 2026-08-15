package com.flowtimer.app

import android.app.Application
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.service.TimerEngine

class FlowtimerApp : Application() {
    val timerPreferences: TimerPreferences by lazy { TimerPreferences(this) }
    val timerEngine: TimerEngine by lazy { TimerEngine(this) }
}
