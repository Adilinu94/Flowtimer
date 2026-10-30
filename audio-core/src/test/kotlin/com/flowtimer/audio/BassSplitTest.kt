package com.flowtimer.audio

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.math.abs

class BassSplitTest {

    @Test
    fun `an 80 Hz tone passes unchanged`() {
        val tone = Signals.sine(44_100, 2.0, 80.0, 0.5)
        val expected = Signals.rms(tone, 44_100)

        val out = BassSplit.lowpassZeroPhase(tone, 44_100)

        assertThat(Signals.db(Signals.rms(out, 44_100) / expected)).isWithin(1.0).of(0.0)
    }

    @Test
    fun `a 5 kHz tone is attenuated by at least 40 dB`() {
        val tone = Signals.sine(44_100, 2.0, 5_000.0, 0.5)
        val before = Signals.rms(tone, 44_100)

        val out = BassSplit.lowpassZeroPhase(tone, 44_100)

        val attenuation = Signals.db(Signals.rms(out, 44_100) / before)
        assertThat(attenuation).isLessThan(-40.0)
    }

    @Test
    fun `the impulse response is symmetric`() {
        val rate = 6_000
        val impulse = FloatArray(4_096)
        val center = impulse.size / 2
        impulse[center] = 1f

        val out = BassSplit.lowpassZeroPhase(impulse, rate)

        for (offset in 1..500) {
            assertThat(abs(out[center + offset] - out[center - offset])).isLessThan(1e-6f)
        }
    }

    @Test
    fun `silence stays silent`() {
        val out = BassSplit.lowpassZeroPhase(FloatArray(1_000), 6_000)

        assertThat(out.all { it == 0f }).isTrue()
    }

    @Test
    fun `the filter adapts to a lower sample rate`() {
        // Same 150 Hz cutoff at 6 kHz: 80 Hz passes, 1 kHz (6.7x cutoff) does not.
        val low = Signals.sine(6_000, 2.0, 80.0, 0.5)
        val high = Signals.sine(6_000, 2.0, 1_000.0, 0.5)

        val lowOut = BassSplit.lowpassZeroPhase(low, 6_000)
        val highOut = BassSplit.lowpassZeroPhase(high, 6_000)

        assertThat(Signals.db(Signals.rms(lowOut, 6_000) / Signals.rms(low, 6_000)))
            .isWithin(1.0).of(0.0)
        assertThat(Signals.db(Signals.rms(highOut, 6_000) / Signals.rms(high, 6_000)))
            .isLessThan(-40.0)
    }
}
