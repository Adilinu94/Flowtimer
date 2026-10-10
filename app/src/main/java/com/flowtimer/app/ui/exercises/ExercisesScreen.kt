package com.flowtimer.app.ui.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.domain.fmtW
import com.flowtimer.app.ui.components.muscleLabel
import com.flowtimer.app.ui.components.weightRepsCompactText
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography

/**
 * Übungen tab (v2) — the start screen for the user's own exercise library.
 * Live search + muscle chips above a list of user-created exercises, each
 * showing a PR badge (Lime) when a personal best exists, otherwise the last
 * logged weight × reps. A "+" button (or the empty state) opens the create
 * dialog; tap a row opens the detail.
 */
@Composable
fun ExercisesScreen(onOpenExercise: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    val viewModel: ExercisesViewModel = viewModel {
        ExercisesViewModel(app.database.exerciseDao(), app.database.setLogDao(), app.database.targetDao())
    }
    val rows by viewModel.visible.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val muscle by viewModel.selectedMuscle.collectAsStateWithLifecycle()
    val hasExercises by viewModel.hasExercises.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var showCreate by remember { mutableStateOf(false) }

    // Reset to the top whenever the filter changes.
    LaunchedEffect(query, muscle) {
        listState.scrollToItem(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = FlowtimerSpacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.exercises_title),
                style = FlowtimerTypography.h2,
                color = FlowtimerColors.TextPrimary,
                modifier = Modifier
                    .weight(1f)
                    .padding(top = FlowtimerSpacing.base, bottom = FlowtimerSpacing.md),
            )
            IconButton(onClick = { showCreate = true }) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = stringResource(R.string.exercise_create_title),
                    tint = FlowtimerColors.TextPrimary,
                )
            }
        }
        SearchField(query = query, onQueryChange = viewModel::setQuery)
        Spacer(Modifier.height(FlowtimerSpacing.sm))
        MuscleChips(muscles = viewModel.muscles, selected = muscle, onSelect = viewModel::setMuscle)
        Spacer(Modifier.height(FlowtimerSpacing.sm))
        if (rows.isEmpty()) {
            if (hasExercises) {
                FilteredEmpty()
            } else {
                EmptyExercises(onCreate = { showCreate = true })
            }
        } else {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.md),
            ) {
                items(rows, key = { it.exercise.id }) { row ->
                    ExerciseCard(row = row, onClick = { onOpenExercise(row.exercise.id) })
                }
                item { Spacer(Modifier.height(FlowtimerSpacing.xl)) }
            }
        }
    }

    if (showCreate) {
        CreateExerciseDialog(
            muscles = viewModel.muscles,
            onDismiss = { showCreate = false },
            onCreate = { name, muscle ->
                viewModel.create(name, muscle)
                showCreate = false
            },
        )
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(FlowtimerColors.CardSurface, FlowtimerRadius.pill)
            .padding(horizontal = FlowtimerSpacing.base, vertical = FlowtimerSpacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = null,
                tint = FlowtimerColors.InkMuted,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(FlowtimerSpacing.sm))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = FlowtimerTypography.body.copy(color = FlowtimerColors.TextPrimary),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.exercises_search_hint),
                            style = FlowtimerTypography.body,
                            color = FlowtimerColors.InkMuted,
                        )
                    }
                    inner()
                },
            )
            if (query.isNotEmpty()) {
                Spacer(Modifier.width(FlowtimerSpacing.sm))
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.exercises_clear_search),
                    tint = FlowtimerColors.InkMuted,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable { onQueryChange("") },
                )
            }
        }
    }
}

@Composable
private fun MuscleChips(muscles: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
    ) {
        muscles.forEach { name ->
            val isSelected = name == selected
            Box(
                modifier = Modifier
                    .background(
                        // ContrastSurface, not Ink: Ink is a TEXT color and
                        // flips to near-white in dark mode, which would put
                        // lime on white here.
                        color = if (isSelected) FlowtimerColors.ContrastSurface else FlowtimerColors.CardSurface,
                        shape = FlowtimerRadius.pill,
                    )
                    .clickable { onSelect(name) }
                    .padding(horizontal = FlowtimerSpacing.base, vertical = FlowtimerSpacing.sm),
            ) {
                Text(
                    text = name,
                    style = FlowtimerTypography.caption,
                    color = if (isSelected) FlowtimerColors.AccentLime else FlowtimerColors.TextPrimary,
                )
            }
        }
    }
}

