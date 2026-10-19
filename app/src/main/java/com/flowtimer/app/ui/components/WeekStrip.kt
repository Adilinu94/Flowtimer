package com.flowtimer.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flowtimer.app.R
import com.flowtimer.app.domain.AppDateFormats
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * The current week as seven 36 dp circles (V2.1 Teil D6): Monday..Sunday with
 * the two-letter weekday abbreviation inside. A day with a session is white
 * filled with a black label; today without a session gets a 2 dp white ring;
 * every other day is a faint border dot. Pure presentational — callers
 * derive the session days (design: `sessions.any { sameDay }`).
 *
 * This is the ONE week strip of the app. Home used to render its own variant
 * (30 dp circles with a check icon, driven by a `BooleanArray` + a day index
 * derived from `Calendar`) — two components showing the same week in two
 * different ways, and two chances to get the Monday-first offset wrong.
 */
@Composable
fun WeekStrip(
    today: LocalDate,
    sessionDays: Set<LocalDate>,
    modifier: Modifier = Modifier,
) {
    val monday = today.with(DayOfWeek.MONDAY)
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        DayOfWeek.entries.forEach { day ->
            val date = monday.plusDays(day.value.toLong() - 1)
            WeekDot(
                day = day,
                hasSession = date in sessionDays,
                isToday = date == today,
            )
        }
    }
}

/**
 * [WeekStrip] with the streak headline above it, on a glass card — the Home
 * (Heute) presentation. The strip itself is shared with the Fortschritt tab,
 * so both tabs can no longer disagree about which days are filled.
 */
@Composable
fun StreakWeekCard(
    streak: Int,
    today: LocalDate,
    sessionDays: Set<LocalDate>,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = FlowtimerRadius.card,
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = FlowtimerSpacing.md,
                vertical = FlowtimerSpacing.md,
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = FlowtimerSpacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = pluralStringResource(R.plurals.home_streak_days, streak, streak),
                    style = FlowtimerTypography.bodyStrong,
                    color = FlowtimerColors.TextPrimary,
                )
                Text(
                    text = stringResource(R.string.home_this_week),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.TextSecondary,
                )
            }
            WeekStrip(today = today, sessionDays = sessionDays)
        }
    }
}

@Composable
private fun WeekDot(
    day: DayOfWeek,
    hasSession: Boolean,
    isToday: Boolean,
) {
    // Locale-derived abbreviations (V4 §2.4) instead of a German literal list:
    // the strip now follows the same locale as every other date in the app.
    val dateFormats = AppDateFormats.current()
    val abbreviation = dateFormats.weekdayShort[day.value - 1]
    val fullDay = day.getDisplayName(TextStyle.FULL, dateFormats.locale)
    val description =
        if (hasSession) stringResource(R.string.dashboard_weekday_session_a11y, fullDay) else fullDay

    val background: Color
    val labelColor: Color
    val borderModifier = if (isToday && !hasSession) {
        Modifier.border(2.dp, FlowtimerColors.TextDisplay, CircleShape)
    } else {
        Modifier
    }
    when {
        hasSession -> {
            // Inverted Nothing selection: white dot, black label.
            background = FlowtimerColors.TextDisplay
            labelColor = if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary
        }
        isToday -> {
            background = Color.Transparent
            labelColor = FlowtimerColors.TextPrimary
        }
        else -> {
            background = FlowtimerColors.Border.copy(alpha = 0.40f)
            labelColor = FlowtimerColors.TextSecondary
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = borderModifier
            .size(36.dp)
            .background(background, CircleShape)
            .semantics { contentDescription = description },
    ) {
        Text(
            text = abbreviation,
            style = FlowtimerTypography.caption,
            color = labelColor,
        )
    }
}
