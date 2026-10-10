package com.flowtimer.app.ui.history

import com.flowtimer.app.entity.SessionSetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "Repeat this workout" (V4 §3.4) rebuilds a plan from a past session's set
 * list. That mapping is the only logic on the session-detail screen, so it is
 * kept as a plain function and pinned here — no device, no database.
 */
class SessionRepeatTest {

    private fun set(
        exerciseId: String,
        name: String,
        setIndex: Int,
        weightKg: Double = 0.0,
        reps: Int = 10,
        rowId: Long = setIndex.toLong(),
    ) = SessionSetEntity(
        rowId = rowId,
        sessionId = "s1",
        exerciseId = exerciseId,
        name = name,
        setIndex = setIndex,
        weightKg = weightKg,
        reps = reps,
        dateMs = 1_700_000_000_000,
    )

    @Test
    fun groupsSetsPerExerciseInTrainingOrder() {
        val items = exercisesOf(
            listOf(
                set("a", "Bankdrücken", 1, weightKg = 80.0, reps = 8),
                set("b", "Kniebeuge", 2, weightKg = 100.0, reps = 5),
                set("a", "Bankdrücken", 3, weightKg = 82.5, reps = 8),
            ),
            muscleById = mapOf("a" to "CHEST", "b" to "LEGS"),
        )

        assertEquals(listOf("a", "b"), items.map { it.id })
        assertEquals(2, items[0].sets)
        assertEquals(1, items[1].sets)
        // The first set of the exercise carries the weight to suggest — not the
        // last, so a warm-up set stays a warm-up set.
        assertEquals(80.0, items[0].suggestW, 0.001)
        assertEquals("8", items[0].reps)
        assertEquals("CHEST", items[0].muscle)
    }

    @Test
    fun orderFollowsTheFirstSetIndexOfEachExercise() {
        val items = exercisesOf(
            listOf(
                set("warmup", "Aufwärmen", 1),
                set("main", "Kreuzheben", 2),
            ),
        )

        assertEquals(listOf("warmup", "main"), items.map { it.id })
    }

    @Test
    fun unknownMuscleFallsBackToEmptyInsteadOfCrashing() {
        // The set rows snapshot the exercise name but not the muscle group; a
        // deleted exercise has no live row, so the map simply has no entry.
        val items = exercisesOf(listOf(set("gone", "Gelöscht", 1)), muscleById = emptyMap())

        assertEquals(1, items.size)
        assertEquals("", items[0].muscle)
    }

    @Test
    fun blankNameFallsBackToTheExerciseId() {
        val items = exercisesOf(listOf(set("abc", "", 1)))

        assertEquals("abc", items[0].name)
    }

    @Test
    fun emptySessionYieldsNoPlan() {
        assertTrue(exercisesOf(emptyList()).isEmpty())
    }
}
