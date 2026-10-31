package com.flowtimer.app.ui.components

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import com.flowtimer.app.R
import com.flowtimer.app.data.RestTrigger
import com.flowtimer.app.data.SoundMode
import com.flowtimer.app.service.MotionDetector
import com.flowtimer.app.ui.theme.FlowtimerAlpha
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography

/**
 * Settings content (D-39). Rendered as the third tab since 06-02 — pass
 * onBack = null for the tab variant (no back arrow); a non-null callback
 * restores the old overlay header.
 *
 * Block order follows how central each setting is to the app's core value,
 * not the order in which the features were built: motion detection first
 * (that IS the product), then training, then the alarm signals, then
 * appearance, then the destructive data block last.
 */
@Composable
fun SettingsScreen(
    sensitivity: Int,
    onSensitivitySelected: (Int) -> Unit,
    /** Minimum set duration in seconds before a pick-up counts; 0 = off (V4 §2.3). */
    minSetDurationSec: Int,
    onMinSetDurationSelected: (Int) -> Unit,
    onPickSystemSound: () -> Unit,
    onSelectAnnouncement: () -> Unit,
    /** Where the rest signal comes from: the picked sound or the announcement. */
    soundMode: SoundMode,
    /** The name of the picked system sound, shown in the "Aktiv" line. */
    soundTitle: String,
    restTrigger: RestTrigger,
    onRestTriggerSelected: (RestTrigger) -> Unit,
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
    exerciseCount: Int,
    sessionCount: Int,
    onDeleteAllData: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    /** Live sensor path of this device; null = not wired (test/preview). */
    sensorPipeline: MotionDetector.SensorPipeline? = null,
    /** Opens the rest-music library (v4.0). Null hides the whole block. */
    onOpenRestMusic: (() -> Unit)? = null,
) {
    val context = LocalContext.current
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
                        tint = FlowtimerColors.TextPrimary,
                    )
                }
                Spacer(modifier = Modifier.width(FlowtimerSpacing.sm))
            }
            Text(
                text = stringResource(R.string.settings_title),
                style = FlowtimerTypography.heading,
                color = FlowtimerColors.TextPrimary,
                modifier = Modifier.semantics { heading() },
            )
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

        // --- Motion detection: rest trigger + sensitivity ------------------
        // These two used to sit in separate cards in positions 4 and 5, below
        // Dark Mode. They are the same decision ("how does the app read my
        // movement?") and they are the reason the app exists, so they lead.
        SettingsCard {
            SettingsSectionLabel(text = stringResource(R.string.settings_rest_trigger))
            Text(
                text = stringResource(R.string.settings_rest_trigger_hint),
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextSecondary,
                modifier = Modifier.padding(bottom = FlowtimerSpacing.md),
            )
            // Three triggers, not two: MANUAL leaves the sensors off entirely
            // and the log button alone starts the rest — for pockets,
            // machines and everyone who does not trust the motion detection.
            Row(horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm)) {
                SettingsActionButton(
                    label = stringResource(R.string.settings_rest_pick_up),
                    onClick = { onRestTriggerSelected(RestTrigger.PICK_UP) },
                    selected = restTrigger == RestTrigger.PICK_UP,
                    modifier = Modifier.weight(1f),
                )
                SettingsActionButton(
                    label = stringResource(R.string.settings_rest_put_down),
                    onClick = { onRestTriggerSelected(RestTrigger.PUT_DOWN) },
                    selected = restTrigger == RestTrigger.PUT_DOWN,
                    modifier = Modifier.weight(1f),
                )
                SettingsActionButton(
                    label = stringResource(R.string.settings_rest_manual),
                    onClick = { onRestTriggerSelected(RestTrigger.MANUAL) },
                    selected = restTrigger == RestTrigger.MANUAL,
                    modifier = Modifier.weight(1f),
                )
            }
            if (restTrigger == RestTrigger.MANUAL) {
                Text(
                    text = stringResource(R.string.settings_rest_manual_hint),
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.TextSecondary,
                    modifier = Modifier.padding(top = FlowtimerSpacing.sm),
                )
            }

            Spacer(modifier = Modifier.height(FlowtimerSpacing.lg))

            SettingsSectionLabel(text = stringResource(R.string.settings_sensitivity))
            Text(
                text = stringResource(R.string.settings_sensitivity_hint),
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextSecondary,
                modifier = Modifier.padding(bottom = FlowtimerSpacing.md),
            )
            SensitivitySelector(
                selected = sensitivity,
                onSelect = onSensitivitySelected,
            )
            // The consequence of each level was documented in Kotlin only —
            // the user saw three bare words and had to guess which direction
            // "high" pushed the false-positive rate.
            Text(
                text = stringResource(
                    when (sensitivity) {
                        1 -> R.string.sensitivity_mid_hint
                        2 -> R.string.sensitivity_high_hint
                        else -> R.string.sensitivity_low_hint
                    },
                ),
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextSecondary,
                modifier = Modifier.padding(top = FlowtimerSpacing.sm),
            )

            Spacer(modifier = Modifier.height(FlowtimerSpacing.lg))

            // V4 §2.3: the setting existed end to end in data + engine + sensor
            // and had no control. It sits directly below the sensitivity because
            // both answer the same question — how eagerly the app reacts to
            // movement — and this one is the false-positive brake.
            SettingsSectionLabel(text = stringResource(R.string.settings_min_set_duration))
            Text(
                text = stringResource(R.string.settings_min_set_duration_hint),
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextSecondary,
                modifier = Modifier.padding(bottom = FlowtimerSpacing.md),
            )
            MinSetDurationSelector(
                selectedSeconds = minSetDurationSec,
                onSelect = onMinSetDurationSelected,
            )

            // Sensor diagnostics: which detection path this device actually
            // runs. The hardware triggers and the accelerometer fallback behave
            // very differently on real hardware, and the fallback is the only
            // case that still needs a CPU wake lock — so a device UAT session
            // has to be able to read the live path off the device instead of
            // guessing from "detection felt flaky".
            sensorPipeline?.let { pipeline ->
                Spacer(modifier = Modifier.height(FlowtimerSpacing.lg))
                SettingsSectionLabel(text = stringResource(R.string.settings_sensor_pipeline))
                Text(
                    text = if (!pipeline.active) {
                        stringResource(R.string.settings_sensor_pipeline_idle)
                    } else {
                        stringResource(
                            R.string.settings_sensor_pipeline_value,
                            stringResource(
                                if (pipeline.putDownTrigger) {
                                    R.string.settings_sensor_pipeline_trigger
                                } else {
                                    R.string.settings_sensor_pipeline_accel
                                },
                            ),
                            stringResource(
                                if (pipeline.pickUpTrigger) {
                                    R.string.settings_sensor_pipeline_trigger
                                } else {
                                    R.string.settings_sensor_pipeline_accel
                                },
                            ),
                        )
                    },
                    // Live pipeline value: readable secondary text (bodySm),
                    // not metadata — the UAT reads the live path off this line.
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.TextPrimary,
                    modifier = Modifier.padding(top = FlowtimerSpacing.sm),
                )
                if (pipeline.accelerometerFallback) {
                    Text(
                        text = stringResource(R.string.settings_sensor_pipeline_fallback_hint),
                        style = FlowtimerTypography.bodySm,
                        color = FlowtimerColors.TextSecondary,
                        modifier = Modifier.padding(top = FlowtimerSpacing.xs),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

        // --- Training block: auto-mode toggle ------------------------------
        SettingsCard {
            SettingsSectionLabel(text = stringResource(R.string.settings_training))
            SettingsToggle(
                title = stringResource(R.string.settings_auto_mode),
                hint = stringResource(R.string.settings_auto_mode_hint),
                checked = autoMode,
                onCheckedChange = onAutoModeChanged,
            )
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

        // --- Alarm block: master switch first, then everything it governs --
        SettingsCard {
            SettingsSectionLabel(text = stringResource(R.string.settings_sound))
            // The master switch used to sit BELOW the slider it silences, and
            // source/volume/ducking stayed fully live while the alarm was off.
            SettingsToggle(
                title = stringResource(R.string.settings_sound_enabled),
                hint = stringResource(R.string.settings_sound_enabled_hint),
                checked = soundEnabled,
                onCheckedChange = onSoundEnabledChanged,
            )
            Spacer(modifier = Modifier.height(FlowtimerSpacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm)) {
                SettingsActionButton(
                    label = stringResource(R.string.sound_system),
                    onClick = onPickSystemSound,
                    selected = soundEnabled && soundMode == SoundMode.SYSTEM,
                    enabled = soundEnabled,
                    modifier = Modifier.weight(1f),
                )
                SettingsActionButton(
                    // The spoken announcement replaces the "own file" option:
                    // the files ship with the app, so a gym timer can announce
                    // the remaining time without any setup.
                    label = stringResource(R.string.sound_announcement),
                    onClick = onSelectAnnouncement,
                    selected = soundEnabled && soundMode == SoundMode.ANNOUNCEMENT,
                    enabled = soundEnabled,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = stringResource(
                    R.string.settings_sound_active,
                    if (soundMode == SoundMode.ANNOUNCEMENT) {
                        stringResource(R.string.sound_announcement)
                    } else {
                        soundTitle
                    },
                ),
                style = FlowtimerTypography.caption,
                color = FlowtimerColors.TextSecondary,
                modifier = Modifier.padding(top = FlowtimerSpacing.sm),
            )
            if (soundMode == SoundMode.ANNOUNCEMENT) {
                Text(
                    text = stringResource(R.string.sound_announcement_hint),
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.TextSecondary,
                    modifier = Modifier.padding(top = FlowtimerSpacing.xs),
                )
            }

            // The chime never plays on the phone speaker, so "no headphones"
            // means "no sound" — and the app used to say nothing about it.
            // The user could not tell a broken chime from an intentional
            // silence. This line closes that gap.
            if (soundEnabled) {
                val headphonesConnected by rememberHeadphoneConnected()
                Text(
                    text = stringResource(
                        if (headphonesConnected) {
                            R.string.settings_sound_output_connected
                        } else {
                            R.string.settings_sound_output_no_headphones
                        },
                    ),
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.TextSecondary,
                    modifier = Modifier.padding(top = FlowtimerSpacing.xs),
                )
                // The real limiter: the chime plays on the phone's alarm
                // stream, and the app's own slider can only scale *within*
                // that stream volume. Without this line a user at 100 % has
                // no idea why the tone is still quiet.
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val alarmVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
                val alarmMax = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
                Text(
                    text = stringResource(
                        R.string.settings_sound_system_volume,
                        alarmVolume,
                        alarmMax,
                    ),
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.TextSecondary,
                    modifier = Modifier.padding(top = FlowtimerSpacing.xs),
                )
            }

            // remember(soundVolume): without the key this read the DataStore
            // default once and then never caught up, so the thumb and the
            // label showed two different volumes.
            var dragVolume by remember(soundVolume) { mutableFloatStateOf(soundVolume) }
            val volumePercent = (dragVolume * 100).toInt()
            Text(
                // Reads the DRAG value, not the committed one: the label used
                // to freeze while the thumb moved, so a sweep gave no feedback.
                text = stringResource(R.string.settings_volume_value, volumePercent),
                style = FlowtimerTypography.bodySm,
                color = if (soundEnabled) FlowtimerColors.TextPrimary else FlowtimerColors.TextDisabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = FlowtimerSpacing.md),
            )
            val volumeLabel = stringResource(R.string.settings_volume_value, volumePercent)
            val volumeState = pluralStringResource(
                R.plurals.settings_volume_state,
                volumePercent,
                volumePercent,
            )
            Slider(
                value = dragVolume,
                onValueChange = { dragVolume = it },
                enabled = soundEnabled,
                // Preview fires once on release, so sweeping the slider does
                // not machine-gun the chime.
                onValueChangeFinished = {
                    onSoundVolumeChanged(dragVolume)
                    onSoundVolumePreview(dragVolume)
                },
                colors = SliderDefaults.colors(
                    thumbColor = FlowtimerColors.TextPrimary,
                    activeTrackColor = FlowtimerColors.TextDisplay,
                    inactiveTrackColor = FlowtimerColors.SurfaceRaised,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = volumeLabel
                        // Was the literal "$volumePercent %": the localized
                        // string for exactly this existed (and lint flagged it
                        // as unused), so the screen reader announced "50 %"
                        // where it should say "50 Prozent" (V4 §2.9).
                        stateDescription = volumeState
                    },
            )
            Text(
                text = stringResource(R.string.settings_volume_hint),
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextSecondary,
            )
            Spacer(modifier = Modifier.height(FlowtimerSpacing.md))
            SettingsToggle(
                title = stringResource(R.string.settings_duck_audio),
                hint = stringResource(R.string.settings_duck_audio_hint),
                checked = duckAudio,
                enabled = soundEnabled,
                onCheckedChange = onDuckAudioChanged,
            )
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

        // --- Vibration block: duration slider with direct test -------------
        SettingsCard {
            SettingsSectionLabel(text = stringResource(R.string.settings_vibration))
            var dragDuration by remember(vibrationDurationMs) {
                mutableFloatStateOf(vibrationDurationMs.toFloat())
            }
            val durationMs = dragDuration.toInt()
            Text(
                text = stringResource(R.string.settings_vibration_value, durationMs),
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = FlowtimerSpacing.sm),
            )
            val durationLabel = stringResource(R.string.settings_vibration_value, durationMs)
            val durationState = pluralStringResource(
                R.plurals.settings_vibration_state,
                durationMs,
                durationMs,
            )
            Slider(
                value = dragDuration,
                onValueChange = { dragDuration = it },
                valueRange = VIBRATION_MIN_MS..VIBRATION_MAX_MS,
                steps = VIBRATION_STEPS,
                onValueChangeFinished = {
                    onVibrationDurationChanged(durationMs)
                    onVibrationPreview(durationMs)
                },
                colors = SliderDefaults.colors(
                    thumbColor = FlowtimerColors.TextPrimary,
                    activeTrackColor = FlowtimerColors.TextDisplay,
                    inactiveTrackColor = FlowtimerColors.SurfaceRaised,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = durationLabel
                        // The M3 default announces the fraction of the range,
                        // so 1000 ms was read out as "47 %".
                        stateDescription = durationState
                    },
            )
            GhostButton(
                text = stringResource(R.string.settings_vibration_test),
                onClick = { onVibrationPreview(durationMs) },
            )
            Text(
                text = stringResource(R.string.settings_vibration_hint),
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextSecondary,
                modifier = Modifier.padding(top = FlowtimerSpacing.md),
            )
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

        // --- Rest music (v4.0, Phase 22): library entry only. Mode and
        // latency live in Phase 25 and are deliberately not anticipated here.
        if (onOpenRestMusic != null) {
            SettingsCard {
                SettingsSectionLabel(text = stringResource(R.string.rest_music_title))
                Text(
                    text = stringResource(R.string.rest_music_hint),
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.TextSecondary,
                    modifier = Modifier.padding(bottom = FlowtimerSpacing.md),
                )
                OutlinedButton(
                    onClick = onOpenRestMusic,
                    shape = FlowtimerRadius.pill,
                    border = BorderStroke(
                        width = FlowtimerSize.strokeThin,
                        brush = SolidColor(FlowtimerColors.TextPrimary),
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = FlowtimerColors.TextPrimary,
                    ),
                    contentPadding = PaddingValues(
                        horizontal = FlowtimerSpacing.md,
                        vertical = FlowtimerSpacing.sm,
                    ),
                    modifier = Modifier.heightIn(min = FlowtimerSize.touchTarget),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_music),
                        contentDescription = null,
                        modifier = Modifier.size(FlowtimerSize.iconSm),
                    )
                    Spacer(modifier = Modifier.width(FlowtimerSpacing.sm))
                    Text(
                        text = stringResource(R.string.rest_music_open).uppercase(),
                        style = FlowtimerTypography.action,
                    )
                }
            }

            Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))
        }

        // --- Appearance block ---------------------------------------------
        SettingsCard {
            SettingsSectionLabel(text = stringResource(R.string.settings_appearance))
            SettingsToggle(
                title = stringResource(R.string.settings_dark_mode),
                hint = stringResource(R.string.settings_dark_mode_hint),
                checked = darkMode,
                onCheckedChange = onDarkModeChanged,
            )
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

        // --- Data block: destructive, so it goes through a real dialog -----
        var showDeleteDialog by remember { mutableStateOf(false) }
        SettingsCard {
            SettingsSectionLabel(text = stringResource(R.string.settings_data))
            Text(
                text = stringResource(R.string.settings_delete_data_hint),
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextSecondary,
                modifier = Modifier.padding(bottom = FlowtimerSpacing.md),
            )
            // Used to be a full-width red Text with no button chrome: it did
            // not read as an action, yet the whole row width invited a stray tap.
            OutlinedButton(
                onClick = { showDeleteDialog = true },
                shape = FlowtimerRadius.pill,
                border = BorderStroke(
                    width = FlowtimerSize.strokeThin,
                    brush = SolidColor(FlowtimerColors.Danger),
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = FlowtimerColors.Danger,
                ),
                contentPadding = PaddingValues(
                    horizontal = FlowtimerSpacing.md,
                    vertical = FlowtimerSpacing.sm,
                ),
                modifier = Modifier.heightIn(min = FlowtimerSize.touchTarget),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = null,
                    modifier = Modifier.size(FlowtimerSize.iconSm),
                )
                Spacer(modifier = Modifier.width(FlowtimerSpacing.sm))
                Text(
                    text = stringResource(R.string.settings_delete_data).uppercase(),
                    style = FlowtimerTypography.action,
                )
            }
        }

        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text(stringResource(R.string.settings_delete_first)) },
                text = {
                    // The dialog used to repeat the hint text verbatim, so it
                    // added no information to the decision. Naming the actual
                    // amount does.
                    Text(
                        stringResource(
                            R.string.settings_delete_scope,
                            pluralStringResource(
                                R.plurals.settings_delete_exercises,
                                exerciseCount,
                                exerciseCount,
                            ),
                            pluralStringResource(
                                R.plurals.settings_delete_sessions,
                                sessionCount,
                                sessionCount,
                            ),
                        ),
                    )
                },
                // Cancel is the emphasized button here: on an irreversible
                // wipe the safe path deserves the strong slot.
                confirmButton = {
                    Button(
                        onClick = { showDeleteDialog = false },
                        shape = FlowtimerRadius.pill,
                        colors = ButtonDefaults.buttonColors(
                            // Inverted Nothing: white pill, black text. The safe
                            // path keeps the strong slot on an irreversible wipe.
                            containerColor = FlowtimerColors.TextDisplay,
                            contentColor = if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary,
                        ),
                    ) { Text(stringResource(R.string.settings_delete_cancel).uppercase(), style = FlowtimerTypography.action) }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showDeleteDialog = false
                            onDeleteAllData()
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = FlowtimerColors.Danger,
                        ),
                        modifier = Modifier.border(
                            FlowtimerSize.strokeThin,
                            FlowtimerColors.InterruptRed,
                            FlowtimerRadius.pill,
                        ),
                    ) { Text(stringResource(R.string.settings_delete_second).uppercase(), style = FlowtimerTypography.action) }
                },
            )
        }
    }
}

