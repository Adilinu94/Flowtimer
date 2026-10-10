package com.flowtimer.app.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing

/**
 * The one card container. Before this existed the app had four parallel
 * dialects for "a card" — a raw `PureWhite.copy(0.72f)` background, a
 * [GlassSurface], an M3 `Surface`, and a `background(BentoInk) + clip` — which
 * is how the dark-mode contrast bug spread across three screens.
 *
 * Pass [onClick] to make it interactive: it then gets the shared [pressScale]
 * plus a ripple, so tappable cards feel identical everywhere. Pass
 * [onLongClick] too when the card also carries a destructive action — a long
 * press is the conventional "show me the dangerous option" gesture and keeps
 * that option out of the thumb's resting path (V4 §3.3).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FlowtimerCard(
    modifier: Modifier = Modifier,
    shape: Shape = FlowtimerRadius.card,
    color: Color = FlowtimerColors.CardSurface,
    contentPadding: PaddingValues = PaddingValues(FlowtimerSpacing.base),
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val interactive = if (onClick != null || onLongClick != null) {
        Modifier
            .pressScale(interactionSource)
            .clip(shape)
            .combinedClickable(
                interactionSource = interactionSource,
                // Ripple stays: press-scale alone is invisible to focus
                // navigation and to users who need the touch confirmation.
                indication = ripple(),
                onClick = onClick ?: {},
                onLongClick = onLongClick,
            )
    } else {
        Modifier.clip(shape)
    }

    Box(
        modifier = modifier
            .then(interactive)
            .background(color)
            .padding(contentPadding),
        content = content,
    )
}
