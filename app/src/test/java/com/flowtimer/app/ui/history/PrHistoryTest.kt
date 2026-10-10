package com.flowtimer.app.ui.history

import com.flowtimer.app.data.db.ExerciseBest
import com.flowtimer.app.entity.SessionSetEntity
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The session detail's PR comparison is the only logic on that screen, and it
 * is the number a lifter reads to decide whether the session was progress.
 * These tests pin the two cases that are easy to get wrong: a tie on weight
 * with more reps is still a best, and an exercise that was never trained before
 * must not be reported as "no progress".
 */
class PrHistoryTest {

    private fun set(
        exerciseId: String,
        name: String,
        setIndex: Int,
        weightKg: Double,
        reps: Int,
    ) = SessionSetEntity(
        sessionId = "s1",
        exerciseId = exerciseId,
        name = name,
        setIndex = setIndex,
        weightKg = weightKg,
        reps = reps,
        dateMs = 1_700_000_000_000,
    )

    @Test
    fun todayBeatsPreviousByWeight() {
        val rows = prHistoryOf(
            sets = listOf(set("e1", "Bankdrücken", 0, 90.0, 5)),
            bestsByExercise = mapOf("e1" to ExerciseBest("e1", 85.0, 8, 1L)),
        )

        assertThat(rows).hasSize(1)
        assertThat(rows[0].isNewBest).isTrue()
        assertThat(rows[0].previous).isEqualTo(85.0 to 8)
        assertThat(rows[0].today).isEqualTo(90.0 to 5)
    }

    @Test
    fun equalWeightWithMoreRepsIsStillABest() {
        val rows = prHistoryOf(
            sets = listOf(set("e1", "Kniebeuge", 0, 100.0, 6)),
            bestsByExercise = mapOf("e1" to ExerciseBest("e1", 100.0, 5, 1L)),
        )

        assertThat(rows[0].isNewBest).isTrue()
    }

    @Test
    fun equalWeightWithFewerRepsIsNotABest() {
        val rows = prHistoryOf(
            sets = listOf(set("e1", "Kreuzheben", 0, 140.0, 3)),
            bestsByExercise = mapOf("e1" to ExerciseBest("e1", 140.0, 5, 1L)),
        )

        assertThat(rows[0].isNewBest).isFalse()
        assertThat(rows[0].previous).isEqualTo(140.0 to 5)
    }

    @Test
    fun anExerciseWithNoHistoryCountsAsABest() {
        val rows = prHistoryOf(
            sets = listOf(set("e9", "Frontkniebeuge", 0, 60.0, 8)),
            bestsByExercise = emptyMap(),
        )

        assertThat(rows).hasSize(1)
        assertThat(rows[0].isNewBest).isTrue()
        assertThat(rows[0].previous).isNull()
    }

    @Test
    fun onlyTheHeaviestSetOfTheSessionIsCompared() {
        val rows = prHistoryOf(
            sets = listOf(
                set("e1", "Bankdrücken", 0, 60.0, 12),
                set("e1", "Bankdrücken", 1, 80.0, 8),
                set("e1", "Bankdrücken", 2, 75.0, 9),
            ),
            bestsByExercise = mapOf("e1" to ExerciseBest("e1", 70.0, 8, 1L)),
        )

        assertThat(rows[0].today).isEqualTo(80.0 to 8)
    }

    @Test
    fun bodyweightSetsAreSkippedInsteadOfRenderingZeroes() {
        val rows = prHistoryOf(
            sets = listOf(set("e1", "Klimmzüge", 0, 0.0, 12)),
            bestsByExercise = emptyMap(),
        )

        assertThat(rows).isEmpty()
    }

    @Test
    fun rowsFollowTheOrderTheExercisesWereTrainedIn() {
        val rows = prHistoryOf(
            sets = listOf(
                set("e2", "Rudern", 0, 70.0, 8),
                set("e1", "Bankdrücken", 1, 90.0, 5),
                set("e2", "Rudern", 2, 75.0, 6),
            ),
            bestsByExercise = emptyMap(),
        )

        assertThat(rows.map { it.exerciseId }).containsExactly("e2", "e1").inOrder()
    }
}
