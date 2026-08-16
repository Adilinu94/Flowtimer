package com.flowtimer.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object FlowtimerRadius {
    val pill = RoundedCornerShape(999.dp)
    val card = RoundedCornerShape(24.dp)
    val floating = RoundedCornerShape(32.dp)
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

val LocalFlowtimerColors = staticCompositionLocalOf { FlowtimerColors }

/**
 * M3 bridge derived from the Kit tokens (04-UI-SPEC, verbatim mapping).
 * M3 components (e.g. NavigationBar) read MaterialTheme.colorScheme and get
 * correct Kit colors without per-use overrides. Own composables keep reading
 * the CompositionLocals / token objects.
 */
private val KitLightColors = lightColorScheme(
    primary = FlowtimerColors.AccentLime,
    onPrimary = FlowtimerColors.Ink,
    primaryContainer = FlowtimerColors.LimeSoft,
    onPrimaryContainer = FlowtimerColors.Ink,
    secondary = FlowtimerColors.BlueGrey,
    onSecondary = FlowtimerColors.Ink,
    secondaryContainer = FlowtimerColors.AccentLime,
    onSecondaryContainer = FlowtimerColors.Ink,
    tertiary = FlowtimerColors.LimeSoft,
    onTertiary = FlowtimerColors.Ink,
    background = FlowtimerColors.BlueWhite,
    onBackground = FlowtimerColors.Ink,
    surface = FlowtimerColors.PureWhite,
    onSurface = FlowtimerColors.Ink,
    surfaceVariant = FlowtimerColors.BlueWhite,
    onSurfaceVariant = FlowtimerColors.InkMuted,
    surfaceContainer = FlowtimerColors.PureWhite,
    surfaceContainerHigh = FlowtimerColors.PureWhite,
    outline = FlowtimerColors.BlueGrey,
    outlineVariant = FlowtimerColors.BlueGrey.copy(alpha = 0.4f),
    error = Color(0xFFB3261E), // placeholder until the Phase 7 destructive color decision
)

@Composable
fun FlowtimerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = KitLightColors) {
        CompositionLocalProvider(LocalFlowtimerColors provides FlowtimerColors) {
            content()
        }
    }
}
