package com.flowtimer.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flowtimer.app.R
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography

/**
 * Three-level sensitivity picker for motion detection (D-44).
 *
 * Levels: 0 = low (conservative default, fewest false positives),
 * 1 = medium, 2 = high (aggressive). The selected level gets the
 * Kit Accent Lime CTA pill treatment per the brand system.
 */
@Composable
fun SensitivitySelector(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        R.string.sensitivity_low to 0,
        R.string.sensitivity_mid to 1,
        R.string.sensitivity_high to 2,
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
        modifier = modifier,
    ) {
        options.forEach { (labelRes, level) ->
            SensitivityPill(
                label = stringResource(labelRes),
                selected = selected == level,
                onClick = { onSelect(level) },
            )
        }
    }
}

@Composable
private fun SensitivityPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        shape = FlowtimerRadius.pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) FlowtimerColors.AccentLime else FlowtimerColors.PureWhite,
            contentColor = if (selected) FlowtimerColors.Ink else FlowtimerColors.InkMuted,
        ),
        contentPadding = PaddingValues(horizontal = FlowtimerSpacing.lg, vertical = FlowtimerSpacing.sm),
        modifier = Modifier.height(40.dp),
    ) {
        Text(
            text = label,
            style = FlowtimerTypography.caption,
        )
    }
}
