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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flowtimer.app.R
import com.flowtimer.app.data.db.SessionWithSets
import com.flowtimer.app.domain.fmtClock
import com.flowtimer.app.domain.fmtDur
import com.flowtimer.app.domain.bestStreakCount
import com.flowtimer.app.domain.fmtVol
import com.flowtimer.app.domain.streakCount
import com.flowtimer.app.ui.components.AnimatedCountUp
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.components.StatRow
import com.flowtimer.app.ui.components.WeekBar
import com.flowtimer.app.ui.components.WeekBars
import com.flowtimer.app.ui.components.WeekStrip
import com.flowtimer.app.ui.components.pressScale
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerDuration
import com.flowtimer.app.ui.theme.FlowtimerMotion
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Everything the Verlauf dashboard renders. It used to be derived inside the
 * composable (`remember(sessions) { Stats.from(...) }` and friends), which ran
 * the week aggregation, the streak and the 8-week bucketing on the UI thread on
 * every recomposition that touched the session list. The view model now derives
 * it once per database emission on `Dispatchers.Default`.
 */
data class DashboardData(
    val today: LocalDate,
    val stats: Stats,
    val sessionDays: Set<LocalDate>,
    val bars: List<WeekBar>,
    val isEmpty: Boolean,
) {
    companion object {
        fun empty(): DashboardData {
            val today = LocalDate.now(ZoneId.systemDefault())
            return DashboardData(
                today = today,
                stats = Stats(
                    weekSessions = 0,
                    totalSessions = 0,
                    avgRestSec = 0,
                    totalOvertimeSec = 0,
                    currentStreak = 0,
                    bestStreak = 0,
                    totalVolumeKg = 0.0,
                    avgDurationSec = 0,
                ),
                sessionDays = emptySet(),
                bars = emptyList(),
                isEmpty = true,
            )
        }
    }
}

/**
 * Verlauf dashboard (V2.1 Teil F1): one hero card carrying the streak and the
 * weekly-goal ring, the week as a day strip, the metrics as count-up rows,
 * and the 8-week bar chart. All numbers arrive precomputed via [DashboardData].
 */
@Composable
fun DashboardSection(
    data: DashboardData,
    weeklyGoal: Int,
    onWeeklyGoalSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = data.today
    val stats = data.stats
    val sessionDays = data.sessionDays
    val bars = data.bars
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
                    val ringA11y = pluralStringResource(
                        R.plurals.dashboard_week_sessions_a11y,
                        stats.weekSessions,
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
                                // TODO-NOTHING-19: non-hero h1 (ring value) — Phase 19 assigns Grotesk.
                                style = FlowtimerTypography.displayMd,
                                color = FlowtimerColors.TextPrimary,
                            )
                            Text(
                                text = stringResource(R.string.dashboard_week_goal).uppercase(),
                                style = FlowtimerTypography.label,
                                color = FlowtimerColors.TextSecondary,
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
                        modifier = Modifier
                            .padding(top = FlowtimerSpacing.md)
                            // Seven 48 dp targets need ~380 dp: on a compact
                            // phone the row scrolls instead of shrinking the
                            // targets below the accessibility floor.
                            .horizontalScroll(rememberScrollState()),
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
                .padding(horizontal = FlowtimerSpacing.md),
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
            style = FlowtimerTypography.label,
            color = FlowtimerColors.TextSecondary,
            modifier = Modifier
                .align(Alignment.Start)
                .padding(horizontal = FlowtimerSpacing.md),
        )
        Spacer(modifier = Modifier.height(FlowtimerSpacing.sm))
        WeekBars(bars = bars, today = today)

        if (data.isEmpty) {
            Spacer(modifier = Modifier.height(FlowtimerSpacing.md))
            Text(
                text = stringResource(R.string.dashboard_empty_stats),
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun StreakBlock(currentStreak: Int, bestStreak: Int) {
    // Two counts in one sentence: the template takes the two finished plural
    // strings, so "1 Tage" can no longer be announced (V4 §2.4).
    val streakA11y = stringResource(
        R.string.dashboard_streak_a11y,
        pluralStringResource(R.plurals.dashboard_streak_days, currentStreak, currentStreak),
        pluralStringResource(R.plurals.dashboard_streak_days, bestStreak, bestStreak),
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
                tint = FlowtimerColors.TextPrimary,
                modifier = Modifier.size(24.dp),
            )
            Row(verticalAlignment = Alignment.Bottom) {
                AnimatedCountUp(
                    value = currentStreak,
                    // TODO-NOTHING-19: non-hero h1 (streak count) — Phase 19 assigns Grotesk.
                    style = FlowtimerTypography.displayMd,
                    color = FlowtimerColors.TextPrimary,
                )
                Text(
                    text = unit,
                    style = FlowtimerTypography.bodyStrong,
                    color = FlowtimerColors.TextSecondary,
                    modifier = Modifier
                        .padding(start = 6.dp, bottom = 5.dp),
                )
            }
        }
        Text(
            text = stringResource(R.string.dashboard_best_streak, bestStreak),
            style = FlowtimerTypography.caption,
            color = FlowtimerColors.TextSecondary,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun WeeklyRingCanvas(weekSessions: Int, weeklyGoal: Int, modifier: Modifier = Modifier) {
    val progress = (weekSessions.toFloat() / weeklyGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val ringTrack = FlowtimerColors.Border.copy(alpha = 0.60f)
    val ringAccent = FlowtimerColors.TextDisplay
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
            // 40 dp visual was below the 48 dp minimum touch target.
            .size(FlowtimerSize.touchTarget)
            .pressScale(interaction)
            .background(
                if (selected) FlowtimerColors.TextDisplay else FlowtimerColors.SurfaceRaised,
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
            // Goal digit: mono by the numbers rule (segment text follows Phase 20).
            style = FlowtimerTypography.caption.copy(fontWeight = FontWeight.Bold),
            color = if (selected) {
                if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary
            } else FlowtimerColors.TextPrimary,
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

            // Streaks come from domain/Streak.kt so Home and Fortschritt can
            // never disagree. This block used to re-implement them with its own
            // rules (only sessions with >= 2 sets, today mandatory), which
            // produced two different numbers for the same user.
            val sessionDates = sessions.map { it.session.dateMs }
            val nowMs = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

            return Stats(
                weekSessions = weekSessions,
                totalSessions = sessions.size,
                avgRestSec = avgRest,
                totalOvertimeSec = totalOvertime,
                currentStreak = streakCount(sessionDates, nowMs, zone),
                bestStreak = bestStreakCount(sessionDates, zone),
                totalVolumeKg = totalVolumeKg,
                avgDurationSec = avgDurationSec,
            )
        }
    }
}
