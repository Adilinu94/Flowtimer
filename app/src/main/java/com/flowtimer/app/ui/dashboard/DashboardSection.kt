package com.flowtimer.app.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.flowtimer.app.R
import com.flowtimer.app.data.db.SessionWithSets
import com.flowtimer.app.domain.fmtClock
import com.flowtimer.app.domain.fmtDur
import com.flowtimer.app.domain.fmtVol
import com.flowtimer.app.ui.components.AnimatedCountUp
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.components.StatRow
import com.flowtimer.app.ui.components.WeekBars
import com.flowtimer.app.ui.components.WeekStrip
import com.flowtimer.app.ui.components.pressScale
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerDuration
import com.flowtimer.app.ui.theme.FlowtimerMotion
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Verlauf dashboard (V2.1 Teil F1): one hero card carrying the streak and the
 * weekly-goal ring, the week as a day strip, the metrics as count-up rows,
 * and the 8-week bar chart. All numbers derive client-side from the session
 * list — a gym history is small.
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
    val stats = remember(sessions, today) { Stats.from(sessions, zone, today) }
    val sessionDays = remember(sessions, zone) {
        sessions.map { Instant.ofEpochMilli(it.session.dateMs).atZone(zone).toLocalDate() }.toSet()
    }
    val bars = remember(sessions, zone, today) { WeekBars.from(sessions, zone, today) }
    var goalPickerOpen by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // --- 1. Hero: streak + weekly ring (F1) ---
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = FlowtimerRadius.card,
            surfaceAlpha = 0.72f,
        ) {
            Column(modifier = Modifier.padding(FlowtimerSpacing.lg)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StreakBlock(currentStreak = stats.currentStreak, bestStreak = stats.bestStreak)

                    // Weekly goal ring (DASH-01/02) — tap to edit the goal.
                    val ringA11y = stringResource(
                        R.string.dashboard_week_sessions_a11y,
                        stats.weekSessions,
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(120.dp)
                            .clickable { goalPickerOpen = !goalPickerOpen }
                            .clearAndSetSemantics { contentDescription = ringA11y },
                    ) {
                        WeeklyRingCanvas(
                            weekSessions = stats.weekSessions,
                            weeklyGoal = weeklyGoal,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${stats.weekSessions}/$weeklyGoal",
                                style = FlowtimerTypography.h2,
                                color = FlowtimerColors.Ink,
                            )
                            Text(
                                text = stringResource(R.string.dashboard_week_goal),
                                style = FlowtimerTypography.smallLabel,
                                color = FlowtimerColors.InkMuted,
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = goalPickerOpen,
                    enter = expandVertically(FlowtimerMotion.expressive()) +
                        fadeIn(tween(FlowtimerDuration.FadeIn)),
                    exit = shrinkVertically(FlowtimerMotion.press()) +
                        fadeOut(tween(FlowtimerDuration.FadeOut)),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
                        modifier = Modifier.padding(top = FlowtimerSpacing.md),
                    ) {
                        (1..7).forEach { goal ->
                            GoalPill(
                                goal = goal,
                                selected = goal == weeklyGoal,
                                onClick = {
                                    onWeeklyGoalSelected(goal)
                                    goalPickerOpen = false
                                },
                            )
                        }
                    }
                }
            }
        }

        // --- 2. Week strip (F1/D6) ---
        Spacer(modifier = Modifier.height(FlowtimerSpacing.md))
        WeekStrip(today = today, sessionDays = sessionDays)

        // --- 3. Metric rows (F1/D5) ---
        Spacer(modifier = Modifier.height(FlowtimerSpacing.lg))
        Column(
            verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FlowtimerSpacing.base),
        ) {
            StatRow(
                icon = R.drawable.ic_activity,
                label = stringResource(R.string.dashboard_row_workouts),
                value = stats.totalSessions,
            )
            StatRow(
                icon = R.drawable.ic_clock,
                label = stringResource(R.string.dashboard_row_avg_rest),
                value = stats.avgRestSec,
                format = ::fmtClock,
            )
            StatRow(
                icon = R.drawable.ic_trending_up,
                label = stringResource(R.string.dashboard_row_volume),
                value = stats.totalVolumeKg.toFloat(),
                format = { fmtVol(it.toDouble()) + " kg" },
            )
            StatRow(
                icon = R.drawable.ic_timer,
                label = stringResource(R.string.dashboard_row_avg_duration),
                value = stats.avgDurationSec,
                format = ::fmtDur,
            )
            StatRow(
                icon = R.drawable.ic_zap,
                label = stringResource(R.string.dashboard_row_overtime),
                value = stats.totalOvertimeSec,
                format = ::fmtDur,
            )
        }

        // --- 4. 8-week chart (F1/D6) ---
        Spacer(modifier = Modifier.height(FlowtimerSpacing.lg))
        Text(
            text = stringResource(R.string.dashboard_weeks_8).uppercase(),
            style = FlowtimerTypography.smallLabel,
            color = FlowtimerColors.InkMuted,
            modifier = Modifier
                .align(Alignment.Start)
                .padding(horizontal = FlowtimerSpacing.base),
        )
        Spacer(modifier = Modifier.height(FlowtimerSpacing.sm))
        WeekBars(bars = bars, today = today)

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
private fun StreakBlock(currentStreak: Int, bestStreak: Int) {
    val streakA11y = stringResource(
        R.string.dashboard_streak_a11y,
        currentStreak,
        bestStreak,
    )
    val unit = stringResource(
        if (currentStreak == 1) R.string.dashboard_streak_day else R.string.dashboard_streak_days,
    )
    Column(
        modifier = Modifier.clearAndSetSemantics { contentDescription = streakA11y },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_flame),
                contentDescription = null,
                tint = FlowtimerColors.Ink,
                modifier = Modifier.size(24.dp),
            )
            Row(verticalAlignment = Alignment.Bottom) {
                AnimatedCountUp(
                    value = currentStreak,
                    style = FlowtimerTypography.h1,
                    color = FlowtimerColors.Ink,
                )
                Text(
                    text = unit,
                    style = FlowtimerTypography.bodyLarge,
                    color = FlowtimerColors.InkMuted,
                    modifier = Modifier
                        .padding(start = 6.dp, bottom = 5.dp),
                )
            }
        }
        Text(
            text = stringResource(R.string.dashboard_best_streak, bestStreak),
            style = FlowtimerTypography.caption,
            color = FlowtimerColors.InkMuted,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun WeeklyRingCanvas(weekSessions: Int, weeklyGoal: Int, modifier: Modifier = Modifier) {
    val progress = (weekSessions.toFloat() / weeklyGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val ringTrack = FlowtimerColors.BlueGrey.copy(alpha = 0.40f)
    val ringAccent = FlowtimerColors.AccentLime
    Canvas(modifier = modifier) {
        val stroke = 12.dp.toPx()
        val inset = stroke / 2
        val arcSize = Size(size.width - stroke, size.height - stroke)
        drawArc(
            color = ringTrack,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        if (progress > 0f) {
            drawArc(
                color = ringAccent,
                startAngle = -90f,
                sweepAngle = progress * 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
private fun GoalPill(goal: Int, selected: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .pressScale(interaction)
            .background(
                if (selected) FlowtimerColors.AccentLime else FlowtimerColors.BlueWhiteDeep,
                FlowtimerRadius.pill,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Text(
            text = goal.toString(),
            style = FlowtimerTypography.bodyLarge,
            color = FlowtimerColors.Ink,
        )
    }
}

/** Pure derived numbers for the metric rows (unit-testable by construction). */
data class Stats(
    val weekSessions: Int,
    val totalSessions: Int,
    val avgRestSec: Int,
    val totalOvertimeSec: Int,
    val currentStreak: Int,
    val bestStreak: Int,
    val totalVolumeKg: Double,
    val avgDurationSec: Int,
) {
    companion object {
        fun from(sessions: List<SessionWithSets>, zone: ZoneId, today: LocalDate): Stats {
            val weekStart = today.with(DayOfWeek.MONDAY)
            val weekSessions = sessions.count {
                Instant.ofEpochMilli(it.session.dateMs).atZone(zone).toLocalDate() >= weekStart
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
            val totalVolumeKg = sessions.sumOf { it.session.volumeKg }
            val avgDurationSec = sessions
                .map { it.session.durationSec }
                .filter { it > 0 }
                .takeIf { it.isNotEmpty() }
                ?.average()
                ?.roundToInt()
                ?: 0

            // A valid session has >= 2 sets; streaks are local calendar days
            // with no grace days — the current streak must include today.
            val validDates = sessions
                .filter { it.sets.size >= 2 }
                .map { Instant.ofEpochMilli(it.session.dateMs).atZone(zone).toLocalDate() }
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
                totalVolumeKg = totalVolumeKg,
                avgDurationSec = avgDurationSec,
            )
        }
    }
}
