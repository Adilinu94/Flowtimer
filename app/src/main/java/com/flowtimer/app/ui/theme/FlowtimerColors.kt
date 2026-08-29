package com.flowtimer.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Flowtimer Kit color tokens (see design/BRAND-SYSTEM.md, v1.1 Kit redesign).
 * One neutral grey family + Accent Lime as the single signal color. Light is
 * the default (D-51); a dark variant ships behind the Settings "Dark Mode"
 * toggle. `FlowtimerColorScheme` is provided through [LocalFlowtimerColors];
 * screens read it via the `FlowtimerColors` composable accessor so the same
 * call site resolves light or dark automatically.
 */
class FlowtimerColorScheme(
    // Raw Kit tokens
    val AccentLime: Color,
    val LimeSoft: Color,
    val LimeSofter: Color,
    val LightBlue: Color,
    val BlueWhite: Color,
    val BlueWhiteDeep: Color,
    val BlueWhiteSoft: Color,
    val BlueGrey: Color,
    val PureWhite: Color,
    val Ink: Color,
    val InkSurface: Color,
    val InkSurfaceSoft: Color,
    val InkMuted: Color,
    val BentoInk: Color,
    val GradientLime: Color,
    val GradientBlue: Color,
    // Derived roles
    val Background: Color,
    val ScaffoldBackground: Color,
    val Surface: Color,
    /**
     * Translucent list/card fill. Exists because ~9 call sites used
     * `PureWhite.copy(alpha = 0.72f)` directly — and `PureWhite` is literal
     * white in BOTH schemes, so those cards rendered near-white text on a
     * near-white fill in dark mode. This role flips with the theme.
     */
    val CardSurface: Color,
    val ContrastSurface: Color,
    val Primary: Color,
    val OnPrimary: Color,
    val TextPrimary: Color,
    val TextSecondary: Color,
    /** Destructive actions (delete). Readable on Surface in both schemes. */
    val Danger: Color,
    val Track: Color,
    /** Whether this scheme is the dark variant (component branching). */
    val isDark: Boolean,
)

/**
 * Kit-Light palette (default, D-51). Light blue surfaces, near-black ink,
 * lime accent. All darks are one neutral grey family (#1D1D1D) — no warm/cool
 * mixing (anti-slop "one grey family").
 */
val LightFlowtimerColors = FlowtimerColorScheme(
    AccentLime = Color(0xFFDFFE24),
    LimeSoft = Color(0xFFE6FB5E),
    LimeSofter = Color(0xFFE2F68B),
    LightBlue = Color(0xFFB7D0F9),
    BlueWhite = Color(0xFFE3EBF5),
    BlueWhiteDeep = Color(0xFFDBE9FF),
    BlueWhiteSoft = Color(0xFFE9F2FF),
    BlueGrey = Color(0xFFA4B4CE),
    PureWhite = Color(0xFFFDFDFD),
    Ink = Color(0xFF0D0E10),
    InkSurface = Color(0xFF1D1D1D),
    InkSurfaceSoft = Color(0xFF1D1D1D),
    InkMuted = Color(0xFF5C6B87),
    BentoInk = Color(0xFF1D1D1D),
    GradientLime = Color(0xFFE6F940),
    GradientBlue = Color(0xFFE6F0FF),
    Background = Color(0xFFB7D0F9),
    ScaffoldBackground = Color(0xFFE3EBF5),
    Surface = Color(0xFFFDFDFD),
    CardSurface = Color(0xB8FDFDFD), // PureWhite @ 72% — the historical look
    ContrastSurface = Color(0xFF1D1D1D),
    Primary = Color(0xFFDFFE24),
    OnPrimary = Color(0xFF0D0E10),
    TextPrimary = Color(0xFF0D0E10),
    TextSecondary = Color(0xFF5C6B87),
    Danger = Color(0xFFB3261E),
    Track = Color(0xFFA4B4CE),
    isDark = false,
)

/**
 * Dark palette. Same neutral grey family (near-neutral surfaces), lime accent
 * unchanged, primary text flips to light. `PureWhite` stays literal white for
 * text on the #1D1D1D bento boxes; card surfaces use `Surface` instead.
 */
val DarkFlowtimerColors = FlowtimerColorScheme(
    AccentLime = Color(0xFFDFFE24),
    LimeSoft = Color(0xFFE6FB5E),
    LimeSofter = Color(0xFFE2F68B),
    LightBlue = Color(0xFF0E0F11),
    BlueWhite = Color(0xFF1B1D20),
    BlueWhiteDeep = Color(0xFF232529),
    BlueWhiteSoft = Color(0xFF181A1E),
    BlueGrey = Color(0xFF64718A),
    PureWhite = Color(0xFFFDFDFD),
    Ink = Color(0xFFE9EDF3),
    InkSurface = Color(0xFF16181C),
    InkSurfaceSoft = Color(0xFF1E2025),
    InkMuted = Color(0xFF98A4B8),
    BentoInk = Color(0xFF1D1D1D),
    GradientLime = Color(0xFFE6F940),
    GradientBlue = Color(0xFF121417),
    Background = Color(0xFF0E0F11),
    ScaffoldBackground = Color(0xFF1B1D20),
    Surface = Color(0xFF16181C),
    // Lifted above the scaffold so cards stay readable with light Ink text.
    CardSurface = Color(0xFF212429),
    ContrastSurface = Color(0xFF1D1D1D),
    Primary = Color(0xFFDFFE24),
    OnPrimary = Color(0xFF0D0E10),
    TextPrimary = Color(0xFFE9EDF3),
    TextSecondary = Color(0xFF98A4B8),
    Danger = Color(0xFFF2B8B5),
    Track = Color(0xFF3A4353),
    isDark = true,
)
