package com.flowtimer.app.ui.sensor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.sensor.data.ProfileState
import com.flowtimer.app.ui.components.FlowtimerCard
import com.flowtimer.app.ui.components.GhostButton
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import kotlinx.coroutines.flow.emptyFlow

/**
 * Exercise-detail counter card (plan §4.2), between BestCard and the
 * primary start button. The training action stays the only PrimaryButton
 * on this screen; calibration is deliberately quieter.
 */
@Composable
fun ExerciseCounterCard(
    exerciseId: String,
    onOpenCalibration: (String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    val connectedDeviceId by app.sensorProvider.connectedDeviceId.collectAsStateWithLifecycle()
    var lastDeviceId by remember(exerciseId) { mutableStateOf<String?>(null) }
    LaunchedEffect(exerciseId) {
        lastDeviceId = app.calibrationRepository.lastDeviceId()
    }
    val deviceId = connectedDeviceId ?: lastDeviceId

    val state by remember(exerciseId, deviceId) {
        if (deviceId != null) {
            app.calibrationRepository.observeState(exerciseId, deviceId)
        } else {
            emptyFlow<ProfileState>()
        }
    }.collectAsStateWithLifecycle(initialValue = ProfileState.Empty)

    FlowtimerCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
    ) {
        Column(modifier = Modifier.padding(FlowtimerSpacing.lg)) {
            Text(
                text = stringResource(R.string.rep_counter_title),
                style = FlowtimerTypography.subheading,
                color = FlowtimerColors.TextPrimary,
            )
            Spacer(Modifier.height(FlowtimerSpacing.xs))
            val (statusText, calibrated) =
                when (val s = state) {
                    is ProfileState.Ready -> {
                        stringResource(R.string.profiles_status_ready) +
                            " · " +
                            stringResource(R.string.profiles_revision, s.profile.revision) to true
                    }

                    is ProfileState.Recalibrate -> stringResource(R.string.profiles_status_recalibrate) to false
                    ProfileState.Empty -> stringResource(R.string.rep_counter_status_uncalibrated) to false
                }
            Text(
                text = statusText,
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextSecondary,
            )
            if (deviceId != null) {
                Text(
                    text = counterShortLabel(deviceId),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.TextSecondary,
                )
            }
            Spacer(Modifier.height(FlowtimerSpacing.md))
            GhostButton(
                text =
                    stringResource(
                        if (calibrated) R.string.profiles_recalibrate else R.string.rep_counter_calibrate,
                    ),
                onClick = { onOpenCalibration(exerciseId) },
            )
        }
    }
}
