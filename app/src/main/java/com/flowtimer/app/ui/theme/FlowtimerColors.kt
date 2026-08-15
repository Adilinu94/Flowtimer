package com.flowtimer.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Flowtimer brand colors (see design/BRAND-SYSTEM.md).
 * Primary Black background, Signature Lime as the single accent color.
 */
object FlowtimerColors {
    val PrimaryBlack = Color(0xFF0D0D0D)
    val PureWhite = Color(0xFFFFFFFF)
    val SignatureLime = Color(0xFFDFFF2F)
    val SoftGray = Color(0xFFF5F5F5)
    val BorderGray = Color(0xFFEAEAEA)
    val NeutralTextGray = Color(0xFF6B6B6B)
    val Surface = Color(0xFF1A1A1A)

    // Derived roles
    val Background = PrimaryBlack
    val OnBackground = PureWhite
    val Primary = SignatureLime
    val OnPrimary = PrimaryBlack
    val TextPrimary = PureWhite
    val TextSecondary = NeutralTextGray
}
