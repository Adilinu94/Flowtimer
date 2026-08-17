package com.flowtimer.app.ui.dashboard

import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flowtimer.app.R
import com.flowtimer.app.data.db.SessionWithSets
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Dashboard header of the Verlauf tab (07-02): the weekly goal ring with
 * inline goal picker (tap the ring) and the stat cards. All numbers are
 * derived client-side from the session list — a gym history is small.
 */
@Composable
fun DashboardSection(
    sessions: List<SessionWithSets>,
    weeklyGoal: Int,
    onWeeklyGoalSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val stats = remember(sessions) { Stats.from(sessions, zone, today) }
    var goalPickerOpen by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // --- Weekly goal ring (DASH-01/DASH-02) ---
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(150.dp)
                .clickable { goalPickerOpen = !goalPickerOpen },
        ) {
            val progress = (stats.weekSessions.toFloat() / weeklyGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 16.dp.toPx()
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(
                    color = FlowtimerColors.BlueGrey,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                if (progress > 0f) {
                    drawArc(
                        color = FlowtimerColors.AccentLime,
                        startAngle = -90f,
                        sweepAngle = progress * 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${stats.weekSessions}/$weeklyGoal",
                    style = FlowtimerTypography.h2,
                    color = FlowtimerColors.Ink,
                )
                Text(
                    text = stringResource(R.string.dashboard_week_goal),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.InkMuted,
                )
            }
        }

        if (goalPickerOpen) {
            Spacer(modifier = Modifier.height(FlowtimerSpacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm)) {
                (1..7).forEach { goal ->
                    val selected = goal == weeklyGoal
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                if (selected) FlowtimerColors.AccentLime else FlowtimerColors.BlueWhiteDeep,
                                FlowtimerRadius.pill,
                            )
                            .clickable {
                                onWeeklyGoalSelected(goal)
                                goalPickerOpen = false
                            },
                    ) {
                        Text(
                            text = goal.toString(),
                            style = FlowtimerTypography.bodyLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = FlowtimerColors.Ink,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.lg))

        // --- Stat cards (DASH-03) on a white glass surface (UAT: replaces
        // the former black ink card so the Verlauf tab stays light) ---
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = FlowtimerRadius.card,
            surfaceAlpha = 0.72f,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FlowtimerSpacing.lg),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StatCell(stringResource(R.string.dashboard_total_sessions), stats.totalSessions.toString())
                    StatCell(
                        stringResource(R.string.summary_avg_rest),
                        stringResource(R.string.summary_seconds_short, stats.avgRestSec),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FlowtimerSpacing.lg)
                        .padding(bottom = FlowtimerSpacing.lg),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StatCell(
                        stringResource(R.string.summary_overtime),
                        stringResource(R.string.summary_seconds_short, stats.totalOvertimeSec),
                    )
                    StatCell(
                        stringResource(R.string.dashboard_streak),
                        "${stats.currentStreak}/${stats.bestStreak}",
                    )
                }
            }
        }

        if (sessions.isEmpty()) {
            Spacer(modifier = Modifier.height(FlowtimerSpacing.md))
            Text(
                text = stringResource(R.string.dashboard_empty_stats),
                style = FlowtimerTypography.caption,
                color = FlowtimerColors.InkMuted,
            )
        }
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
            color = FlowtimerColors.Ink,
        )
    }
}

/** Pure derived numbers for DASH-03 (unit-testable by construction). */
data class Stats(
    val weekSessions: Int,
    val totalSessions: Int,
    val avgRestSec: Int,
    val totalOvertimeSec: Int,
    val currentStreak: Int,
    val bestStreak: Int,
) {
    companion object {
        fun from(sessions: List<SessionWithSets>, zone: ZoneId, today: LocalDate): Stats {
            val weekStart = today.with(DayOfWeek.MONDAY)
            val weekSessions = sessions.count {
                Instant.ofEpochMilli(it.session.startedAt).atZone(zone).toLocalDate() >= weekStart
            }
            val totalOvertime = sessions.sumOf { s -> s.sets.sumOf { it.overtimeSeconds } }
            val avgRest = sessions
                .flatMap { it.sets }
                .filter { it.restTargetSeconds > 0 }
                .map { it.restActualSeconds }
                .takeIf { it.isNotEmpty() }
                ?.average()
                ?.roundToInt()
                ?: 0

            // DASH-03: a valid session has >= 2 sets; streaks are local
            // calendar days with no grace days — the current streak must
            // include today.
            val validDates = sessions
                .filter { it.sets.size >= 2 }
                .map { Instant.ofEpochMilli(it.session.startedAt).atZone(zone).toLocalDate() }
                .toSortedSet()

            var current = 0
            if (validDates.contains(today)) {
                var day = today
                while (validDates.contains(day)) {
                    current++
                    day = day.minusDays(1)
                }
            }

            var best = 0
            var run = 0
            var previous: LocalDate? = null
            for (day in validDates) {
                run = if (previous != null && day == previous.plusDays(1)) run + 1 else 1
                if (run > best) best = run
                previous = day
            }

            return Stats(
                weekSessions = weekSessions,
                totalSessions = sessions.size,
                avgRestSec = avgRest,
                totalOvertimeSec = totalOvertime,
                currentStreak = current,
                bestStreak = best,
            )
        }
    }
}
