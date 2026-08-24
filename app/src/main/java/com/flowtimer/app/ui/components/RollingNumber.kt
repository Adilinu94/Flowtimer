package com.flowtimer.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.flowtimer.app.ui.theme.FlowtimerDuration
import com.flowtimer.app.ui.theme.FlowtimerMotion
import com.flowtimer.app.ui.theme.rememberReducedMotion

/**
 * Odometer text (V2.1 Teil D1): every digit is its own [AnimatedContent] that
 * rolls vertically when it changes — up when the value rises, down when it
 * falls. Non-digit characters (":" "," "+" " ") render statically. Digit widths
 * come from the style's tabular figures, so the total width never jitters.
 */
@Composable
fun RollingText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val reduced = rememberReducedMotion()
    if (reduced) {
        Text(text = text, style = style, color = color, modifier = modifier, softWrap = false)
        return
    }
    Row(modifier = modifier, verticalAlignment = Alignment.Top) {
        text.forEach { char ->
            if (char.isDigit()) {
                RollingDigit(digit = char, style = style, color = color)
            } else {
                Text(text = char.toString(), style = style, color = color, softWrap = false)
            }
        }
    }
}

@Composable
private fun RollingDigit(digit: Char, style: TextStyle, color: Color) {
    AnimatedContent(
        targetState = digit,
        transitionSpec = {
            val rollsUp = targetState >= initialState
            val enter = slideInVertically(animationSpec = FlowtimerMotion.smooth()) { fullHeight ->
                if (rollsUp) fullHeight else -fullHeight
            } + fadeIn(tween(FlowtimerDuration.FadeIn))
            val exit = slideOutVertically(animationSpec = FlowtimerMotion.smooth()) { fullHeight ->
                if (rollsUp) -fullHeight else fullHeight
            } + fadeOut(tween(FlowtimerDuration.FadeOut))
            enter togetherWith exit
        },
        label = "rolling-digit",
    ) { d ->
        Text(text = d.toString(), style = style, color = color, softWrap = false)
    }
}

/**
 * Counts 0 -> value once on first composition (the "earned it" moment on the
 * DONE screen), then follows later changes. Rendering goes through
 * [RollingText] so the final digits settle with the same odometer feel.
 */
@Composable
fun AnimatedCountUp(
    value: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    format: (Int) -> String = { it.toString() },
) {
    val reduced = rememberReducedMotion()
    var target by remember { mutableIntStateOf(0) }
    LaunchedEffect(value) { target = value }
    val animated by animateIntAsState(
        targetValue = target,
        animationSpec = FlowtimerMotion.smooth(),
        label = "count-up-int",
    )
    RollingText(
        text = if (reduced) format(value) else format(animated),
        style = style,
        color = color,
        modifier = modifier,
    )
}

/** Float variant for volume-style values formatted from a running number. */
@Composable
fun AnimatedCountUp(
    value: Float,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    format: (Float) -> String,
) {
    val reduced = rememberReducedMotion()
    var target by remember { mutableStateOf(0f) }
    LaunchedEffect(value) { target = value }
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = FlowtimerMotion.smooth(),
        label = "count-up-float",
    )
    RollingText(
        text = if (reduced) format(value) else format(animated),
        style = style,
        color = color,
        modifier = modifier,
    )
}
