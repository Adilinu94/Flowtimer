package com.flowtimer.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.flowtimer.app.R
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography

/**
 * Three-level sensitivity picker for motion detection (D-44).
 *
 * Levels: 0 = low (conservative default, fewest false positives),
 * 1 = medium, 2 = high (aggressive). The selected level gets the
 * inverted Nothing treatment (white pill, black text).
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
    val isSelected = selected
    Button(
        onClick = onClick,
        shape = FlowtimerRadius.pill,
        colors = ButtonDefaults.buttonColors(
            // Inverted Nothing selection: white pill with black text for the
            // selected level; raised surface for the rest.
            containerColor = if (isSelected) FlowtimerColors.TextDisplay else FlowtimerColors.SurfaceRaised,
            contentColor = if (isSelected) {
                if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary
            } else FlowtimerColors.TextSecondary,
        ),
        contentPadding = PaddingValues(horizontal = FlowtimerSpacing.lg, vertical = FlowtimerSpacing.sm),
        modifier = Modifier
            // Visual pill height stays 40 dp, the hit area is the 48 dp floor.
            .defaultMinSize(minHeight = FlowtimerSize.touchTarget)
            .height(FlowtimerSize.touchTarget)
            .semantics {
                role = Role.RadioButton
                this.selected = isSelected
            },
    ) {
        Text(
            text = label.uppercase(),
            style = FlowtimerTypography.action,
        )
    }
}
