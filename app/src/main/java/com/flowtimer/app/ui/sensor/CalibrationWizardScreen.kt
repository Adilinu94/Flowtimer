package com.flowtimer.app.ui.sensor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.ui.components.FlowtimerCard
import com.flowtimer.app.ui.components.GhostButton
import com.flowtimer.app.ui.components.PrimaryButton
import com.flowtimer.app.ui.session.RepWaveform
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import com.flowtimer.sensor.domain.calibration.CalibrationController
import com.flowtimer.sensor.domain.calibration.CalibrationFailure
import com.flowtimer.sensor.domain.calibration.ChosenSignal
import java.util.Locale

/** Below this dominant-axis variance share the axis counts as unclear (§7.4). */
private const val MIN_AXIS_VARIANCE_SHARE = 0.4

/**
 * Five-stage calibration wizard (plan §4.8): REST → SINGLE_REP → KNOWN_SET →
 * SLOW_SET → REVIEW. Fullscreen Flowtimer overlay; the caller stays
 * underneath. Dirty back asks before discarding; a clean wizard closes
 * directly (AppTab's handler owns the rest of the chain).
 */
@Composable
fun CalibrationWizardScreen(
    exerciseId: String,
    onClose: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    val viewModel: CalibrationViewModel = viewModel(key = "calib-$exerciseId") {
        CalibrationViewModel(app, exerciseId)
    }
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val exercise by remember(exerciseId) {
        app.database.exerciseDao().observeById(exerciseId)
    }.collectAsStateWithLifecycle(initialValue = null)

    var showDiscard by remember { mutableStateOf(false) }
    fun requestClose() {
        if (ui.isDirty) showDiscard = true else onClose()
    }

    BackHandler(enabled = ui.isDirty) { showDiscard = true }

    LaunchedEffect(ui.saved, ui.exerciseGone) {
        if (ui.saved || ui.exerciseGone) onClose()
    }

    val stageIndex =
        when (ui.stage) {
            CalibrationController.Stage.REST -> 0
            CalibrationController.Stage.SINGLE_REP -> 1
            CalibrationController.Stage.KNOWN_SET -> 2
            CalibrationController.Stage.SLOW_SET -> 3
            else -> 4
        }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FlowtimerColors.ScaffoldBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = FlowtimerSpacing.lg, vertical = FlowtimerSpacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = ::requestClose) {
                Icon(
                    painter = painterResource(R.drawable.ic_back),
                    contentDescription = stringResource(R.string.back),
                    tint = FlowtimerColors.TextPrimary,
                )
            }
            Spacer(Modifier.width(FlowtimerSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = exercise?.name ?: stringResource(R.string.calib_title),
                    style = FlowtimerTypography.subheading,
                    color = FlowtimerColors.TextPrimary,
                )
                ui.deviceId?.let { deviceId ->
                    Text(
                        text = counterShortLabel(deviceId),
                        style = FlowtimerTypography.caption,
                        color = FlowtimerColors.TextSecondary,
                    )
                }
            }
        }

        Spacer(Modifier.height(FlowtimerSpacing.md))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.calib_step_of, stageIndex + 1, 5).uppercase(),
                style = FlowtimerTypography.label,
                color = FlowtimerColors.TextSecondary,
            )
            Spacer(Modifier.width(FlowtimerSpacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.xs)) {
                repeat(5) { index ->
                    val color =
                        when {
                            index < stageIndex -> FlowtimerColors.TextPrimary
                            index == stageIndex -> FlowtimerColors.TextDisplay
                            else -> FlowtimerColors.Border
                        }
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(color, CircleShape)
                            .border(1.dp, FlowtimerColors.BorderVisible, CircleShape),
                    )
                }
            }
        }

        Spacer(Modifier.height(FlowtimerSpacing.lg))

        if (!ui.streaming) {
            FlowtimerCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(FlowtimerSpacing.lg)) {
                    Text(
                        text =
                            if (ui.deviceId != null || ui.bufferedCount > 0) {
                                stringResource(R.string.calib_disconnected_mid)
                            } else {
                                stringResource(R.string.calib_streaming_needed)
                            },
                        style = FlowtimerTypography.body,
                        color = FlowtimerColors.TextPrimary,
                    )
                    Spacer(Modifier.height(FlowtimerSpacing.md))
                    PrimaryButton(
                        text = stringResource(R.string.calib_reconnect),
                        onClick = viewModel::reconnect,
                    )
                }
            }
        } else {
            FlowtimerCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(FlowtimerSpacing.lg)) {
                    when (ui.stage) {
                        CalibrationController.Stage.REST -> RestStageBody(ui)
                        CalibrationController.Stage.SINGLE_REP -> SingleRepStageBody(ui)
                        CalibrationController.Stage.KNOWN_SET ->
                            CountedStageBody(
                                title = stringResource(R.string.calib_known_title),
                                instruction = stringResource(R.string.calib_instruction_reps, 5),
                                ui = ui,
                            )
                        CalibrationController.Stage.SLOW_SET ->
                            CountedStageBody(
                                title = stringResource(R.string.calib_slow_title),
                                instruction = stringResource(R.string.calib_instruction_reps, 3),
                                ui = ui,
                            )
                        else -> ReviewStageBody(ui = ui, viewModel = viewModel)
                    }
                    ui.failure?.let { failure ->
                        Spacer(Modifier.height(FlowtimerSpacing.md))
                        Text(
                            text = failureText(failure),
                            style = FlowtimerTypography.bodySm,
                            color = FlowtimerColors.InterruptRed,
                        )
                    }
                }
            }

            Spacer(Modifier.height(FlowtimerSpacing.lg))
            WizardActions(ui = ui, viewModel = viewModel, onClose = ::requestClose)
        }
    }

    if (showDiscard) {
        AlertDialog(
            onDismissRequest = { showDiscard = false },
            title = { Text(stringResource(R.string.calib_discard_title)) },
            text = { Text(stringResource(R.string.calib_discard_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscard = false
                        onClose()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.InterruptRed),
                ) { Text(stringResource(R.string.exercise_delete).uppercase(), style = FlowtimerTypography.action) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDiscard = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.TextSecondary),
                ) { Text(stringResource(R.string.exercise_create_cancel).uppercase(), style = FlowtimerTypography.action) }
            },
        )
    }
}

