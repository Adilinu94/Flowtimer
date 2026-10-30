package com.flowtimer.audio

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.math.abs

class LoudnessTest {

    private val rate = 44_100

    @Test
    fun `a 1 kHz sine at -20 dBFS measures about -23 LUFS`() {
        // BS.1770-4: a 997 Hz sine at 0 dBFS reads -3.01 LUFS, so -20 dBFS reads -23.01.
        val sine = Signals.sine(rate, 10.0, 1_000.0, 0.1)

        val lufs = Loudness.integrated(sine, rate)

        assertThat(abs(lufs - (-23.01))).isLessThan(0.3)
    }

    @Test
    fun `doubling the amplitude raises loudness by six decibels`() {
        val quiet = Loudness.integrated(Signals.sine(rate, 5.0, 1_000.0, 0.1), rate)
        val loud = Loudness.integrated(Signals.sine(rate, 5.0, 1_000.0, 0.2), rate)

        assertThat(abs((loud - quiet) - 6.0)).isLessThan(0.1)
    }

    @Test
    fun `silence has no loudness and keeps unity gain`() {
        val silence = Signals.silence(rate, 3.0)

        val lufs = Loudness.integrated(silence, rate)

        assertThat(lufs.isFinite()).isFalse()
        assertThat(Loudness.targetGain(lufs, 0.0)).isEqualTo(1.0)
    }

    @Test
    fun `chunked feeding matches a single pass`() {
        val sine = Signals.sine(rate, 4.0, 440.0, 0.3)
        val collector = Loudness.Collector(rate)
        var offset = 0
        var chunk = 997
        while (offset < sine.size) {
            val end = minOf(offset + chunk, sine.size)
            collector.add(sine, offset, end)
            offset = end
            chunk = (chunk * 3 + 17) % 8_000 + 1
        }

        val chunked = collector.integrated()
        val single = Loudness.integrated(sine, rate)

        assertThat(abs(chunked - single)).isLessThan(0.01)
    }

    @Test
    fun `a very loud track is attenuated but not below minus six decibels`() {
        val gain = Loudness.targetGain(lufs = -3.0, samplePeak = 0.99)

        assertThat(gain).isEqualTo(Loudness.MIN_GAIN)
    }

    @Test
    fun `a quiet track is boosted at most to plus six decibels`() {
        val gain = Loudness.targetGain(lufs = -34.0, samplePeak = 0.02)

        assertThat(gain).isEqualTo(Loudness.MAX_GAIN)
    }

    @Test
    fun `the boost stops at the peak ceiling`() {
        // -20 LUFS wants +6 dB, but a 0.9 peak only allows 0.891 / 0.9 = 0.99.
        val gain = Loudness.targetGain(lufs = -20.0, samplePeak = 0.9)

        assertThat(gain).isWithin(0.005).of(0.99)
    }
}
