package com.flowtimer.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowtimer.app.data.LaunchTheme
import com.flowtimer.app.ui.AppAction
import com.flowtimer.app.ui.AppRoot
import kotlinx.coroutines.flow.MutableStateFlow
import com.flowtimer.app.ui.onboarding.OnboardingScreen
import com.flowtimer.app.ui.theme.FlowtimerTheme

class MainActivity : ComponentActivity() {

    /**
     * Entry points arriving from outside the app — launcher shortcut, quick
     * settings tile (V4 §3.6). Held as state because a warm start delivers the
     * intent through [onNewIntent], which happens after composition has already
     * run.
     */
    private val pendingAction = MutableStateFlow<AppAction?>(null)

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // D-25: Ergebnis wird nicht blockierend behandelt — der Timer läuft auch ohne Berechtigung.
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Order matters and is the whole point of this method (V4 §3.5):
        //  1. setTheme() picks the window background. It has to happen before
        //     super.onCreate(), because that is where the window is created.
        //     The value comes from the synchronous LaunchTheme mirror — DataStore
        //     cannot answer this question in time.
        //  2. enableEdgeToEdge() with the matching SystemBarStyle makes the very
        //     first frame already carry the right status/navigation bar icons.
        //     Using `light()` unconditionally (as before) meant light-mode icons
        //     on the dark stage until the first composition corrected them.
        //  3. super.onCreate() creates the window with a correct background.
        val dark = LaunchTheme.isDark(this)
        setTheme(if (dark) R.style.Theme_Flowtimer else R.style.Theme_Flowtimer_Light)

        val barStyle = if (dark) {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)

        super.onCreate(savedInstanceState)
        pendingAction.value = AppAction.fromAction(intent?.action)

        val activity = this
        setContent {
            val app = applicationContext as FlowtimerApp
            // `pendingAction` is already a StateFlow; calling an operator such
            // as asStateFlow() here would be a flow operator in composition.
            val entryAction by pendingAction.collectAsStateWithLifecycle()
            val darkMode by app.timerPreferences.darkMode
                .collectAsStateWithLifecycle(initialValue = dark)

            // System bars follow the theme: dark icons on light, light icons on
            // dark (edge-to-edge keeps the backgrounds transparent). The session
            // stage overrides this for the duration of the stage.
            DisposableEffect(darkMode) {
                WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
                    isAppearanceLightStatusBars = !darkMode
                    isAppearanceLightNavigationBars = !darkMode
                }
                onDispose { }
            }

            FlowtimerTheme(isDark = darkMode) {
                // Phase 8: first run shows the onboarding, every later start
                // goes straight to the app. null = DataStore still loading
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
                    true -> AppRoot(
                        action = entryAction,
                        onActionConsumed = { pendingAction.value = null },
                    )
                    else -> Unit
                }
            }
        }
    }

    /**
     * Warm start from a shortcut or the tile: the activity is `singleTop`, so a
     * second launch lands here instead of stacking a new task. Without this the
     * shortcut would only work on a cold start.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        AppAction.fromAction(intent.action)?.let { pendingAction.value = it }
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
