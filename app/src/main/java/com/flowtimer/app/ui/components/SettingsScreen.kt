package com.flowtimer.app.ui.components

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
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
    soundEnabled: Boolean,
    onSoundEnabledChanged: (Boolean) -> Unit,
    duckAudio: Boolean,
    onDuckAudioChanged: (Boolean) -> Unit,
    vibrationDurationMs: Int,
    onVibrationDurationChanged: (Int) -> Unit,
    onVibrationPreview: (Int) -> Unit,
    darkMode: Boolean,
    onDarkModeChanged: (Boolean) -> Unit,
    autoMode: Boolean,
    onAutoModeChanged: (Boolean) -> Unit,
    onDeleteAllData: () -> Unit,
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

        // --- Appearance block: dark mode toggle (default light) ---
        Surface(
            shape = FlowtimerRadius.card,
            color = FlowtimerColors.Surface,
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = FlowtimerSpacing.base,
                    vertical = FlowtimerSpacing.lg,
                ),
            ) {
                SettingsSectionLabel(text = stringResource(R.string.settings_appearance))
                SettingsToggle(
                    title = stringResource(R.string.settings_dark_mode),
                    hint = stringResource(R.string.settings_dark_mode_hint),
                    checked = darkMode,
                    onCheckedChange = onDarkModeChanged,
                )
            }
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

        // --- Sound block: source, volume and live preview (UAT) ---
        Surface(
            shape = FlowtimerRadius.card,
            color = FlowtimerColors.Surface,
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
                        thumbColor = FlowtimerColors.TextPrimary,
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
                Spacer(modifier = Modifier.height(FlowtimerSpacing.md))
                SettingsToggle(
                    title = stringResource(R.string.settings_sound_enabled),
                    hint = stringResource(R.string.settings_sound_enabled_hint),
                    checked = soundEnabled,
                    onCheckedChange = onSoundEnabledChanged,
                )
                SettingsToggle(
                    title = stringResource(R.string.settings_duck_audio),
                    hint = stringResource(R.string.settings_duck_audio_hint),
                    checked = duckAudio,
                    onCheckedChange = onDuckAudioChanged,
                )
            }
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

        // --- Vibration block (UAT): duration slider with direct test ---
        Surface(
            shape = FlowtimerRadius.card,
            color = FlowtimerColors.Surface,
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = FlowtimerSpacing.base,
                    vertical = FlowtimerSpacing.lg,
                ),
            ) {
                SettingsSectionLabel(text = stringResource(R.string.settings_vibration))
                Text(
                    text = stringResource(
                        R.string.settings_vibration_value,
                        vibrationDurationMs,
                    ),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.Ink,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = FlowtimerSpacing.sm),
                )
                // Same drag pattern as the volume slider: the test vibration
                // fires once on release, not on every step of the sweep.
                var dragDuration by remember { mutableFloatStateOf(vibrationDurationMs.toFloat()) }
                Slider(
                    value = dragDuration,
                    onValueChange = { dragDuration = it },
                    valueRange = 100f..2000f,
                    steps = 18,
                    onValueChangeFinished = {
                        onVibrationDurationChanged(dragDuration.toInt())
                        onVibrationPreview(dragDuration.toInt())
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = FlowtimerColors.TextPrimary,
                        activeTrackColor = FlowtimerColors.AccentLime,
                        inactiveTrackColor = FlowtimerColors.BlueWhiteDeep,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                GhostButton(
                    text = stringResource(R.string.settings_vibration_test),
                    onClick = { onVibrationPreview(dragDuration.toInt()) },
                )
                Text(
                    text = stringResource(R.string.settings_vibration_hint),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.TextSecondary,
                    modifier = Modifier.padding(top = FlowtimerSpacing.md),
                )
            }
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

        // --- Rest-start trigger (UAT): pick-up or put-down ---
        Surface(
            shape = FlowtimerRadius.card,
            color = FlowtimerColors.Surface,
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
            color = FlowtimerColors.Surface,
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
        Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

        // --- Training block (Phase 15): auto-mode toggle ---
        Surface(
            shape = FlowtimerRadius.card,
            color = FlowtimerColors.Surface,
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = FlowtimerSpacing.base,
                    vertical = FlowtimerSpacing.lg,
                ),
            ) {
                SettingsSectionLabel(text = stringResource(R.string.settings_training))
                SettingsToggle(
                    title = stringResource(R.string.settings_auto_mode),
                    hint = stringResource(R.string.settings_auto_mode_hint),
                    checked = autoMode,
                    onCheckedChange = onAutoModeChanged,
                )
            }
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

        // --- Data block: destructive, so it goes through a real dialog ---
        // The old two-tap "arm then tap again" pattern rendered lime-on-white
        // (~1.2:1) and could wipe everything on a stray second tap; the rest of
        // the app already confirms deletes with a dialog.
        var showDeleteDialog by remember { mutableStateOf(false) }
        Surface(
            shape = FlowtimerRadius.card,
            color = FlowtimerColors.Surface,
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = FlowtimerSpacing.base,
                    vertical = FlowtimerSpacing.lg,
                ),
            ) {
                Text(
                    text = stringResource(R.string.settings_delete_data),
                    style = FlowtimerTypography.bodyLarge,
                    color = FlowtimerColors.Danger,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable { showDeleteDialog = true }
                        .padding(vertical = FlowtimerSpacing.sm),
                )
                Text(
                    text = stringResource(R.string.settings_delete_data_hint),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.TextSecondary,
                )
            }
        }

        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text(stringResource(R.string.settings_delete_first)) },
                text = { Text(stringResource(R.string.settings_delete_data_hint)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDeleteDialog = false
                            onDeleteAllData()
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = FlowtimerColors.Danger,
                        ),
                    ) { Text(stringResource(R.string.settings_delete_second)) }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showDeleteDialog = false },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = FlowtimerColors.TextSecondary,
                        ),
                    ) { Text(stringResource(R.string.settings_delete_cancel)) }
                },
            )
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = FlowtimerTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
        color = FlowtimerColors.TextPrimary,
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
            containerColor = if (selected) FlowtimerColors.AccentLime else FlowtimerColors.BlueWhite,
            contentColor = if (selected) FlowtimerColors.OnPrimary else FlowtimerColors.TextPrimary,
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

/**
 * A labelled on/off toggle with a caption hint; the whole row is tappable.
 * Lime track when on, matching the rest of the signal color system.
 */
@Composable
private fun SettingsToggle(
    title: String,
    hint: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = FlowtimerSpacing.sm),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = FlowtimerTypography.bodyLarge,
                color = FlowtimerColors.Ink,
            )
            Text(
                text = hint,
                style = FlowtimerTypography.caption,
                color = FlowtimerColors.TextSecondary,
            )
        }
        Spacer(modifier = Modifier.width(FlowtimerSpacing.base))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = FlowtimerColors.OnPrimary,
                checkedTrackColor = FlowtimerColors.AccentLime,
                uncheckedThumbColor = FlowtimerColors.InkMuted,
                uncheckedTrackColor = FlowtimerColors.BlueWhiteDeep,
            ),
        )
    }
}
