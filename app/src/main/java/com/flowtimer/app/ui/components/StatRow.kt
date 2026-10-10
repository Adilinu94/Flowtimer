package com.flowtimer.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerTypography

/**
 * Metrics line of the Verlauf dashboard (V2.1 Teil D5): a 20 dp stroke icon in
 * a 40 dp tile, the label in body, the value right-aligned in heading — counted up
 * on first view through [AnimatedCountUp]. Not clickable, therefore no press
 * scale (D2).
 */
@Composable
fun StatRow(
    icon: Int,
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    format: (Int) -> String = { it.toString() },
) {
    StatRowImpl(
        icon = icon,
        label = label,
        modifier = modifier,
        value = { AnimatedCountUp(value = value, style = FlowtimerTypography.heading, color = FlowtimerColors.TextPrimary, format = format) },
    )
}

/** Float variant for volume-style values. */
@Composable
fun StatRow(
    icon: Int,
    label: String,
    value: Float,
    format: (Float) -> String,
    modifier: Modifier = Modifier,
) {
    StatRowImpl(
        icon = icon,
        label = label,
        modifier = modifier,
        value = { AnimatedCountUp(value = value, style = FlowtimerTypography.heading, color = FlowtimerColors.TextPrimary, format = format) },
    )
}

@Composable
private fun StatRowImpl(
    icon: Int,
    label: String,
    modifier: Modifier = Modifier,
    value: @Composable () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .background(FlowtimerColors.SurfaceRaised, FlowtimerRadius.compact),
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = FlowtimerColors.TextSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = label,
            style = FlowtimerTypography.body,
            color = FlowtimerColors.TextPrimary,
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        )
        value()
    }
}
