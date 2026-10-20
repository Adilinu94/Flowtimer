package com.flowtimer.app.ui.builder

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.domain.SessionItem
import com.flowtimer.app.domain.previewItem
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography

/**
 * Phase 15 Builder tab: assemble a multi-exercise workout — order (up/down),
 * set stepper per exercise, optional workout name. The draft persists across
 * restarts and configuration changes (state lives in [BuilderViewModel]);
 * "Training starten" launches the guided session over all listed exercises.
 */
@Composable
fun BuilderScreen(onStartSession: (List<SessionItem>, String) -> Unit) {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    val viewModel: BuilderViewModel = viewModel {
        BuilderViewModel(app.database.exerciseDao(), app.timerPreferences)
    }
    val library by viewModel.allExercises.collectAsStateWithLifecycle()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val name by viewModel.name.collectAsStateWithLifecycle()
    val dropped by viewModel.droppedOnRestore.collectAsStateWithLifecycle()
    var showPicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = FlowtimerSpacing.lg),
    ) {
        Text(
            text = stringResource(R.string.builder_title),
            style = FlowtimerTypography.heading,
            color = FlowtimerColors.TextPrimary,
            modifier = Modifier
                .padding(top = FlowtimerSpacing.md, bottom = FlowtimerSpacing.md)
                .semantics { heading() },
        )

        OutlinedTextField(
            value = name,
            onValueChange = viewModel::setName,
            label = { Text(stringResource(R.string.builder_name_label).uppercase(), style = FlowtimerTypography.label) },
            placeholder = { Text(stringResource(R.string.builder_name_hint)) },
            singleLine = true,
            shape = FlowtimerRadius.card,
            colors = flowtimerFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )

        // Draft entries whose exercise was deleted meanwhile are dropped on
        // restore. Saying so beats a plan that silently came back shorter.
        if (dropped > 0) {
            Text(
                text = pluralStringResource(R.plurals.builder_dropped_items, dropped, dropped),
                style = FlowtimerTypography.caption,
                color = FlowtimerColors.TextPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = viewModel::acknowledgeDropped)
                    .padding(top = FlowtimerSpacing.sm)
                    .border(FlowtimerSize.strokeThin, FlowtimerColors.InterruptRed, FlowtimerRadius.compact)
                    .padding(FlowtimerSpacing.sm),
            )
        }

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
                        // animateItem(): without it the list jumps on every
                        // reorder tap, and reordering is this screen's job.
                        modifier = Modifier.animateItem(),
                        onSetsChanged = { viewModel.setSets(index, it) },
                        onMoveUp = { viewModel.moveUp(index) },
                        onMoveDown = { viewModel.moveDown(index) },
                        onRemove = { viewModel.removeAt(index) },
                    )
                }
                item {
                    AddExerciseCard(onClick = { showPicker = true })
                }
            }

            Spacer(Modifier.height(FlowtimerSpacing.md))

            val totalSets = items.sumOf { it.sets }
            Text(
                text = stringResource(
                    R.string.builder_summary,
                    pluralStringResource(R.plurals.builder_exercise_count, items.size, items.size),
                    pluralStringResource(R.plurals.builder_set_count, totalSets, totalSets),
                ),
                style = FlowtimerTypography.caption,
                color = FlowtimerColors.TextSecondary,
                modifier = Modifier.padding(bottom = FlowtimerSpacing.sm),
            )
            Button(
                // The preview items ride along so the stage opens with the
                // right exercises instead of an empty frame (V4 §2.7).
                onClick = {
                    onStartSession(
                        items.map { previewItem(it.exerciseId, it.name, muscle = "", sets = it.sets) },
                        name.trim(),
                    )
                },
                shape = FlowtimerRadius.pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FlowtimerColors.TextDisplay,
                    contentColor = if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FlowtimerSize.buttonHeight),
            ) {
                Text(
                    text = stringResource(R.string.training_start).uppercase(),
                    style = FlowtimerTypography.action,
                )
            }
            Spacer(Modifier.height(FlowtimerSpacing.lg))
        }
    }

    if (showPicker) {
        ExercisePickerDialog(
            library = library,
            selectedIds = items.map { it.exerciseId }.toSet(),
            onToggle = { viewModel.toggle(it.id, it.name) },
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
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = FlowtimerRadius.card,
        color = FlowtimerColors.Surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = FlowtimerSpacing.md, vertical = FlowtimerSpacing.md),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    // TODO-NOTHING-19: draft row name is body (not dot) in the list spec.
                    text = stringResource(R.string.builder_row_name, index + 1, item.name),
                    style = FlowtimerTypography.bodyStrong,
                    color = FlowtimerColors.TextPrimary,
                    // Two lines: the exercise name is the only thing that
                    // identifies the row, and "1. Hammer Breit Rud…" told
                    // the user nothing. The name wraps, the controls stay.
                    maxLines = 2,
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
                        // TODO-NOTHING-19: stepper value is body (not dot) in the list spec.
                        text = item.sets.toString(),
                        style = FlowtimerTypography.bodyStrong,
                        color = FlowtimerColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = FlowtimerSpacing.xs),
                    )
                    StepIcon(
                        iconRes = R.drawable.ic_add,
                        desc = stringResource(R.string.builder_sets_plus),
                        enabled = item.sets < BuilderViewModel.MAX_SETS_PER_EXERCISE,
                        onClick = { onSetsChanged(item.sets + 1) },
                    )
                }
            }
            // Vector arrows instead of "↑"/"↓" glyphs: the Nothing stack
            // (Doto/Grotesk/Mono) has no arrow cuts, so those fell back to a
            // system font mid-row — and the screen reader read the raw
            // character instead of the action.
            OrderButton(
                iconRes = R.drawable.ic_arrow_up,
                desc = stringResource(R.string.builder_move_up),
                enabled = index > 0,
                onClick = onMoveUp,
            )
            OrderButton(
                iconRes = R.drawable.ic_arrow_down,
                desc = stringResource(R.string.builder_move_down),
                enabled = index < total - 1,
                onClick = onMoveDown,
            )
            IconButton(onClick = onRemove) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.builder_remove),
                    tint = FlowtimerColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun StepIcon(iconRes: Int, desc: String, enabled: Boolean, onClick: () -> Unit) {
    // The hit area is the 48 dp floor; only the glyph inside is small. This
    // used to be a 28 dp button with a 4 dp neighbour gap — two mis-taps wide.
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(FlowtimerSize.touchTarget),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = desc,
            tint = if (enabled) FlowtimerColors.TextPrimary else FlowtimerColors.TextSecondary,
            modifier = Modifier.size(FlowtimerSize.iconSm),
        )
    }
}