private const val VIBRATION_MIN_MS = 100f
private const val VIBRATION_MAX_MS = 2000f
private const val VIBRATION_STEPS = 18

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = FlowtimerRadius.card,
        color = FlowtimerColors.Surface,
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = FlowtimerSpacing.md,
                vertical = FlowtimerSpacing.lg,
            ),
            content = content,
        )
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = FlowtimerTypography.bodyStrong,
        color = FlowtimerColors.TextPrimary,
        // heading(): with seven blocks a screen reader user needs section
        // jumps instead of swiping through every control linearly.
        modifier = Modifier
            .padding(bottom = FlowtimerSpacing.sm)
            .semantics { heading() },
    )
}

@Composable
internal fun SettingsActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
) {
    val isSelected = selected
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = FlowtimerRadius.pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isSelected) FlowtimerColors.TextDisplay else FlowtimerColors.SurfaceRaised,
            contentColor = if (isSelected) {
                if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary
            } else FlowtimerColors.TextPrimary,
            disabledContainerColor = FlowtimerColors.SurfaceRaised.copy(alpha = FlowtimerAlpha.Muted),
            disabledContentColor = FlowtimerColors.TextDisabled,
        ),
        contentPadding = PaddingValues(horizontal = FlowtimerSpacing.md, vertical = FlowtimerSpacing.sm),
        modifier = modifier
            .height(FlowtimerSize.touchTarget)
            .semantics {
                role = Role.RadioButton
                this.selected = isSelected
            },
    ) {
        Text(
            text = label.uppercase(),
            // Segment text follows the action role (Mono 13 Bold caps);
            // selected state is carried by the inverted surface, not weight.
            style = FlowtimerTypography.action,
        )
    }
}

