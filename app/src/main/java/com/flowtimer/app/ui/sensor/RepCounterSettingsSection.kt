package com.flowtimer.app.ui.sensor

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.sensor.BlePermissionPolicy
import com.flowtimer.app.sensor.CounterAvailability
import com.flowtimer.app.ui.components.GhostButton
import com.flowtimer.app.ui.components.PrimaryButton
import com.flowtimer.app.ui.components.SettingsCard
import com.flowtimer.app.ui.components.SettingsSectionLabel
import com.flowtimer.app.ui.components.SettingsToggle
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import com.flowtimer.sensor.domain.SensorConnectionState
import java.util.Locale

private enum class BluetoothUiState { UNAVAILABLE, OFF, ON }

private fun readBluetoothState(context: Context): BluetoothUiState {
    val adapter = ContextCompat.getSystemService(context, BluetoothManager::class.java)?.adapter
        ?: return BluetoothUiState.UNAVAILABLE
    return if (adapter.isEnabled) BluetoothUiState.ON else BluetoothUiState.OFF
}

/**
 * Settings block "Rep counter" (plan §4.1), inserted into the existing
 * SettingsScreen between the training and sound blocks. Owns no session
 * logic: connection actions go through the provider, counting stays with
 * SessionController, and the profile lifecycle stays in the repository.
 *
 * MissingPermission is suppressed for the whole section: every Bluetooth
 * call here is guarded by [BlePermissionPolicy] checks at runtime (the
 * lint detector cannot see through the policy object), and the provider
 * layer carries its own suppression.
 */
@android.annotation.SuppressLint("MissingPermission")
@Composable
fun RepCounterSettingsSection() {
    val context = LocalContext.current
    val app = context.applicationContext as FlowtimerApp
    val nav = LocalRepCounterNav.current
    val viewModel: RepCounterSettingsViewModel = viewModel { RepCounterSettingsViewModel(app) }

    val enabled by viewModel.enabled.collectAsStateWithLifecycle()
    val introSeen by viewModel.introSeen.collectAsStateWithLifecycle(initialValue = null)
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val deviceId by viewModel.connectedDeviceId.collectAsStateWithLifecycle()
    val availability by viewModel.counterView.availability.collectAsStateWithLifecycle()
    val calibratedCount by viewModel.calibratedExerciseCount.collectAsStateWithLifecycle()
    val diagnostics by viewModel.counterView.lastDiagnostics.collectAsStateWithLifecycle()
    val connectError by viewModel.connectError.collectAsStateWithLifecycle()
    val connecting by viewModel.connecting.collectAsStateWithLifecycle()

    var bluetoothState by remember { mutableStateOf(readBluetoothState(context)) }
    var permissionsGranted by remember {
        mutableStateOf(BlePermissionPolicy.hasAll(context, Build.VERSION.SDK_INT))
    }
    var permanentlyDenied by remember { mutableStateOf(isPermanentlyDenied(context)) }

    // Permission/Bluetooth truth changes outside our control (system dialogs,
    // app settings, toggles) — re-read on every resume.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                bluetoothState = readBluetoothState(context)
                permissionsGranted = BlePermissionPolicy.hasAll(context, Build.VERSION.SDK_INT)
                permanentlyDenied = isPermanentlyDenied(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // One-time explainer with the first enable (plan §4.1): shown until the
    // section has actually rendered it once.
    val showIntroHint = enabled && introSeen == false
    LaunchedEffect(showIntroHint) {
        if (showIntroHint) viewModel.markIntroSeen()
    }

    SettingsCard {
        SettingsSectionLabel(text = stringResource(R.string.rep_counter_title))
        SettingsToggle(
            title = stringResource(R.string.rep_counter_use_toggle),
            hint = stringResource(R.string.rep_counter_use_hint),
            checked = enabled,
            onCheckedChange = viewModel::setEnabled,
        )
        if (showIntroHint) {
            Text(
                text = stringResource(R.string.rep_counter_intro_hint),
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextSecondary,
                modifier = Modifier.padding(bottom = FlowtimerSpacing.sm),
            )
        }

        if (enabled) {
            SettingsValueRow(
                label = stringResource(R.string.rep_counter_permission),
                value = stringResource(
                    if (permissionsGranted) R.string.settings_permission_granted else R.string.settings_permission_missing,
                ),
            )
            if (!permissionsGranted) {
                Text(
                    text = stringResource(R.string.rep_counter_permission_rationale),
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.TextSecondary,
                    modifier = Modifier.padding(bottom = FlowtimerSpacing.sm),
                )
                if (permanentlyDenied) {
                    GhostButton(
                        text = stringResource(R.string.rep_counter_open_app_settings),
                        onClick = {
                            context.startActivity(
                                Intent(
                                    AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    android.net.Uri.fromParts("package", context.packageName, null),
                                ),
                            )
                        },
                    )
                } else {
                    GhostButton(
                        text = stringResource(R.string.rep_counter_permission_grant),
                        onClick = nav.requestPermissions,
                    )
                }
                Spacer(Modifier.height(FlowtimerSpacing.sm))
            }

            SettingsValueRow(
                label = stringResource(R.string.rep_counter_bluetooth),
                value = stringResource(
                    when (bluetoothState) {
                        BluetoothUiState.ON -> R.string.rep_counter_bluetooth_on
                        BluetoothUiState.OFF -> R.string.rep_counter_bluetooth_off
                        BluetoothUiState.UNAVAILABLE -> R.string.rep_counter_bluetooth_unavailable
                    },
                ),
            )
            if (bluetoothState == BluetoothUiState.OFF) {
                GhostButton(
                    text = stringResource(R.string.rep_counter_bluetooth_enable),
                    onClick = {
                        // Lint/UX: only touch the adapter with the connect
                        // right granted; otherwise ask for permission first.
                        if (BlePermissionPolicy.canConnect(context)) {
                            runCatching {
                                context.startActivity(Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE))
                            }
                        } else {
                            nav.requestPermissions()
                        }
                    },
                )
                Spacer(Modifier.height(FlowtimerSpacing.sm))
            }

            val deviceText =
                if (deviceId != null) {
                    counterShortLabel(deviceId!!) + " · " + stringResource(
                        when (connectionState) {
                            SensorConnectionState.STREAMING -> R.string.rep_counter_state_streaming
                            SensorConnectionState.CONNECTED,
                            SensorConnectionState.CONNECTING,
                            -> R.string.rep_counter_state_connected
                            SensorConnectionState.DISCONNECTED -> R.string.rep_counter_state_disconnected
                        },
                    )
                } else {
                    stringResource(R.string.rep_counter_device_none)
                }
            SettingsValueRow(label = stringResource(R.string.rep_counter_title), value = deviceText)

            if (connectError != null) {
                Text(
                    text = sensorErrorReasonText(connectError!!),
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.InterruptRed,
                    modifier = Modifier.padding(bottom = FlowtimerSpacing.sm),
                )
            }

            val isConnected = deviceId != null || connectionState != SensorConnectionState.DISCONNECTED
            if (isConnected) {
                GhostButton(
                    text = stringResource(R.string.rep_counter_disconnect),
                    onClick = viewModel::disconnect,
                )
            } else {
                PrimaryButton(
                    text =
                        stringResource(
                            when {
                                connecting && availability == CounterAvailability.NO_CHIP -> R.string.rep_counter_searching
                                connecting -> R.string.rep_counter_connecting
                                else -> R.string.rep_counter_connect
                            },
                        ),
                    onClick = viewModel::connect,
                    enabled = !connecting && bluetoothState == BluetoothUiState.ON && permissionsGranted,
                )
            }
            Spacer(Modifier.height(FlowtimerSpacing.sm))
            GhostButton(
                text = stringResource(R.string.rep_counter_manage_profiles),
                onClick = nav.openProfiles,
            )

            Spacer(Modifier.height(FlowtimerSpacing.md))
            Text(
                text =
                    if (calibratedCount == 0) {
                        stringResource(R.string.rep_counter_calibrated_none)
                    } else {
                        pluralStringResource(R.plurals.rep_counter_calibrated_exercises, calibratedCount, calibratedCount)
                    },
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextSecondary,
            )

            RepCounterDiagnosticsBlock(diagnostics = diagnostics)
        }
    }
}

