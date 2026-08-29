package com.flowtimer.app.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StreakTest {
    private val DAY = DAY_MS

    @Test fun empty_is_zero() {
        assertThat(streakCount(emptyList(), now = 10 * DAY)).isEqualTo(0)
    }

    @Test fun today_and_yesterday_is_two() {
        val now = 10 * DAY
        assertThat(streakCount(listOf(now, now - DAY), now)).isEqualTo(2)
    }

    @Test fun missing_today_but_yesterday_counts() {
        val now = 10 * DAY
        assertThat(streakCount(listOf(now - DAY, now - 2 * DAY), now)).isEqualTo(2)
    }

    @Test fun gap_breaks_streak() {
        val now = 10 * DAY
        assertThat(streakCount(listOf(now, now - 2 * DAY), now)).isEqualTo(1)
    }

    @Test fun best_streak_is_zero_without_sessions() {
        assertThat(bestStreakCount(emptyList())).isEqualTo(0)
    }

    @Test fun best_streak_finds_the_longest_past_run() {
        val now = 20 * DAY
        // A 3-day run 10 days ago, a 2-day run right now — the best is 3.
        val dates = listOf(
            now - 12 * DAY, now - 11 * DAY, now - 10 * DAY,
            now - DAY, now,
        )
        assertThat(bestStreakCount(dates)).isEqualTo(3)
    }

    @Test fun best_streak_counts_a_day_once_per_calendar_day() {
        val now = 20 * DAY
        // Three sessions on the same day must not inflate the streak.
        val dates = listOf(now, now + 3_600_000L, now + 7_200_000L)
        assertThat(bestStreakCount(dates)).isEqualTo(1)
    }
}
