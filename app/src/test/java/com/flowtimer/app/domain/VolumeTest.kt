package com.flowtimer.app.domain

import com.flowtimer.app.entity.SessionSetEntity
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Volume used to be computed three times with plain Double arithmetic
 * (SessionEngine, SessionRecorder, dashboard). These tests pin the shared
 * gram-exact implementation.
 */
class VolumeTest {

    @Test fun set_volume_is_weight_times_reps() {
        assertThat(setVolumeKg(80.0, 10)).isEqualTo(800.0)
    }

    @Test fun unweighted_sets_contribute_nothing() {
        assertThat(setVolumeKg(0.0, 12)).isEqualTo(0.0)
        assertThat(setVolumeKg(-5.0, 12)).isEqualTo(0.0)
        assertThat(setVolumeKg(50.0, 0)).isEqualTo(0.0)
    }

    /**
     * The reason the core computes in milli-kg: summing 0.1 as a Double drifts.
     * 2.5 kg plates and 0.1 kg micro-plates must stay exact across a session.
     */
    @Test fun fractional_weights_stay_exact_across_many_sets() {
        var total = 0.0
        repeat(30) { total = addVolumeKg(total, 20.1, 1) }
        assertThat(total).isEqualTo(603.0)
    }

    @Test fun session_volume_sums_only_weighted_sets() {
        val sets = listOf(
            set(weightKg = 100.0, reps = 5),
            set(weightKg = 0.0, reps = 20), // bodyweight
            set(weightKg = 62.5, reps = 8),
        )
        assertThat(sessionVolumeKg(sets)).isEqualTo(1000.0)
    }

    @Test fun empty_session_has_no_volume() {
        assertThat(sessionVolumeKg(emptyList())).isEqualTo(0.0)
    }

    private fun set(weightKg: Double, reps: Int) = SessionSetEntity(
        sessionId = "s",
        exerciseId = "e",
        name = "Test",
        setIndex = 1,
        weightKg = weightKg,
        reps = reps,
        dateMs = 0L,
    )
}