@Composable
private fun RestStageBody(ui: CalibrationUiState) {
    Text(
        text = stringResource(R.string.calib_rest_title),
        style = FlowtimerTypography.subheading,
        color = FlowtimerColors.TextPrimary,
    )
    Spacer(Modifier.height(FlowtimerSpacing.xs))
    Text(
        text = stringResource(R.string.calib_rest_instruction),
        style = FlowtimerTypography.bodySm,
        color = FlowtimerColors.TextSecondary,
    )
    Spacer(Modifier.height(FlowtimerSpacing.sm))
    Text(
        text = stringResource(R.string.calib_prep_hint),
        style = FlowtimerTypography.bodySm,
        color = FlowtimerColors.TextSecondary,
    )
    val gate = ui.restGate
    if (gate != null) {
        Spacer(Modifier.height(FlowtimerSpacing.md))
        WizardFactRow(
            label = stringResource(R.string.calib_rest_title),
            value = stringResource(
                R.string.calib_rest_seconds,
                String.format(Locale.US, "%.1f", gate.seconds),
            ),
        )
        WizardFactRow(
            label = stringResource(R.string.calib_rest_gate_ok),
            value =
                stringResource(
                    if (gate.gateOk) R.string.calib_rest_gate_ok else R.string.calib_rest_gate_moving,
                ),
        )
    }
}

@Composable
private fun SingleRepStageBody(ui: CalibrationUiState) {
    Text(
        text = stringResource(R.string.calib_single_title),
        style = FlowtimerTypography.subheading,
        color = FlowtimerColors.TextPrimary,
    )
    Spacer(Modifier.height(FlowtimerSpacing.xs))
    Text(
        text = stringResource(R.string.calib_single_instruction),
        style = FlowtimerTypography.bodySm,
        color = FlowtimerColors.TextSecondary,
    )
    Spacer(Modifier.height(FlowtimerSpacing.md))
    RepWaveform(ui.waveform)
    ui.liveRepEstimate?.let { estimate ->
        Spacer(Modifier.height(FlowtimerSpacing.sm))
        Text(
            text = stringResource(R.string.calib_live_reps, estimate),
            style = FlowtimerTypography.bodySm,
            color = FlowtimerColors.TextSecondary,
        )
    }
}

