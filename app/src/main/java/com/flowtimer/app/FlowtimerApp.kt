package com.flowtimer.app

import android.app.Application
import com.flowtimer.app.data.TimerPreferences

class FlowtimerApp : Application() {
    val timerPreferences: TimerPreferences by lazy { TimerPreferences(this) }
}
