package com.flowtimer.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.data.db.SessionWithSets
import com.flowtimer.app.data.recording.SessionRecorder
import com.flowtimer.app.domain.AppDateFormats
import com.flowtimer.app.domain.SessionItem
import com.flowtimer.app.domain.fmtClock
import com.flowtimer.app.domain.fmtW
import com.flowtimer.app.domain.targetPct
import com.flowtimer.app.ui.dashboard.DashboardSection
import com.flowtimer.app.ui.components.FlowtimerCard
import com.flowtimer.app.ui.components.muscleLabel
import com.flowtimer.app.ui.components.weightRepsText
import com.flowtimer.app.ui.theme.FlowtimerAlpha
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerMotion
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt



/**
 * Verlauf tab (07, extended in Phase 14): dashboard header (weekly ring +
 * stats), the personal-best list, the target progress, then the session
 * history. Tap a session opens the new-model detail; the trash icons delete
 * with confirmation.
 */
@Composable
fun HistoryScreen(
    onStartSession: (List<SessionItem>, String) -> Unit = { _, _ -> },
) {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    val viewModel: HistoryViewModel = viewModel {
        HistoryViewModel(app.timerPreferences, app.database)
    }
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val listState by viewModel.listState.collectAsStateWithLifecycle()
    val weeklyGoal by viewModel.weeklyGoal.collectAsStateWithLifecycle()
    val prs by viewModel.prs.collectAsStateWithLifecycle()
    val targets by viewModel.targets.collectAsStateWithLifecycle()
    val dashboard by viewModel.dashboard.collectAsStateWithLifecycle()

    var detailSessionId by remember { mutableStateOf<String?>(null) }
    var deleteCandidate by remember { mutableStateOf<SessionWithSets?>(null) }
    var deleteTargetCandidate by remember { mutableStateOf<TargetEntry?>(null) }
    var query by remember { mutableStateOf("") }
    var period by remember { mutableStateOf(HistoryPeriod.All) }

    val zone = remember { ZoneId.systemDefault() }

    val detailId = detailSessionId
    if (detailId != null) {
        SessionDetailScreen(
            sessionId = detailId,
            onBack = { detailSessionId = null },
            onRepeat = { items, name ->
                // Leave the detail route before the stage opens; otherwise the
                // history screen would still be the top route behind it.
                detailSessionId = null
                onStartSession(items, name)
            },
        )
        return
    }

    deleteCandidate?.let { candidate ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = FlowtimerColors.SurfaceRaised,
            title = {
                Text(
                    stringResource(R.string.history_delete_title),
                    style = FlowtimerTypography.heading,
                    color = FlowtimerColors.TextPrimary,
                )
            },
            text = {
                Text(
                    stringResource(R.string.history_delete_body),
                    style = FlowtimerTypography.body,
                    color = FlowtimerColors.TextSecondary,
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        viewModel.deleteSession(candidate.session.id)
                        deleteCandidate = null
                    },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = FlowtimerColors.TextPrimary,
                    ),
                ) { Text(stringResource(R.string.history_delete_confirm).uppercase(), style = FlowtimerTypography.action) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { deleteCandidate = null },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = FlowtimerColors.TextSecondary,
                    ),
                ) { Text(stringResource(R.string.history_delete_cancel).uppercase(), style = FlowtimerTypography.action) }
            },
        )
    }

    deleteTargetCandidate?.let { candidate ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { deleteTargetCandidate = null },
            containerColor = FlowtimerColors.SurfaceRaised,
            title = {
                Text(
                    stringResource(R.string.target_delete_title),
                    style = FlowtimerTypography.heading,
                    color = FlowtimerColors.TextPrimary,
                )
            },
            text = {
                Text(
                    stringResource(R.string.target_delete_body, candidate.name),
                    style = FlowtimerTypography.body,
                    color = FlowtimerColors.TextSecondary,
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        viewModel.deleteTarget(candidate.target.id)
                        deleteTargetCandidate = null
                    },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = FlowtimerColors.TextPrimary,
                    ),
                ) { Text(stringResource(R.string.history_delete_confirm).uppercase(), style = FlowtimerTypography.action) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { deleteTargetCandidate = null },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = FlowtimerColors.TextSecondary,
                    ),
                ) { Text(stringResource(R.string.history_delete_cancel).uppercase(), style = FlowtimerTypography.action) }
            },
        )
    }

    if (sessions.isEmpty() && prs.isEmpty() && targets.isEmpty()) {
        EmptyHistory()
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Dashboard + PRs + targets scroll with the list, but the search and
        // filter row sits above it so it stays reachable once the history is
        // long (V4 §3.3).
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = FlowtimerSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.md),
        ) {
            item {
                DashboardSection(
                    data = dashboard,
                    weeklyGoal = weeklyGoal,
                    onWeeklyGoalSelected = viewModel::setWeeklyGoal,
                    modifier = Modifier.padding(top = FlowtimerSpacing.md, bottom = FlowtimerSpacing.md),
                )
            }

            if (prs.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.history_pr_header)) }
                items(prs, key = { it.exerciseId }) { entry ->
                    PrCard(entry = entry, zone = zone)
                }
            }

            if (targets.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.history_targets_header)) }
                items(targets, key = { it.target.id }) { entry ->
                    TargetCard(entry = entry, onDelete = { deleteTargetCandidate = entry })
                }
            }

            if (sessions.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.history_list_header)) }
                item {
                    HistoryFilterBar(
                        query = query,
                        onQueryChange = {
                            query = it
                            viewModel.setQuery(it)
                        },
                        period = period,
                        onPeriodChange = {
                            period = it
                            viewModel.setPeriod(it)
                        },
                    )
                }

                if (listState.matched == 0) {
                    item { NoMatches() }
                }

                // Sticky month headers: the aggregation the list needs already
                // existed, it was just never surfaced as structure.
                listState.groups.forEach { group ->
                    stickyHeader(key = "month-${group.label}") {
                        MonthHeader(group.label)
                    }
                    items(group.sessions, key = { it.session.id }) { entry ->
                        SessionCard(
                            entry = entry,
                            zone = zone,
                            onClick = { detailSessionId = entry.session.id },
                            onLongPress = { deleteCandidate = entry },
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(FlowtimerSpacing.xl)) }
        }
    }
}

