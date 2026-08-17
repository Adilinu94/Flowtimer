package com.flowtimer.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flowtimer.app.ui.theme.FlowtimerColors

@Composable
fun CountdownRing(
    progress: Float,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 20.dp, // D-57: thick Lime arc, ~8% of the 260dp ring box (Kit reference design_screen_2.png)
    backgroundColor: Color = FlowtimerColors.PureWhite, // UAT: white track under the shrinking arc
    foregroundColor: Color = FlowtimerColors.AccentLime,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "ring-progress",
    )
    // UAT: the arc color itself glides (blue with lots of time left → lime
    // towards the end) instead of snapping between recompositions.
    val animatedColor by animateColorAsState(
        targetValue = foregroundColor,
        animationSpec = tween(durationMillis = 400),
        label = "ring-color",
    )

    Canvas(modifier = modifier) {
        val stroke = strokeWidth.toPx()
        val inset = stroke / 2
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)

        // Background track: full circle, starting at 12-o'clock.
        drawArc(
            color = backgroundColor,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )

        // Foreground progress: shrinking arc.
        val sweep = animatedProgress.coerceIn(0f, 1f) * 360f
        if (sweep > 0f) {
            drawArc(
                color = animatedColor,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}
