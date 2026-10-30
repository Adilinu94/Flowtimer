package com.flowtimer.audio

import kotlin.math.log10

/**
 * Energy per 20-ms frame in dB (Bauplan §7.3). The analysis counts in
 * milliseconds, never in samples, so the sample rate only decides how many
 * samples a frame holds.
 *
 * Band separation happens in *linear* energy: the high band is
 * `total - bass`, and only then converted to dB. Subtracting dB values would
 * be wrong and is the classic mistake here.
 */
object FrameEnergy {

    const val FRAME_MS = 20
    private const val FLOOR_DB = -80.0
    private const val EPSILON = 1e-10

    fun samplesPerFrame(rate: Int): Int {
        require(rate > 0) { "rate must be > 0, got $rate" }
        return rate * FRAME_MS / 1000
    }

    fun frameCount(sampleCount: Int, rate: Int): Int =
        if (sampleCount <= 0) 0 else sampleCount / samplesPerFrame(rate)

    /** Mean square per frame; a trailing partial frame is ignored. */
    fun frameMeanSquares(samples: FloatArray, rate: Int): DoubleArray {
        val perFrame = samplesPerFrame(rate)
        val count = samples.size / perFrame
        val out = DoubleArray(count)
        for (frame in 0 until count) {
            var sum = 0.0
            val start = frame * perFrame
            for (i in start until start + perFrame) sum += samples[i].toDouble() * samples[i]
            out[frame] = sum / perFrame
        }
        return out
    }

    fun toDb(meanSquares: DoubleArray): DoubleArray =
        DoubleArray(meanSquares.size) { index ->
            val value = 10.0 * log10(meanSquares[index] + EPSILON)
            value.coerceIn(FLOOR_DB, 0.0)
        }

    /** Linear residual energy, never negative. */
    fun residual(total: DoubleArray, part: DoubleArray): DoubleArray {
        val count = minOf(total.size, part.size)
        return DoubleArray(count) { index ->
            val rest = total[index] - part[index]
            if (rest > 0.0) rest else 0.0
        }
    }

    /**
     * Accumulates frame energies across chunk boundaries. A decoder hands over
     * blocks that almost never end on a frame boundary; without this the last
     * frame of every chunk would be truncated and read as a level drop.
     */
    class Accumulator(rate: Int) {

        private val perFrame = samplesPerFrame(rate)
        private var sum = 0.0
        private var filled = 0
        private val frames = ArrayList<Double>()

        fun add(samples: FloatArray, from: Int = 0, to: Int = samples.size) {
            for (i in from until to) {
                val value = samples[i].toDouble()
                sum += value * value
                filled++
                if (filled == perFrame) {
                    frames.add(sum / perFrame)
                    sum = 0.0
                    filled = 0
                }
            }
        }

        fun meanSquares(): DoubleArray = frames.toDoubleArray()
    }
}
