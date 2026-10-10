package com.flowtimer.app.ui.components

import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.flowtimer.app.R
import com.flowtimer.app.data.db.SessionWithSets
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerMotion
import com.flowtimer.app.ui.theme.rememberReducedMotion
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import com.flowtimer.app.domain.AppDateFormats

/** One week's aggregate for the Verlauf bar chart. */
data class WeekBar(
    val weekStart: LocalDate,
    val count: Int,
    val volumeKg: Double,
)

/**
 * Pure derivation of the last 8 calendar weeks (Monday-based, oldest first)
 * from the session list — unit-testable like `Stats.from`. `volumeKg` rides
 * along as the secondary axis even though the bars tell the session story
 * (V2.1 Teil D6).
 */
object WeekBars {
    fun from(sessions: List<SessionWithSets>, zone: ZoneId, today: LocalDate): List<WeekBar> {
        val thisMonday = today.with(DayOfWeek.MONDAY)
        val byWeek = sessions.groupBy {
            Instant.ofEpochMilli(it.session.dateMs).atZone(zone).toLocalDate().with(DayOfWeek.MONDAY)
        }
        return (7 downTo 0).map { back ->
            val monday = thisMonday.minusWeeks(back.toLong())
            val week = byWeek[monday].orEmpty()
            WeekBar(
                weekStart = monday,
                count = week.size,
                volumeKg = week.sumOf { it.session.volumeKg },
            )
        }
    }

    /**
     * Short week label for a11y strings, in the current locale (V4 §2.4):
     * `3.8.` in German, `8/3` in English. It used to be a hard-coded German
     * pattern, which is exactly the kind of thing a bar label cannot be.
     */
    fun label(weekStart: LocalDate, formats: AppDateFormats = AppDateFormats.current()): String =
        weekStart.format(formats.weekMonthDate)
}

/**
 * The 8-week session bar chart (V2.1 Teil D6): bars grow in once on first
 * composition, the current week is white, past weeks are faint border, and
 * the current week's value floats above its bar. Height ∝ session count.
 */
@Composable
fun WeekBars(
    bars: List<WeekBar>,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val reduced = rememberReducedMotion()
    val grow = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) grow.animateTo(1f, FlowtimerMotion.smooth())
    }

    val currentWeekStart = today.with(DayOfWeek.MONDAY)
    val current = bars.lastOrNull { it.weekStart == currentWeekStart }
    val description = current?.let {
        pluralStringResource(
            R.plurals.dashboard_weekbar_a11y,
            it.count,
            WeekBars.label(it.weekStart),
            it.count,
        )
    } ?: ""

    val labelColor = FlowtimerColors.TextSecondary
    val currentBar = FlowtimerColors.TextDisplay
    val pastBar = FlowtimerColors.Border.copy(alpha = 0.60f)
    val density = LocalDensity.current
    val context = LocalContext.current
    val labelPaint = remember(density, labelColor) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = with(density) { 12.sp.toPx() }
            color = labelColor.toArgb()
            typeface = ResourcesCompat.getFont(context, R.font.mono_regular) ?: Typeface.DEFAULT
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(96.dp)
            .semantics { if (description.isNotEmpty()) contentDescription = description },
    ) {
        if (bars.isEmpty()) return@Canvas
        val maxCount = bars.maxOf { it.count }.coerceAtLeast(1)
        val slot = size.width / bars.size
        val barWidth = 24.dp.toPx().coerceAtMost(slot * 0.62f)
        val minBar = 6.dp.toPx()
        val labelSpace = 18.dp.toPx()
        val usable = size.height - labelSpace
        val corner = 8.dp.toPx()

        bars.forEachIndexed { index, bar ->
            val isCurrent = bar.weekStart == currentWeekStart
            val left = slot * index + (slot - barWidth) / 2f
            val barHeight = when {
                bar.count == 0 && isCurrent -> 3.dp.toPx() // position anchor, no fake data
                bar.count == 0 -> 0f
                else -> (minBar + (usable - minBar) * (bar.count.toFloat() / maxCount) * grow.value)
                    .coerceAtMost(usable)
            }
            if (barHeight <= 0f) return@forEachIndexed
            val top = size.height - barHeight
            val path = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = left,
                        top = top,
                        right = left + barWidth,
                        bottom = size.height,
                        topLeftCornerRadius = CornerRadius(corner, corner),
                        topRightCornerRadius = CornerRadius(corner, corner),
                    ),
                )
            }
            drawPath(path, if (isCurrent) currentBar else pastBar)

            if (isCurrent && bar.count > 0) {
                drawContext.canvas.nativeCanvas.drawText(
                    bar.count.toString(),
                    left + barWidth / 2f,
                    top - 6.dp.toPx(),
                    labelPaint,
                )
            }
        }
    }
}
