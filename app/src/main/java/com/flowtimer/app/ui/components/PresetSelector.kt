package com.flowtimer.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import com.flowtimer.app.ui.theme.Raleway

private val FIXED_PRESETS = listOf(60, 90, 120)
private const val MIN_CUSTOM = 10
private const val MAX_CUSTOM = 300
private const val CUSTOM_STEP = 5
private const val DEFAULT_CUSTOM = 45

@Composable
fun PresetSelector(
    selectedPreset: Int,
    onPresetSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isCustom = selectedPreset !in FIXED_PRESETS
    val customLabel = if (isCustom) selectedPreset else DEFAULT_CUSTOM

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm)) {
            FIXED_PRESETS.forEach { preset ->
                PresetPill(
                    label = preset.toString(),
                    selected = selectedPreset == preset,
                    onClick = { onPresetSelected(preset) },
                )
            }
            PresetPill(
                label = customLabel.toString(),
                selected = isCustom,
                onClick = { onPresetSelected(customLabel) },
            )
        }

        if (isCustom) {
            Spacer(modifier = Modifier.height(FlowtimerSpacing.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AdjustButton("−") { onPresetSelected((selectedPreset - CUSTOM_STEP).coerceAtLeast(MIN_CUSTOM)) }
                Spacer(modifier = Modifier.width(FlowtimerSpacing.base))
                Text(
                    text = "$selectedPreset s",
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.PureWhite,
                )
                Spacer(modifier = Modifier.width(FlowtimerSpacing.base))
                AdjustButton("+") { onPresetSelected((selectedPreset + CUSTOM_STEP).coerceAtMost(MAX_CUSTOM)) }
            }
        }
    }
}

@Composable
private fun PresetPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        shape = FlowtimerRadius.pill,
        border = BorderStroke(
            1.dp,
            if (selected) FlowtimerColors.SignatureLime else FlowtimerColors.PureWhite.copy(alpha = 0.3f),
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected) FlowtimerColors.SignatureLime else Color.Transparent,
            contentColor = if (selected) FlowtimerColors.PrimaryBlack else FlowtimerColors.PureWhite.copy(alpha = 0.5f),
        ),
        contentPadding = PaddingValues(horizontal = FlowtimerSpacing.lg, vertical = FlowtimerSpacing.sm),
        modifier = Modifier.height(40.dp),
    ) {
        Text(
            text = label,
            fontFamily = Raleway,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
        )
    }
}

@Composable
private fun AdjustButton(
    label: String,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        shape = FlowtimerRadius.pill,
        border = BorderStroke(1.dp, FlowtimerColors.PureWhite.copy(alpha = 0.3f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = FlowtimerColors.PureWhite),
        contentPadding = PaddingValues(horizontal = FlowtimerSpacing.base),
        modifier = Modifier.height(40.dp),
    ) {
        Text(
            text = label,
            fontFamily = Raleway,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
        )
    }
}
