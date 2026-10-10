package com.flowtimer.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Ambient app background (Phase 17, Nothing contract): a flat fill, no
 * gradients, no shaders. Nothing renders color gradients — separation comes
 * from borders, never from color fields.
 *
 * The signature is intentionally unchanged so no call site had to move:
 * dark fills [FlowtimerColorScheme.Background], light fills
 * [FlowtimerColorScheme.ScaffoldBackground].
 */
@Composable
fun AmbientBackground(modifier: Modifier = Modifier) {
    if (FlowtimerColors.isDark) {
        Box(
            modifier = modifier.fillMaxSize().background(FlowtimerColors.Background),
        )
        return
    }
    Box(
        modifier = modifier.fillMaxSize().background(FlowtimerColors.ScaffoldBackground),
    )
}
