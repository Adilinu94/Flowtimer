package com.flowtimer.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.data.db.SessionWithSets
import com.flowtimer.app.domain.fmtClock
import com.flowtimer.app.domain.fmtW
import com.flowtimer.app.domain.targetPct
import com.flowtimer.app.ui.dashboard.DashboardSection
import com.flowtimer.app.ui.components.FlowtimerCard
import com.flowtimer.app.ui.theme.FlowtimerAlpha
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerMotion
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val HISTORY_DATE = DateTimeFormatter.ofPattern("EEE, dd. MMM · HH:mm")
private val PR_DATE = DateTimeFormatter.ofPattern("dd. MMM yyyy")

/**
 * Verlauf tab (07, extended in Phase 14): dashboard header (weekly ring +
 * stats), the personal-best list, the target progress, then the session
 * history. Tap a session opens the new-model detail; the trash icons delete
 * with confirmation.
 */
@Composable
fun HistoryScreen() {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    val viewModel: HistoryViewModel = viewModel {
        HistoryViewModel(app.timerPreferences, app.database)
    }
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val weeklyGoal by viewModel.weeklyGoal.collectAsStateWithLifecycle()
    val prs by viewModel.prs.collectAsStateWithLifecycle()
    val targets by viewModel.targets.collectAsStateWithLifecycle()

    var detailSessionId by remember { mutableStateOf<String?>(null) }
    var deleteCandidate by remember { mutableStateOf<SessionWithSets?>(null) }
    var deleteTargetCandidate by remember { mutableStateOf<TargetEntry?>(null) }

    val zone = remember { ZoneId.systemDefault() }

    val detailId = detailSessionId
    if (detailId != null) {
        SessionDetailScreen(sessionId = detailId, onBack = { detailSessionId = null })
        return
    }

    deleteCandidate?.let { candidate ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text(stringResource(R.string.history_delete_title)) },
            text = { Text(stringResource(R.string.history_delete_body)) },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        viewModel.deleteSession(candidate.session.id)
                        deleteCandidate = null
                    },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = FlowtimerColors.TextPrimary,
                    ),
                ) { Text(stringResource(R.string.history_delete_confirm)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { deleteCandidate = null },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = FlowtimerColors.InkMuted,
                    ),
                ) { Text(stringResource(R.string.history_delete_cancel)) }
            },
        )
    }

    deleteTargetCandidate?.let { candidate ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { deleteTargetCandidate = null },
            title = { Text(stringResource(R.string.target_delete_title)) },
            text = { Text(stringResource(R.string.target_delete_body, candidate.name)) },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        viewModel.deleteTarget(candidate.target.id)
                        deleteTargetCandidate = null
                    },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = FlowtimerColors.TextPrimary,
                    ),
                ) { Text(stringResource(R.string.history_delete_confirm)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { deleteTargetCandidate = null },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = FlowtimerColors.InkMuted,
                    ),
                ) { Text(stringResource(R.string.history_delete_cancel)) }
            },
        )
    }

    if (sessions.isEmpty() && prs.isEmpty() && targets.isEmpty()) {
        EmptyHistory()
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = FlowtimerSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.md),
    ) {
        item {
            DashboardSection(
                sessions = sessions,
                weeklyGoal = weeklyGoal,
                onWeeklyGoalSelected = viewModel::setWeeklyGoal,
                modifier = Modifier.padding(top = FlowtimerSpacing.base, bottom = FlowtimerSpacing.md),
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
            items(sessions, key = { it.session.id }) { entry ->
                SessionCard(
                    entry = entry,
                    zone = zone,
                    onClick = { detailSessionId = entry.session.id },
                    onDelete = { deleteCandidate = entry },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(FlowtimerSpacing.xl)) }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = FlowtimerTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
        color = FlowtimerColors.TextPrimary,
        modifier = Modifier.padding(horizontal = FlowtimerSpacing.base),
    )
}

@Composable
private fun PrCard(entry: PrEntry, zone: ZoneId) {
    val date = Instant.ofEpochMilli(entry.best.dateMs).atZone(zone).format(PR_DATE)
    FlowtimerCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            horizontal = FlowtimerSpacing.base,
            vertical = FlowtimerSpacing.md,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = FlowtimerTypography.bodyLarge,
                    color = FlowtimerColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.history_pr_sub, entry.muscle, date),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.InkMuted,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${fmtW(entry.best.weightKg)} kg × ${entry.best.reps}",
                    style = FlowtimerTypography.bodyLarge,
                    color = FlowtimerColors.TextPrimary,
                )
                Text(
                    text = stringResource(R.string.exercise_e1rm, entry.best.e1rm),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.InkMuted,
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
            start = FlowtimerSpacing.base,
            end = FlowtimerSpacing.sm,
            top = FlowtimerSpacing.md,
            bottom = FlowtimerSpacing.md,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = FlowtimerTypography.bodyLarge,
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
                    color = FlowtimerColors.InkMuted,
                )
                Spacer(Modifier.height(FlowtimerSpacing.sm))
                LinearProgressIndicator(
                    progress = { animatedPct },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = FlowtimerColors.AccentLime,
                    trackColor = FlowtimerColors.Track.copy(alpha = FlowtimerAlpha.Muted),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.history_target_delete),
                    tint = FlowtimerColors.InkMuted,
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
    onDelete: () -> Unit,
) {
    val started = Instant.ofEpochMilli(entry.session.dateMs).atZone(zone)
    val durationSec = ((entry.session.endedAt ?: entry.session.dateMs) - entry.session.dateMs) / 1000L
    val avgRest = entry.sets
        .filter { it.restTargetSeconds > 0 }
        .map { it.restActualSeconds }
        .takeIf { it.isNotEmpty() }
        ?.average()
        ?.roundToInt()
        ?: 0

    FlowtimerCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        contentPadding = PaddingValues(
            start = FlowtimerSpacing.base,
            end = FlowtimerSpacing.sm,
            top = FlowtimerSpacing.md,
            bottom = FlowtimerSpacing.md,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = started.format(HISTORY_DATE),
                    style = FlowtimerTypography.bodyLarge,
                    color = FlowtimerColors.TextPrimary,
                )
                Text(
                    text = stringResource(
                        R.string.history_card_line,
                        entry.sets.size,
                        fmtClock(durationSec.toInt()),
                        avgRest,
                    ),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.InkMuted,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.history_delete),
                    tint = FlowtimerColors.InkMuted,
                    modifier = Modifier.size(FlowtimerSize.iconMd),
                )
            }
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
            tint = FlowtimerColors.InkMuted,
            modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.height(FlowtimerSpacing.md))
        Text(
            text = stringResource(R.string.history_empty_title),
            style = FlowtimerTypography.h2,
            color = FlowtimerColors.TextPrimary,
        )
        Spacer(modifier = Modifier.height(FlowtimerSpacing.sm))
        Text(
            text = stringResource(R.string.history_empty_body),
            style = FlowtimerTypography.body,
            color = FlowtimerColors.InkMuted,
        )
    }
}