@Composable
private fun CountedStageBody(title: String, instruction: String, ui: CalibrationUiState) {
    Text(
        text = title,
        style = FlowtimerTypography.subheading,
        color = FlowtimerColors.TextPrimary,
    )
    Spacer(Modifier.height(FlowtimerSpacing.xs))
    Text(
        text = instruction,
        style = FlowtimerTypography.bodySm,
        color = FlowtimerColors.TextSecondary,
    )
    ui.liveRepEstimate?.let { estimate ->
        Spacer(Modifier.height(FlowtimerSpacing.md))
        Text(
            text = stringResource(R.string.calib_live_reps, estimate),
            style = FlowtimerTypography.counterValue,
            color = FlowtimerColors.TextPrimary,
        )
    }
}

@Composable
private fun ReviewStageBody(ui: CalibrationUiState, viewModel: CalibrationViewModel) {
    Text(
        text = stringResource(R.string.calib_review_title),
        style = FlowtimerTypography.subheading,
        color = FlowtimerColors.TextPrimary,
    )
    val result = ui.review
    val facts = result?.review
    if (result == null || facts == null) {
        Spacer(Modifier.height(FlowtimerSpacing.sm))
        Text(
            text = stringResource(R.string.calib_no_motion),
            style = FlowtimerTypography.bodySm,
            color = FlowtimerColors.InterruptRed,
        )
        return
    }
    Spacer(Modifier.height(FlowtimerSpacing.md))
    WizardFactRow(
        label = stringResource(R.string.calib_known_title),
        value = stringResource(R.string.calib_detected, facts.detectedRepsKnownSet, facts.expectedRepsKnownSet),
    )
    facts.detectedRepsSlowSet?.let { detected ->
        WizardFactRow(
            label = stringResource(R.string.calib_slow_title),
            value = stringResource(R.string.calib_detected, detected, facts.expectedRepsSlowSet ?: detected),
        )
    }
    facts.intervalCv?.let { cv ->
        WizardFactRow(
            label = stringResource(R.string.calib_interval_cv),
            value = String.format(Locale.US, "%.0f %%", cv * 100.0),
        )
    }
    WizardFactRow(
        label = stringResource(R.string.calib_threshold_noise),
        value = String.format(Locale.US, "%.1f×", facts.thresholdOverNoise),
    )
    WizardFactRow(
        label = stringResource(R.string.calib_axis_quality),
        value = String.format(Locale.US, "%.0f %%", facts.axisVarianceShare * 100.0),
    )
    if (facts.axisVarianceShare < MIN_AXIS_VARIANCE_SHARE) {
        Text(
            text = stringResource(R.string.calib_axis_quality_low),
            style = FlowtimerTypography.bodySm,
            color = FlowtimerColors.InterruptRed,
        )
    }
    WizardFactRow(
        label = stringResource(R.string.calib_expected_duration),
        value = String.format(Locale.US, "%.2f s", facts.expectedRepSeconds),
    )
    if (result.accelThreshold > 0.0) {
        WizardFactRow(
            label = stringResource(R.string.calib_accel_threshold),
            value = String.format(Locale.US, "%.3f", result.accelThreshold),
        )
    }
    if (result.chosenSignal != ChosenSignal.GP) {
        Spacer(Modifier.height(FlowtimerSpacing.sm))
        Text(
            text = stringResource(R.string.calib_signal_not_gp),
            style = FlowtimerTypography.bodySm,
            color = FlowtimerColors.InterruptRed,
        )
    }

    // Actual-count correction (plan §4.8): re-optimizes against the truth.
    var knownCount by remember(facts.expectedRepsKnownSet) { mutableIntStateOf(facts.expectedRepsKnownSet) }
    Spacer(Modifier.height(FlowtimerSpacing.md))
    CountCorrectionRow(
        label = stringResource(R.string.calib_correct_count) + " · " + stringResource(R.string.calib_known_title),
        count = knownCount,
        onCountChange = { knownCount = it },
        onApply = { viewModel.correctKnownCount(it) },
    )
    facts.expectedRepsSlowSet?.let { slowExpected ->
        var slowCount by remember(slowExpected) { mutableIntStateOf(slowExpected) }
        CountCorrectionRow(
            label = stringResource(R.string.calib_correct_count) + " · " + stringResource(R.string.calib_slow_title),
            count = slowCount,
            onCountChange = { slowCount = it },
            onApply = { viewModel.correctSlowCount(it) },
        )
    }

    ui.saveError?.let { error ->
        Spacer(Modifier.height(FlowtimerSpacing.sm))
        Text(
            text =
                stringResource(
                    if (error == CalibrationSaveError.STALE) R.string.calib_save_stale else R.string.calib_save_failed,
                ),
            style = FlowtimerTypography.bodySm,
            color = FlowtimerColors.InterruptRed,
        )
    }
}

