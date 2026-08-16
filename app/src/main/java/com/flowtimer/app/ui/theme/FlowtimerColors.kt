package com.flowtimer.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Flowtimer Kit-Light color tokens (see design/BRAND-SYSTEM.md, v1.1 Kit redesign).
 * Light blue surfaces with Accent Lime as the single signal color,
 * Near-Black ink for text and contrast surfaces. Light-only (D-51).
 */
object FlowtimerColors {
    // Kit palette (15 tokens)
    val AccentLime = Color(0xFFDFFE24)
    val LimeSoft = Color(0xFFE6FB5E)
    val LimeSofter = Color(0xFFE2F68B)
    val LightBlue = Color(0xFFB7D0F9)
    val BlueWhite = Color(0xFFE3EBF5)
    val BlueWhiteDeep = Color(0xFFDBE9FF)
    val BlueWhiteSoft = Color(0xFFE9F2FF)
    val BlueGrey = Color(0xFFA4B4CE)
    val PureWhite = Color(0xFFFDFDFD)
    val Ink = Color(0xFF0D0E10)
    val InkSurface = Color(0xFF1B1B1B)
    val InkSurfaceSoft = Color(0xFF1E1E1F)
    val InkMuted = Color(0xFF5C6B87)
    val GradientLime = Color(0xFFE6F940)
    val GradientBlue = Color(0xFFE6F0FF)

    // Derived roles
    val Background = LightBlue
    val ScaffoldBackground = BlueWhite
    val Surface = PureWhite
    val ContrastSurface = InkSurface
    val Primary = AccentLime
    val OnPrimary = Ink
    val TextPrimary = Ink
    val TextSecondary = InkMuted
    val Track = BlueGrey
}
