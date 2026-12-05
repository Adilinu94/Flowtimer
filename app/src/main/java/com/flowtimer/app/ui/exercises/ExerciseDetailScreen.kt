package com.flowtimer.app.ui.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.domain.Best
import com.flowtimer.app.domain.SessionItem
import com.flowtimer.app.domain.bestForLogs
import com.flowtimer.app.domain.fmtW
import com.flowtimer.app.domain.previewItem
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.app.entity.SetLogEntity
import com.flowtimer.app.entity.TargetEntity
import com.flowtimer.app.ui.components.GhostButton
import com.flowtimer.app.ui.components.muscleLabel
import com.flowtimer.app.ui.components.PrimaryButton
import com.flowtimer.app.ui.components.weightRepsText
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Exercise detail (v2 custom library) — a top-level route above the tab bar.
 * Shows the muscle group, the best/PR card, and a delete action that removes
 * the exercise plus its logged sets.
 */
@Composable
fun ExerciseDetailScreen(
    exerciseId: String,
    onBack: () -> Unit,
    onStartSession: (SessionItem) -> Unit,
    onOpenCalibration: (String) -> Unit = {},
) {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    val viewModel: ExercisesViewModel = viewModel {
        ExercisesViewModel(app.database.exerciseDao(), app.database.setLogDao(), app.database.targetDao())
    }
    // Observed, not fetched once: a newly created goal (or a set logged from
    // the session stage) did not show up until the user left the screen and
    // came back, because the previous produceState read ran exactly once per
    // exerciseId.
    val exercise by remember(exerciseId) {
        app.database.exerciseDao().observeById(exerciseId)
    }.collectAsStateWithLifecycle(initialValue = null)
    val logs by remember(exerciseId) {
        app.database.setLogDao().observeForExercise(exerciseId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val ex = exercise ?: return
    val best = remember(logs) { bestForLogs(logs) }
    val last = remember(logs) { logs.maxByOrNull { it.dateMs } }
    var showDelete by remember { mutableStateOf(false) }
    var showTarget by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = FlowtimerSpacing.lg),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = FlowtimerSpacing.sm, bottom = FlowtimerSpacing.md),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_back),
                    contentDescription = stringResource(R.string.back),
                    tint = FlowtimerColors.TextPrimary,
                )
            }
            Spacer(Modifier.width(FlowtimerSpacing.sm))
            Text(
                // TODO-NOTHING-19: exercise name is subheading (not dot) in the detail spec.
                text = ex.name,
                style = FlowtimerTypography.subheading,
                color = FlowtimerColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { showDelete = true }) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.exercise_delete),
                    tint = FlowtimerColors.TextSecondary,
                )
            }
        }
        Box(
            modifier = Modifier
                .background(FlowtimerColors.Surface, FlowtimerRadius.pill)
                .padding(horizontal = FlowtimerSpacing.md, vertical = FlowtimerSpacing.sm),
        ) {
            Text(
                muscleLabel(ex.muscle).uppercase(),
                style = FlowtimerTypography.label,
                color = FlowtimerColors.TextPrimary,
            )
        }
        Spacer(Modifier.height(FlowtimerSpacing.md))
        BestCard(best = best, last = last)
        Spacer(Modifier.height(FlowtimerSpacing.md))
        // Rep counter (plan §4.2): quiet ghost action below the best card;
        // the training start stays the only primary button on this screen.
        com.flowtimer.app.ui.sensor.ExerciseCounterCard(
            exerciseId = ex.id,
            onOpenCalibration = onOpenCalibration,
        )
        Spacer(Modifier.height(FlowtimerSpacing.md))
        // Phase 13: quick-logging — start a session for exactly this exercise.
        PrimaryButton(
            text = stringResource(R.string.training_start),
            // The whole preview item travels with the tap, so the stage can
            // render the exercise before the prefill query answers (V4 §2.7).
            onClick = { onStartSession(previewItem(ex.id, ex.name, ex.muscle)) },
        )
        Spacer(Modifier.height(FlowtimerSpacing.sm))
        // Phase 14: set a weight goal over N weeks (shown in the Verlauf tab).
        GhostButton(
            text = stringResource(R.string.target_create),
            onClick = { showTarget = true },
        )
        Spacer(Modifier.height(FlowtimerSpacing.xl))
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            containerColor = FlowtimerColors.SurfaceRaised,
            title = {
                Text(
                    stringResource(R.string.exercise_delete_title),
                    style = FlowtimerTypography.heading,
                    color = FlowtimerColors.TextPrimary,
                )
            },
            text = {
                Text(
                    stringResource(R.string.exercise_delete_body, ex.name),
                    style = FlowtimerTypography.body,
                    color = FlowtimerColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDelete = false
                        viewModel.delete(ex.id)
                        onBack()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.TextPrimary),
                ) { Text(stringResource(R.string.exercise_delete_confirm).uppercase(), style = FlowtimerTypography.action) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDelete = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.TextSecondary),
                ) { Text(stringResource(R.string.exercise_delete_cancel).uppercase(), style = FlowtimerTypography.action) }
            },
        )
    }

    if (showTarget) {
        TargetDialog(
            startKg = best?.weightKg ?: last?.weightKg ?: 0.0,
            onDismiss = { showTarget = false },
            onCreate = { targetKg, targetReps ->
                scope.launch {
                    app.database.targetDao().insert(
                        TargetEntity(
                            id = UUID.randomUUID().toString(),
                            exerciseId = ex.id,
                            targetKg = targetKg,
                            targetReps = targetReps,
                            startKg = best?.weightKg ?: last?.weightKg ?: 0.0,
                        ),
                    )
                }
                showTarget = false
            },
        )
    }
}

