package com.flowtimer.app.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.flowtimer.app.R

/**
 * Raleway is the single typeface for the whole system (design/BRAND-SYSTEM.md).
 * Weights 400 / 600 / 700 / 800.
 */
val Raleway = FontFamily(
    Font(R.font.raleway_regular, FontWeight.Normal),
    Font(R.font.raleway_semibold, FontWeight.SemiBold),
    Font(R.font.raleway_bold, FontWeight.Bold),
    Font(R.font.raleway_extrabold, FontWeight.ExtraBold),
)

object FlowtimerTypography {
    val hero = TextStyle(
        fontFamily = Raleway,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 80.sp,
        lineHeight = 80.sp,
        letterSpacing = (-2).sp,
    )
    val h1 = TextStyle(fontFamily = Raleway, fontWeight = FontWeight.Bold, fontSize = 56.sp)
    val h2 = TextStyle(fontFamily = Raleway, fontWeight = FontWeight.Bold, fontSize = 40.sp)
    val h3 = TextStyle(fontFamily = Raleway, fontWeight = FontWeight.SemiBold, fontSize = 32.sp)
    val h4 = TextStyle(fontFamily = Raleway, fontWeight = FontWeight.SemiBold, fontSize = 24.sp)
    val bodyLarge = TextStyle(
        fontFamily = Raleway,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 26.sp,
    )
    val body = TextStyle(
        fontFamily = Raleway,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    )
    val caption = TextStyle(fontFamily = Raleway, fontWeight = FontWeight.Medium, fontSize = 14.sp)
    val smallLabel = TextStyle(fontFamily = Raleway, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
}
