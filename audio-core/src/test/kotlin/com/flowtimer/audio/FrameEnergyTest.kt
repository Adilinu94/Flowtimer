package com.flowtimer.audio

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.math.abs

class FrameEnergyTest {

    private val rate = 44_100

    @Test
    fun `one second holds fifty frames`() {
        assertThat(FrameEnergy.frameCount(rate, rate)).isEqualTo(50)
        assertThat(FrameEnergy.samplesPerFrame(rate)).isEqualTo(882)
        assertThat(FrameEnergy.samplesPerFrame(6_000)).isEqualTo(120)
    }

    @Test
    fun `a full scale sine frame measures about minus three decibels`() {
        val sine = Signals.sine(rate, 1.0, 1_000.0, 1.0)

        val db = FrameEnergy.toDb(FrameEnergy.frameMeanSquares(sine, rate))

        // mean(sin^2) = 0.5 -> 10 * log10(0.5) = -3.01
        assertThat(db).hasLength(50)
        for (value in db) assertThat(abs(value - (-3.01))).isLessThan(0.2)
    }

    @Test
    fun `silence is clamped to the noise floor`() {
        val db = FrameEnergy.toDb(FrameEnergy.frameMeanSquares(FloatArray(rate), rate))

        assertThat(db.all { it == -80.0 }).isTrue()
    }

    @Test
    fun `the high band is the linear residual`() {
        // 0.51 total minus 0.01 bass leaves 0.5, i.e. -3.01 dB.
        val total = doubleArrayOf(0.51)
        val bass = doubleArrayOf(0.01)

        val high = FrameEnergy.toDb(FrameEnergy.residual(total, bass))

        assertThat(abs(high[0] - (-3.01))).isLessThan(0.01)
    }

    @Test
    fun `the residual never goes negative`() {
        val residual = FrameEnergy.residual(doubleArrayOf(0.01), doubleArrayOf(0.5))

        assertThat(residual[0]).isEqualTo(0.0)
    }

    @Test
    fun `an accumulator across chunks equals one pass`() {
        val signal = Signals.concat(
            Signals.sine(rate, 0.5, 200.0, 0.6),
            Signals.silence(rate, 0.5),
        )
        val single = FrameEnergy.frameMeanSquares(signal, rate)

        val accumulator = FrameEnergy.Accumulator(rate)
        var offset = 0
        var size = 1_001
        while (offset < signal.size) {
            val end = minOf(offset + size, signal.size)
            accumulator.add(signal, offset, end)
            offset = end
            size = (size * 5 + 13) % 9_000 + 1
        }
        val chunked = accumulator.meanSquares()

        assertThat(chunked.size).isEqualTo(single.size)
        for (i in single.indices) assertThat(abs(chunked[i] - single[i])).isLessThan(1e-12)
    }
}
