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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import com.flowtimer.app.ui.theme.FlowtimerDuration
import com.flowtimer.app.ui.theme.FlowtimerMotion
import com.flowtimer.app.ui.theme.rememberReducedMotion

/**
 * Odometer text (V2.1 Teil D1): every digit is its own [AnimatedContent] that
 * rolls vertically when it changes — up when the value rises, down when it
 * falls. Non-digit characters (":" "," "+" " ") render statically. Digit widths
 * come from the style's tabular figures, so the total width never jitters.
 *
 * Accessibility: the per-digit Row would otherwise expose one node per
 * character, so TalkBack read "2:14" as four separate announcements. The whole
 * component is collapsed into a single node; pass [a11yText] to control what is
 * spoken (e.g. "2 Minuten 14" instead of "2:14").
 */
@Composable
fun RollingText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    a11yText: String? = null,
) {
    val spoken = a11yText ?: text
    val semantics = Modifier.clearAndSetSemantics { contentDescription = spoken }
    val reduced = rememberReducedMotion()
    if (reduced) {
        Text(
            text = text,
            style = style,
            color = color,
            modifier = modifier.then(semantics),
            softWrap = false,
        )
        return
    }
    Row(modifier = modifier.then(semantics), verticalAlignment = Alignment.Top) {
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
 * Counts 0 -> value once per screen entry (the "earned it" moment on the DONE
 * screen), then follows later changes.
 *
 * Two deliberate details:
 * - The count-up renders as plain [Text], not as an odometer. Running both at
 *   once started a fresh slide transition per digit per intermediate value —
 *   dozens of overlapping animations for a single number.
 * - `rememberSaveable` guards the replay: with plain `remember` a list item
 *   scrolled out of composition counted from zero again on the way back, and a
 *   rotation replayed the whole celebration.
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
    var played by rememberSaveable { mutableStateOf(false) }
    var target by remember { mutableIntStateOf(if (played) value else 0) }
    LaunchedEffect(value) {
        target = value
        played = true
    }
    val animated by animateIntAsState(
        targetValue = target,
        animationSpec = FlowtimerMotion.smooth(),
        label = "count-up-int",
    )
    val shown = if (reduced) value else animated
    val settled = shown == value
    val text = format(shown)
    if (settled) {
        RollingText(text = text, style = style, color = color, modifier = modifier)
    } else {
        Text(
            text = text,
            style = style,
            color = color,
            modifier = modifier.clearAndSetSemantics { contentDescription = format(value) },
            softWrap = false,
        )
    }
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
    var played by rememberSaveable { mutableStateOf(false) }
    var target by remember { mutableFloatStateOf(if (played) value else 0f) }
    LaunchedEffect(value) {
        target = value
        played = true
    }
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = FlowtimerMotion.smooth(),
        label = "count-up-float",
    )
    val shown = if (reduced) value else animated
    val settled = shown == value
    val text = format(shown)
    if (settled) {
        RollingText(text = text, style = style, color = color, modifier = modifier)
    } else {
        Text(
            text = text,
            style = style,
            color = color,
            modifier = modifier.clearAndSetSemantics { contentDescription = format(value) },
            softWrap = false,
        )
    }
}
