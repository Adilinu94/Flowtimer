package com.flowtimer.app.ui.session

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.sensor.CounterAvailability
import com.flowtimer.app.sensor.RepCounterPhase
import com.flowtimer.app.ui.components.GhostButton
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.components.RollingText
import com.flowtimer.app.ui.sensor.signalQualityText
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import com.flowtimer.sensor.domain.SetAbortReason
import com.flowtimer.sensor.domain.SetRecount

/**
 * WORK counter card (plan §4.3) in existing Flowtimer stage style.
 * Renders nothing while the feature is off; a slim status line while no
 * chip is connected; the full card otherwise. It can start/stop counting
 * only — saving a set stays with the phone boundary + pending confirm.
 */
@Composable
fun RepCounterPanel(
    controller: SessionController,
    exerciseId: String,
    onOpenSettings: () -> Unit,
    onOpenCalibration: (String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    val enabled by app.timerPreferences.repCounterEnabled.collectAsStateWithLifecycle(initialValue = false)
    if (!enabled) return

    val view = controller.repCounterView
    val phase by view.phase.collectAsStateWithLifecycle()
    val availability by view.availability.collectAsStateWithLifecycle()
    val counted by view.countedReps.collectAsStateWithLifecycle()
    val quality by view.signalQuality.collectAsStateWithLifecycle()
    val waveform by view.waveform.collectAsStateWithLifecycle()
    val lastResult by view.lastResult.collectAsStateWithLifecycle()
    val deviceId by app.sensorProvider.connectedDeviceId.collectAsStateWithLifecycle()

    if (availability == CounterAvailability.NO_CHIP && deviceId == null && phase != RepCounterPhase.COUNTING) {
        // No chip: one quiet line, never a full card stealing stage space.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.rep_counter_no_chip),
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextDisplay.copy(alpha = 0.64f),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.rep_counter_connect_action).uppercase(),
                style = FlowtimerTypography.action,
                color = FlowtimerColors.TextDisplay,
                modifier = Modifier
                    .height(48.dp)
                    .padding(horizontal = FlowtimerSpacing.md, vertical = FlowtimerSpacing.md)
                    .clickable(onClick = onOpenSettings),
            )
        }
        return
    }

    GlassSurface(
        shape = FlowtimerRadius.card,
        surfaceAlpha = 0.10f,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = FlowtimerSpacing.md, vertical = FlowtimerSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.rep_counter_title).uppercase(),
                    style = FlowtimerTypography.label,
                    color = FlowtimerColors.TextDisplay.copy(alpha = 0.64f),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(FlowtimerSpacing.sm))
                if (phase == RepCounterPhase.COUNTING) {
                    Text(
                        text = signalQualityText(quality),
                        style = FlowtimerTypography.caption,
                        color = FlowtimerColors.TextDisplay.copy(alpha = 0.64f),
                    )
                }
            }

            when {
                phase == RepCounterPhase.COUNTING -> {
                    Row(verticalAlignment = Alignment.Bottom) {
                        RollingText(
                            text = counted.toString(),
                            a11yText = pluralStringResource(R.plurals.rep_counter_a11y_counted, counted, counted),
                            style = FlowtimerTypography.counterValue,
                            color = FlowtimerColors.TextDisplay,
                        )
                        Spacer(Modifier.width(FlowtimerSpacing.sm))
                        Text(
                            text = stringResource(R.string.rep_counter_counted_label),
                            style = FlowtimerTypography.caption,
                            color = FlowtimerColors.TextDisplay.copy(alpha = 0.64f),
                            modifier = Modifier.padding(bottom = FlowtimerSpacing.xs),
                        )
                    }
                    RepWaveform(waveform)
                    Text(
                        text = stringResource(R.string.rep_counter_live_label),
                        style = FlowtimerTypography.caption,
                        color = FlowtimerColors.TextDisplay.copy(alpha = 0.64f),
                    )
                    GhostButton(
                        text = stringResource(R.string.rep_counter_stop),
                        onClick = controller::stopCounter,
                    )
                }

                availability == CounterAvailability.NO_PROFILE -> {
                    Text(
                        text = stringResource(R.string.rep_counter_no_profile_work),
                        style = FlowtimerTypography.body,
                        color = FlowtimerColors.TextDisplay,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                    )
                    GhostButton(
                        text = stringResource(R.string.rep_counter_calibrate),
                        onClick = { onOpenCalibration(exerciseId) },
                    )
                }

                availability == CounterAvailability.ABORTED -> {
                    Text(
                        text = abortReasonText(lastResult?.abortReason),
                        style = FlowtimerTypography.body,
                        color = FlowtimerColors.TextDisplay,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm)) {
                        GhostButton(
                            text = stringResource(R.string.rep_counter_retry),
                            onClick = controller::startCounter,
                            modifier = Modifier.weight(1f),
                        )
                        GhostButton(
                            text = stringResource(R.string.rep_counter_calibrate),
                            onClick = { onOpenCalibration(exerciseId) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                availability == CounterAvailability.NOT_STREAMING -> {
                    Text(
                        text = stringResource(R.string.rep_counter_not_active),
                        style = FlowtimerTypography.body,
                        color = FlowtimerColors.TextDisplay,
                    )
                    GhostButton(
                        text = stringResource(R.string.rep_counter_connect_action),
                        onClick = onOpenSettings,
                    )
                }

                phase == RepCounterPhase.STOPPED -> {
                    Row(verticalAlignment = Alignment.Bottom) {
                        RollingText(
                            text = counted.toString(),
                            a11yText = pluralStringResource(R.plurals.rep_counter_a11y_counted, counted, counted),
                            style = FlowtimerTypography.counterValue,
                            color = FlowtimerColors.TextDisplay,
                        )
                        Spacer(Modifier.width(FlowtimerSpacing.sm))
                        Text(
                            text = stringResource(R.string.rep_counter_counted_label),
                            style = FlowtimerTypography.caption,
                            color = FlowtimerColors.TextDisplay.copy(alpha = 0.64f),
                            modifier = Modifier.padding(bottom = FlowtimerSpacing.xs),
                        )
                    }
                    val recount = lastResult?.recount
                    if (recount != null && recount.confidence == SetRecount.Confidence.HIGH && recount.count != counted) {
                        Text(
                            text = stringResource(R.string.rep_pending_recount) + ": " + recount.count,
                            style = FlowtimerTypography.caption,
                            color = FlowtimerColors.TextDisplay.copy(alpha = 0.64f),
                        )
                    }
                    GhostButton(
                        text = stringResource(R.string.rep_counter_resume),
                        onClick = controller::startCounter,
                    )
                }

                else -> {
                    Text(
                        text = stringResource(R.string.rep_counter_ready),
                        style = FlowtimerTypography.body,
                        color = FlowtimerColors.TextDisplay,
                    )
                    GhostButton(
                        text = stringResource(R.string.rep_counter_start),
                        onClick = controller::startCounter,
                    )
                }
            }
        }
    }
}

