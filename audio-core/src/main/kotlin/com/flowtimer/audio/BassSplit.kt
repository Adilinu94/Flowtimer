package com.flowtimer.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Zero-phase low-pass at 150 Hz for the bass band (Bauplan §7.1/§7.3).
 *
 * A causal filter shifts energy into the neighbouring band: the Audioplayer
 * project measured 42 % of an 80 Hz tone leaking into the adjacent band with a
 * one-directional filter, which would blur exactly the bass condition the drop
 * detector depends on. So the signal is filtered forward and backward
 * (filtfilt), which is phase-free and therefore time-symmetric.
 *
 * The 4th-order Butterworth is two cascaded RBJ biquads with Q = 0.5412 and
 * 1.3066, coefficients derived from the actual rate — not hardcoded for one
 * sample rate (K2).
 */
object BassSplit {

    const val CUTOFF_HZ = 150.0

    /** Padding at both ends keeps the start-up transient out of the result. */
    private const val EDGE_PAD = 256

    private val BUTTERWORTH_Q = doubleArrayOf(0.5411961001461969, 1.3065629648763766)

    fun lowpassZeroPhase(samples: FloatArray, rate: Int, cutoffHz: Double = CUTOFF_HZ): FloatArray {
        require(rate > 0) { "rate must be > 0, got $rate" }
        require(cutoffHz > 0.0 && cutoffHz < rate / 2.0) {
            "cutoff $cutoffHz must lie between 0 and the Nyquist rate ${rate / 2}"
        }
        if (samples.isEmpty()) return FloatArray(0)

        val pad = minOf(EDGE_PAD, samples.size)
        val padded = FloatArray(samples.size + 2 * pad)
        samples.copyInto(padded, pad)
        padded.fill(samples.first(), 0, pad)
        padded.fill(samples.last(), pad + samples.size, padded.size)

        val sections = sections(rate, cutoffHz)
        var signal = padded
        for (section in sections) signal = section.apply(signal)
        signal.reverse()
        for (section in sections) signal = section.apply(signal)
        signal.reverse()

        return signal.copyOfRange(pad, pad + samples.size)
    }

    internal fun sections(rate: Int, cutoffHz: Double): List<Biquad> =
        BUTTERWORTH_Q.map { q -> lowpass(rate, cutoffHz, q) }

    private fun lowpass(rate: Int, cutoffHz: Double, q: Double): Biquad {
        val w0 = 2.0 * PI * cutoffHz / rate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val a0 = 1.0 + alpha
        val b0 = (1.0 - cosW0) / 2.0
        return Biquad(
            b0 = b0 / a0,
            b1 = (1.0 - cosW0) / a0,
            b2 = b0 / a0,
            a1 = (-2.0 * cosW0) / a0,
            a2 = (1.0 - alpha) / a0,
        )
    }

    /** One direct-form-I biquad carrying its own state. */
    internal class Biquad(
        private val b0: Double,
        private val b1: Double,
        private val b2: Double,
        private val a1: Double,
        private val a2: Double,
    ) {
        fun apply(input: FloatArray): FloatArray {
            val out = FloatArray(input.size)
            var x1 = 0.0
            var x2 = 0.0
            var y1 = 0.0
            var y2 = 0.0
            for (i in input.indices) {
                val x0 = input[i].toDouble()
                val y0 = b0 * x0 + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
                out[i] = y0.toFloat()
                x2 = x1
                x1 = x0
                y2 = y1
                y1 = y0
            }
            return out
        }
    }
}
