package com.flowtimer.app.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Size scale for icons, control heights and stroke widths. Introduced because
 * ~126 raw `.dp` literals had accumulated across the screens — six different
 * icon sizes, three stroke widths, and control heights ranging from 40 to 68 dp
 * for the same kind of element.
 *
 * The touch-target floor is 48 dp (Android accessibility guideline): anything
 * visually smaller must still be wrapped in a 48 dp hit area.
 */
object FlowtimerSize {
    /** Inline icon inside dense text rows. */
    val iconSm = 16.dp

    /** Default icon. */
    val icon = 20.dp

    /** Icon in headers and cards. */
    val iconMd = 24.dp

    /** Empty-state / illustrative icon. */
    val iconLg = 56.dp

    /** Minimum touch target — never go below this for interactive elements. */
    val touchTarget = 48.dp

    /** Pill/chip height (visual); combine with [touchTarget] for the hit area. */
    val pillHeight = 40.dp

    /** Primary and secondary CTA height (BRAND-SYSTEM.md). */
    val buttonHeight = 56.dp

    /** Transport button in the session stage. */
    val transportPrimary = 68.dp
    val transportSecondary = 52.dp

    /** Countdown ring box on the session stage. */
    val stageRing = 296.dp

    /** Progress ring on the dashboard. */
    val dashboardRing = 120.dp

    /** Ring / progress stroke. */
    val strokeThin = 1.dp
    val stroke = 2.dp
    val strokeRing = 12.dp

    /** Set-progress dot. */
    val dot = 10.dp

    /** Scrollable list inside a dialog — tall enough to show ~6 rows. */
    val pickerMaxHeight = 320.dp

    /**
     * Bottom-nav item width. The nav is icon-only (the German tab names did
     * not fit a column in the label role), so this is now the touch area of
     * one tab, not the width of a text line.
     */
    val navItemWidth = 56.dp

    /**
     * Navigation-rail item width on large screens. The rail is icon-only as
     * well; it can afford a roomier hit area than the bottom bar.
     */
    val navRailItemWidth = 72.dp

    /**
     * Size of a bottom-nav glyph. Bigger than the default icon because the
     * bar carries no text any more: the glyph is the whole label.
     */
    val navIcon = 28.dp

    /**
     * Diameter of the white selection surface behind the active nav icon.
     * The icon itself is 28 dp, so the circle leaves 8 dp of air around the
     * glyph — the active tab reads as a dot, not as a filled block.
     */
    val navIndicator = 44.dp
}

/**
 * Named alpha values. These were magic numbers scattered over the screens
 * (0.08, 0.10, 0.12, 0.25, 0.30, 0.35, 0.40, 0.64, 0.72, 0.85) with no stated
 * meaning, so equivalent elements drifted apart.
 */
object FlowtimerAlpha {
    /** Barely-there tint on the dark stage (surfaces, pills). */
    const val StageSurface = 0.10f

    /** Hairline borders and inactive tracks on the dark stage. */
    const val StageHairline = 0.12f

    /** Secondary text on the dark stage. */
    const val StageTextSecondary = 0.64f

    /** Dimmed/inactive element. */
    const val Muted = 0.40f

    /** Disabled element. */
    const val Disabled = 0.25f

    /** Translucent card fill (baked into CardSurface for the light scheme). */
    const val Card = 0.72f

    /** Modal scrim behind a full-screen overlay. */
    const val Scrim = 0.60f
}