@Composable
private fun SettingsValueRow(label: String, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = FlowtimerSize.touchTarget)
            .padding(vertical = FlowtimerSpacing.xs),
    ) {
        Text(
            text = label,
            style = FlowtimerTypography.bodyStrong,
            color = FlowtimerColors.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(FlowtimerSpacing.md))
        Text(
            text = value,
            style = FlowtimerTypography.bodySm,
            color = FlowtimerColors.TextSecondary,
        )
    }
}

/** Compact last-set diagnostics (plan §10.1); no raw traces in release UI. */
@Composable
private fun RepCounterDiagnosticsBlock(
    diagnostics: com.flowtimer.sensor.domain.SetDiagnostics?,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(modifier = Modifier.padding(top = FlowtimerSpacing.md)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = FlowtimerSize.touchTarget)
                .clickable { expanded = !expanded }
                .semantics { role = Role.Button },
        ) {
            Text(
                text = stringResource(R.string.rep_counter_last_set),
                style = FlowtimerTypography.bodyStrong,
                color = FlowtimerColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (expanded) "−" else "+",
                style = FlowtimerTypography.heading,
                color = FlowtimerColors.TextSecondary,
            )
        }
        if (expanded) {
            if (diagnostics == null) {
                Text(
                    text = stringResource(R.string.rep_counter_diag_none),
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.TextSecondary,
                )
            } else {
                val lines =
                    buildList {
                        add(stringResource(R.string.rep_counter_diag_counted, diagnostics.countedReps))
                        add(
                            stringResource(
                                R.string.rep_counter_diag_rate,
                                String.format(Locale.US, "%.1f", diagnostics.measuredSampleRateHz),
                            ),
                        )
                        add(
                            pluralStringResource(
                                R.plurals.rep_counter_diag_gaps,
                                diagnostics.largeGapCount,
                                diagnostics.largeGapCount,
                            ),
                        )
                        if (diagnostics.totalRejections > 0) {
                            add(stringResource(R.string.rep_counter_diag_rejections, diagnostics.totalRejections))
                        }
                        if (diagnostics.unknownTemplateReps > 0) {
                            add(stringResource(R.string.rep_counter_diag_template_unknown, diagnostics.unknownTemplateReps))
                        }
                    }
                Column(verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.xs)) {
                    lines.forEach { line ->
                        Text(
                            text = line,
                            style = FlowtimerTypography.bodySm,
                            color = FlowtimerColors.TextSecondary,
                        )
                    }
                }
            }
        }
    }
}
