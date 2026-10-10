package com.flowtimer.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.flowtimer.app.R
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerMotion
import com.flowtimer.app.ui.theme.rememberReducedMotion

/**
 * Set progress dots for the dark session stage (V2.1 Teil D4): done sets fill
 * white with an expressive pop at the moment of completion, the current set is
 * a translucent dot with a white ring, future sets stay dim. `currentSet = 0`
 * means no active set (rest view — everything up to `completedSets` is done).
 */
@Composable
fun SetDots(
    totalSets: Int,
    currentSet: Int,
    completedSets: Int,
    modifier: Modifier = Modifier,
) {
    val reduced = rememberReducedMotion()
    val a11y = stringResource(
        R.string.session_set_a11y,
        currentSet.coerceAtLeast(1),
        totalSets,
        pluralStringResource(R.plurals.session_sets_done, completedSets, completedSets),
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.semantics { contentDescription = a11y },
    ) {
        repeat(totalSets) { index ->
            // key(): without it the per-dot Animatable/LaunchedEffect state is
            // positional, so changing totalSets shifted remembered state onto
            // the wrong dot and popped dots that had not just completed.
            key(index) {
                val setNum = index + 1
                val isDone = setNum <= completedSets
                val isCurrent = setNum == currentSet

                val pop = remember { Animatable(1f) }
                LaunchedEffect(isDone) {
                    if (isDone && !reduced) {
                        pop.snapTo(1.35f)
                        pop.animateTo(1f, FlowtimerMotion.expressive())
                    }
                }
                val color by animateColorAsState(
                    targetValue = when {
                        // Phase 17: done dots are white (Nothing signal),
                        // current is a translucent dot with white ring.
                        isDone -> FlowtimerColors.TextDisplay
                        isCurrent -> FlowtimerColors.TextDisplay.copy(alpha = 0.40f)
                        else -> FlowtimerColors.TextDisplay.copy(alpha = 0.25f)
                    },
                    animationSpec = FlowtimerMotion.snap(),
                    label = "set-dot-color",
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .graphicsLayer {
                            scaleX = pop.value
                            scaleY = pop.value
                        }
                        .background(color, CircleShape)
                        .then(
                            if (isCurrent) {
                                Modifier.border(1.5.dp, FlowtimerColors.TextDisplay, CircleShape)
                            } else {
                                Modifier
                            },
                        ),
                )
            }
        }
    }
}
