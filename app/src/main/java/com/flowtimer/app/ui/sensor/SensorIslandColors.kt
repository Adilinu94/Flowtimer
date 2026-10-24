package com.flowtimer.app.ui.sensor

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/** Farben der Zähler-Insel — Fusion-Werte 1:1 (Theme.kt), kein MaterialTheme (FD-2). */
@Immutable
data class SensorIslandColors(
    val ground: Color,
    val surface: Color,
    val outline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val warning: Color,
    val track: Color,
)

val DarkSensorIslandColors = SensorIslandColors(
    ground = Color(0xFF141414),
    surface = Color(0xFF151515),
    outline = Color(0xFF353535),
    textPrimary = Color(0xFFF7FBFF),
    textSecondary = Color(0xFFB7B7B7),
    accent = Color(0xFFDFFF2F),
    onAccent = Color(0xFF101010),
    warning = Color(0xFFFF6B6B),
    track = Color(0xFF1D1D1D),
)

val LightSensorIslandColors = SensorIslandColors(
    ground = Color(0xFFF7FBFF),
    surface = Color(0xFFFFFFFF),
    outline = Color(0xFFE0E0E0),
    textPrimary = Color(0xFF141414),
    textSecondary = Color(0xFF6B6B6B),
    accent = Color(0xFFDFFF2F),
    onAccent = Color(0xFF101010),
    warning = Color(0xFFB3261E),
    track = Color(0xFFEDEDED),
)

val LocalSensorIslandColors = staticCompositionLocalOf { DarkSensorIslandColors }
