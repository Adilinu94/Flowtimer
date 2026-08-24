package com.flowtimer.app.domain

import com.google.common.truth.Truth.assertThat
import java.time.ZoneOffset
import org.junit.Test

class WeekAggTest {
    private val DAY = DAY_MS

    @Test fun buckets_volume_by_day_from_monday() {
        val weekStart = 0L
        val sessions = listOf(
            SessionRecord("a", weekStart + 0 * DAY + 3_600_000, "Push", 1800, 4, 1000.0, 0), // Mon
            SessionRecord("b", weekStart + 2 * DAY + 3_600_000, "Push", 1800, 4, 500.0, 0), // Wed
        )
        val agg = weekAgg(sessions, weekStart, ZoneOffset.UTC)
        assertThat(agg.dayVolumeKg[0]).isEqualTo(1000.0)
        assertThat(agg.dayVolumeKg[2]).isEqualTo(500.0)
        assertThat(agg.dayHit[0]).isTrue()
        assertThat(agg.dayHit[1]).isFalse()
        assertThat(agg.workouts).isEqualTo(2)
        assertThat(agg.totalVolumeKg).isEqualTo(1500.0)
    }

    @Test fun ignores_sessions_before_week_start() {
        val weekStart = 10 * DAY
        val sessions = listOf(
            SessionRecord("old", weekStart - DAY, "Push", 1800, 4, 999.0, 0),
            SessionRecord("new", weekStart + DAY, "Push", 1800, 4, 200.0, 0),
        )
        val agg = weekAgg(sessions, weekStart, ZoneOffset.UTC)
        assertThat(agg.workouts).isEqualTo(1)
        assertThat(agg.totalVolumeKg).isEqualTo(200.0)
    }

    @Test fun week_start_is_local_monday_midnight() {
        // 2026-08-19 is a Wednesday; Monday was 2026-08-17.
        val monday = weekStartLocal(1_755_000_000_000L)
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = monday
        assertThat(cal.get(java.util.Calendar.DAY_OF_WEEK)).isEqualTo(java.util.Calendar.MONDAY)
        assertThat(cal.get(java.util.Calendar.HOUR_OF_DAY)).isEqualTo(0)
    }
}