/**
 * Free-text search over workout and exercise names plus the time window
 * (V4 §3.3). Both feed [HistoryViewModel.listState], so the filtering happens
 * once per change off the main thread instead of per recomposition.
 */
@Composable
private fun HistoryFilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    period: HistoryPeriod,
    onPeriodChange: (HistoryPeriod) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(FlowtimerColors.Surface, FlowtimerRadius.pill)
                .border(1.dp, FlowtimerColors.Border, FlowtimerRadius.pill)
                .padding(horizontal = FlowtimerSpacing.md, vertical = FlowtimerSpacing.md),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    tint = FlowtimerColors.TextSecondary,
                    modifier = Modifier.size(FlowtimerSize.iconSm),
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
                                text = stringResource(R.string.history_search_hint),
                                style = FlowtimerTypography.body,
                                color = FlowtimerColors.TextSecondary,
                            )
                        }
                        inner()
                    },
                )
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(FlowtimerSize.touchTarget),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.history_search_clear),
                            tint = FlowtimerColors.TextSecondary,
                            modifier = Modifier.size(FlowtimerSize.iconSm),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
        ) {
            HistoryPeriod.entries.forEach { option ->
                PeriodChip(
                    label = stringResource(option.labelRes()),
                    selected = option == period,
                    onClick = { onPeriodChange(option) },
                )
            }
        }
    }
}

private fun HistoryPeriod.labelRes(): Int = when (this) {
    HistoryPeriod.ThirtyDays -> R.string.history_period_30_days
    HistoryPeriod.ThreeMonths -> R.string.history_period_3_months
    HistoryPeriod.OneYear -> R.string.history_period_year
    HistoryPeriod.All -> R.string.history_period_all
}

@Composable
private fun PeriodChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label.uppercase(),
        style = FlowtimerTypography.label,
        color = if (selected) {
            if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary
        } else FlowtimerColors.TextPrimary,
        modifier = Modifier
            .clip(FlowtimerRadius.pill)
            .background(
                if (selected) FlowtimerColors.TextDisplay else FlowtimerColors.Surface,
            )
            .border(1.dp, FlowtimerColors.Border, FlowtimerRadius.pill)
            .clickable(onClick = onClick)
            // 48 dp minimum: the chips were 32 dp of text with a pill around
            // them, below the accessibility floor.
            .heightIn(min = FlowtimerSize.touchTarget)
            .padding(horizontal = FlowtimerSpacing.md, vertical = FlowtimerSpacing.sm),
    )
}

/** Month headline of a session group; sticks while its month is on screen. */
@Composable
private fun MonthHeader(label: String) {
    Text(
        text = label.uppercase(),
        style = FlowtimerTypography.label,
        color = FlowtimerColors.TextSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .background(FlowtimerColors.ScaffoldBackground)
            .padding(vertical = FlowtimerSpacing.sm),
    )
}

@Composable
private fun NoMatches() {
    Text(
        text = stringResource(R.string.history_no_matches),
        style = FlowtimerTypography.body,
        color = FlowtimerColors.TextSecondary,
        modifier = Modifier.fillMaxWidth().padding(FlowtimerSpacing.md),
    )
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = FlowtimerTypography.bodyStrong,
        color = FlowtimerColors.TextPrimary,
        modifier = Modifier.padding(horizontal = FlowtimerSpacing.md),
    )
}

