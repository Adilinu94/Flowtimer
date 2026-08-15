package com.flowtimer.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerTheme
import com.flowtimer.app.ui.timer.TimerScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FlowtimerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = FlowtimerColors.PrimaryBlack,
                ) {
                    TimerScreen()
                }
            }
        }
    }
}
