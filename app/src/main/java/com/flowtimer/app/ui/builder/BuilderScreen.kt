package com.flowtimer.app.ui.builder

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.data.recording.FREE_TRAINING
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography

private const val MAX_SETS_PER_EXERCISE = 10

/**
 * Phase 15 Builder tab: assemble a multi-exercise workout — order (up/down),
 * set stepper per exercise, optional workout name. The draft persists across
 * restarts (PlanStore-Wiring); "Training starten" launches the guided
 * session over all listed exercises.
 */
@Composable
fun BuilderScreen(onStartSession: (List<String>, String) -> Unit) {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    val viewModel: BuilderViewModel = viewModel {
        BuilderViewModel(app.database.exerciseDao(), app.timerPreferences)
    }
    val library by viewModel.allExercises.collectAsStateWithLifecycle()

    var items by remember { mutableStateOf(listOf<BuilderViewModel.DraftItem>()) }
    var name by remember { mutableStateOf("") }
    var restored by rememberSaveable { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }

    // One-shot restore of the persisted draft (PlanStore-Wiring).
    LaunchedEffect(Unit) {
        if (!restored) {
            val (draftItems, draftName) = viewModel.loadDraft()
            items = draftItems
            name = draftName
            restored = true
        }
    }

    fun applyDraft(transform: (MutableList<BuilderViewModel.DraftItem>) -> Unit) {
        val next = items.toMutableList().also(transform)
        items = next
        viewModel.persist(next, name)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = FlowtimerSpacing.lg),
    ) {
        Text(
            text = stringResource(R.string.builder_title),
            style = FlowtimerTypography.h2,
            color = FlowtimerColors.Ink,
            modifier = Modifier.padding(top = FlowtimerSpacing.base, bottom = FlowtimerSpacing.md),
        )

        OutlinedTextField(
            value = name,
            onValueChange = {
                name = it
                viewModel.persist(items, it)
            },
            placeholder = { Text(stringResource(R.string.builder_name_hint)) },
            singleLine = true,
            shape = FlowtimerRadius.card,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = FlowtimerColors.AccentLime,
                unfocusedBorderColor = FlowtimerColors.BlueWhiteDeep,
                cursorColor = FlowtimerColors.Ink,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(FlowtimerSpacing.md))

        if (items.isEmpty()) {
            EmptyBuilder(onAdd = { showPicker = true })
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.md),
            ) {
                itemsIndexed(items, key = { _, item -> item.exerciseId }) { index, item ->
                    DraftRow(
                        index = index,
                        total = items.size,
                        item = item,
                        onSetsChanged = { sets ->
                            val next = items.toMutableList()
                            next[index] = item.copy(sets = sets.coerceIn(1, MAX_SETS_PER_EXERCISE))
                            items = next
                            viewModel.persist(next, name)
                        },
                        onMoveUp = {
                            if (index > 0) {
                                val next = items.toMutableList()
                                val moved = next.removeAt(index)
                                next.add(index - 1, moved)
                                items = next
                                viewModel.persist(next, name)
                            }
                        },
                        onMoveDown = {
                            if (index < items.size - 1) {
                                val next = items.toMutableList()
                                val moved = next.removeAt(index)
                                next.add(index + 1, moved)
                                items = next
                                viewModel.persist(next, name)
                            }
                        },
                        onRemove = {
                            val next = items.toMutableList()
                            next.removeAt(index)
                            items = next
                            viewModel.persist(next, name)
                        },
                    )
                }
                item {
                    AddExerciseCard(onClick = { showPicker = true })
                }
            }

            Spacer(Modifier.height(FlowtimerSpacing.md))

            val totalSets = items.sumOf { it.sets }
            Text(
                text = stringResource(R.string.builder_summary, items.size, totalSets),
                style = FlowtimerTypography.caption,
                color = FlowtimerColors.TextSecondary,
                modifier = Modifier.padding(bottom = FlowtimerSpacing.sm),
            )
            Button(
                onClick = { onStartSession(items.map { it.exerciseId }, name.trim().ifBlank { FREE_TRAINING }) },
                enabled = items.isNotEmpty(),
                shape = FlowtimerRadius.pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FlowtimerColors.AccentLime,
                    contentColor = FlowtimerColors.OnPrimary,
                    disabledContainerColor = FlowtimerColors.BlueWhite,
                    disabledContentColor = FlowtimerColors.InkMuted,
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text(
                    text = stringResource(R.string.training_start),
                    style = FlowtimerTypography.bodyLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                )
            }
            Spacer(Modifier.height(FlowtimerSpacing.lg))
        }
    }

    if (showPicker) {
        ExercisePickerDialog(
            library = library,
            selectedIds = items.map { it.exerciseId }.toSet(),
            onToggle = { exercise ->
                val existing = items.indexOfFirst { it.exerciseId == exercise.id }
                if (existing >= 0) {
                    applyDraft { it.removeAt(existing) }
                } else {
                    applyDraft { it.add(BuilderViewModel.DraftItem(exercise.id, exercise.name, 3)) }
                }
            },
            onDismiss = { showPicker = false },
        )
    }
}

