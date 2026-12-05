package com.flowtimer.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.data.db.ExerciseBest
import com.flowtimer.app.data.db.SessionWithSets
import com.flowtimer.app.data.recording.FREE_TRAINING
import com.flowtimer.app.domain.AppDateFormats
import com.flowtimer.app.domain.SessionItem
import com.flowtimer.app.domain.fmtClock
import com.flowtimer.app.domain.fmtVol
import com.flowtimer.app.domain.fmtW
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.app.entity.SessionSetEntity
import com.flowtimer.app.ui.components.FlowtimerCard
import com.flowtimer.app.ui.components.PrimaryButton
import com.flowtimer.app.ui.components.weightRepsText
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Debounce for the note field — long enough not to write on every keystroke,
 * short enough that the "saved" hint appears before the user leaves the screen. */
private const val NOTE_DEBOUNCE_MS = 500L

/**
 * Session detail on the new training model (Phase 14): headline stats
 * (duration, sets, volume, PRs) plus one row per set with exercise name,
 * weight × reps, rest timing, trigger and PR badge.
 *
 * The set list is lazy: a long session used to compose every row (each with up
 * to four badges) up front inside a scrolling Column.
 */
@Composable
fun SessionDetailScreen(
    sessionId: String,
    onBack: () -> Unit,
    onRepeat: (List<SessionItem>, String) -> Unit = { _, _ -> },
) {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    // Reactive instead of a one-shot load in a LaunchedEffect: the previous
    // imperative version composed a blank frame until the query returned and
    // kept showing stale numbers after the row changed (delete, recovery).
    val data by remember(sessionId) {
        app.database.sessionDao().observeSessionWithSets(sessionId)
    }.collectAsStateWithLifecycle(initialValue = null)
    val session = data ?: return // still loading — blank frame
    // Needed to label the repeat entries with their muscle group; the set rows
    // themselves only snapshot the exercise name.
    val exerciseRows by remember {
        app.database.exerciseDao().observeAll()
    }.collectAsStateWithLifecycle(initialValue = emptyList<ExerciseEntity>())
    val muscleById = remember(exerciseRows) { exerciseRows.associate { it.id to it.muscle } }

    // Baseline for the "against your best" card: the heaviest set per exercise
    // recorded *before* this session started. Keyed on the session start, so a
    // later edit elsewhere does not silently re-point the comparison.
    val previousBests by remember(sessionId, session.session.dateMs) {
        app.database.setLogDao().observeBestsBefore(session.session.dateMs)
    }.collectAsStateWithLifecycle(initialValue = emptyList<ExerciseBest>())
    val prRows = remember(session.sets, previousBests) {
        prHistoryOf(session.sets, previousBests.associateBy { it.exerciseId })
    }

    val scope = rememberCoroutineScope()

    val zone = remember { ZoneId.systemDefault() }
    val started = Instant.ofEpochMilli(session.session.dateMs).atZone(zone)
        .format(AppDateFormats.current().dateTime)
    val durationSec = ((session.session.endedAt ?: session.session.dateMs) - session.session.dateMs) / 1000L

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = FlowtimerSpacing.lg,
            end = FlowtimerSpacing.lg,
            top = FlowtimerSpacing.md,
            bottom = FlowtimerSpacing.xxl,
        ),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        painter = painterResource(R.drawable.ic_back),
                        contentDescription = stringResource(R.string.back),
                        tint = FlowtimerColors.TextPrimary,
                    )
                }
                Spacer(Modifier.width(FlowtimerSpacing.sm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.session.name,
                        style = FlowtimerTypography.heading,
                        color = FlowtimerColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = started,
                        style = FlowtimerTypography.caption,
                        color = FlowtimerColors.TextSecondary,
                    )
                }
            }
            Spacer(Modifier.height(FlowtimerSpacing.md))
        }

        // V4 §3.4: this screen is where a lifter decides what to do next, and it
        // used to allow nothing but Back. Repeating the workout needs no new
        // data path — the exercise ids and their order are right there in the
        // set list.
        item {
            RepeatButton(
                sets = session.sets,
                muscleById = muscleById,
                onRepeat = { items ->
                    onRepeat(items, session.session.name.ifBlank { FREE_TRAINING })
                },
            )
            Spacer(Modifier.height(FlowtimerSpacing.md))
        }

        item {
            FlowtimerCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(
                    horizontal = FlowtimerSpacing.xl,
                    vertical = FlowtimerSpacing.lg,
                ),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.md)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        StatCell(stringResource(R.string.summary_duration), fmtClock(durationSec.toInt()))
                        StatCell(stringResource(R.string.summary_sets), session.session.totalSets.toString())
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        StatCell(stringResource(R.string.session_volume), fmtVol(session.session.volumeKg))
                        StatCell(stringResource(R.string.history_detail_prs), session.session.prs.toString())
                    }
                }
            }
            Spacer(Modifier.height(FlowtimerSpacing.lg))
        }

        // V4 §3.4: PR history. The session row itself only carries a PR count;
        // "by how much" is the number that tells a lifter whether the day was
        // actually progress, and both sides of it are already in the DB.
        if (prRows.isNotEmpty()) {
            item {
                PrHistoryCard(prRows)
                Spacer(Modifier.height(FlowtimerSpacing.lg))
            }
        }

        // V4 §3.4: the session note. Written after the workout, so it lives on
        // the detail screen and not in the live session stage.
        item {
            SessionNoteField(
                sessionId = sessionId,
                storedNote = session.session.note,
                onPersist = { text ->
                    scope.launch { app.database.sessionDao().updateNote(sessionId, text) }
                },
            )
            Spacer(Modifier.height(FlowtimerSpacing.lg))
        }

        if (session.sets.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.history_detail_empty),
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.TextSecondary,
                )
            }
        }

        items(session.sets, key = { it.rowId }) { set ->
            SetRow(set)
        }
    }
}

