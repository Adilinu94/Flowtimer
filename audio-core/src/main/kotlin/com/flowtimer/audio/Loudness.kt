package com.flowtimer.audio

import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.tan

/**
 * Integrated loudness after ITU-R BS.1770-4 (port of `Lautheit.kt` from the
 * Audioplayer project, Bauplan §5.1 / N1).
 *
 * K-weighting is two biquads (high shelf + high pass) whose coefficients are
 * derived per sample rate via the bilinear transform. 400-ms blocks with a
 * 100-ms step, absolute gate at -70 LUFS, relative gate 10 dB below the
 * pre-average, offset -0.691 dB.
 *
 * The only deliberate difference to the original: [targetGain] also knows the
 * sample peak, so quiet tracks may be boosted — but only as far as -1 dBFS
 * allows. The original could not boost at all because it had no peak value,
 * which would leave quiet songs quiet in the random mode (N1).
 */
object Loudness {

    /** Target loudness for playback (N1). */
    const val TARGET_LUFS = -14.0

    /** +/-6 dB around unity: more would be audible as a different mix. */
    const val MIN_GAIN = 0.5
    const val MAX_GAIN = 2.0

    /** -1 dBFS. Above this a 16-bit master clips audibly. */
    private const val PEAK_CEILING = 0.891

    private const val BLOCK_SECONDS = 0.400
    private const val STEP_SECONDS = 0.100
    private const val ABSOLUTE_GATE_LUFS = -70.0
    private const val RELATIVE_GATE_DB = -10.0
    private const val OFFSET_DB = -0.691

    private const val SHELF_F0 = 1681.974450955533
    private const val SHELF_G = 3.999843853973347
    private const val SHELF_Q = 0.7071752369554196
    private const val HIGHPASS_F0 = 38.13547087602444
    private const val HIGHPASS_Q = 0.5003270373238773

    /**
     * Gain that brings [lufs] to [TARGET_LUFS], clamped to [MIN_GAIN]..[MAX_GAIN]
     * and limited so the loudest sample stays at or below -1 dBFS.
     */
    fun targetGain(lufs: Double, samplePeak: Double): Double {
        if (!lufs.isFinite()) return 1.0
        val desired = 10.0.pow((TARGET_LUFS - lufs) / 20.0)
        val peakLimited = if (samplePeak > 1e-6) PEAK_CEILING / samplePeak else desired
        return min(desired, peakLimited).coerceIn(MIN_GAIN, MAX_GAIN)
    }

    private fun shelf(rate: Int): Pair<DoubleArray, DoubleArray> {
        val k = tan(PI * SHELF_F0 / rate)
        val vh = 10.0.pow(SHELF_G / 20.0)
        val vb = vh.pow(0.4996667741545416)
        val a0 = 1.0 + k / SHELF_Q + k * k
        val b = doubleArrayOf(
            (vh + vb * k / SHELF_Q + k * k) / a0,
            2.0 * (k * k - vh) / a0,
            (vh - vb * k / SHELF_Q + k * k) / a0,
        )
        val a = doubleArrayOf(1.0, 2.0 * (k * k - 1.0) / a0, (1.0 - k / SHELF_Q + k * k) / a0)
        return b to a
    }

    private fun highpass(rate: Int): Pair<DoubleArray, DoubleArray> {
        val k = tan(PI * HIGHPASS_F0 / rate)
        val a0 = 1.0 + k / HIGHPASS_Q + k * k
        val b = doubleArrayOf(1.0, -2.0, 1.0)
        val a = doubleArrayOf(1.0, 2.0 * (k * k - 1.0) / a0, (1.0 - k / HIGHPASS_Q + k * k) / a0)
        return b to a
    }

    internal fun shelfCoefficients(rate: Int): Pair<DoubleArray, DoubleArray> = shelf(rate)
    internal fun highpassCoefficients(rate: Int): Pair<DoubleArray, DoubleArray> = highpass(rate)

