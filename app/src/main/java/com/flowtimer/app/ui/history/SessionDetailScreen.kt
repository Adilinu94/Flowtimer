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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.data.db.SessionWithSets
import com.flowtimer.app.domain.fmtClock
import com.flowtimer.app.domain.fmtVol
import com.flowtimer.app.domain.fmtW
import com.flowtimer.app.entity.SessionSetEntity
import com.flowtimer.app.ui.components.FlowtimerCard
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DETAIL_DATE = DateTimeFormatter.ofPattern("EEE, dd. MMM yyyy · HH:mm")

/**
 * Session detail on the new training model (Phase 14): headline stats
 * (duration, sets, volume, PRs) plus one row per set with exercise name,
 * weight × reps, rest timing, trigger and PR badge.
 *
 * The set list is lazy: a long session used to compose every row (each with up
 * to four badges) up front inside a scrolling Column.
 */
@Composable
fun SessionDetailScreen(sessionId: String, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    var data by remember { mutableStateOf<SessionWithSets?>(null) }
    LaunchedEffect(sessionId) {
        data = app.database.sessionDao().sessionWithSets(sessionId)
    }
    val session = data ?: return // still loading — blank frame

    val zone = remember { ZoneId.systemDefault() }
    val started = Instant.ofEpochMilli(session.session.dateMs).atZone(zone).format(DETAIL_DATE)
    val durationSec = ((session.session.endedAt ?: session.session.dateMs) - session.session.dateMs) / 1000L

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = FlowtimerSpacing.lg,
            end = FlowtimerSpacing.lg,
            top = FlowtimerSpacing.base,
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
                        style = FlowtimerTypography.h2,
                        color = FlowtimerColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = started,
                        style = FlowtimerTypography.caption,
                        color = FlowtimerColors.InkMuted,
                    )
                }
            }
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

        if (session.sets.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.history_detail_empty),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.InkMuted,
                )
            }
        }

        items(session.sets, key = { it.rowId }) { set ->
            SetRow(set)
        }
    }
}

@Composable
private fun SetRow(set: SessionSetEntity) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FlowtimerSpacing.base)
            .padding(vertical = FlowtimerSpacing.xs),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (set.name.isBlank()) {
                    stringResource(R.string.history_detail_unnamed_set, set.setIndex)
                } else {
                    set.name
                },
                style = FlowtimerTypography.bodyLarge,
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
                color = FlowtimerColors.InkMuted,
            )
        }
        Spacer(Modifier.width(FlowtimerSpacing.sm))
        if (set.weightKg > 0) {
            Text(
                text = "${fmtW(set.weightKg)} kg × ${set.reps}",
                style = FlowtimerTypography.bodyLarge,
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
            .background(FlowtimerColors.AccentLime, CircleShape)
            .padding(horizontal = FlowtimerSpacing.base, vertical = FlowtimerSpacing.xs),
    ) {
        Text(
            text = text,
            style = FlowtimerTypography.caption.copy(fontWeight = FontWeight.Bold),
            // Lime is identical in both schemes, so its content stays dark.
            color = FlowtimerColors.OnPrimary,
        )
    }
}

@Composable
private fun StatCell(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = FlowtimerTypography.smallLabel,
            color = FlowtimerColors.InkMuted,
        )
        Text(
            text = value,
            style = FlowtimerTypography.h2,
            color = FlowtimerColors.TextPrimary,
        )
    }
}
