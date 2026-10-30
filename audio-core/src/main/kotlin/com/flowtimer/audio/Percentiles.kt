package com.flowtimer.audio

import kotlin.math.floor

/**
 * Percentile with linear interpolation, matching the numpy behaviour the
 * Audioplayer prototype relied on (`np.percentile`, default interpolation).
 * Values are not modified; the array is copied for sorting.
 */
object Percentiles {

    fun of(values: DoubleArray, percentile: Double): Double {
        require(percentile in 0.0..100.0) { "percentile must be within 0..100, got $percentile" }
        if (values.isEmpty()) return 0.0
        if (values.size == 1) return values[0]
        val sorted = values.copyOf()
        sorted.sort()
        val position = (sorted.size - 1) * percentile / 100.0
        val lower = floor(position).toInt()
        val upper = minOf(lower + 1, sorted.size - 1)
        val fraction = position - lower
        return sorted[lower] * (1.0 - fraction) + sorted[upper] * fraction
    }
}
