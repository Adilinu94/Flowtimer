package com.flowtimer.audio

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WaveformBuilderTest {

    private val rate = 44_100

    @Test
    fun `a constant level fills every column`() {
        // A square alternates at full level, so every 0.6 ms column sees the
        // same magnitude — a sine would not, because a column is shorter than a
        // carrier cycle at 100 Hz.
        val signal = FloatArray(rate) { if (it % 2 == 0) 0.5f else -0.5f }
        val builder = WaveformBuilder(signal.size)
        builder.add(signal)

        val waveform = builder.build()

        assertThat(waveform.peaks).hasSize(Waveform.COLUMN_COUNT)
        assertThat(waveform.peaks.max()).isEqualTo(Waveform.PEAK_MAX)
        // Every column saw the same amplitude, so every column is at full scale.
        assertThat(waveform.peaks.all { it == Waveform.PEAK_MAX }).isTrue()
    }

    @Test
    fun `an impulse lands in one column and leaves the others quiet`() {
        val signal = Signals.silence(rate, 2.0)
        signal[signal.size / 2] = 1f
        val builder = WaveformBuilder(signal.size)
        builder.add(signal)

        val waveform = builder.build()

        val loud = waveform.peaks.count { it == Waveform.PEAK_MAX }
        assertThat(loud).isEqualTo(1)
        assertThat(waveform.peaks.count { it == 0.toShort() }).isEqualTo(Waveform.COLUMN_COUNT - 1)
    }

    @Test
    fun `silence gives an empty envelope instead of a division by zero`() {
        val builder = WaveformBuilder(rate)
        builder.add(FloatArray(rate))

        val waveform = builder.build()

        assertThat(waveform.peaks.all { it == 0.toShort() }).isTrue()
    }

    @Test
    fun `one clipping click does not flatten the rest of the track`() {
        // 1.6 s at 0.2 amplitude, plus a single full-scale sample in the middle.
        val signal = Signals.sine(rate, 1.6, 100.0, 0.2)
        signal[signal.size / 2] = 1f
        val builder = WaveformBuilder(signal.size)
        builder.add(signal)

        val waveform = builder.build()

        // The click column saturates, but the 0.2-level body must stay near the
        // top of the scale instead of being normalised down to a fifth.
        val ordinary = waveform.peaks.filter { it != Waveform.PEAK_MAX }
        assertThat(ordinary).isNotEmpty()
        assertThat(ordinary.max().toInt()).isGreaterThan(Waveform.PEAK_MAX / 2)
    }

    @Test
    fun `chunked feeding matches one pass`() {
        val signal = Signals.sine(rate, 1.0, 440.0, 0.4)

        val single = WaveformBuilder(signal.size).apply { add(signal) }.build()

        val builder = WaveformBuilder(signal.size)
        var offset = 0
        var size = 777
        while (offset < signal.size) {
            val end = minOf(offset + size, signal.size)
            builder.add(signal, offset, end)
            offset = end
            size = (size * 3 + 29) % 4_000 + 1
        }
        val chunked = builder.build()

        assertThat(chunked.peaks).isEqualTo(single.peaks)
    }

    @Test
    fun `more samples than announced are clamped into the last column`() {
        val builder = WaveformBuilder(1_000)
        builder.add(FloatArray(2_000) { 0.5f })

        val waveform = builder.build()

        assertThat(waveform.peaks.last()).isEqualTo(Waveform.PEAK_MAX)
    }
}
