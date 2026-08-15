package com.flowtimer.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

object FlowtimerRadius {
    val pill = RoundedCornerShape(999.dp)
    val card = RoundedCornerShape(24.dp)
    val floating = RoundedCornerShape(40.dp)
}

object FlowtimerSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val base = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
    val xxxl = 64.dp
    val huge = 80.dp
    val massive = 96.dp
    val ultra = 120.dp
}

val LocalFlowtimerColors = staticCompositionLocalOf { FlowtimerColors }

@Composable
fun FlowtimerTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalFlowtimerColors provides FlowtimerColors) {
        content()
    }
}
