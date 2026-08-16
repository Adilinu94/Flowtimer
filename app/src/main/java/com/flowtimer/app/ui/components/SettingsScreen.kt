package com.flowtimer.app.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

private const val MIN_DURATION_STEP_SEC = 5
private const val MIN_DURATION_MAX_SEC = 600

/**
 * Settings screen opened via the gear icon (D-39). Replaces the direct
 * sound picker path and bundles three blocks: sound selection, motion
 * sensitivity (D-44) and the minimum set duration (D-40).
 *
 * Kit-Light styling: BlueWhite scaffold background, white flat cards
 * with Kit-Radius, Ink text, PureWhite pill buttons.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    sensitivity: Int,
    onSensitivitySelected: (Int) -> Unit,
    minSetDurationSec: Int,
    onMinSetDurationSelected: (Int) -> Unit,
    onPickSystemSound: () -> Unit,
    onPickCustomSound: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FlowtimerColors.ScaffoldBackground)
            .verticalScroll(rememberScrollState())
            .padding(FlowtimerSpacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_back),
                    contentDescription = stringResource(R.string.back),
                    tint = FlowtimerColors.Ink,
                )
            }
            Spacer(modifier = Modifier.width(FlowtimerSpacing.sm))
            Text(
                text = stringResource(R.string.settings_title),
                style = FlowtimerTypography.h2,
                color = FlowtimerColors.Ink,
            )
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

        // --- Sound block (previously the direct SoundPicker dialog) ---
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

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

        // --- Minimum set duration block (D-40) ---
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
                SettingsSectionLabel(text = stringResource(R.string.settings_min_duration))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AdjustPill("−") {
                        onMinSetDurationSelected(minSetDurationSec - MIN_DURATION_STEP_SEC)
                    }
                    Spacer(modifier = Modifier.width(FlowtimerSpacing.base))
                    Text(
                        text = "$minSetDurationSec s",
                        style = FlowtimerTypography.bodyLarge,
                        color = FlowtimerColors.Ink,
                    )
                    Spacer(modifier = Modifier.width(FlowtimerSpacing.base))
                    AdjustPill("+") {
                        onMinSetDurationSelected(minSetDurationSec + MIN_DURATION_STEP_SEC)
                    }
                }
                Text(
                    text = stringResource(R.string.settings_min_duration_hint),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.TextSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = FlowtimerSpacing.sm),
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
) {
    Button(
        onClick = onClick,
        shape = FlowtimerRadius.pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = FlowtimerColors.PureWhite,
            contentColor = FlowtimerColors.Ink,
        ),
        contentPadding = PaddingValues(horizontal = FlowtimerSpacing.base, vertical = FlowtimerSpacing.sm),
        modifier = modifier.height(48.dp),
    ) {
        Text(
            text = label,
            style = FlowtimerTypography.caption,
        )
    }
}

@Composable
private fun AdjustPill(
    label: String,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        shape = FlowtimerRadius.pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = FlowtimerColors.PureWhite,
            contentColor = FlowtimerColors.Ink,
        ),
        contentPadding = PaddingValues(horizontal = FlowtimerSpacing.base),
        modifier = Modifier.height(40.dp),
    ) {
        Text(
            text = label,
            style = FlowtimerTypography.caption.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
        )
    }
}
