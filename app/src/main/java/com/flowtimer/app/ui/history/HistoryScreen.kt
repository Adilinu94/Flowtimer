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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.data.db.SessionWithSets
import com.flowtimer.app.ui.dashboard.DashboardSection
import com.flowtimer.app.ui.summary.SummaryScreen
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private val HISTORY_DATE = DateTimeFormatter.ofPattern("EEE, dd. MMM · HH:mm")

/**
 * Verlauf tab (07): dashboard header (weekly ring + stats) above the
 * session list. Tap opens the detail (reusing the SummaryScreen), the
 * trash icon deletes with confirmation. Empty state keeps the placeholder
 * copy from Phase 4.
 */
@Composable
fun HistoryScreen() {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    val viewModel: HistoryViewModel = viewModel {
        HistoryViewModel(app.timerPreferences, app.database.sessionDao())
    }
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val weeklyGoal by viewModel.weeklyGoal.collectAsStateWithLifecycle()

    var detailSessionId by remember { mutableStateOf<Long?>(null) }
    var deleteCandidate by remember { mutableStateOf<SessionWithSets?>(null) }

    val zone = remember { ZoneId.systemDefault() }

    if (detailSessionId != null) {
        val id = detailSessionId
        if (id != null) {
            SummaryScreen(sessionId = id, onDone = { detailSessionId = null })
            return
        }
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
                ) { Text(stringResource(R.string.history_delete_confirm)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { deleteCandidate = null },
                ) { Text(stringResource(R.string.history_delete_cancel)) }
            },
        )
    }

    if (sessions.isEmpty()) {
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
        item {
            Text(
                text = stringResource(R.string.history_list_header).uppercase(),
                style = FlowtimerTypography.smallLabel,
                color = FlowtimerColors.InkMuted,
                modifier = Modifier.padding(horizontal = FlowtimerSpacing.base),
            )
        }
        items(sessions, key = { it.session.id }) { entry ->
            SessionCard(
                entry = entry,
                zone = zone,
                onClick = { detailSessionId = entry.session.id },
                onDelete = { deleteCandidate = entry },
            )
        }
        item { Spacer(modifier = Modifier.height(FlowtimerSpacing.xl)) }
    }
}

@Composable
private fun SessionCard(
    entry: SessionWithSets,
    zone: ZoneId,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val started = Instant.ofEpochMilli(entry.session.startedAt).atZone(zone)
    val durationSec = ((entry.session.endedAt ?: entry.session.startedAt) - entry.session.startedAt) / 1000L
    val avgRest = entry.sets
        .filter { it.restTargetSeconds > 0 }
        .map { it.restActualSeconds }
        .takeIf { it.isNotEmpty() }
        ?.average()
        ?.roundToInt()
        ?: 0

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(FlowtimerColors.PureWhite.copy(alpha = 0.72f), FlowtimerRadius.card)
            .clickable(onClick = onClick)
            .padding(horizontal = FlowtimerSpacing.base, vertical = FlowtimerSpacing.md),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = started.format(HISTORY_DATE),
                style = FlowtimerTypography.bodyLarge,
                color = FlowtimerColors.Ink,
            )
            Text(
                text = stringResource(
                    R.string.history_card_line,
                    entry.sets.size,
                    formatDuration(durationSec),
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
                modifier = Modifier.size(22.dp),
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
            painter = painterResource(R.drawable.ic_tab_history),
            contentDescription = null,
            tint = FlowtimerColors.InkMuted,
            modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.height(FlowtimerSpacing.md))
        Text(
            text = stringResource(R.string.history_empty_title),
            style = FlowtimerTypography.h2,
            color = FlowtimerColors.Ink,
        )
        Spacer(modifier = Modifier.height(FlowtimerSpacing.sm))
        Text(
            text = stringResource(R.string.history_empty_body),
            style = FlowtimerTypography.body,
            color = FlowtimerColors.InkMuted,
        )
    }
}

private fun formatDuration(seconds: Long): String {
    val minutes = TimeUnit.SECONDS.toMinutes(seconds)
    val secs = seconds - TimeUnit.MINUTES.toSeconds(minutes)
    return "%d:%02d".format(minutes, secs)
}
