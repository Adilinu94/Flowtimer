package com.flowtimer.audio

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DecimatorTest {

    private val rate = 44_100

    private fun decimate(samples: FloatArray): FloatArray {
        val decimator = Decimator(rate)
        val head = decimator.process(samples)
        val tail = decimator.finish()
        return head + tail
    }

    @Test
    fun `an 80 Hz tone survives decimation within one decibel`() {
        val tone = Signals.sine(rate, 3.0, 80.0, 0.5)
        val expected = Signals.rms(tone, rate)

        val out = decimate(tone)

        assertThat(Signals.db(Signals.rms(out, Decimator.TARGET_RATE) / expected)).isWithin(1.0).of(0.0)
    }

    @Test
    fun `a 5 kHz tone is removed by the anti-alias filter`() {
        val tone = Signals.sine(rate, 3.0, 5_000.0, 0.5)
        val before = Signals.rms(tone, rate)

        val out = decimate(tone)

        val attenuation = Signals.db(Signals.rms(out, Decimator.TARGET_RATE) / before)
        assertThat(attenuation).isLessThan(-50.0)
    }

    @Test
    fun `a 5_9 kHz tone does not fold into the bass band`() {
        val tone = Signals.sine(rate, 2.0, 5_900.0, 0.5)

        val out = decimate(tone)

        // Folding 5900 Hz down to 6 kHz would land at 100 Hz — exactly the band
        // the drop detector looks at.
        val folded = Signals.amplitudeAt(out, Decimator.TARGET_RATE, 100.0)
        assertThat(folded).isLessThan(0.5 * 0.001)
    }

    @Test
    fun `chunked processing matches a single pass`() {
        val tone = Signals.concat(
            Signals.sine(rate, 1.0, 80.0, 0.4),
            Signals.sine(rate, 1.0, 1_000.0, 0.4),
        )

        val single = decimate(tone)

        val decimator = Decimator(rate)
        val pieces = ArrayList<Float>()
        var offset = 0
        var size = 333
        while (offset < tone.size) {
            val end = minOf(offset + size, tone.size)
            decimator.process(tone, offset, end).forEach { pieces.add(it) }
            offset = end
            size = (size * 7 + 11) % 5_000 + 1
        }
        decimator.finish().forEach { pieces.add(it) }

        assertThat(pieces).hasSize(single.size)
        assertThat(pieces.toFloatArray()).isEqualTo(single)
    }

    @Test
    fun `the output length follows the rate ratio`() {
        val oneSecond = Signals.sine(rate, 1.0, 440.0, 0.3)

        val out = decimate(oneSecond)

        assertThat(kotlin.math.abs(out.size - Decimator.TARGET_RATE)).isAtMost(2)
    }
}
