package com.flowtimer.app.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.flowtimer.app.R

/**
 * Satoshi is the single typeface for the whole system (design/BRAND-SYSTEM.md).
 * Weights 400 / 500 / 700 / 900 (D-47: Medium covers the former SemiBold role,
 * Black covers the former ExtraBold/hero role).
 */
val Satoshi = FontFamily(
    Font(R.font.satoshi_regular, FontWeight.Normal),
    Font(R.font.satoshi_medium, FontWeight.Medium),
    Font(R.font.satoshi_bold, FontWeight.Bold),
    Font(R.font.satoshi_black, FontWeight.Black),
)

object FlowtimerTypography {
    /** Bench-mode display (v3): readable from 2 m+, tabular digits. */
    val display = TextStyle(
        fontFamily = Satoshi,
        fontWeight = FontWeight.Black,
        fontSize = 140.sp,
        lineHeight = 140.sp,
        letterSpacing = (-1.4).sp,
        fontFeatureSettings = "tnum",
    )
    val hero = TextStyle(
        fontFamily = Satoshi,
        fontWeight = FontWeight.Black,
        fontSize = 84.sp,
        lineHeight = 84.sp,
        letterSpacing = (-0.84).sp,
        fontFeatureSettings = "tnum", // D-49: tabular digits verified in all bundled cuts
    )
    /** Stat-scale numerals and exercise names (v3 "stat" role). */
    val stat = TextStyle(
        fontFamily = Satoshi,
        fontWeight = FontWeight.Bold,
        fontSize = 56.sp,
        lineHeight = 60.sp,
        letterSpacing = (-0.56).sp,
        fontFeatureSettings = "tnum",
    )
    val h1 = TextStyle(
        fontFamily = Satoshi,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 42.sp,
        fontFeatureSettings = "tnum",
    )
    val h2 = TextStyle(
        fontFamily = Satoshi,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 29.sp,
        fontFeatureSettings = "tnum", // v3: tabular digits from 24sp up
    )
    val body = TextStyle(
        fontFamily = Satoshi,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    )
    val bodyLarge = TextStyle(
        fontFamily = Satoshi,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    )
    val caption = TextStyle(
        fontFamily = Satoshi,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    )
    val smallLabel = TextStyle(
        fontFamily = Satoshi,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.24.sp, // UPPERCASE handling stays caller-side
    )
}
