package com.flowtimer.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography

private val FIXED_PRESETS = listOf(60, 120, 180, 280)
private const val MIN_CUSTOM = 10
private const val MAX_CUSTOM = 600
private const val CUSTOM_STEP = 5

// UAT-Fix: the + slot continues right after the largest fixed preset instead
// of dropping back to 45s.
private const val DEFAULT_CUSTOM = 310

/**
 * Preset durations inside one liquid-glass pill (v1.1): 60/120/180/280 plus
 * a "+" slot that activates the custom duration; the selected item is an
 * ink pill. While a custom value is active, a compact −/+ adjust row sits
 * directly below the glass pill.
 */
@Composable
fun PresetSelector(
    selectedPreset: Int,
    onPresetSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isCustom = selectedPreset !in FIXED_PRESETS
    val customLabel = if (isCustom) selectedPreset else DEFAULT_CUSTOM

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        GlassSurface(surfaceAlpha = 0.6f) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FIXED_PRESETS.forEach { preset ->
                    PresetItem(
                        label = preset.toString(),
                        selected = selectedPreset == preset,
                        onClick = { onPresetSelected(preset) },
                    )
                }
                PresetItem(
                    // The custom slot shows "+" until a custom value is active.
                    label = if (isCustom) customLabel.toString() else "+",
                    plusGlyph = !isCustom,
                    selected = isCustom,
                    onClick = { onPresetSelected(customLabel) },
                )
            }
        }

        if (isCustom) {
            Spacer(modifier = Modifier.height(FlowtimerSpacing.sm))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.md),
            ) {
                AdjustButton("−") { onPresetSelected((selectedPreset - CUSTOM_STEP).coerceAtLeast(MIN_CUSTOM)) }
                Text(
                    text = "$selectedPreset s",
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.Ink,
                )
                AdjustButton("+") { onPresetSelected((selectedPreset + CUSTOM_STEP).coerceAtMost(MAX_CUSTOM)) }
            }
        }
    }
}

@Composable
private fun PresetItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    plusGlyph: Boolean = false,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(40.dp)
            .then(
                if (selected) {
                    Modifier.background(FlowtimerColors.Ink, FlowtimerRadius.pill)
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
    ) {
        Text(
            text = label,
            style = if (plusGlyph) {
                FlowtimerTypography.caption.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold)
            } else {
                FlowtimerTypography.caption
            },
            color = if (selected) FlowtimerColors.PureWhite else FlowtimerColors.InkMuted,
        )
    }
}

@Composable
private fun AdjustButton(
    label: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .background(FlowtimerColors.Ink.copy(alpha = 0.08f), FlowtimerRadius.pill)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = FlowtimerTypography.caption.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            color = FlowtimerColors.Ink,
        )
    }
}