/**
 * Rebuilds the plan of a past session from its set list: one entry per
 * exercise, in the order it was trained, with the number of sets actually
 * performed. Exercises that no longer exist are skipped — the session log is an
 * exercise-name snapshot, so a deleted exercise cannot be started again.
 */
@Composable
private fun RepeatButton(
    sets: List<SessionSetEntity>,
    muscleById: Map<String, String>,
    onRepeat: (List<SessionItem>) -> Unit,
) {
    val exercises = remember(sets, muscleById) { exercisesOf(sets, muscleById) }
    PrimaryButton(
        text = stringResource(R.string.history_detail_repeat),
        enabled = exercises.isNotEmpty(),
        onClick = { onRepeat(exercises) },
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * Set list -> starting order. Kept as a plain function so the mapping is
 * unit-testable without a device: it is the only piece of this screen with
 * logic in it.
 */
internal fun exercisesOf(
    sets: List<SessionSetEntity>,
    muscleById: Map<String, String> = emptyMap(),
): List<SessionItem> =
    sets.groupBy { it.exerciseId }
        .map { (exerciseId, group) ->
            // The set row snapshots the name but not the muscle group (the
            // stage only needs the name); the live muscle key comes from the
            // exercise table, and is simply absent for a deleted exercise.
            val first = group.minByOrNull { it.setIndex } ?: return@map null
            SessionItem(
                id = exerciseId,
                name = first.name.ifBlank { exerciseId },
                muscle = muscleById[exerciseId].orEmpty(),
                sets = group.size,
                reps = first.reps.toString(),
                suggestW = first.weightKg,
            )
        }
        .filterNotNull()
        .sortedBy { item -> sets.first { it.exerciseId == item.id }.setIndex }

/**
 * One exercise's comparison for this session.
 *
 * @property previous best set before this session, null when the exercise has
 *   never been trained with weight before
 * @property today best weighted set inside this session
 * @property isNewBest today beats [previous] (or there is nothing to beat)
 */
internal data class PrRow(
    val exerciseId: String,
    val name: String,
    val previous: Pair<Double, Int>?,
    val today: Pair<Double, Int>,
    val isNewBest: Boolean,
)

/**
 * Builds the PR-history rows: one per weighted exercise in the session, in the
 * order it was trained.
 *
 * Kept as a plain function so the comparison is unit-testable without a device
 * — it is the only logic on this screen. Unweighted sets are skipped: a
 * bodyweight set logs `0 kg`, and "0 kg → 0 kg" is noise, not progress.
 */
internal fun prHistoryOf(
    sets: List<SessionSetEntity>,
    bestsByExercise: Map<String, ExerciseBest>,
): List<PrRow> {
    val order = sets.groupBy { it.exerciseId }.mapValues { (_, group) ->
        group.minOf { it.setIndex }
    }
    return sets.asSequence()
        .filter { it.weightKg > 0 }
        .groupBy { it.exerciseId }
        .mapNotNull { (exerciseId, group) ->
            val today = group.maxWithOrNull(
                compareBy({ it.weightKg }, { it.reps }),
            ) ?: return@mapNotNull null
            val previous = bestsByExercise[exerciseId]
            PrRow(
                exerciseId = exerciseId,
                name = today.name.ifBlank { exerciseId },
                previous = previous?.let { it.weightKg to it.reps },
                today = today.weightKg to today.reps,
                isNewBest = previous == null ||
                    today.weightKg > previous.weightKg ||
                    (today.weightKg == previous.weightKg && today.reps > previous.reps),
            )
        }
        .sortedBy { order[it.exerciseId] ?: Int.MAX_VALUE }
        .toList()
}

@Composable
private fun PrHistoryCard(rows: List<PrRow>) {
    FlowtimerCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            horizontal = FlowtimerSpacing.xl,
            vertical = FlowtimerSpacing.lg,
        ),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.md)) {
            Text(
                text = stringResource(R.string.history_pr_history_title).uppercase(),
                style = FlowtimerTypography.label,
                color = FlowtimerColors.TextSecondary,
            )
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        // TODO-NOTHING-19: PR-history name is body (not dot) in the list spec.
                        text = row.name,
                        style = FlowtimerTypography.body,
                        color = FlowtimerColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(FlowtimerSpacing.sm))
                    Text(
                        text = stringResource(
                            R.string.history_pr_history_line,
                            row.previous?.let { weightRepsText(it.first, it.second) }
                                ?: stringResource(R.string.history_pr_history_first),
                            weightRepsText(row.today.first, row.today.second),
                        ),
                        // TODO-NOTHING-19: PR-history value is body (not dot) in the list spec.
                        style = FlowtimerTypography.body,
                        color = FlowtimerColors.TextPrimary,
                    )
                    if (row.isNewBest) {
                        Spacer(Modifier.width(FlowtimerSpacing.sm))
                        Badge(stringResource(R.string.history_pr_history_new))
                    }
                }
            }
        }
    }
}

