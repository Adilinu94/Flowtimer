package com.flowtimer.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.flowtimer.app.ui.theme.FlowtimerMotion

/**
 * The shared press-scale (V2.1 Teil D2): 0.97 while pressed, springing back
 * with [FlowtimerMotion.press]. Callers own the [MutableInteractionSource] and
 * wire it into their clickable so ripple/scale stay in sync (PrimaryButton
 * pattern, now available to every interactive element).
 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    scaleDown: Float = 0.97f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) scaleDown else 1f,
        animationSpec = FlowtimerMotion.press(),
        label = "press-scale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