@Composable
private fun TargetDialog(
    startKg: Double,
    onDismiss: () -> Unit,
    onCreate: (targetKg: Double, targetReps: Int) -> Unit,
) {
    var targetText by remember { mutableStateOf("") }
    var repsText by remember { mutableStateOf("") }
    val targetKg = targetText.toDoubleOrNull()
    val targetReps = repsText.toIntOrNull()
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = FlowtimerColors.TextPrimary,
        unfocusedBorderColor = FlowtimerColors.BorderVisible,
        focusedLabelColor = FlowtimerColors.TextSecondary,
        unfocusedLabelColor = FlowtimerColors.TextSecondary,
        cursorColor = FlowtimerColors.TextPrimary,
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FlowtimerColors.SurfaceRaised,
        title = {
            Text(
                stringResource(R.string.target_create),
                style = FlowtimerTypography.heading,
                color = FlowtimerColors.TextPrimary,
            )
        },
        text = {
            Column {
                if (startKg > 0) {
                    Text(
                        text = stringResource(R.string.target_start, fmtW(startKg)),
                        style = FlowtimerTypography.caption,
                        color = FlowtimerColors.TextSecondary,
                    )
                    Spacer(Modifier.height(FlowtimerSpacing.sm))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm)) {
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.target_kg_label).uppercase(), style = FlowtimerTypography.label) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { repsText = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.target_reps_label).uppercase(), style = FlowtimerTypography.label) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { targetKg?.let { onCreate(it, targetReps ?: 0) } },
                enabled = targetKg != null && targetKg > 0 && targetReps != null && targetReps > 0,
                colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.TextPrimary),
            ) { Text(stringResource(R.string.target_create_confirm).uppercase(), style = FlowtimerTypography.action) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.TextSecondary),
            ) { Text(stringResource(R.string.exercise_create_cancel).uppercase(), style = FlowtimerTypography.action) }
        },
    )
}

@Composable
private fun BestCard(best: Best?, last: SetLogEntity?) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FlowtimerRadius.card)
            .background(FlowtimerColors.SurfaceRaised)
            .padding(FlowtimerSpacing.md),
    ) {
        if (best == null && last == null) {
            Text(
                text = stringResource(R.string.exercise_no_logs),
                style = FlowtimerTypography.body,
                color = FlowtimerColors.TextSecondary,
            )
        } else {
            Column {
                if (best != null) {
                    Text(
                        text = stringResource(R.string.exercise_best).uppercase(),
                        style = FlowtimerTypography.label,
                        color = FlowtimerColors.TextSecondary,
                    )
                    Text(
                        // TODO-NOTHING-19: best value is body (not dot) in the detail spec.
                        text = weightRepsText(best.weightKg, best.reps),
                        style = FlowtimerTypography.subheading,
                        color = FlowtimerColors.TextDisplay,
                    )
                    Text(
                        text = stringResource(R.string.exercise_e1rm, best.e1rm),
                        style = FlowtimerTypography.caption,
                        color = FlowtimerColors.TextSecondary,
                    )
                }
                if (last != null) {
                    Text(
                        text = stringResource(R.string.exercise_last, fmtW(last.weightKg), last.reps),
                        style = FlowtimerTypography.caption,
                        color = FlowtimerColors.TextPrimary,
                    )
                }
            }
        }
    }
}