/**
 * Free-text note for a finished session.
 *
 * The draft is local and written back debounced. The "saved" hint is not extra
 * state: it is simply `draft == storedNote`, and `storedNote` comes from the
 * reactive row — so the label appears exactly when the write has actually
 * landed, and never claims more than the database confirms.
 */
@Composable
private fun SessionNoteField(
    sessionId: String,
    storedNote: String,
    onPersist: (String) -> Unit,
) {
    // rememberSaveable, so a rotation does not throw away a half-typed note.
    var draft by rememberSaveable(sessionId) { mutableStateOf(storedNote) }
    LaunchedEffect(draft) {
        if (draft == storedNote) return@LaunchedEffect
        delay(NOTE_DEBOUNCE_MS)
        onPersist(draft)
    }
    val persisted = draft == storedNote

    FlowtimerCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            horizontal = FlowtimerSpacing.xl,
            vertical = FlowtimerSpacing.lg,
        ),
    ) {
        Column {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.history_note_label).uppercase(), style = FlowtimerTypography.label) },
                placeholder = { Text(stringResource(R.string.history_note_placeholder)) },
                supportingText = {
                    if (persisted && draft.isNotEmpty()) {
                        Text(stringResource(R.string.history_note_saved))
                    }
                },
                minLines = 2,
                maxLines = 5,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FlowtimerColors.TextSecondary,
                    unfocusedBorderColor = FlowtimerColors.Track,
                    focusedLabelColor = FlowtimerColors.TextSecondary,
                    unfocusedLabelColor = FlowtimerColors.TextSecondary,
                    cursorColor = FlowtimerColors.TextDisplay,
                    focusedTextColor = FlowtimerColors.TextPrimary,
                    unfocusedTextColor = FlowtimerColors.TextPrimary,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                ),
            )
        }
    }
}