    /** Causal biquad (direct form I), same as `lfilter` in the prototype. */
    internal fun biquad(x: FloatArray, b: DoubleArray, a: DoubleArray): DoubleArray {
        val y = DoubleArray(x.size)
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
        for (i in x.indices) {
            val x0 = x[i].toDouble()
            val y0 = b[0] * x0 + b[1] * x1 + b[2] * x2 - a[1] * y1 - a[2] * y2
            y[i] = y0
            x2 = x1
            x1 = x0
            y2 = y1
            y1 = y0
        }
        return y
    }

    /** Integrated loudness of a whole signal. */
    fun integrated(mono: FloatArray, rate: Int): Double {
        if (mono.isEmpty()) return Double.NEGATIVE_INFINITY
        val collector = Collector(rate)
        collector.add(mono, 0, mono.size)
        return collector.integrated()
    }

    internal fun fromBlockEnergies(blocks: DoubleArray): Double {
        if (blocks.isEmpty()) return Double.NEGATIVE_INFINITY
        val loudness = DoubleArray(blocks.size) { toLufs(blocks[it]) }
        val aboveAbsolute = BooleanArray(blocks.size) { loudness[it] > ABSOLUTE_GATE_LUFS }
        if (aboveAbsolute.none { it }) return Double.NEGATIVE_INFINITY

        var sum = 0.0
        var count = 0
        for (i in blocks.indices) {
            if (aboveAbsolute[i]) {
                sum += blocks[i]
                count++
            }
        }
        val preAverage = toLufs(sum / count)

        var gatedSum = 0.0
        var gatedCount = 0
        for (i in blocks.indices) {
            if (aboveAbsolute[i] && loudness[i] > preAverage + RELATIVE_GATE_DB) {
                gatedSum += blocks[i]
                gatedCount++
            }
        }
        return if (gatedCount == 0) Double.NEGATIVE_INFINITY else toLufs(gatedSum / gatedCount)
    }

    private fun toLufs(meanSquare: Double): Double =
        if (meanSquare <= 0.0) Double.NEGATIVE_INFINITY else OFFSET_DB + 10.0 * log10(meanSquare)

    /**
     * Streaming K-weighting plus 400-ms block means. Keeps the filter state and
     * a ring buffer of the last block, so a decoder that hands over arbitrary
     * chunks never needs the whole signal in memory.
     */
    class Collector(rate: Int) {

        private val blockLength = max(1, (BLOCK_SECONDS * rate).toInt())
        private val step = max(1, (STEP_SECONDS * rate).toInt())
        private val ring = DoubleArray(blockLength)
        private var position = 0
        private var sum = 0.0
        private var count = 0
        private val blocks = ArrayList<Double>()

        private val shelfB: DoubleArray
        private val shelfA: DoubleArray
        private val highpassB: DoubleArray
        private val highpassA: DoubleArray

        private val shelfState = DoubleArray(4)
        private val highpassState = DoubleArray(4)

        init {
            val (b1, a1) = shelf(rate)
            shelfB = b1
            shelfA = a1
            val (b2, a2) = highpass(rate)
            highpassB = b2
            highpassA = a2
        }

        fun add(samples: FloatArray, from: Int = 0, to: Int = samples.size) {
            for (i in from until to) addSample(samples[i].toDouble())
        }

        fun addSample(value: Double) {
            val filtered = filter(highpassB, highpassA, filter(shelfB, shelfA, value, shelfState), highpassState)
            val square = filtered * filtered
            sum += square - ring[position]
            ring[position] = square
            position++
            if (position == blockLength) position = 0
            count++
            if (count >= blockLength && (count - blockLength) % step == 0) {
                blocks.add(sum / blockLength)
            }
        }

        fun integrated(): Double = fromBlockEnergies(blocks.toDoubleArray())

        private fun filter(b: DoubleArray, a: DoubleArray, x: Double, state: DoubleArray): Double {
            val y = b[0] * x + b[1] * state[0] + b[2] * state[1] - a[1] * state[2] - a[2] * state[3]
            state[1] = state[0]
            state[0] = x
            state[3] = state[2]
            state[2] = y
            return y
        }
    }
}