@Composable
private fun OrderButton(iconRes: Int, desc: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(FlowtimerSize.touchTarget),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = desc,
            tint = if (enabled) FlowtimerColors.TextPrimary else FlowtimerColors.TextSecondary,
            modifier = Modifier.size(FlowtimerSize.icon),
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
            .clickable(onClick = onClick, role = Role.Button),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = FlowtimerSpacing.md),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = null,
                tint = FlowtimerColors.TextPrimary,
            )
            Spacer(Modifier.width(FlowtimerSpacing.sm))
            Text(
                text = stringResource(R.string.builder_add_exercise),
                style = FlowtimerTypography.bodyStrong,
                color = FlowtimerColors.TextPrimary,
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
                style = FlowtimerTypography.heading,
                color = FlowtimerColors.TextPrimary,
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
                    containerColor = FlowtimerColors.TextDisplay,
                    contentColor = if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary,
                ),
                modifier = Modifier.heightIn(min = FlowtimerSize.touchTarget),
            ) {
                Text(stringResource(R.string.builder_add_exercise).uppercase(), style = FlowtimerTypography.action)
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
    val inPlan = stringResource(R.string.builder_in_plan)
    val notInPlan = stringResource(R.string.builder_not_in_plan)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FlowtimerColors.SurfaceRaised,
        title = {
            Text(
                stringResource(R.string.builder_pick_title),
                style = FlowtimerTypography.heading,
                color = FlowtimerColors.TextPrimary,
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.exercises_search_hint)) },
                    singleLine = true,
                    // Without this the cursor inherits the M3 primary color —
                    // lime on white, ~1.2:1, effectively invisible.
                    colors = flowtimerFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(FlowtimerSpacing.sm))
                if (visible.isEmpty()) {
                    // Used to be a 320 dp blank rectangle: a dead end for
                    // every new user and after "delete all data".
                    Text(
                        text = if (library.isEmpty()) {
                            stringResource(R.string.builder_pick_empty_library)
                        } else {
                            stringResource(R.string.builder_pick_no_matches, query.trim())
                        },
                        style = FlowtimerTypography.body,
                        color = FlowtimerColors.TextSecondary,
                        modifier = Modifier.padding(vertical = FlowtimerSpacing.lg),
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = PICKER_MAX_HEIGHT)) {
                        items(visible, key = { it.id }) { exercise ->
                            val isSelected = exercise.id in selectedIds
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = FlowtimerSize.touchTarget)
                                    .toggleable(
                                        value = isSelected,
                                        role = Role.Checkbox,
                                        onValueChange = { onToggle(exercise) },
                                    )
                                    .semantics {
                                        stateDescription = if (isSelected) inPlan else notInPlan
                                    }
                                    .padding(vertical = FlowtimerSpacing.sm),
                            ) {
                                Text(
                                    // TODO-NOTHING-19: picker row is body (not dot) in the list spec.
                                    text = exercise.name,
                                    style = FlowtimerTypography.bodyStrong,
                                    color = FlowtimerColors.TextPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (isSelected) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_check),
                                        contentDescription = null,
                                        tint = FlowtimerColors.TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.builder_done).uppercase(), style = FlowtimerTypography.action)
            }
        },
    )
}

@Composable
private fun flowtimerFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = FlowtimerColors.TextPrimary,
    unfocusedBorderColor = FlowtimerColors.TextSecondary,
    focusedLabelColor = FlowtimerColors.TextSecondary,
    unfocusedLabelColor = FlowtimerColors.TextSecondary,
    focusedPlaceholderColor = FlowtimerColors.TextSecondary,
    unfocusedPlaceholderColor = FlowtimerColors.TextSecondary,
    cursorColor = FlowtimerColors.TextPrimary,
    focusedTextColor = FlowtimerColors.TextPrimary,
    unfocusedTextColor = FlowtimerColors.TextPrimary,
)

private val PICKER_MAX_HEIGHT = FlowtimerSize.pickerMaxHeight
