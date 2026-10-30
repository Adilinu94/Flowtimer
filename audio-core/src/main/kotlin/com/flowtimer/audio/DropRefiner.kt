package com.flowtimer.audio

/**
 * Moves a coarse drop onto the actual bass entry (Bauplan §7.3): the search
 * runs ±[SEARCH_MS] around the unit start in [STEP_MS] steps and maximises the
 * bass rise across the point, so the result is frame accurate instead of only
 * unit accurate. Replaces the bar snapping of the prototype.
 */
object DropRefiner {

    const val SEARCH_MS = 1_000
    const val WINDOW_MS = 500
    const val STEP_MS = 20

    fun refine(unitStartMs: Long, bassDb: DoubleArray, frameMs: Int = DropDetector.FRAME_MS): Long {
        require(frameMs > 0) { "frameMs must be > 0, got $frameMs" }
        if (bassDb.isEmpty()) return unitStartMs

        val step = STEP_MS / frameMs
        if (step <= 0) return unitStartMs
        val window = WINDOW_MS / frameMs
        val search = SEARCH_MS / frameMs
        if (window <= 0) return unitStartMs

        val prefix = DoubleArray(bassDb.size + 1)
        for (i in bassDb.indices) prefix[i + 1] = prefix[i] + bassDb[i]

        val centre = (unitStartMs / frameMs).toInt()
        var bestFrame = -1
        var bestScore = Double.NEGATIVE_INFINITY
        var offset = -search
        while (offset <= search) {
            val frame = centre + offset
            offset += step
            if (frame - window < 0 || frame + window > bassDb.size) continue
            val after = (prefix[frame + window] - prefix[frame]) / window
            val before = (prefix[frame] - prefix[frame - window]) / window
            val score = after - before
            if (score > bestScore) {
                bestScore = score
                bestFrame = frame
            }
        }

        return if (bestFrame < 0) unitStartMs else bestFrame.toLong() * frameMs
    }
}