@Composable
private fun ExerciseCard(row: ExerciseRow, onClick: () -> Unit) {
    val ex = row.exercise
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(FlowtimerColors.CardSurface, FlowtimerRadius.card)
            .clickable(onClick = onClick)
            .padding(FlowtimerSpacing.base),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ex.name,
                style = FlowtimerTypography.bodyLarge,
                color = FlowtimerColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = muscleLabel(ex.muscle),
                style = FlowtimerTypography.caption,
                color = FlowtimerColors.InkMuted,
            )
        }
        Spacer(Modifier.width(FlowtimerSpacing.sm))
        Badge(row)
    }
}

@Composable
private fun Badge(row: ExerciseRow) {
    val best = row.best
    val last = row.last
    when {
        best != null -> Text(
            text = pluralStringResource(
                R.plurals.exercise_pr_badge,
                best.reps,
                fmtW(best.weightKg),
                best.reps,
            ),
            style = FlowtimerTypography.smallLabel,
            // OnPrimary, not Ink: lime is fixed in both schemes, so the text on
            // it must stay dark — Ink flips to near-white in dark mode.
            color = FlowtimerColors.OnPrimary,
            modifier = Modifier
                .background(FlowtimerColors.AccentLime, FlowtimerRadius.pill)
                .padding(horizontal = FlowtimerSpacing.sm, vertical = 4.dp),
        )
        last != null -> Text(
            text = weightRepsCompactText(last.weightKg, last.reps),
            style = FlowtimerTypography.smallLabel,
            color = FlowtimerColors.InkMuted,
        )
    }
}

@Composable
private fun EmptyExercises(onCreate: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(FlowtimerSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.exercises_empty_title),
            style = FlowtimerTypography.h2,
            color = FlowtimerColors.TextPrimary,
        )
        Spacer(Modifier.height(FlowtimerSpacing.sm))
        Text(
            text = stringResource(R.string.exercises_empty_body),
            style = FlowtimerTypography.body,
            color = FlowtimerColors.InkMuted,
        )
        Spacer(Modifier.height(FlowtimerSpacing.lg))
        Box(
            modifier = Modifier
                .background(FlowtimerColors.AccentLime, FlowtimerRadius.pill)
                .clickable(onClick = onCreate)
                .padding(horizontal = FlowtimerSpacing.lg, vertical = FlowtimerSpacing.md),
        ) {
            Text(
                text = stringResource(R.string.exercise_create_title),
                style = FlowtimerTypography.bodyLarge,
                color = FlowtimerColors.OnPrimary,
            )
        }
    }
}

@Composable
private fun FilteredEmpty() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(FlowtimerSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.exercises_empty),
            style = FlowtimerTypography.body,
            color = FlowtimerColors.InkMuted,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateExerciseDialog(
    muscles: List<String>,
    onDismiss: () -> Unit,
    onCreate: (name: String, muscle: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf<String?>(null) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = FlowtimerColors.InkMuted,
        unfocusedBorderColor = FlowtimerColors.InkMuted,
        focusedLabelColor = FlowtimerColors.InkMuted,
        unfocusedLabelColor = FlowtimerColors.InkMuted,
        cursorColor = FlowtimerColors.InkMuted,
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.exercise_create_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.exercise_name_label)) },
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(FlowtimerSpacing.md))
                Text(
                    text = stringResource(R.string.exercise_muscle_label),
                    style = FlowtimerTypography.smallLabel,
                    color = FlowtimerColors.InkMuted,
                )
                Spacer(Modifier.height(FlowtimerSpacing.sm))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
                ) {
                    muscles.forEach { option ->
                        val isSelected = option == muscle
                        Box(
                            modifier = Modifier
                                .background(
                                    color = if (isSelected) FlowtimerColors.ContrastSurface else FlowtimerColors.BlueWhite,
                                    shape = FlowtimerRadius.pill,
                                )
                                .clickable { muscle = option }
                                .padding(horizontal = FlowtimerSpacing.base, vertical = FlowtimerSpacing.sm),
                        ) {
                            Text(
                                text = muscleLabel(option),
                                style = FlowtimerTypography.caption,
                                color = if (isSelected) FlowtimerColors.AccentLime else FlowtimerColors.TextPrimary,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { muscle?.let { onCreate(name, it) } },
                enabled = name.isNotBlank() && muscle != null,
                colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.TextPrimary),
            ) { Text(stringResource(R.string.exercise_create_confirm)) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.InkMuted),
            ) { Text(stringResource(R.string.exercise_create_cancel)) }
        },
    )
}