@Composable
private fun SetRow(set: SessionSetEntity) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FlowtimerSpacing.md)
            .padding(vertical = FlowtimerSpacing.xs),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (set.name.isBlank()) {
                    stringResource(R.string.history_detail_unnamed_set, set.setIndex)
                } else {
                    set.name
                },
                // TODO-NOTHING-19: set name is body (not dot) in the list spec.
                style = FlowtimerTypography.body,
                color = FlowtimerColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(
                    R.string.history_detail_set_line,
                    set.setIndex,
                    set.restTargetSeconds,
                    set.restActualSeconds,
                    if (set.trigger == "SENSOR") {
                        stringResource(R.string.summary_trigger_sensor)
                    } else {
                        stringResource(R.string.summary_trigger_manual)
                    },
                ),
                style = FlowtimerTypography.caption,
                color = FlowtimerColors.TextSecondary,
            )
            // Counter provenance is a separate fact from the phone trigger
            // (plan §4.7); MANUAL rows get no extra label. The raw live
            // count (sensorReps) never replaces confirmed reps here.
            val provenanceTextRes =
                when (set.repSource) {
                    "SENSOR" -> R.string.rep_source_sensor
                    "SENSOR_CORRECTED" -> R.string.rep_source_corrected
                    "SENSOR_UNUSABLE" -> R.string.rep_source_unusable
                    else -> null
                }
            if (provenanceTextRes != null) {
                Text(
                    text = stringResource(provenanceTextRes),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.TextSecondary,
                )
            }
        }
        Spacer(Modifier.width(FlowtimerSpacing.sm))
        if (set.weightKg > 0) {
            Text(
                text = weightRepsText(set.weightKg, set.reps),
                // TODO-NOTHING-19: set value is body (not dot) in the list spec.
                style = FlowtimerTypography.body,
                color = FlowtimerColors.TextPrimary,
            )
        }
        if (set.isPr) {
            Spacer(Modifier.width(FlowtimerSpacing.sm))
            Badge(stringResource(R.string.history_detail_pr))
        }
        if (set.overtimeSeconds > 0) {
            Spacer(Modifier.width(FlowtimerSpacing.sm))
            Badge(stringResource(R.string.summary_overtime_badge, set.overtimeSeconds))
        }
    }
}

@Composable
private fun Badge(text: String) {
    Box(
        modifier = Modifier
            .background(FlowtimerColors.TextDisplay, CircleShape)
            .padding(horizontal = FlowtimerSpacing.md, vertical = FlowtimerSpacing.xs),
    ) {
        Text(
            text = text.uppercase(),
            style = FlowtimerTypography.label,
            color = if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary,
        )
    }
}

@Composable
private fun StatCell(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label.uppercase(),
            style = FlowtimerTypography.label,
            color = FlowtimerColors.TextSecondary,
        )
        Text(
            // TODO-NOTHING-19: stat value is body (not dot) in the list spec.
            text = value,
            style = FlowtimerTypography.bodyStrong,
            color = FlowtimerColors.TextPrimary,
        )
    }
}
