package com.flowtimer.audio

import kotlin.math.roundToInt

/**
 * Peak envelope for the editor (Bauplan §7.2): [columns] columns across the
 * whole track, each holding the largest absolute sample. Normalised to the
 * 99.5th percentile so a single click cannot flatten the rest of the song.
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
    private var consumed = 0L

    fun add(samples: FloatArray, from: Int = 0, to: Int = samples.size) {
        for (i in from until to) {
            val column = ((consumed * columns) / totalSamples).toInt().coerceIn(0, columns - 1)
            val magnitude = if (samples[i] < 0f) -samples[i].toDouble() else samples[i].toDouble()
            if (magnitude > peaks[column]) peaks[column] = magnitude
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
}