@Composable
private fun PrCard(entry: PrEntry, zone: ZoneId) {
    val date = Instant.ofEpochMilli(entry.best.dateMs).atZone(zone)
        .format(AppDateFormats.current().shortDate)
    FlowtimerCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            horizontal = FlowtimerSpacing.md,
            vertical = FlowtimerSpacing.md,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    // TODO-NOTHING-19: exercise name is body (not dot) in the list spec.
                    text = entry.name,
                    style = FlowtimerTypography.bodyStrong,
                    color = FlowtimerColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.history_pr_sub, muscleLabel(entry.muscle), date),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.TextSecondary,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    // TODO-NOTHING-19: PR value is body (not dot) in the list spec.
                    text = weightRepsText(entry.best.weightKg, entry.best.reps),
                    style = FlowtimerTypography.bodyStrong,
                    color = FlowtimerColors.TextPrimary,
                )
                Text(
                    text = stringResource(R.string.exercise_e1rm, entry.best.e1rm),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun TargetCard(entry: TargetEntry, onDelete: () -> Unit) {
    val t = entry.target
    val pct = targetPct(entry.currentKg, t.startKg, t.targetKg)
    // Animated so the bar behaves like every other progress element in the app.
    val animatedPct by animateFloatAsState(
        targetValue = pct.toFloat(),
        animationSpec = FlowtimerMotion.smooth(),
        label = "target-progress",
    )
    FlowtimerCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = FlowtimerSpacing.md,
            end = FlowtimerSpacing.sm,
            top = FlowtimerSpacing.md,
            bottom = FlowtimerSpacing.md,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    // TODO-NOTHING-19: target name is body (not dot) in the list spec.
                    text = entry.name,
                    style = FlowtimerTypography.bodyStrong,
                    color = FlowtimerColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.history_target_progress,
                        fmtW(entry.currentKg),
                        fmtW(t.targetKg),
                        t.targetReps,
                    ),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.TextSecondary,
                )
                Spacer(Modifier.height(FlowtimerSpacing.sm))
                LinearProgressIndicator(
                    progress = { animatedPct },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = FlowtimerColors.TextDisplay,
                    trackColor = FlowtimerColors.Track.copy(alpha = FlowtimerAlpha.Muted),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.history_target_delete),
                    tint = FlowtimerColors.TextSecondary,
                    modifier = Modifier.size(FlowtimerSize.iconMd),
                )
            }
        }
    }
}

@Composable
private fun SessionCard(
    entry: SessionWithSets,
    zone: ZoneId,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val deleteActionLabel = stringResource(R.string.history_delete)
    val deleteActionLabelTip = stringResource(R.string.history_delete_hint)
    val started = Instant.ofEpochMilli(entry.session.dateMs).atZone(zone)
    val durationSec = ((entry.session.endedAt ?: entry.session.dateMs) - entry.session.dateMs) / 1000L
    val avgRest = entry.sets
        .filter { it.restTargetSeconds > 0 }
        .map { it.restActualSeconds }
        .takeIf { it.isNotEmpty() }
        ?.average()
        ?.roundToInt()
        ?: 0

    // V4 §3.3: the delete button used to sit inside this card, i.e. the only
    // irreversible action of the screen was directly next to the surface the
    // thumb aims at anyway. It is now a long press, which reveals the same
    // confirmation dialog from a gesture nobody performs by accident.
    FlowtimerCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { onLongClick(label = deleteActionLabel) { onLongPress(); true } },
        onClick = onClick,
        onLongClick = onLongPress,
        contentPadding = PaddingValues(
            horizontal = FlowtimerSpacing.md,
            vertical = FlowtimerSpacing.md,
        ),
    ) {
        Column {
            Text(
                // TODO-NOTHING-19: session date is body (not dot) in the list spec.
                text = started.format(AppDateFormats.current().dateTime),
                style = FlowtimerTypography.bodyStrong,
                color = FlowtimerColors.TextPrimary,
            )
            Text(
                text = stringResource(
                    R.string.history_card_line,
                    pluralStringResource(R.plurals.history_set_count, entry.sets.size, entry.sets.size),
                    fmtClock(durationSec.toInt()),
                    avgRest,
                ),
                style = FlowtimerTypography.caption,
                color = FlowtimerColors.TextSecondary,
            )
            // A session that was interrupted (the app was killed, the phone
            // died) is stored as RECOVERED. Without this line it showed up as
            // "0 Sätze · 0:00" and read like a broken row.
            if (entry.session.status == SessionRecorder.STATUS_RECOVERED) {
                Text(
                    text = stringResource(R.string.history_card_recovered).uppercase(),
                    style = FlowtimerTypography.label,
                    color = FlowtimerColors.TextSecondary,
                )
            }
            Text(
                text = deleteActionLabelTip.uppercase(),
                style = FlowtimerTypography.label,
                color = FlowtimerColors.TextSecondary,
                modifier = Modifier.padding(top = FlowtimerSpacing.xs),
            )
        }
    }
}

@Composable
private fun EmptyHistory() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(FlowtimerSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_tab_progress),
            contentDescription = null,
            tint = FlowtimerColors.TextSecondary,
            modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.height(FlowtimerSpacing.md))
        Text(
            text = stringResource(R.string.history_empty_title),
            style = FlowtimerTypography.heading,
            color = FlowtimerColors.TextPrimary,
        )
        Spacer(modifier = Modifier.height(FlowtimerSpacing.sm))
        Text(
            text = stringResource(R.string.history_empty_body),
            style = FlowtimerTypography.body,
            color = FlowtimerColors.TextSecondary,
        )
    }
}
