package com.flowtimer.audio

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Belegt nur, dass das JVM-Modul eingebunden ist, kompiliert und seine Tests
 * laufen — die Modelle selbst bekommen ihre Tests in Phase 23 zusammen mit
 * dem Code, der sie erzeugt.
 */
class ModuleSmokeTest {

    @Test
    fun `a waveform exposes its columns`() {
        val waveform = Waveform(List(Waveform.COLUMN_COUNT) { 0 })

        assertThat(waveform.peaks).hasSize(Waveform.COLUMN_COUNT)
    }

    @Test
    fun `a waveform rejects a peak count that does not match`() {
        val failure = runCatching { Waveform(List(10) { 0 }) }.exceptionOrNull()

        assertThat(failure).isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `drops sort by time`() {
        val drops = listOf(DropCandidate(118_300), DropCandidate(45_200), DropCandidate(201_450))

        assertThat(drops.sortedBy { it.timeMs }.map { it.timeMs })
            .containsExactly(45_200L, 118_300L, 201_450L)
            .inOrder()
    }

    @Test
    fun `the primary drop follows the primary index`() {
        val analysis = TrackAnalysis(
            durationMs = 240_000,
            waveform = Waveform(List(Waveform.COLUMN_COUNT) { 0 }),
            drops = listOf(DropCandidate(45_200), DropCandidate(118_300)),
            primaryDropIndex = 1,
        )

        assertThat(analysis.primaryDrop?.timeMs).isEqualTo(118_300L)
    }

    @Test
    fun `an analysis without drops has no primary drop`() {
        val analysis = TrackAnalysis(
            durationMs = 240_000,
            waveform = Waveform(List(Waveform.COLUMN_COUNT) { 0 }),
            drops = emptyList(),
        )

        assertThat(analysis.primaryDrop).isNull()
    }

    @Test
    fun `a drop candidate rejects a negative timestamp`() {
        val failure = runCatching { DropCandidate(-1) }.exceptionOrNull()

        assertThat(failure).isInstanceOf(IllegalArgumentException::class.java)
    }
}
