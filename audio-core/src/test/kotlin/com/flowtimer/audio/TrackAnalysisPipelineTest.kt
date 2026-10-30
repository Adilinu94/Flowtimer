package com.flowtimer.audio

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.math.abs

class TrackAnalysisPipelineTest {

    private val rate = SyntheticTrack.RATE
    private val fixture: FloatArray by lazy {
        SyntheticTrack.concat(
            SyntheticTrack.silence(8.0),
            SyntheticTrack.build(8.0),
            SyntheticTrack.full(44.0),
        )
    }

    private fun analyse(
        track: FloatArray,
        durationMs: Long,
        chunkSizes: IntArray? = null,
    ): TrackAnalysis {
        val pipeline = TrackAnalysisPipeline(rate, durationMs)
        if (chunkSizes == null) {
            pipeline.feed(track)
        } else {
            var offset = 0
            var index = 0
            while (offset < track.size) {
                val end = minOf(offset + chunkSizes[index % chunkSizes.size], track.size)
                pipeline.feed(track, offset, end)
                offset = end
                index++
            }
        }
        return pipeline.finish()
    }

    @Test
    fun `one pass and random chunks agree`() {
        val single = analyse(fixture, durationMs = 60_000)

        val chunked = analyse(
            fixture,
            durationMs = 60_000,
            chunkSizes = intArrayOf(777, 4_321, 1, 20_000, 333),
        )

        assertThat(chunked.waveform.peaks).isEqualTo(single.waveform.peaks)
        assertThat(chunked.drops.map { it.timeMs }).isEqualTo(single.drops.map { it.timeMs })
        assertThat(chunked.drops.map { it.score }).isEqualTo(single.drops.map { it.score })
        assertThat(chunked.gain).isWithin(1e-9).of(single.gain)
    }

    @Test
    fun `a track without drops yields an empty list and the current version`() {
        val analysis = analyse(SyntheticTrack.full(40.0), durationMs = 40_000)

        assertThat(analysis.drops).isEmpty()
        assertThat(analysis.primaryDrop).isNull()
        assertThat(analysis.analysisVersion).isEqualTo(TrackAnalysis.CURRENT_VERSION)
        assertThat(analysis.waveform.columnCount).isEqualTo(Waveform.COLUMN_COUNT)
        assertThat(analysis.durationMs).isEqualTo(40_000)
    }

    @Test
    fun `the fixture yields a drop at sixteen seconds and a usable gain`() {
        val analysis = analyse(fixture, durationMs = 60_000)

        assertThat(analysis.drops).hasSize(1)
        assertThat(abs(analysis.drops[0].timeMs - 16_000)).isAtMost(100)
        assertThat(analysis.primaryDrop).isEqualTo(analysis.drops[0])
        assertThat(analysis.gain).isAtLeast(Loudness.MIN_GAIN)
        assertThat(analysis.gain).isAtMost(Loudness.MAX_GAIN)
    }

    @Test
    fun `too short tracks are rejected with a reason code`() {
        assertThat(AnalysisLimits.rejectReason(24_999)).isEqualTo(AnalysisLimits.TOO_SHORT)
        assertThat(AnalysisLimits.rejectReason(AnalysisLimits.MIN_DURATION_MS)).isNull()
        assertThat(AnalysisLimits.rejectReason(60_000)).isNull()
        assertThat(AnalysisLimits.rejectReason(721_000)).isEqualTo(AnalysisLimits.TOO_LONG)
    }
}
