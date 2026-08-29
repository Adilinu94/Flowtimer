package com.flowtimer.app.ui.dashboard

import com.flowtimer.app.data.db.SessionWithSets
import com.flowtimer.app.entity.WorkoutSessionEntity
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** V2.1 M6: the new Stats fields totalVolumeKg / avgDurationSec. */
class StatsTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 8, 21)

    private fun session(id: String, daysAgo: Long, volumeKg: Double, durationSec: Int) =
        SessionWithSets(
            session = WorkoutSessionEntity(
                id = id,
                dateMs = today.minusDays(daysAgo).atStartOfDay(zone).toInstant().toEpochMilli(),
                endedAt = null,
                status = "COMPLETED",
                name = "Test",
                durationSec = durationSec,
                totalSets = 0,
                volumeKg = volumeKg,
                prs = 0,
            ),
            sets = emptyList(),
        )

    @Test fun volume_sums_and_duration_averages_over_finalized_sessions() {
        val stats = Stats.from(
            listOf(
                session("a", daysAgo = 0, volumeKg = 600.0, durationSec = 2400),
                session("b", daysAgo = 1, volumeKg = 300.0, durationSec = 1200),
                session("open", daysAgo = 7, volumeKg = 0.0, durationSec = 0),
            ),
            zone,
            today,
        )
        assertThat(stats.totalVolumeKg).isEqualTo(900.0)
        assertThat(stats.avgDurationSec).isEqualTo(1800)
        assertThat(stats.totalSessions).isEqualTo(3)
        assertThat(stats.weekSessions).isEqualTo(2)
    }

    @Test fun empty_history_is_all_zero() {
        val stats = Stats.from(emptyList(), zone, today)
        assertThat(stats.totalVolumeKg).isEqualTo(0.0)
        assertThat(stats.avgDurationSec).isEqualTo(0)
        assertThat(stats.totalSessions).isEqualTo(0)
        assertThat(stats.currentStreak).isEqualTo(0)
        assertThat(stats.bestStreak).isEqualTo(0)
    }

    /**
     * The dashboard used to compute streaks itself with different rules than
     * domain/Streak.kt (only sessions with >= 2 sets, today mandatory), so Home
     * and Fortschritt showed different numbers. Both now read the same source.
     */
    @Test fun streaks_match_the_shared_domain_definition() {
        val stats = Stats.from(
            listOf(
                session("today", daysAgo = 0, volumeKg = 100.0, durationSec = 600),
                session("yesterday", daysAgo = 1, volumeKg = 100.0, durationSec = 600),
            ),
            zone,
            today,
        )
        assertThat(stats.currentStreak).isEqualTo(2)
        assertThat(stats.bestStreak).isEqualTo(2)
    }

    /** A session without sets still counts — the old rule silently dropped it. */
    @Test fun a_single_set_session_counts_towards_the_streak() {
        val stats = Stats.from(
            listOf(session("today", daysAgo = 0, volumeKg = 50.0, durationSec = 300)),
            zone,
            today,
        )
        assertThat(stats.currentStreak).isEqualTo(1)
    }

    /** No session today: counting starts yesterday (streakCount contract). */
    @Test fun missing_today_starts_counting_yesterday() {
        val stats = Stats.from(
            listOf(
                session("yesterday", daysAgo = 1, volumeKg = 100.0, durationSec = 600),
                session("before", daysAgo = 2, volumeKg = 100.0, durationSec = 600),
            ),
            zone,
            today,
        )
        assertThat(stats.currentStreak).isEqualTo(2)
    }
}
