package com.flowtimer.audio

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Test signal generators — no binary fixtures, everything is reproducible. */
internal object Signals {

    fun silence(rate: Int, seconds: Double): FloatArray =
        FloatArray((rate * seconds).toInt())

    fun sine(
        rate: Int,
        seconds: Double,
        freqHz: Double,
        amplitude: Double,
        phase: Double = 0.0,
    ): FloatArray {
        val size = (rate * seconds).toInt()
        return FloatArray(size) {
            (amplitude * sin(2.0 * PI * freqHz * it / rate + phase)).toFloat()
        }
    }

    /** White noise in -amplitude..amplitude; RMS is amplitude / sqrt(3). */
    fun noise(rate: Int, seconds: Double, amplitude: Double, seed: Long = 42L): FloatArray {
        val random = Random(seed)
        val size = (rate * seconds).toInt()
        return FloatArray(size) { ((random.nextDouble() * 2.0 - 1.0) * amplitude).toFloat() }
    }

    fun concat(vararg parts: FloatArray): FloatArray {
        val total = parts.sumOf { it.size }
        val out = FloatArray(total)
        var offset = 0
        for (part in parts) {
            part.copyInto(out, offset)
            offset += part.size
        }
        return out
    }

    /** Amplitude of the component at [freqHz] (Goertzel), for alias checks. */
    fun amplitudeAt(
        samples: FloatArray,
        rate: Int,
        freqHz: Double,
        from: Int = 0,
        to: Int = samples.size,
    ): Double {
        val count = to - from
        if (count <= 0) return 0.0
        val w = 2.0 * PI * freqHz / rate
        val coefficient = 2.0 * kotlin.math.cos(w)
        var s1 = 0.0
        var s2 = 0.0
        for (i in from until to) {
            val s0 = samples[i] + coefficient * s1 - s2
            s2 = s1
            s1 = s0
        }
        val real = s1 - s2 * kotlin.math.cos(w)
        val imaginary = s2 * sin(w)
        return 2.0 * kotlin.math.sqrt(real * real + imaginary * imaginary) / count
    }

    /** RMS over a window; skips the first and last quarter second by default. */
    fun rms(samples: FloatArray, rate: Int, skipSeconds: Double = 0.25): Double {
        val skip = (rate * skipSeconds).toInt().coerceAtMost(samples.size / 2)
        val from = skip
        val to = samples.size - skip
        if (to <= from) return 0.0
        var sum = 0.0
        for (i in from until to) sum += samples[i].toDouble() * samples[i]
        return kotlin.math.sqrt(sum / (to - from))
    }

    fun db(ratio: Double): Double = 20.0 * kotlin.math.log10(ratio)
}
