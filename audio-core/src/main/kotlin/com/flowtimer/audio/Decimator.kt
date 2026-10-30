package com.flowtimer.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Decimates the native decode rate to [TARGET_RATE] for the bass path
 * (Bauplan §7.1). The BassSplit needs a signal it can hold in memory and run
 * backwards through; at 6 kHz that is 17 MB for 12 minutes instead of 57 MB at
 * 48 kHz.
 *
 * Windowed-sinc FIR (Blackman, cutoff 2.4 kHz) with a 256-phase lookup table,
 * so no sine is computed per output sample. Stateful: [process] may be called
 * with arbitrary chunks and produces exactly the same samples as one call with
 * the whole signal, provided [finish] is called at the end in both cases.
 */
class Decimator(
    private val sourceRate: Int,
    private val targetRate: Int = TARGET_RATE,
) {
    init {
        require(targetRate > 0) { "target rate must be > 0, got $targetRate" }
        require(sourceRate > targetRate) {
            "decimation needs a source rate above the target, got $sourceRate -> $targetRate"
        }
    }

    private val phases: Array<DoubleArray> = Array(PHASE_COUNT) { phase ->
        val fraction = phase.toDouble() / PHASE_COUNT
        val taps = DoubleArray(TAPS)
        var sum = 0.0
        for (k in 0 until TAPS) {
            val t = (k - HALF).toDouble() - fraction
            val normalizedCutoff = CUTOFF_HZ / sourceRate
            val sinc = if (abs(t) < 1e-9) {
                2.0 * normalizedCutoff
            } else {
                sin(2.0 * PI * normalizedCutoff * t) / (PI * t)
            }
            val window = blackman(t)
            taps[k] = sinc * window
            sum += taps[k]
        }
        require(sum != 0.0) { "degenerate filter taps at phase $phase" }
        DoubleArray(TAPS) { taps[it] / sum }
    }

    private var buffer = FloatArray(INITIAL_CAPACITY)
    private var size = 0

    /** Absolute index of `buffer[0]` in the input stream. */
    private var start = 0L
    private var nextOutput = 0L
    private var finished = false

    init {
        // The filter needs HALF samples of history before the first input sample;
        // without it the first output would index below the buffer.
        buffer.fill(0f, 0, HALF)
        size = HALF
        start = -HALF.toLong()
    }

    fun process(samples: FloatArray, from: Int = 0, to: Int = samples.size): FloatArray {
        require(!finished) { "process after finish" }
        append(samples, from, to)
        return drain()
    }

    /** Feeds the tail through the filter and returns whatever is still pending. */
    fun finish(): FloatArray {
        if (finished) return FloatArray(0)
        append(FloatArray(HALF), 0, HALF)
        finished = true
        return drain()
    }

    private fun append(samples: FloatArray, from: Int, to: Int) {
        val count = to - from
        if (count <= 0) return
        ensureCapacity(size + count)
        samples.copyInto(buffer, size, from, to)
        size += count
    }

    private fun drain(): FloatArray {
        var out = FloatArray(maxOf(64, estimatedPending()))
        var written = 0
        val ratio = sourceRate.toDouble() / targetRate
        while (true) {
            val position = nextOutput * ratio
            val center = floor(position).toLong()
            if (center + HALF >= start + size) break
            val taps = phases[phaseIndex(position - center)]
            val first = (center - HALF - start).toInt()
            var sum = 0.0
            for (k in 0 until TAPS) sum += taps[k] * buffer[first + k]
            if (written == out.size) out = out.copyOf(out.size * 2)
            out[written++] = sum.toFloat()
            nextOutput++
        }
        trim()
        return if (written == out.size) out else out.copyOf(written)
    }

    private fun estimatedPending(): Int {
        if (size <= 0) return 0
        val remaining = start + size - HALF - floor(nextOutput * sourceRate.toDouble() / targetRate)
        if (remaining <= 0) return 0
        return (remaining * targetRate / sourceRate + 2).toInt()
    }

    private fun trim() {
        val keepFrom = maxOf(start, floor(nextOutput * sourceRate.toDouble() / targetRate).toLong() - HALF)
        val drop = (keepFrom - start).toInt()
        if (drop <= 0) return
        if (drop >= size) {
            start += size
            size = 0
            return
        }
        buffer.copyInto(buffer, 0, drop, size)
        size -= drop
        start = keepFrom
    }

    private fun ensureCapacity(required: Int) {
        if (required <= buffer.size) return
        var capacity = buffer.size
        while (capacity < required) capacity = capacity * 3 / 2 + 16
        buffer = buffer.copyOf(capacity)
    }

    private fun phaseIndex(fraction: Double): Int {
        val index = (fraction * PHASE_COUNT).toInt()
        return index.coerceIn(0, PHASE_COUNT - 1)
    }

    private fun blackman(t: Double): Double {
        val u = (t + HALF) / (2.0 * HALF)
        return 0.42 - 0.5 * cos(2.0 * PI * u) + 0.08 * cos(4.0 * PI * u)
    }

    companion object {
        const val TARGET_RATE = 6_000
        const val CUTOFF_HZ = 2_400.0
        const val TAPS = 127
        const val PHASE_COUNT = 256
        private const val HALF = (TAPS - 1) / 2
        private const val INITIAL_CAPACITY = 4_096
    }
}
