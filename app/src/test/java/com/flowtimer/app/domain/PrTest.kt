package com.flowtimer.app.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PrTest {
    // proto SEED.bench: [[85,8],[92.5,6],[100,5]]
    private val benchSets = listOf(
        LoggedSet("bench", 85.0, 8, 0),
        LoggedSet("bench", 92.5, 6, 0),
        LoggedSet("bench", 100.0, 5, 0),
    )

    @Test fun best_picks_max_weight_and_e1rm() {
        val b = bestFor(benchSets)!!
        assertThat(b.weightKg).isEqualTo(100.0)
        assertThat(b.reps).isEqualTo(5)
        assertThat(b.e1rm).isEqualTo(117) // round(100*(1+5/30)) = 117
    }

    @Test fun best_tiebreaks_on_reps() {
        val sets = listOf(
            LoggedSet("a", 100.0, 5, 0),
            LoggedSet("a", 100.0, 8, 1),
        )
        assertThat(bestFor(sets)!!.reps).isEqualTo(8)
    }

    @Test fun best_empty_is_null() {
        assertThat(bestFor(emptyList())).isNull()
    }

    @Test fun e1rm_formula() {
        assertThat(e1rm(60.0, 8)).isEqualTo(76) // 60*(1+8/30) = 76
        assertThat(e1rm(0.0, 10)).isEqualTo(0)
    }
}
