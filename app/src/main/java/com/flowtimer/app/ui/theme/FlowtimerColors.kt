package com.flowtimer.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Flowtimer Nothing-Dark color tokens (Phase 17, see 17-UI-SPEC.md).
 *
 * Dark-first: the dark scheme is the primary brand expression — an
 * unbroken `#000000` OLED floor, raised surfaces separated by borders
 * (never shadows), white (`TextDisplay`) as the single signal color in
 * the normal state, and `InterruptRed` reserved for overtime, errors and
 * destructive actions. Data states (`Success` / `Warning` / `InterruptRed`)
 * tint only the value itself, never backgrounds or labels.
 *
 * Text on Black (contrast-verified, see 17-UI-SPEC.md): TextDisplay 21:1,
 * TextPrimary 17.14:1, TextSecondary 7.37:1. InterruptRed at 4.05:1 is only
 * used for Bold text >= 13 sp caps (documented contract exception, not AA)
 * or large text (large-scale floor 3:1);
 * otherwise a red border pairs with white text. TextDisabled is restricted
 * to real disabled states and decorative dot grids.
 *
 * Light is the secondary option and currently holds INTERIM values (nearest
 * old light values, compilable only) — Phase 21 finalizes the light contract
 * (`#F5F5F5` paper, black ink, `#FFFFFF` cards).
 *
 * `FlowtimerColorScheme` is provided through [LocalFlowtimerColors];
 * screens read it via the `FlowtimerColors` composable accessor so the same
 * call site resolves light or dark automatically.
 */
/**
 * The one white, as ARGB, for the places that cannot read a composition:
 * notifications, RemoteViews, widgets.
 *
 * The notification accent used to be a lime literal while the app rendered
 * a different lime, so the notification carried a visibly different accent
 * than the app it belongs to. The accent is now signal white; there is one
 * literal left in the project, and it is this one.
 */
val SIGNAL_WHITE_ARGB: Int = 0xFFFFFFFF.toInt()

class FlowtimerColorScheme(
    // Nothing-Dark tokens
    val Black: Color,
    val Surface: Color,
    val SurfaceRaised: Color,
    val Border: Color,
    val BorderVisible: Color,
    val TextDisabled: Color,
    val TextSecondary: Color,
    val TextPrimary: Color,
    val TextDisplay: Color,
    val InterruptRed: Color,
    val Success: Color,
    val Warning: Color,
    val Interactive: Color,
    // Roles
    val Primary: Color,
    val OnPrimary: Color,
    val Background: Color,
    val ScaffoldBackground: Color,
    /**
     * Raised card fill. Exists because call sites used to build translucent
     * white fills directly — a literal white in dark mode rendered near-white
     * text on a near-white fill. This role flips with the theme.
     */
    val CardSurface: Color,
    /** Kept as a name for M3 `error`. Identical to [InterruptRed]. */
    val Danger: Color,
    /** Kept as a name for ring tracks. Identical to [Border]. */
    val Track: Color,
    /** Whether this scheme is the dark variant (component branching). */
    val isDark: Boolean,
)

/**
 * Nothing-Dark palette — the primary scheme. Elevation ladder:
 * Black #000000 (screen floor) < Surface #111111 < SurfaceRaised #1A1A1A.
 * Separation comes from borders (#222222 decorative, #333333 intentional),
 * never from shadows or gradients.
 */
val DarkFlowtimerColors = FlowtimerColorScheme(
    Black = Color(0xFF000000),
    Surface = Color(0xFF111111),
    SurfaceRaised = Color(0xFF1A1A1A),
    Border = Color(0xFF222222),
    BorderVisible = Color(0xFF333333),
    TextDisabled = Color(0xFF666666),
    TextSecondary = Color(0xFF999999),
    TextPrimary = Color(0xFFE8E8E8),
    TextDisplay = Color(0xFFFFFFFF),
    InterruptRed = Color(0xFFD71921),
    Success = Color(0xFF4A9E5C),
    Warning = Color(0xFFD4A843),
    Interactive = Color(0xFF5B9BF6),
    Primary = Color(0xFFFFFFFF),
    OnPrimary = Color(0xFF000000),
    Background = Color(0xFF000000),
    ScaffoldBackground = Color(0xFF000000),
    CardSurface = Color(0xFF111111),
    Danger = Color(0xFFD71921),
    Track = Color(0xFF222222),
    isDark = true,
)

/**
 * Light palette — INTERIM values only (nearest old light values so the
 * project compiles); Phase 21 finalizes the light contract. Same roles as
 * dark, no design polish here.
 */
val LightFlowtimerColors = FlowtimerColorScheme(
    Black = Color(0xFF0D0E10),
    Surface = Color(0xFFFDFDFD),
    SurfaceRaised = Color(0xFFE9F2FF),
    Border = Color(0xFFA4B4CE),
    BorderVisible = Color(0xFF54647E),
    TextDisabled = Color(0xFFA4B4CE),
    TextSecondary = Color(0xFF54647E),
    TextPrimary = Color(0xFF0D0E10),
    TextDisplay = Color(0xFF0D0E10),
    InterruptRed = Color(0xFFB3261E),
    Success = Color(0xFF4A9E5C),
    Warning = Color(0xFFD4A843),
    Interactive = Color(0xFF5B9BF6),
    Primary = Color(0xFF0D0E10),
    OnPrimary = Color(0xFFFDFDFD),
    Background = Color(0xFFB7D0F9),
    ScaffoldBackground = Color(0xFFE3EBF5),
    CardSurface = Color(0xB8FDFDFD),
    Danger = Color(0xFFB3261E),
    Track = Color(0xFFA4B4CE),
    isDark = false,
)