/**
 * A labelled on/off toggle with a readable bodySm hint; the whole row is tappable.
 * White track when on, matching the signal color system.
 *
 * The row owns the toggle semantics and the [Switch] is inert. It used to be
 * the other way around AND the row was separately clickable, so a screen
 * reader announced every setting twice: once as a stateless "button", once
 * as the switch.
 */
@Composable
private fun SettingsToggle(
    title: String,
    hint: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val onText = stringResource(R.string.settings_toggle_on)
    val offText = stringResource(R.string.settings_toggle_off)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = FlowtimerSize.touchTarget)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .semantics { stateDescription = if (checked) onText else offText }
            .padding(vertical = FlowtimerSpacing.sm),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = FlowtimerTypography.bodyStrong,
                color = if (enabled) FlowtimerColors.TextPrimary else FlowtimerColors.TextDisabled,
            )
            Text(
                text = hint,
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextSecondary,
            )
        }
        Spacer(modifier = Modifier.width(FlowtimerSpacing.md))
        Switch(
            checked = checked,
            // null: the row above already carries the toggle action.
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                // Mechanical Nothing switch: white track on, border track off.
                checkedThumbColor = if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary,
                checkedTrackColor = FlowtimerColors.TextDisplay,
                uncheckedThumbColor = FlowtimerColors.TextDisabled,
                uncheckedTrackColor = FlowtimerColors.BorderVisible,
            ),
        )
    }
}
