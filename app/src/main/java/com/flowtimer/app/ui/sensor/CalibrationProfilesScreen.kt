package com.flowtimer.app.ui.sensor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.sensor.data.ProfileState
import com.flowtimer.app.sensor.data.RoomCalibrationProfileRepository
import com.flowtimer.app.ui.components.FlowtimerCard
import com.flowtimer.app.ui.components.GhostButton
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed interface ProfileDialog {
    data class Rollback(val summary: RoomCalibrationProfileRepository.ProfileSummary) : ProfileDialog
    data class DeleteForDevice(val summary: RoomCalibrationProfileRepository.ProfileSummary) : ProfileDialog
    data class ForgetDevice(val deviceId: String) : ProfileDialog
}

/**
 * Calibration management (plan §4.9): per-exercise/device state, manual
 * rollback, per-device deletion and forget-device. Disconnecting alone
 * never deletes profiles — every destructive path asks first.
 */
@Composable
fun CalibrationProfilesScreen(
    onClose: () -> Unit,
    onOpenCalibration: (String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    val repository = app.calibrationRepository
    val summaries by repository.observeSummaries().collectAsStateWithLifecycle(initialValue = emptyList())
    val exercises by remember(app.database.exerciseDao()) {
        app.database.exerciseDao().observeAll()
    }.collectAsStateWithLifecycle(emptyList())
    val nameById = remember(exercises) { exercises.associate { it.id to it.name } }
    val scope = rememberCoroutineScope()
    var dialog by remember { mutableStateOf<ProfileDialog?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = FlowtimerSpacing.lg, vertical = FlowtimerSpacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(
                    painter = painterResource(R.drawable.ic_back),
                    contentDescription = stringResource(R.string.back),
                    tint = FlowtimerColors.TextPrimary,
                )
            }
            Spacer(Modifier.width(FlowtimerSpacing.sm))
            Text(
                text = stringResource(R.string.profiles_title),
                style = FlowtimerTypography.heading,
                color = FlowtimerColors.TextPrimary,
            )
        }

        Spacer(Modifier.height(FlowtimerSpacing.lg))

        if (summaries.isEmpty()) {
            Text(
                text = stringResource(R.string.profiles_empty),
                style = FlowtimerTypography.body,
                color = FlowtimerColors.TextSecondary,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.md)) {
                summaries.forEach { summary ->
                    ProfileSummaryCard(
                        summary = summary,
                        exerciseName = nameById[summary.exerciseId] ?: summary.exerciseId,
                        onRecalibrate = { onOpenCalibration(summary.exerciseId) },
                        onRollback = { dialog = ProfileDialog.Rollback(summary) },
                        onDeleteForDevice = { dialog = ProfileDialog.DeleteForDevice(summary) },
                        onForgetDevice = { dialog = ProfileDialog.ForgetDevice(summary.deviceId) },
                    )
                }
            }
        }
    }

    when (val active = dialog) {
        is ProfileDialog.Rollback -> {
            ConfirmDialog(
                title = stringResource(R.string.profiles_rollback_title),
                text = stringResource(R.string.profiles_rollback_text),
                onConfirm = {
                    dialog = null
                    scope.launch { repository.rollback(active.summary.exerciseId, active.summary.deviceId) }
                },
                onDismiss = { dialog = null },
            )
        }

        is ProfileDialog.DeleteForDevice -> {
            ConfirmDialog(
                title = stringResource(R.string.profiles_delete_device_exercise),
                text = stringResource(R.string.profiles_forget_confirm_text),
                onConfirm = {
                    dialog = null
                    scope.launch { repository.delete(active.summary.exerciseId, active.summary.deviceId) }
                },
                onDismiss = { dialog = null },
            )
        }

        is ProfileDialog.ForgetDevice -> {
            ConfirmDialog(
                title = stringResource(R.string.profiles_forget_confirm_title),
                text = stringResource(R.string.profiles_forget_confirm_text),
                onConfirm = {
                    dialog = null
                    scope.launch {
                        if (app.sensorProvider.connectedDeviceId.value == active.deviceId) {
                            app.sensorProvider.disconnect()
                        }
                        app.traceStore.removeForDevice(active.deviceId)
                        repository.deleteForDevice(active.deviceId)
                    }
                },
                onDismiss = { dialog = null },
            )
        }

        null -> Unit
    }
}

@Composable
private fun ProfileSummaryCard(
    summary: RoomCalibrationProfileRepository.ProfileSummary,
    exerciseName: String,
    onRecalibrate: () -> Unit,
    onRollback: () -> Unit,
    onDeleteForDevice: () -> Unit,
    onForgetDevice: () -> Unit,
) {
    val state = summary.state
    FlowtimerCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
    ) {
        Column(modifier = Modifier.padding(FlowtimerSpacing.lg)) {
            Text(
                text = exerciseName,
                style = FlowtimerTypography.subheading,
                color = FlowtimerColors.TextPrimary,
            )
            val statusText =
                when (state) {
                    is ProfileState.Ready ->
                        stringResource(R.string.profiles_status_ready) +
                            " · " +
                            stringResource(R.string.profiles_revision, state.profile.revision)
                    is ProfileState.Recalibrate -> stringResource(R.string.profiles_status_recalibrate)
                    ProfileState.Empty -> stringResource(R.string.rep_counter_status_uncalibrated)
                }
            Text(
                text = statusText,
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextSecondary,
            )
            Text(
                text = counterShortLabel(summary.deviceId),
                style = FlowtimerTypography.caption,
                color = FlowtimerColors.TextSecondary,
            )
            Text(
                text =
                    stringResource(
                        R.string.profiles_updated,
                        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(summary.updatedAtMs)),
                    ),
                style = FlowtimerTypography.caption,
                color = FlowtimerColors.TextSecondary,
            )

            Spacer(Modifier.height(FlowtimerSpacing.md))
            GhostButton(text = stringResource(R.string.profiles_recalibrate), onClick = onRecalibrate)
            Spacer(Modifier.height(FlowtimerSpacing.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm)) {
                if (state is ProfileState.Ready && state.profile.parentRevision != null) {
                    TextButton(onClick = onRollback, modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.profiles_rollback).uppercase(),
                            style = FlowtimerTypography.action,
                            color = FlowtimerColors.TextPrimary,
                        )
                    }
                }
                TextButton(onClick = onDeleteForDevice, modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.profiles_delete_device_exercise).uppercase(),
                        style = FlowtimerTypography.action,
                        color = FlowtimerColors.InterruptRed,
                    )
                }
            }
            TextButton(onClick = onForgetDevice) {
                Text(
                    stringResource(R.string.profiles_forget_device).uppercase(),
                    style = FlowtimerTypography.action,
                    color = FlowtimerColors.InterruptRed,
                )
            }
        }
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.InterruptRed),
            ) { Text(stringResource(R.string.exercise_delete).uppercase(), style = FlowtimerTypography.action) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.TextSecondary),
            ) { Text(stringResource(R.string.exercise_create_cancel).uppercase(), style = FlowtimerTypography.action) }
        },
    )
}
