package com.flowtimer.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowtimer.app.R
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography

/**
 * Settings content (D-39). Rendered as the third tab since 06-02 — pass
 * onBack = null for the tab variant (no back arrow); a non-null callback
 * restores the old overlay header. Blocks: sound selection with volume
 * slider and live preview, motion sensitivity (D-44), and the rest-start
 * trigger (UAT). The minimum set duration block was removed on user
 * request — the engine keeps its default (0 = off).
 */
@Composable
fun SettingsScreen(
    sensitivity: Int,
    onSensitivitySelected: (Int) -> Unit,
    onPickSystemSound: () -> Unit,
    onPickCustomSound: () -> Unit,
    restStartsOnPutDown: Boolean,
    onRestTriggerSelected: (Boolean) -> Unit,
    soundVolume: Float,
    onSoundVolumeChanged: (Float) -> Unit,
    onSoundVolumePreview: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(FlowtimerSpacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        painter = painterResource(R.drawable.ic_back),
                        contentDescription = stringResource(R.string.back),
                        tint = FlowtimerColors.Ink,
                    )
                }
                Spacer(modifier = Modifier.width(FlowtimerSpacing.sm))
            }
            Text(
                text = stringResource(R.string.settings_title),
                style = FlowtimerTypography.h2,
                color = FlowtimerColors.Ink,
            )
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

        // --- Sound block: source, volume and live preview (UAT) ---
        Surface(
            shape = FlowtimerRadius.card,
            color = FlowtimerColors.PureWhite,
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = FlowtimerSpacing.base,
                    vertical = FlowtimerSpacing.lg,
                ),
            ) {
                SettingsSectionLabel(text = stringResource(R.string.settings_sound))
                Row(horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm)) {
                    SettingsActionButton(
                        label = stringResource(R.string.sound_system),
                        onClick = onPickSystemSound,
                        modifier = Modifier.weight(1f),
                    )
                    SettingsActionButton(
                        label = stringResource(R.string.sound_custom),
                        onClick = onPickCustomSound,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = stringResource(
                        R.string.settings_volume_value,
                        (soundVolume * 100).toInt(),
                    ),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.Ink,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = FlowtimerSpacing.md),
                )
                // Local drag state: preview fires once when the thumb is
                // released, so sweeping the slider doesn't machine-gun the
                // chime.
                var dragVolume by remember { mutableFloatStateOf(soundVolume) }
                Slider(
                    value = dragVolume,
                    onValueChange = { dragVolume = it },
                    onValueChangeFinished = {
                        onSoundVolumeChanged(dragVolume)
                        onSoundVolumePreview(dragVolume)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = FlowtimerColors.Ink,
                        activeTrackColor = FlowtimerColors.AccentLime,
                        inactiveTrackColor = FlowtimerColors.BlueWhiteDeep,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.settings_volume_hint),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.TextSecondary,
                )
            }
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

        // --- Rest-start trigger (UAT): pick-up or put-down ---
        Surface(
            shape = FlowtimerRadius.card,
            color = FlowtimerColors.PureWhite,
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = FlowtimerSpacing.base,
                    vertical = FlowtimerSpacing.lg,
                ),
            ) {
                SettingsSectionLabel(text = stringResource(R.string.settings_rest_trigger))
                Text(
                    text = stringResource(R.string.settings_rest_trigger_hint),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.TextSecondary,
                    modifier = Modifier.padding(bottom = FlowtimerSpacing.md),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm)) {
                    SettingsActionButton(
                        label = stringResource(R.string.settings_rest_pick_up),
                        onClick = { onRestTriggerSelected(false) },
                        selected = !restStartsOnPutDown,
                        modifier = Modifier.weight(1f),
                    )
                    SettingsActionButton(
                        label = stringResource(R.string.settings_rest_put_down),
                        onClick = { onRestTriggerSelected(true) },
                        selected = restStartsOnPutDown,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

        // --- Sensitivity block (D-44) ---
        Surface(
            shape = FlowtimerRadius.card,
            color = FlowtimerColors.PureWhite,
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = FlowtimerSpacing.base,
                    vertical = FlowtimerSpacing.lg,
                ),
            ) {
                SettingsSectionLabel(text = stringResource(R.string.settings_sensitivity))
                SensitivitySelector(
                    selected = sensitivity,
                    onSelect = onSensitivitySelected,
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = FlowtimerTypography.smallLabel,
        color = FlowtimerColors.TextSecondary,
        modifier = Modifier.padding(bottom = FlowtimerSpacing.sm),
    )
}

@Composable
private fun SettingsActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    Button(
        onClick = onClick,
        shape = FlowtimerRadius.pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) FlowtimerColors.AccentLime else FlowtimerColors.PureWhite,
            contentColor = FlowtimerColors.Ink,
        ),
        contentPadding = PaddingValues(horizontal = FlowtimerSpacing.base, vertical = FlowtimerSpacing.sm),
        modifier = modifier.height(48.dp),
    ) {
        Text(
            text = label,
            style = FlowtimerTypography.caption.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 14.sp,
            ),
        )
    }
}
