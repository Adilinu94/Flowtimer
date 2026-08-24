package com.flowtimer.app.ui.dashboard

import com.flowtimer.app.data.db.SessionWithSets
import com.flowtimer.app.entity.WorkoutSessionEntity
import com.flowtimer.app.ui.components.WeekBars
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

/**
 * V2.1 M6: the 8-week chart derives from a pure function (design Teil D6) —
 * fixed zone and today keep bucketing deterministic on any machine.
 */
class WeekBarsTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 8, 21) // Friday

    private fun session(id: String, date: LocalDate, volumeKg: Double = 100.0) = SessionWithSets(
        session = WorkoutSessionEntity(
            id = id,
            dateMs = date.atStartOfDay(zone).toInstant().toEpochMilli(),
            endedAt = null,
            status = "COMPLETED",
            name = "Test",
            durationSec = 0,
            totalSets = 0,
            volumeKg = volumeKg,
            prs = 0,
        ),
        sets = emptyList(),
    )

    @Test fun eight_weeks_oldest_first_ending_this_week() {
        val bars = WeekBars.from(emptyList(), zone, today)
        assertThat(bars).hasSize(8)
        assertThat(bars.first().weekStart).isEqualTo(today.with(DayOfWeek.MONDAY).minusWeeks(7))
        assertThat(bars.last().weekStart).isEqualTo(today.with(DayOfWeek.MONDAY))
    }

    @Test fun counts_and_volume_per_week() {
        val monday = today.with(DayOfWeek.MONDAY)
        val sessions = listOf(
            session("a", monday, volumeKg = 100.0),
            session("b", monday.plusDays(2), volumeKg = 50.0),
            session("c", monday.minusWeeks(1), volumeKg = 25.0),
        )
        val bars = WeekBars.from(sessions, zone, today)
        assertThat(bars.last().count).isEqualTo(2)
        assertThat(bars.last().volumeKg).isEqualTo(150.0)
        assertThat(bars[6].count).isEqualTo(1)
        assertThat(bars[6].volumeKg).isEqualTo(25.0)
    }

    @Test fun ignores_sessions_before_the_window() {
        val tooOld = today.with(DayOfWeek.MONDAY).minusWeeks(8)
        val bars = WeekBars.from(listOf(session("old", tooOld)), zone, today)
        assertThat(bars.sumOf { it.count }).isEqualTo(0)
        assertThat(bars.sumOf { it.volumeKg }).isEqualTo(0.0)
    }

    @Test fun monday_session_belongs_to_that_week_not_previous() {
        val monday = today.with(DayOfWeek.MONDAY)
        val bars = WeekBars.from(listOf(session("m", monday)), zone, today)
        assertThat(bars.last().count).isEqualTo(1)
        assertThat(bars[6].count).isEqualTo(0)
    }
}