@Composable
private fun abortReasonText(reason: SetAbortReason?): String =
    stringResource(
        when (reason) {
            SetAbortReason.DISCONNECT -> R.string.rep_error_disconnected
            SetAbortReason.CALIBRATION_CHANGED -> R.string.rep_counter_no_profile_work
            else -> R.string.rep_counter_not_active
        },
    )

/** Accel-magnitude waveform, fixed 0–3 g scale (plan §4.3). */
@Composable
internal fun RepWaveform(values: List<Float>) {
    val lineColor = FlowtimerColors.TextDisplay.copy(alpha = 0.9f)
    val baseColor = FlowtimerColors.Border
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
    ) {
        drawLine(
            color = baseColor,
            start = Offset(0f, size.height),
            end = Offset(size.width, size.height),
            strokeWidth = 1.dp.toPx(),
        )
        if (values.size < 2) return@Canvas
        val stepX = size.width / (values.size - 1)
        var previous: Offset? = null
        values.forEachIndexed { index, value ->
            val fraction = (value / 3f).coerceIn(0f, 1f)
            val point = Offset(index * stepX, size.height * (1f - fraction))
            previous?.let { drawLine(lineColor, it, point, strokeWidth = 1.5.dp.toPx()) }
            previous = point
        }
    }
}
