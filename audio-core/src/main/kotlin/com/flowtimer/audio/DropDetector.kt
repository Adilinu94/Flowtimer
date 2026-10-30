package com.flowtimer.audio

import kotlin.math.abs
import kotlin.math.min

/**
 * Drop detection on 20 ms frames (Bauplan §7.3), ported from the Audioplayer
 * prototype with a fixed 2 s analysis unit instead of a beat grid.
 *
 * Each unit is scored by how much total and bass energy rises across it
 * ([JUMP_LOOKAHEAD] units on both sides). A candidate is only accepted inside
 * an active passage, at least [MIN_JUMP_DB] above the surrounding level and at
 * least [RELATIVE_JUMP] of the strongest jump, and drops keep
 * [MIN_SPACING_MS] apart so one build-up cannot fill the list.
 */
object DropDetector {

    const val UNIT_MS = 2_000
    const val FRAME_MS = 20
    const val MAX_DROPS = 4

    /** Units averaged before and after a candidate. */
    const val JUMP_LOOKAHEAD = 4

    /** Absolute floor; the original needed 9 dB over three lines. */
    const val MIN_JUMP_DB = 6.0

    /** A candidate must reach this fraction of the best jump. */
    const val RELATIVE_JUMP = 0.4

    const val MIN_SPACING_MS = 24_000L

    private const val NOISE_FLOOR_DB = 0.0
    private const val BASS_MASK_DB = 10.0
    private const val HIGH_MASK_DB = 9.0
    private const val MASK_UNITS = 4
    private const val MASK_MIN_ACTIVE = 3

    /**
     * The relative mask has no bottom: a track without any bass would have a
     * p90 of -80 dB and count as active everywhere. -60 dB lies below any real
     * bass part and above the -80 dB frame floor, so a loud section without a
     * low end is rejected.
     */
    private const val BASS_ACTIVE_FLOOR_DB = -60.0

    /** Fewer units than this carry no usable structure — the original `n < 16`. */
    private const val MIN_UNITS = 16

    fun detect(
        totalDb: DoubleArray,
        bassDb: DoubleArray,
        highDb: DoubleArray,
        unitMs: Int = UNIT_MS,
        frameMs: Int = FRAME_MS,
    ): List<DropCandidate> {
        require(totalDb.size == bassDb.size && bassDb.size == highDb.size) {
            "bands must share a frame count, got ${totalDb.size}/${bassDb.size}/${highDb.size}"
        }
        require(unitMs > 0 && frameMs > 0) { "unitMs and frameMs must be > 0" }
        val framesPerUnit = unitMs / frameMs
        if (framesPerUnit <= 0) return emptyList()

        val unitCount = totalDb.size / framesPerUnit
        if (unitCount < MIN_UNITS) return emptyList()

        val total = unitMeans(totalDb, unitCount, framesPerUnit)
        val bass = unitMeans(bassDb, unitCount, framesPerUnit)
        val high = unitMeans(highDb, unitCount, framesPerUnit)

        val jumps = jumps(total, bass)
        val active = activityMask(bass, high)

        val best = jumps.max()
        if (best < MIN_JUMP_DB) return emptyList()
        val floor = maxOf(MIN_JUMP_DB, RELATIVE_JUMP * best)

        // Strongest jump first; ties keep the earlier unit.
        val order = (0 until unitCount).sortedWith(
            compareByDescending<Int> { jumps[it] }.thenBy { it },
        )
        val accepted = mutableListOf<Int>()
        for (unit in order) {
            if (accepted.size >= MAX_DROPS) break
            if (jumps[unit] < floor) break
            if (!active[unit]) continue
            if (accepted.any { abs(it - unit) * unitMs < MIN_SPACING_MS }) continue
            accepted += unit
        }

        return accepted.sorted().map { unit ->
            DropCandidate(timeMs = unit.toLong() * unitMs, score = jumps[unit])
        }
    }

    private fun unitMeans(frames: DoubleArray, unitCount: Int, framesPerUnit: Int): DoubleArray {
        val out = DoubleArray(unitCount)
        for (unit in 0 until unitCount) {
            val from = unit * framesPerUnit
            var sum = 0.0
            for (i in from until from + framesPerUnit) sum += frames[i]
            out[unit] = sum / framesPerUnit
        }
        return out
    }

    private fun jumps(total: DoubleArray, bass: DoubleArray): DoubleArray {
        val prefixTotal = prefixSums(total)
        val prefixBass = prefixSums(bass)
        val look = JUMP_LOOKAHEAD
        return DoubleArray(total.size) { unit ->
            if (unit < look || unit + look > total.size) {
                NOISE_FLOOR_DB
            } else {
                (average(prefixTotal, unit, unit + look) - average(prefixTotal, unit - look, unit)) +
                    (average(prefixBass, unit, unit + look) - average(prefixBass, unit - look, unit))
            }
        }
    }

    private fun activityMask(bass: DoubleArray, high: DoubleArray): BooleanArray {
        val bassFloor = maxOf(Percentiles.of(bass, 90.0) - BASS_MASK_DB, BASS_ACTIVE_FLOOR_DB)
        val highFloor = Percentiles.of(high, 90.0) - HIGH_MASK_DB
        val active = BooleanArray(bass.size) { bass[it] > bassFloor && high[it] > highFloor }
        return BooleanArray(bass.size) { unit ->
            var count = 0
            for (i in unit until min(unit + MASK_UNITS, bass.size)) if (active[i]) count++
            count >= MASK_MIN_ACTIVE
        }
    }

    private fun prefixSums(values: DoubleArray): DoubleArray {
        val prefix = DoubleArray(values.size + 1)
        for (i in values.indices) prefix[i + 1] = prefix[i] + values[i]
        return prefix
    }

    private fun average(prefix: DoubleArray, from: Int, to: Int): Double {
        val count = to - from
        if (count <= 0) return NOISE_FLOOR_DB
        return (prefix[to] - prefix[from]) / count
    }
}
