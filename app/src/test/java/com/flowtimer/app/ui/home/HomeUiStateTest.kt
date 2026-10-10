package com.flowtimer.app.ui.home

import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.app.entity.SetLogEntity
import com.flowtimer.app.entity.WorkoutSessionEntity
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Test

/**
 * The Home derivations used to live inside the composable, where they were not
 * reachable from a test. `deriveHomeUiState` is pure, so the parts that were
 * easy to get wrong (last/PR per exercise, muscle counts, day set, streak) are
 * pinned here.
 */
class HomeUiStateTest {

    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 8, 21)
    private val nowMs = today.atTime(9, 30).atZone(zone).toInstant().toEpochMilli()

    private fun session(id: String, daysAgo: Long, volumeKg: Double = 0.0) = WorkoutSessionEntity(
        id = id,
        dateMs = today.minusDays(daysAgo).atStartOfDay(zone).toInstant().toEpochMilli(),
        endedAt = today.minusDays(daysAgo).atTime(1, 0).atZone(zone).toInstant().toEpochMilli(),
        status = "COMPLETED",
        name = "Test",
        durationSec = 600,
        totalSets = 3,
        volumeKg = volumeKg,
        prs = 0,
    )

    private fun log(exerciseId: String, daysAgo: Long, kg: Double, reps: Int) = SetLogEntity(
        exerciseId = exerciseId,
        weightKg = kg,
        reps = reps,
        dateMs = today.minusDays(daysAgo).atTime(12, 0).atZone(zone).toInstant().toEpochMilli(),
    )

    @Test
    fun morning_greeting_hour_is_derived_from_the_same_clock_as_the_date() {
        val state = deriveHomeUiState(emptyList(), emptyList(), emptyList(), nowMs, zone)

        assertThat(state.today).isEqualTo(today)
        assertThat(state.hour).isEqualTo(9)
    }

    @Test
    fun sessions_today_and_yesterday_form_a_two_day_streak() {
        val state = deriveHomeUiState(
            sessions = listOf(session("a", 0), session("b", 1)),
            exercises = emptyList(),
            setLogs = emptyList(),
            nowMs = nowMs,
            zone = zone,
        )

        assertThat(state.streak).isEqualTo(2)
        assertThat(state.sessionDays).containsExactly(today, today.minusDays(1))
        assertThat(state.week.workouts).isEqualTo(2)
    }

    @Test
    fun last_and_best_are_taken_per_exercise_from_the_latest_and_heaviest_set() {
        val state = deriveHomeUiState(
            sessions = emptyList(),
            exercises = listOf(ExerciseEntity("bench", "Bankdrücken", "Brust")),
            setLogs = listOf(
                log("bench", daysAgo = 3, kg = 80.0, reps = 8),
                log("bench", daysAgo = 0, kg = 82.5, reps = 6),
                log("curl", daysAgo = 1, kg = 20.0, reps = 12),
            ),
            nowMs = nowMs,
            zone = zone,
        )

        // Latest set wins for "last", heaviest for the PR badge.
        assertThat(state.lastByExercise.getValue("bench")?.weightKg).isEqualTo(82.5)
        assertThat(state.bestByExercise.getValue("bench")?.weightKg).isEqualTo(82.5)
        assertThat(state.bestByExercise.getValue("curl")?.weightKg).isEqualTo(20.0)
    }

    @Test
    fun muscle_counts_cover_only_existing_exercises() {
        val state = deriveHomeUiState(
            sessions = emptyList(),
            exercises = listOf(
                ExerciseEntity("a", "Bankdrücken", "Brust"),
                ExerciseEntity("b", "Schrägbank", "Brust"),
                ExerciseEntity("c", "Kniebeuge", "Beine"),
            ),
            setLogs = emptyList(),
            nowMs = nowMs,
            zone = zone,
        )

        assertThat(state.muscleCounts).containsExactly("Brust", 2, "Beine", 1)
    }

    @Test
    fun empty_history_yields_a_zeroed_state_without_crashing() {
        val state = deriveHomeUiState(emptyList(), emptyList(), emptyList(), nowMs, zone)

        assertThat(state.streak).isEqualTo(0)
        assertThat(state.sessionDays).isEmpty()
        assertThat(state.week.workouts).isEqualTo(0)
        assertThat(state.lastByExercise).isEmpty()
        assertThat(state.bestByExercise).isEmpty()
    }
}
