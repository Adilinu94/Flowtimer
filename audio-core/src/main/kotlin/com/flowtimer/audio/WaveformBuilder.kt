package com.flowtimer.audio

import kotlin.math.roundToInt

/**
 * Peak envelope for the editor (Bauplan §7.2, Referenz Audioplayer): [columns]
 * columns across the whole track, each holding the maximum of two short probe
 * windows (start and middle of the column). A full-column maximum would hit the
 * loudest transient almost everywhere and turn compressed tracks into a solid
 * block. Normalised to the 99.5th percentile so a single click cannot flatten
 * the rest of the song.
 *
 * Streaming, because the decoder never hands over the whole track at once.
 */
class WaveformBuilder(
    private val totalSamples: Int,
    val columns: Int = Waveform.COLUMN_COUNT,
) {
    init {
        require(totalSamples > 0) { "total samples must be > 0, got $totalSamples" }
        require(columns > 0) { "columns must be > 0, got $columns" }
    }

    private val peaks = DoubleArray(columns)
    private val samplesPerColumn = totalSamples.toDouble() / columns
    private val probeLength = minOf(PROBE_SAMPLES, samplesPerColumn.toInt().coerceAtLeast(1))
    private var consumed = 0L

    fun add(samples: FloatArray, from: Int = 0, to: Int = samples.size) {
        for (i in from until to) {
            val column = ((consumed * columns) / totalSamples).toInt().coerceIn(0, columns - 1)
            val columnStart = (column.toLong() * totalSamples) / columns
            val offset = consumed - columnStart
            val middle = samplesPerColumn / 2.0
            val inFirstProbe = offset < probeLength
            val inSecondProbe = offset >= middle && offset < middle + probeLength
            if (inFirstProbe || inSecondProbe) {
                val magnitude = if (samples[i] < 0f) -samples[i].toDouble() else samples[i].toDouble()
                if (magnitude > peaks[column]) peaks[column] = magnitude
            }
            consumed++
        }
    }

    fun build(): Waveform {
        // A sparse envelope (a single click in silence) has a p99.5 of zero;
        // the peak fallback keeps such a track visible without weakening the
        // click protection for real music.
        val percentile = Percentiles.of(peaks, 99.5)
        val normaliser = if (percentile > 0.0) percentile else (peaks.maxOrNull() ?: 0.0)
        val scaled = if (normaliser <= 0.0) {
            List(columns) { 0.toShort() }
        } else {
            List(columns) { index ->
                val ratio = (peaks[index] / normaliser).coerceIn(0.0, 1.0)
                (ratio * Waveform.PEAK_MAX).roundToInt().toShort()
            }
        }
        return Waveform(scaled, columns)
    }

    private companion object {
        /** Wie in der Audioplayer-Referenz: 256 Frames, bei 44,1 kHz rund 5,8 ms. */
        const val PROBE_SAMPLES = 256
    }
}