/** One planned exercise: order controls, name and the set stepper. */
@Composable
private fun DraftRow(
    index: Int,
    total: Int,
    item: BuilderViewModel.DraftItem,
    onSetsChanged: (Int) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        shape = FlowtimerRadius.card,
        color = FlowtimerColors.Surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = FlowtimerSpacing.base, vertical = FlowtimerSpacing.md),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${index + 1}. ${item.name}",
                    style = FlowtimerTypography.bodyLarge,
                    color = FlowtimerColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.builder_sets_label),
                        style = FlowtimerTypography.caption,
                        color = FlowtimerColors.TextSecondary,
                    )
                    StepIcon(
                        iconRes = R.drawable.ic_minus,
                        desc = stringResource(R.string.builder_sets_minus),
                        enabled = item.sets > 1,
                        onClick = { onSetsChanged(item.sets - 1) },
                    )
                    Text(
                        text = item.sets.toString(),
                        style = FlowtimerTypography.bodyLarge,
                        color = FlowtimerColors.Ink,
                        modifier = Modifier.padding(horizontal = FlowtimerSpacing.xs),
                    )
                    StepIcon(
                        iconRes = R.drawable.ic_add,
                        desc = stringResource(R.string.builder_sets_plus),
                        enabled = item.sets < MAX_SETS_PER_EXERCISE,
                        onClick = { onSetsChanged(item.sets + 1) },
                    )
                }
            }
            OrderGlyph(text = "↑", desc = stringResource(R.string.builder_move_up), enabled = index > 0, onClick = onMoveUp)
            OrderGlyph(text = "↓", desc = stringResource(R.string.builder_move_down), enabled = index < total - 1, onClick = onMoveDown)
            IconButton(onClick = onRemove) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.builder_remove),
                    tint = FlowtimerColors.InkMuted,
                )
            }
        }
    }
}

@Composable
private fun StepIcon(iconRes: Int, desc: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.height(28.dp)) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = desc,
            tint = if (enabled) FlowtimerColors.Ink else FlowtimerColors.InkMuted,
            modifier = Modifier.height(16.dp),
        )
    }
}

@Composable
private fun OrderGlyph(text: String, desc: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled) {
        Text(
            text = text,
            color = if (enabled) FlowtimerColors.Ink else FlowtimerColors.InkMuted,
        )
    }
}

@Composable
private fun AddExerciseCard(onClick: () -> Unit) {
    Surface(
        shape = FlowtimerRadius.card,
        color = FlowtimerColors.Surface,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = FlowtimerSpacing.base),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = null,
                tint = FlowtimerColors.Ink,
            )
            Spacer(Modifier.width(FlowtimerSpacing.sm))
            Text(
                text = stringResource(R.string.builder_add_exercise),
                style = FlowtimerTypography.bodyLarge,
                color = FlowtimerColors.Ink,
            )
        }
    }
}

@Composable
private fun EmptyBuilder(onAdd: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.builder_empty_title),
                style = FlowtimerTypography.h2,
                color = FlowtimerColors.Ink,
            )
            Spacer(Modifier.height(FlowtimerSpacing.sm))
            Text(
                text = stringResource(R.string.builder_empty_body),
                style = FlowtimerTypography.body,
                color = FlowtimerColors.TextSecondary,
                modifier = Modifier.padding(horizontal = FlowtimerSpacing.xl),
            )
            Spacer(Modifier.height(FlowtimerSpacing.lg))
            Button(
                onClick = onAdd,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FlowtimerColors.AccentLime,
                    contentColor = FlowtimerColors.OnPrimary,
                ),
            ) {
                Text(stringResource(R.string.builder_add_exercise))
            }
        }
    }
}

/** Pick exercises from the library; tap toggles membership in the plan. */
@Composable
private fun ExercisePickerDialog(
    library: List<ExerciseEntity>,
    selectedIds: Set<String>,
    onToggle: (ExerciseEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val visible = remember(library, query) {
        if (query.isBlank()) {
            library
        } else {
            library.filter { it.name.contains(query.trim(), ignoreCase = true) }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.builder_pick_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.exercises_search_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(FlowtimerSpacing.sm))
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(visible, key = { it.id }) { exercise ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggle(exercise) }
                                .padding(vertical = FlowtimerSpacing.sm),
                        ) {
                            Text(
                                text = exercise.name,
                                style = FlowtimerTypography.bodyLarge,
                                color = FlowtimerColors.Ink,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (exercise.id in selectedIds) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_check),
                                    contentDescription = stringResource(R.string.builder_in_plan),
                                    tint = FlowtimerColors.AccentLime,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.builder_done))
            }
        },
    )
}
