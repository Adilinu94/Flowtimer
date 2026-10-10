package com.flowtimer.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.rememberReducedMotion

/**
 * Round transport button for the dark session stage (V2.1 Teil D3): glass
 * circle with a white stroke icon for secondary nudges, solid white with a
 * black icon for the single primary action. Press-scale and selection haptics
 * are built in. The glass signature stays untouched (Phase 20 owns glass).
 */
@Composable
fun GlassIconButton(
    icon: Painter,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    primary: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberStageHaptics()
    val reduced = rememberReducedMotion()

    val base = if (reduced) modifier else modifier.pressScale(interaction)
    val clickable = base.clickable(
        interactionSource = interaction,
        indication = null,
    ) {
        if (primary) haptics.confirm() else haptics.select()
        onClick()
    }

    if (primary) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = clickable
                .size(size)
                .background(FlowtimerColors.TextDisplay, CircleShape),
        ) {
            Icon(
                painter = icon,
                contentDescription = contentDescription,
                tint = FlowtimerColors.Black,
                modifier = Modifier.size(26.dp),
            )
        }
    } else {
        GlassSurface(
            shape = CircleShape,
            surfaceAlpha = 0.10f,
            modifier = clickable.size(size),
        ) {
            Icon(
                painter = icon,
                contentDescription = contentDescription,
                tint = FlowtimerColors.TextDisplay,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/** Convenience overload for drawable res ids (mirrors Icon's two shapes). */
@Composable
fun GlassIconButton(
    iconRes: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    primary: Boolean = false,
) {
    GlassIconButton(
        icon = painterResource(iconRes),
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier,
        size = size,
        primary = primary,
    )
}
