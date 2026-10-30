package com.flowtimer.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Reproducible 128 BPM fixture material with a known structure, so the
 * detector can be measured against ground truth instead of against itself.
 *
 * `build` deliberately carries no low end at all: its kick sits at 400 Hz and
 * the snare consists of three high partials, so the only bass onset in a
 * `build`/`full` arrangement is the real drop.
 */
internal object SyntheticTrack {

    const val RATE = 44_100
    const val BPM = 128.0

    private const val BASS_HZ = 55.0
    private const val BASS_AMPLITUDE = 0.3
    private const val KICK_DECAY_MS = 25.0

    /** 60 / 128 s per beat, i.e. 20 671.875 samples — not on a sample boundary. */
    val beatSamples: Double = RATE * 60.0 / BPM

    fun silence(seconds: Double): FloatArray = FloatArray((RATE * seconds).toInt())

    fun noise(seconds: Double, amplitude: Double = 0.25): FloatArray =
        Signals.noise(RATE, seconds, amplitude)

    /** Drums only, no bass: kick at 400 Hz, snare on every beat. */
    fun build(seconds: Double): FloatArray = section(seconds, withBass = false)

    /** Kick at 55 Hz on every beat, snare on 2 and 4, plus a steady 55 Hz bass. */
    fun full(seconds: Double): FloatArray = section(seconds, withBass = true)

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

    fun bands(samples: FloatArray, rate: Int = RATE): Bands {
        val total = FrameEnergy.frameMeanSquares(samples, rate)
        val decimator = Decimator(rate)
        val bassSamples = concat(decimator.process(samples), decimator.finish())
        val low = BassSplit.lowpassZeroPhase(bassSamples, Decimator.TARGET_RATE)
        val bass = FrameEnergy.frameMeanSquares(low, Decimator.TARGET_RATE)

        val frames = minOf(total.size, bass.size)
        val totalFrames = total.copyOf(frames)
        val bassFrames = bass.copyOf(frames)
        return Bands(
            totalDb = FrameEnergy.toDb(totalFrames),
            bassDb = FrameEnergy.toDb(bassFrames),
            highDb = FrameEnergy.toDb(FrameEnergy.residual(totalFrames, bassFrames)),
        )
    }

    data class Bands(
        val totalDb: DoubleArray,
        val bassDb: DoubleArray,
        val highDb: DoubleArray,
    )

    /** The three bands are the same ones [TrackAnalysisPipeline] derives. */
    private fun section(seconds: Double, withBass: Boolean): FloatArray {
        val out = FloatArray((RATE * seconds).toInt())
        if (withBass) {
            for (i in out.indices) {
                out[i] += (BASS_AMPLITUDE * sin(2.0 * PI * BASS_HZ * i / RATE)).toFloat()
            }
        }
        var beat = 0
        while (true) {
            val at = (beat * beatSamples).roundToInt()
            if (at >= out.size) break
            if (withBass) {
                addKick(out, at, BASS_HZ, KICK_DECAY_MS, amplitude = 0.5)
                if (beat % 4 == 1 || beat % 4 == 3) addSnare(out, at, amplitude = 0.4)
            } else {
                addKick(out, at, 400.0, KICK_DECAY_MS, amplitude = 0.4)
                addSnare(out, at, amplitude = 0.4)
            }
            beat++
        }
        return out
    }

    private fun addKick(out: FloatArray, at: Int, freqHz: Double, decayMs: Double, amplitude: Double) {
        val tau = RATE * decayMs / 1_000.0
        val length = minOf(out.size - at, (tau * 4).toInt())
        for (i in 0 until length) {
            val tone = sin(2.0 * PI * freqHz * i / RATE)
            out[at + i] += (amplitude * tone * exp(-i / tau)).toFloat()
        }
    }

    private fun addSnare(out: FloatArray, at: Int, amplitude: Double) {
        val partials = doubleArrayOf(2_000.0, 3_200.0, 4_500.0)
        val tau = RATE * 0.08
        val length = minOf(out.size - at, (tau * 5).toInt())
        for (i in 0 until length) {
            val envelope = exp(-i / tau)
            var tone = 0.0
            for ((index, freqHz) in partials.withIndex()) {
                tone += sin(2.0 * PI * freqHz * i / RATE + index * 0.7)
            }
            out[at + i] += (amplitude * tone / partials.size * envelope).toFloat()
        }
    }
}
