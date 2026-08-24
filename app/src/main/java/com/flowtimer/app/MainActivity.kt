package com.flowtimer.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowtimer.app.ui.AppRoot
import com.flowtimer.app.ui.onboarding.OnboardingScreen
import com.flowtimer.app.ui.theme.FlowtimerTheme
import android.graphics.Color as AndroidColor

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // D-25: Ergebnis wird nicht blockierend behandelt — der Timer läuft auch ohne Berechtigung.
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val activity = this
        setContent {
            val app = applicationContext as FlowtimerApp
            val darkMode by app.timerPreferences.darkMode
                .collectAsStateWithLifecycle(initialValue = false)

            // System bars follow the theme: dark icons on light, light icons
            // on dark (edge-to-edge keeps the backgrounds transparent).
            DisposableEffect(darkMode) {
                WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
                    isAppearanceLightStatusBars = !darkMode
                    isAppearanceLightNavigationBars = !darkMode
                }
                onDispose { }
            }

            FlowtimerTheme(isDark = darkMode) {
                // Phase 8: first run shows the onboarding, every later start
                // goes straight to the timer. null = DataStore still loading
                // (blank frame instead of flashing the wrong screen).
                val onboardingDone by app.timerPreferences.onboardingDone
                    .collectAsStateWithLifecycle(initialValue = null)
                when (onboardingDone) {
                    false -> OnboardingScreen(
                        onFinish = {
                            app.completeOnboarding()
                            // Asked once, contextually, after the intro explains
                            // why notifications matter — not on every cold start.
                            requestNotificationPermission()
                        },
                    )
                    true -> AppRoot()
                    else -> Unit
                }
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
