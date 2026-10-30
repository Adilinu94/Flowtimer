package com.flowtimer.audio

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.math.abs

class DropDetectorTest {

    private fun detect(samples: FloatArray): List<DropCandidate> {
        val bands = SyntheticTrack.bands(samples)
        return DropDetector.detect(bands.totalDb, bands.bassDb, bands.highDb)
    }

    @Test
    fun `silence into a build into the full beat yields one drop at sixteen seconds`() {
        val track = SyntheticTrack.concat(
            SyntheticTrack.silence(8.0),
            SyntheticTrack.build(8.0),
            SyntheticTrack.full(44.0),
        )
        val bands = SyntheticTrack.bands(track)

        val drops = DropDetector.detect(bands.totalDb, bands.bassDb, bands.highDb)

        assertThat(drops).hasSize(1)
        assertThat(abs(drops[0].timeMs - 16_000)).isAtMost(100)
        assertThat(drops[0].score).isAtLeast(DropDetector.MIN_JUMP_DB)

        val refined = DropRefiner.refine(drops[0].timeMs, bands.bassDb)
        assertThat(abs(refined - 16_000)).isAtMost(100)
    }

    @Test
    fun `a steady noise floor yields no drop`() {
        val drops = detect(SyntheticTrack.noise(60.0))

        assertThat(drops).isEmpty()
    }

    @Test
    fun `a loud section without bass is rejected`() {
        // The level jumps by ~60 dB at eight seconds, but drums alone carry no
        // low end - without a bass onset the unit is not an active passage.
        val track = SyntheticTrack.concat(
            SyntheticTrack.silence(8.0),
            SyntheticTrack.build(44.0),
        )

        assertThat(detect(track)).isEmpty()
    }

    @Test
    fun `two equal candidates twelve seconds apart give one drop`() {
        val track = SyntheticTrack.concat(
            SyntheticTrack.silence(4.0),
            SyntheticTrack.build(4.0),
            SyntheticTrack.full(8.0),
            SyntheticTrack.build(4.0),
            SyntheticTrack.full(20.0),
        )

        val drops = detect(track)

        assertThat(drops).hasSize(1)
        assertThat(abs(drops[0].timeMs - 8_000)).isAtMost(100)
    }

    @Test
    fun `more than four strong candidates are cut to four`() {
        val parts = List(6) {
            SyntheticTrack.concat(SyntheticTrack.build(14.0), SyntheticTrack.full(10.0))
        }
        val track = SyntheticTrack.concat(*parts.toTypedArray())

        val drops = detect(track)

        assertThat(drops).hasSize(DropDetector.MAX_DROPS)
    }

    @Test
    fun `fewer than sixteen units yield no drop`() {
        assertThat(detect(SyntheticTrack.full(20.0))).isEmpty()

        val shortWithDrop = SyntheticTrack.concat(
            SyntheticTrack.build(4.0),
            SyntheticTrack.full(8.0),
        )
        assertThat(detect(shortWithDrop)).isEmpty()
    }
}
