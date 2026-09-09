package com.flowtimer.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object FlowtimerRadius {
    // Shape lock (anti-slop "shape lock"): one stated radius scale, no ad-hoc
    // RoundedCornerShape values at call sites. Pill for actions, card/floating
    // for containers, xs..sm for inner tiles (v3: lg dropped, card covers it).
    val xs = RoundedCornerShape(8.dp)
    val sm = RoundedCornerShape(12.dp)
    val card = RoundedCornerShape(24.dp)
    val floating = RoundedCornerShape(32.dp)
    val pill = RoundedCornerShape(999.dp)
}

object FlowtimerSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val base = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
    val xxxl = 64.dp
}

val LocalFlowtimerColors = staticCompositionLocalOf<FlowtimerColorScheme> { DarkFlowtimerColors }

/**
 * Composable accessor so the ~280 existing `FlowtimerColors.X` call sites
 * resolve to the active scheme (light or dark) without per-site changes.
 * Read-only: it only reads the provided scheme, never triggers recomposition
 * on its own.
 */
val FlowtimerColors: FlowtimerColorScheme
    @Composable
    @ReadOnlyComposable
    get() = LocalFlowtimerColors.current

private fun lightColorSchemeOf(c: FlowtimerColorScheme) = lightColorScheme(
    primary = c.AccentLime,
    onPrimary = c.OnPrimary,
    primaryContainer = c.LimeSoft,
    onPrimaryContainer = c.OnPrimary,
    secondary = c.BlueGrey,
    onSecondary = c.Ink,
    secondaryContainer = c.AccentLime,
    onSecondaryContainer = c.Ink,
    tertiary = c.LimeSoft,
    onTertiary = c.Ink,
    background = c.ScaffoldBackground,
    onBackground = c.TextPrimary,
    surface = c.Surface,
    onSurface = c.TextPrimary,
    surfaceVariant = c.BlueWhite,
    onSurfaceVariant = c.TextSecondary,
    surfaceContainer = c.Surface,
    surfaceContainerHigh = c.Surface,
    outline = c.BlueGrey,
    outlineVariant = c.BlueGrey.copy(alpha = 0.4f),
    error = c.Danger,
)

private fun darkColorSchemeOf(c: FlowtimerColorScheme) = darkColorScheme(
    primary = c.AccentLime,
    onPrimary = c.OnPrimary,
    primaryContainer = c.BentoInk,
    onPrimaryContainer = c.AccentLime,
    secondary = c.BlueGrey,
    onSecondary = c.TextPrimary,
    secondaryContainer = c.BentoInk,
    onSecondaryContainer = c.AccentLime,
    tertiary = c.LimeSoft,
    onTertiary = c.OnPrimary,
    background = c.Background,
    onBackground = c.TextPrimary,
    surface = c.Surface,
    onSurface = c.TextPrimary,
    surfaceVariant = c.InkSurface,
    onSurfaceVariant = c.TextSecondary,
    surfaceContainer = c.Surface,
    surfaceContainerHigh = c.InkSurfaceSoft,
    outline = c.BlueGrey,
    outlineVariant = c.InkMuted.copy(alpha = 0.4f),
    error = c.Danger,
)

/**
 * Theme root. v3 is Dark-First: dark is the default presentation; pass
 * isDark=false (from the Settings "Dark Mode" preference) for the light
 * scheme.
 */
@Composable
fun FlowtimerTheme(isDark: Boolean = true, content: @Composable () -> Unit) {
    val scheme = if (isDark) DarkFlowtimerColors else LightFlowtimerColors
    val colorScheme = if (isDark) darkColorSchemeOf(scheme) else lightColorSchemeOf(scheme)
    MaterialTheme(colorScheme = colorScheme) {
        CompositionLocalProvider(LocalFlowtimerColors provides scheme) {
            content()
        }
    }
}
