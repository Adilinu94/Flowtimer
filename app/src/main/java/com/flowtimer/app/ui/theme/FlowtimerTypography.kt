package com.flowtimer.app.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.flowtimer.app.R

/**
 * Nothing font stack (Phase 17, per D-V3-02): Doto for timer heroes (36sp+
 * only, never body), Space Grotesk for UI/body, Space Mono for
 * numbers/labels (labels/actions ALL CAPS, caller-side). All OFL-licensed and
 * bundled locally — the app stays offline (no INTERNET permission).
 *
 * The bundled Doto file spans wght 100-900 and defaults internally to 900.
 * Pin the requested 500/600 axes explicitly; the design uses these cuts,
 * not the file's default. Caption metadata need not be ALL CAPS.
 */
@OptIn(ExperimentalTextApi::class)
val Doto = FontFamily(
    Font(
        R.font.doto_variable,
        FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        R.font.doto_variable,
        FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
)

val Grotesk = FontFamily(
    Font(R.font.grotesk_regular, FontWeight.Normal),
    Font(R.font.grotesk_medium, FontWeight.Medium),
)

val Mono = FontFamily(
    Font(R.font.mono_regular, FontWeight.Normal),
    Font(R.font.mono_bold, FontWeight.Bold),
)

object FlowtimerTypography {
    /** Rest-countdown hero (Doto 72sp). Mono and Doto are tabular by design — no feature flag needed. */
    val displayXl = TextStyle(
        fontFamily = Doto,
        fontWeight = FontWeight.SemiBold,
        fontSize = 72.sp,
        lineHeight = 72.sp,
        letterSpacing = (-2.16).sp,
    )

    /** Section hero (Doto 48sp). */
    val displayLg = TextStyle(
        fontFamily = Doto,
        fontWeight = FontWeight.Medium,
        fontSize = 48.sp,
        lineHeight = 50.sp,
        letterSpacing = (-0.96).sp,
    )

    /**
     * Doto FLOOR (36sp): never render Doto below this size — the dot matrix
     * stops being legible. Body text always uses Grotesk.
     */
    val displayMd = TextStyle(
        fontFamily = Doto,
        fontWeight = FontWeight.Medium,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.72).sp,
    )

    /** Screen titles (Grotesk 24sp Medium). */
    val heading = TextStyle(
        fontFamily = Grotesk,
        fontWeight = FontWeight.Medium,
        fontSize = 24.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.24).sp,
    )

    /** Subsections (Grotesk 18sp Medium). */
    val subheading = TextStyle(
        fontFamily = Grotesk,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 23.sp,
    )

    /** Body text (Grotesk 16sp Regular). */
    val body = TextStyle(
        fontFamily = Grotesk,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    )

    /** Emphasized body (Grotesk 16sp Medium). */
    val bodyStrong = TextStyle(
        fontFamily = Grotesk,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    )

    /** Secondary body (Grotesk 14sp Regular). */
    val bodySm = TextStyle(
        fontFamily = Grotesk,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.14.sp,
    )

    /** Timestamps, footnotes (Mono 12sp, caller renders ALL CAPS where labels). */
    val caption = TextStyle(
        fontFamily = Mono,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.48.sp,
    )

    /** Instrument labels (Mono 11sp Bold, always ALL CAPS caller-side). */
    val label = TextStyle(
        fontFamily = Mono,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.88.sp,
    )

    /**
     * Rep-counter values (Mono Bold 40sp, tabular). Doto stays reserved for
     * timer heroes; a machine proposal must not be staged like the countdown.
     */
    val counterValue = TextStyle(
        fontFamily = Mono,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 44.sp,
    )

    /**
     * Button text (Mono 13sp Bold, always ALL CAPS caller-side). The single
     * sanctioned scale exception: buttons need 13sp for the 44-56dp targets.
     */
    val action = TextStyle(
        fontFamily = Mono,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.78.sp,
    )
}
