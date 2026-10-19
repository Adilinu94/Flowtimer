package com.flowtimer.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

object FlowtimerRadius {
    // Shape lock (anti-slop "shape lock"): one stated radius scale, no ad-hoc
    // RoundedCornerShape values at call sites. Nothing contract (Phase 17):
    // technical for chips/tech elements, compact for inputs/dropdowns,
    // card for cards/dialogs/sheets (was 24 dp, now 16 dp), pill for actions.
    val technical = RoundedCornerShape(4.dp)
    val compact = RoundedCornerShape(8.dp)
    val card = RoundedCornerShape(16.dp)
    val pill = RoundedCornerShape(999.dp)
}

object FlowtimerSpacing {
    // Nothing 8-px basis (Phase 17): md (12 dp) removed — call sites map to
    // sm (8) or md-new (16) by nearest neighbour (remap happens in 17-03).
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
    val xxxl = 64.dp
    val xxxxl = 96.dp
}

val LocalFlowtimerColors = staticCompositionLocalOf<FlowtimerColorScheme> { DarkFlowtimerColors }

/**
 * Composable accessor so the existing `FlowtimerColors.X` call sites
 * resolve to the active scheme (light or dark) without per-site changes.
 * Read-only: it only reads the provided scheme, never triggers recomposition
 * on its own.
 */
val FlowtimerColors: FlowtimerColorScheme
    @Composable
    @ReadOnlyComposable
    get() = LocalFlowtimerColors.current

// Material components with implicit text styles must use the same local fonts
// as explicit FlowtimerTypography call sites (dialogs, fields and buttons).
private val NothingTypography = Typography(
    displayLarge = FlowtimerTypography.displayXl,
    displayMedium = FlowtimerTypography.displayLg,
    displaySmall = FlowtimerTypography.displayMd,
    headlineLarge = FlowtimerTypography.heading,
    headlineMedium = FlowtimerTypography.heading,
    headlineSmall = FlowtimerTypography.heading,
    titleLarge = FlowtimerTypography.heading,
    titleMedium = FlowtimerTypography.subheading,
    titleSmall = FlowtimerTypography.bodyStrong,
    bodyLarge = FlowtimerTypography.body,
    bodyMedium = FlowtimerTypography.body,
    bodySmall = FlowtimerTypography.bodySm,
    labelLarge = FlowtimerTypography.action,
    labelMedium = FlowtimerTypography.label,
    labelSmall = FlowtimerTypography.label,
)

private fun lightColorSchemeOf(c: FlowtimerColorScheme) = lightColorScheme(
    primary = c.TextDisplay,
    onPrimary = c.OnPrimary,
    primaryContainer = c.SurfaceRaised,
    onPrimaryContainer = c.TextDisplay,
    secondary = c.TextSecondary,
    onSecondary = c.TextPrimary,
    secondaryContainer = c.SurfaceRaised,
    onSecondaryContainer = c.TextDisplay,
    tertiary = c.TextSecondary,
    onTertiary = c.TextPrimary,
    background = c.Background,
    onBackground = c.TextPrimary,
    surface = c.Surface,
    onSurface = c.TextPrimary,
    surfaceVariant = c.SurfaceRaised,
    onSurfaceVariant = c.TextSecondary,
    surfaceContainer = c.Surface,
    surfaceContainerHigh = c.SurfaceRaised,
    outline = c.BorderVisible,
    outlineVariant = c.Border,
    error = c.InterruptRed,
)

private fun darkColorSchemeOf(c: FlowtimerColorScheme) = darkColorScheme(
    primary = c.TextDisplay,
    onPrimary = c.Black,
    primaryContainer = c.SurfaceRaised,
    onPrimaryContainer = c.TextDisplay,
    secondary = c.TextSecondary,
    onSecondary = c.TextPrimary,
    secondaryContainer = c.SurfaceRaised,
    onSecondaryContainer = c.TextDisplay,
    tertiary = c.TextSecondary,
    onTertiary = c.TextPrimary,
    background = c.Background,
    onBackground = c.TextPrimary,
    surface = c.Surface,
    onSurface = c.TextPrimary,
    surfaceVariant = c.SurfaceRaised,
    onSurfaceVariant = c.TextSecondary,
    surfaceContainer = c.Surface,
    surfaceContainerHigh = c.SurfaceRaised,
    outline = c.BorderVisible,
    outlineVariant = c.Border,
    error = c.InterruptRed,
)

/**
 * Theme root. Dark-first: dark is the default presentation; pass
 * isDark=false (from the Settings "Dark Mode" preference) for the light
 * scheme (interim values until Phase 21 finalizes the light contract).
 */
@Composable
fun FlowtimerTheme(isDark: Boolean = true, content: @Composable () -> Unit) {
    val scheme = if (isDark) DarkFlowtimerColors else LightFlowtimerColors
    val colorScheme = if (isDark) darkColorSchemeOf(scheme) else lightColorSchemeOf(scheme)
    MaterialTheme(colorScheme = colorScheme, typography = NothingTypography) {
        CompositionLocalProvider(LocalFlowtimerColors provides scheme) {
            content()
        }
    }
}
