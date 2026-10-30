package com.flowtimer.audio

/**
 * Turns one decode pass into a [TrackAnalysis] (Bauplan §7): waveform, loudness,
 * band energies and drops all come out of the same samples, so a 12-minute track
 * is read once and never held in memory at full rate.
 *
 * All stages are streaming and chunk-independent; the only thing buffered is the
 * bass path, decimated to [Decimator.TARGET_RATE] (12 min at 44.1 kHz is roughly
 * 4.3 M floats, about 17 MB, instead of 127 MB at full rate).
 */
class TrackAnalysisPipeline(
    private val sampleRate: Int,
    private val durationMs: Long,
    columns: Int = Waveform.COLUMN_COUNT,
) {

    init {
        require(sampleRate > 0) { "sampleRate must be > 0, got $sampleRate" }
        require(durationMs > 0) { "durationMs must be > 0, got $durationMs" }
    }

    private val totalSamples = ((durationMs * sampleRate) / 1_000).toInt().coerceAtLeast(1)

    private val waveformBuilder = WaveformBuilder(totalSamples, columns)
    private val loudness = Loudness.Collector(sampleRate)
    private val frameAccumulator = FrameEnergy.Accumulator(sampleRate)
    private val decimator = Decimator(sampleRate)

    private var bass = FloatArray(INITIAL_BASS_SAMPLES)
    private var bassSize = 0
    private var samplePeak = 0.0
    private var analysis: TrackAnalysis? = null

    fun feed(samples: FloatArray, from: Int = 0, to: Int = samples.size) {
        if (to <= from) return
        check(analysis == null) { "feed after finish" }

        waveformBuilder.add(samples, from, to)
        for (i in from until to) {
            val magnitude = if (samples[i] < 0f) -samples[i].toDouble() else samples[i].toDouble()
            if (magnitude > samplePeak) samplePeak = magnitude
        }
        loudness.add(samples, from, to)
        frameAccumulator.add(samples, from, to)
        append(decimator.process(samples, from, to))
    }

    fun finish(): TrackAnalysis {
        analysis?.let { return it }

        append(decimator.finish())
        val low = BassSplit.lowpassZeroPhase(bass.copyOf(bassSize), Decimator.TARGET_RATE)
        val bassFrames = FrameEnergy.frameMeanSquares(low, Decimator.TARGET_RATE)
        val totalFrames = frameAccumulator.meanSquares()

        // The two paths may differ by one frame at the tail; only whole pairs
        // keep the bands comparable.
        val frameCount = minOf(totalFrames.size, bassFrames.size)
        val total = DoubleArray(frameCount) { totalFrames[it] }
        val bassBand = DoubleArray(frameCount) { bassFrames[it] }
        val totalDb = FrameEnergy.toDb(total)
        val bassDb = FrameEnergy.toDb(bassBand)
        val highDb = FrameEnergy.toDb(FrameEnergy.residual(total, bassBand))

        val drops = DropDetector.detect(totalDb, bassDb, highDb).map { candidate ->
            val refined = DropRefiner.refine(candidate.timeMs, bassDb).coerceIn(0L, durationMs)
            DropCandidate(refined, candidate.score)
        }

        return TrackAnalysis(
            durationMs = durationMs,
            waveform = waveformBuilder.build(),
            drops = drops,
            primaryDropIndex = 0,
            gain = Loudness.targetGain(loudness.integrated(), samplePeak),
        ).also { analysis = it }
    }

    private fun append(samples: FloatArray) {
        if (samples.isEmpty()) return
        val needed = bassSize + samples.size
        if (needed > bass.size) {
            var capacity = bass.size
            while (capacity < needed) capacity = capacity * 3 / 2 + 1
            bass = bass.copyOf(capacity)
        }
        samples.copyInto(bass, bassSize)
        bassSize = needed
    }

    private companion object {
        const val INITIAL_BASS_SAMPLES = 16_384
    }
}