@Composable
private fun CountCorrectionRow(
    label: String,
    count: Int,
    onCountChange: (Int) -> Unit,
    onApply: (Int) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = FlowtimerTypography.bodySm,
            color = FlowtimerColors.TextSecondary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = count.toString(),
            style = FlowtimerTypography.bodyStrong,
            color = FlowtimerColors.TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .size(48.dp)
                .padding(top = 12.dp),
        )
        TextButton(
            onClick = { onCountChange((count - 1).coerceAtLeast(1)) },
            modifier = Modifier.size(48.dp),
        ) { Text("−", style = FlowtimerTypography.heading, color = FlowtimerColors.TextPrimary) }
        TextButton(
            onClick = { onCountChange(count + 1) },
            modifier = Modifier.size(48.dp),
        ) { Text("+", style = FlowtimerTypography.heading, color = FlowtimerColors.TextPrimary) }
        TextButton(onClick = { onApply(count) }) {
            Text(stringResource(R.string.calib_next).uppercase(), style = FlowtimerTypography.action)
        }
    }
}

@Composable
internal fun WizardFactRow(label: String, value: String) {
    // Both sides weighted: an unweighted long value (e.g. "Erkannt: 5 von 5
    // Wiederholungen") otherwise eats the whole row and squeezes the label
    // into a vertical letter column (device finding 2026-12-05).
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = FlowtimerSpacing.xs),
    ) {
        Text(
            text = label,
            style = FlowtimerTypography.bodySm,
            color = FlowtimerColors.TextSecondary,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(FlowtimerSpacing.md))
        Text(
            text = value,
            style = FlowtimerTypography.bodyStrong,
            color = FlowtimerColors.TextPrimary,
            modifier = Modifier.weight(1.2f),
        )
    }
}

@Composable
private fun WizardActions(
    ui: CalibrationUiState,
    viewModel: CalibrationViewModel,
    onClose: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm)) {
        val isReview = ui.stage == CalibrationController.Stage.REVIEW
        val review = ui.review
        val canSave =
            isReview && review?.review != null &&
                review.review!!.axisVarianceShare >= MIN_AXIS_VARIANCE_SHARE &&
                review.chosenSignal == ChosenSignal.GP
        val canAdvance =
            when (ui.stage) {
                CalibrationController.Stage.REST -> ui.restGate?.ready == true
                else -> ui.bufferedCount > 0
            }
        if (isReview) {
            PrimaryButton(
                text = stringResource(R.string.calib_save),
                onClick = viewModel::save,
                enabled = canSave,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm)) {
                TextButton(onClick = { viewModel.redoFrom(CalibrationController.Stage.KNOWN_SET) }) {
                    Text(stringResource(R.string.calib_back_known).uppercase(), style = FlowtimerTypography.action)
                }
                TextButton(onClick = { viewModel.redoFrom(CalibrationController.Stage.SLOW_SET) }) {
                    Text(stringResource(R.string.calib_back_slow).uppercase(), style = FlowtimerTypography.action)
                }
                TextButton(onClick = { viewModel.redoFrom(CalibrationController.Stage.REST) }) {
                    Text(stringResource(R.string.calib_restart).uppercase(), style = FlowtimerTypography.action)
                }
            }
        } else {
            PrimaryButton(
                text = stringResource(R.string.calib_next),
                onClick = viewModel::next,
                enabled = canAdvance,
            )
            GhostButton(
                text = stringResource(R.string.calib_repeat_stage),
                onClick = viewModel::repeatStage,
                enabled = ui.bufferedCount > 0,
            )
        }
        TextButton(onClick = onClose) {
            Text(stringResource(R.string.calib_cancel).uppercase(), style = FlowtimerTypography.action)
        }
    }
}

@Composable
private fun failureText(failure: CalibrationFailure): String =
    stringResource(
        when (failure) {
            is CalibrationFailure.RestTooShort -> R.string.calib_rest_too_short
            is CalibrationFailure.RestGateFailed -> R.string.calib_rest_moved
            CalibrationFailure.NoMotionWindow -> R.string.calib_no_motion
        },
    )
