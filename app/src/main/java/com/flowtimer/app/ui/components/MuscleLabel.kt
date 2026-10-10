package com.flowtimer.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.flowtimer.app.R

/**
 * Renders the stored `exercises.muscle` value as a localized label.
 *
 * Since schema v6 the column holds a stable key ("CHEST", "BACK", …); the
 * translation lives in `strings.xml` (V4 §2.4). Values that are *not* a known
 * key are passed through unchanged — that keeps rows from an older install or
 * an import readable instead of blanking them out, and it means the function
 * degrades gracefully rather than throwing on unexpected data.
 */
@Composable
fun muscleLabel(muscle: String): String {
    val resId = when (muscle) {
        "CHEST" -> R.string.muscle_chest
        "BACK" -> R.string.muscle_back
        "LEGS" -> R.string.muscle_legs
        "SHOULDERS" -> R.string.muscle_shoulders
        "ARMS" -> R.string.muscle_arms
        "CORE" -> R.string.muscle_core
        "GLUTES" -> R.string.muscle_glutes
        else -> null
    }
    return if (resId != null) stringResource(resId) else muscle
}
