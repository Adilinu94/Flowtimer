package com.flowtimer.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Flowtimer Kit color tokens (see design/V3-REDESIGN.md).
 *
 * v3 is Dark-First: the dark scheme is the primary brand expression ("Stage"
 * near-black surfaces, one grey family, Lime as the single signal color,
 * Danger for overtime + destructive). Light is the secondary option with the
 * same semantics.
 *
 * All text pairs are AA-verified (contrast script in repo history):
 * dark T1/T2 on S1/S2/Stage pass 4.5:1; InkMuted intentionally maps to T2
 * (not T3) because it is used at small text sizes in ~100 call sites.
 *
 * `FlowtimerColorScheme` is provided through [LocalFlowtimerColors];
 * screens read it via the `FlowtimerColors` composable accessor so the same
 * call site resolves light or dark automatically.
 */
/**
 * The one lime, as ARGB, for the places that cannot read a composition:
 * notifications, RemoteViews, widgets (V4 §2.5).
 *
 * Kept here, next to the schemes, because the value had drifted into three
 * places at once — `FlowtimerColors.AccentLime` (#D8FF3E), the notification
 * builder (#DFFE24) and BRAND-SYSTEM.md (#DFFE24) — so the notification carried
 * a visibly different accent than the app it belongs to. There is one literal
 * left in the project, and it is this one.
 */
val ACCENT_LIME_ARGB: Int = 0xFFD8FF3E.toInt()

/** The same value as a Compose [Color]; identical in both schemes. */
val AccentLimeColor: Color = Color(ACCENT_LIME_ARGB)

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
 * v3 dark palette — the primary scheme. Elevation ladder:
 * Stage #08090B (screen floor) < S1 #15171B (scaffold) < S2 #22252B
 * (cards) < S3 #2E323A (elevated). Fill deltas stay small (1.11–1.19) —
 * separation comes from hairlines (#3A3F49) and elevation, not color jumps.
 * Text: T1 #F5F6F8 / T2 #A2A9B5. Lime #D8FF3E is the only signal color;
 * Danger #FF7A6B marks overtime + destructive.
 */
val DarkFlowtimerColors = FlowtimerColorScheme(
    AccentLime = AccentLimeColor,
    LimeSoft = Color(0xFFE4FF70),
    LimeSofter = Color(0xFFDFFFA3),
    LightBlue = Color(0xFF08090B), // Stage
    BlueWhite = Color(0xFF15171B), // S1
    BlueWhiteDeep = Color(0xFF22252B), // S2
    BlueWhiteSoft = Color(0xFF101114),
    BlueGrey = Color(0xFFA2A9B5), // T2 — safe at small text sizes
    PureWhite = Color(0xFFFDFDFD),
    Ink = Color(0xFFF5F6F8), // T1
    InkSurface = Color(0xFF15171B),
    InkSurfaceSoft = Color(0xFF22252B),
    InkMuted = Color(0xFFA2A9B5), // T2, not T3: used at small sizes
    BentoInk = Color(0xFF15171B),
    GradientLime = AccentLimeColor,
    GradientBlue = Color(0xFF101114),
    Background = Color(0xFF08090B), // Stage
    ScaffoldBackground = Color(0xFF15171B), // S1
    Surface = Color(0xFF22252B), // S2
    CardSurface = Color(0xFF22252B),
    ContrastSurface = Color(0xFF08090B),
    Primary = AccentLimeColor,
    OnPrimary = Color(0xFF08090B),
    TextPrimary = Color(0xFFF5F6F8), // T1
    TextSecondary = Color(0xFFA2A9B5), // T2
    Danger = Color(0xFFFF7A6B),
    Track = Color(0xFF3A3F49), // Hair
    isDark = true,
)

/**
 * Light palette — secondary option, same semantics as dark. Secondary text
 * uses #54647E (AA 4.99:1 on the scaffold, 5.90:1 on card surfaces — the old
 * #5C6B87 sat at 4.47 and failed). Lime and Ink stay the signal/ink pair.
 */
val LightFlowtimerColors = FlowtimerColorScheme(
    AccentLime = AccentLimeColor,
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
    InkMuted = Color(0xFF54647E),
    BentoInk = Color(0xFF1D1D1D),
    GradientLime = AccentLimeColor,
    GradientBlue = Color(0xFFE6F0FF),
    Background = Color(0xFFB7D0F9),
    ScaffoldBackground = Color(0xFFE3EBF5),
    Surface = Color(0xFFFDFDFD),
    CardSurface = Color(0xB8FDFDFD), // PureWhite @ 72% — the historical look
    ContrastSurface = Color(0xFF1D1D1D),
    Primary = AccentLimeColor,
    OnPrimary = Color(0xFF0D0E10),
    TextPrimary = Color(0xFF0D0E10),
    TextSecondary = Color(0xFF54647E),
    Danger = Color(0xFFB3261E),
    Track = Color(0xFFA4B4CE),
    isDark = false,
)
