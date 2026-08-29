package com.flowtimer.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * UI haptic vocabulary (V2.1 Teil C2) — selection / confirmation / milestone,
 * clearly weaker than the rest-end alarm in RestFeedback. Uses
 * [View.performHapticFeedback] so no VIBRATE permission is needed and the
 * system "touch feedback off" setting is respected.
 */
class StageHaptics(private val view: View) {

    /** Discrete selection change: preset pill, stepper, segment. */
    fun select() {
        view.performHapticFeedback(
            // SEGMENT_FREQUENT_TICK exists from API 34, not from R (30). Because
            // it is an inlined int constant the old R gate compiled fine, but on
            // API 30..33 it passed a constant the platform does not know — and
            // performHapticFeedback silently does nothing for those, so the
            // selection tick was simply missing on Android 11..13.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            },
        )
    }

    /** Explicit confirmation: set logged, rest skipped, done. */
    fun confirm() {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    /** Earned moment: PR card appears, session finished. */
    fun milestone() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            view.postDelayed({
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }, 80L)
        }
    }
}

@Composable
fun rememberStageHaptics(): StageHaptics {
    val view = LocalView.current
    return remember(view) { StageHaptics(view) }
}
