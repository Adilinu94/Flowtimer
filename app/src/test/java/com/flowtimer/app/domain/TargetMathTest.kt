package com.flowtimer.app.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TargetMathTest {
    @Test fun progress_clamps_0_1() {
        assertThat(targetPct(cur = 105.0, start = 100.0, target = 110.0)).isWithin(0.001).of(0.5)
        assertThat(targetPct(cur = 130.0, start = 100.0, target = 110.0)).isEqualTo(1.0)
        assertThat(targetPct(cur = 90.0, start = 100.0, target = 110.0)).isEqualTo(0.0)
    }

    @Test fun zero_range_does_not_divide_by_zero() {
        assertThat(targetPct(cur = 100.0, start = 100.0, target = 100.0)).isEqualTo(0.0)
    }

}
